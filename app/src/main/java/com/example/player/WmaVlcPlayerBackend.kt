package com.example.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import com.example.data.MusicTrack
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer

/**
 * Native LibVLC audio backend for universal WMA / ASF (WMAv1, WMAv2, WMA Pro, WMA Lossless)
 * playback across all Android devices — supports local file paths, SAF content:// URIs,
 * seeking, playback speed, volume/ducking, and 5-band Equalizer mapping.
 */
class WmaVlcPlayerBackend(
    private val context: Context,
    private val onPreparedOrPlaying: (durationMs: Long) -> Unit,
    private val onDurationChanged: (durationMs: Long) -> Unit,
    private val onCompleted: () -> Unit,
    private val onError: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var libVlc: LibVLC? = null
    private var vlcPlayer: VlcMediaPlayer? = null
    private var activePfd: ParcelFileDescriptor? = null
    private var isPreparedSignaled: Boolean = false
    private var pendingAutoPlay: Boolean = true
    private var lastVolumeFraction: Float = 0.7f
    private var lastSpeed: Float = 1.0f

    val isPlaying: Boolean
        get() = runCatching { vlcPlayer?.isPlaying == true }.getOrDefault(false)

    val currentPositionMs: Long
        get() = runCatching { vlcPlayer?.time?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)

    val durationMs: Long
        get() = runCatching { vlcPlayer?.length?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)

    private fun ensurePlayer(): VlcMediaPlayer {
        val existing = vlcPlayer
        if (existing != null) return existing

        val vlc = libVlc ?: LibVLC(
            context.applicationContext,
            arrayListOf(
                "--no-video",
                "--aout=opensles",
                "--audio-time-stretch",
            ),
        ).also { libVlc = it }

        val player = VlcMediaPlayer(vlc)
        player.setEventListener { event ->
            when (event.type) {
                VlcMediaPlayer.Event.Playing -> {
                    val dur = player.length.coerceAtLeast(0L)
                    mainHandler.post {
                        if (!isPreparedSignaled) {
                            isPreparedSignaled = true
                            applyVolume(lastVolumeFraction)
                            applySpeed(lastSpeed)
                            onPreparedOrPlaying(dur)
                            if (!pendingAutoPlay) {
                                runCatching { player.pause() }
                            }
                        } else if (dur > 0L) {
                            onDurationChanged(dur)
                        }
                    }
                }

                VlcMediaPlayer.Event.LengthChanged -> {
                    val dur = event.lengthChanged.coerceAtLeast(0L)
                    if (dur > 0L) {
                        mainHandler.post { onDurationChanged(dur) }
                    }
                }

                VlcMediaPlayer.Event.EndReached -> {
                    mainHandler.post { onCompleted() }
                }

                VlcMediaPlayer.Event.EncounteredError -> {
                    mainHandler.post { onError() }
                }
            }
        }
        vlcPlayer = player
        return player
    }

    fun startTrack(
        track: MusicTrack,
        autoPlay: Boolean,
        volumeFraction: Float,
        playbackSpeed: Float,
        eqEnabled: Boolean,
        eqBandLevelsDb: List<Float>,
    ): Boolean {
        stopAndCloseMedia()
        pendingAutoPlay = autoPlay
        isPreparedSignaled = false
        lastVolumeFraction = volumeFraction
        lastSpeed = playbackSpeed

        return runCatching {
            val player = ensurePlayer()
            val vlc = libVlc ?: return false

            val media = when {
                !track.filePath.isNullOrBlank() -> Media(vlc, track.filePath)
                !track.contentUri.isNullOrBlank() -> {
                    val pfd = context.contentResolver.openFileDescriptor(Uri.parse(track.contentUri), "r")
                        ?: return false
                    activePfd = pfd
                    Media(vlc, pfd.fileDescriptor)
                }
                else -> return false
            }

            media.addOption(":no-video")
            player.media = media
            media.release()

            applyEqualizer(eqEnabled, eqBandLevelsDb)
            applyVolume(volumeFraction)
            applySpeed(playbackSpeed)
            player.play()
            true
        }.getOrElse {
            stopAndCloseMedia()
            false
        }
    }

    fun pause() {
        runCatching {
            if (vlcPlayer?.isPlaying == true) {
                vlcPlayer?.pause()
            }
        }
    }

    fun resume() {
        runCatching {
            applyVolume(lastVolumeFraction)
            applySpeed(lastSpeed)
            vlcPlayer?.play()
        }
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            vlcPlayer?.time = positionMs.coerceAtLeast(0L)
        }
    }

    fun applyVolume(effectiveFraction: Float) {
        lastVolumeFraction = effectiveFraction.coerceIn(0f, 1f)
        runCatching {
            vlcPlayer?.volume = (lastVolumeFraction * 100f).toInt().coerceIn(0, 100)
        }
    }

    fun applySpeed(speed: Float) {
        lastSpeed = speed.coerceIn(0.5f, 2.0f)
        runCatching {
            vlcPlayer?.rate = lastSpeed
        }
    }

    fun applyEqualizer(enabled: Boolean, fiveBandDb: List<Float>) {
        val player = vlcPlayer ?: return
        runCatching {
            if (!enabled || fiveBandDb.size < 5) {
                player.setEqualizer(null)
                return
            }
            // Map Boombox's 5 bands (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz) onto VLC's 10-band EQ
            val eq = VlcMediaPlayer.Equalizer.create()
            eq.preAmp = 0f
            val b0 = fiveBandDb[0].coerceIn(-12f, 12f)
            val b1 = fiveBandDb[1].coerceIn(-12f, 12f)
            val b2 = fiveBandDb[2].coerceIn(-12f, 12f)
            val b3 = fiveBandDb[3].coerceIn(-12f, 12f)
            val b4 = fiveBandDb[4].coerceIn(-12f, 12f)
            val tenBands = floatArrayOf(
                b0,                 // 60Hz
                (b0 + b1) * 0.5f,   // 170Hz
                b1,                 // 310Hz
                (b1 + b2) * 0.5f,   // 600Hz
                b2,                 // 1kHz
                (b2 + b3) * 0.5f,   // 3kHz
                b3,                 // 6kHz
                (b3 + b4) * 0.5f,   // 12kHz
                b4,                 // 14kHz
                b4,                 // 16kHz
            )
            for (i in tenBands.indices) {
                eq.setAmp(i, tenBands[i])
            }
            player.setEqualizer(eq)
        }
    }

    fun stopAndCloseMedia() {
        runCatching { vlcPlayer?.stop() }
        runCatching { activePfd?.close() }
        activePfd = null
        isPreparedSignaled = false
    }

    fun release() {
        stopAndCloseMedia()
        runCatching {
            vlcPlayer?.setEventListener(null)
            vlcPlayer?.release()
        }
        vlcPlayer = null
        runCatching { libVlc?.release() }
        libVlc = null
    }
}
