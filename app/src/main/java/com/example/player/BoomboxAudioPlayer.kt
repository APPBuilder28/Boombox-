package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.Equalizer
import android.net.Uri
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BoomboxAudioPlayer(
    private val context: Context,
    private val onTrackStarted: (String) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var progressJob: Job? = null
    private var unmutedVolumeFraction: Float = 0.7f

    private val _playbackState = MutableStateFlow(
        PlaybackState(volumeFraction = readSystemVolumeFraction()),
    )
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _equalizerState = MutableStateFlow(EqualizerState())
    val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

    private fun readSystemVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun playQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        sourceLabel: String = "Library",
        shuffle: Boolean = false,
    ) {
        if (tracks.isEmpty()) return
        val ordered = if (shuffle) tracks.shuffled() else tracks
        val safeIndex = startIndex.coerceIn(0, ordered.lastIndex)
        _playbackState.update {
            it.copy(
                queue = ordered,
                currentIndex = safeIndex,
                sourceLabel = sourceLabel,
                isShuffleEnabled = if (shuffle) true else it.isShuffleEnabled,
            )
        }
        startTrackAtIndex(safeIndex, autoPlay = true)
    }

    fun loadTrackIfIdle(tracks: List<MusicTrack>, sourceLabel: String = "Library") {
        if (_playbackState.value.currentTrack != null || tracks.isEmpty()) return
        _playbackState.update {
            it.copy(
                queue = tracks,
                currentIndex = 0,
                currentTrack = tracks.first(),
                durationMs = tracks.first().durationMs,
                positionMs = 0L,
                isPlaying = false,
                sourceLabel = sourceLabel,
                volumeFraction = readSystemVolumeFraction(),
            )
        }
    }

    fun syncUpdatedTracks(updatedTracks: List<MusicTrack>) {
        val byId = updatedTracks.associateBy { it.id }
        _playbackState.update { state ->
            val updatedQueue = state.queue.mapNotNull { byId[it.id] }
            val current = state.currentTrack?.let { byId[it.id] }
            if (current == null && state.currentTrack != null) {
                releaseMediaPlayer()
                state.copy(
                    currentTrack = updatedQueue.firstOrNull(),
                    queue = updatedQueue,
                    currentIndex = if (updatedQueue.isNotEmpty()) 0 else -1,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = updatedQueue.firstOrNull()?.durationMs ?: 0L,
                )
            } else {
                val newIndex = current?.let { c -> updatedQueue.indexOfFirst { it.id == c.id } } ?: -1
                state.copy(
                    currentTrack = current,
                    queue = updatedQueue,
                    currentIndex = newIndex,
                )
            }
        }
    }

    fun togglePlayPause() {
        val state = _playbackState.value
        val current = state.currentTrack ?: return
        val mp = mediaPlayer
        if (mp == null) {
            val idx = state.currentIndex.takeIf { it in state.queue.indices } ?: 0
            startTrackAtIndex(idx, autoPlay = true)
            return
        }
        if (state.isPlaying) {
            runCatching { mp.pause() }
            _playbackState.update { it.copy(isPlaying = false) }
            stopProgressTicker()
        } else {
            runCatching {
                applySpeedToPlayer(mp, state.playbackSpeed)
                mp.start()
            }
            _playbackState.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    fun skipNext() {
        val state = _playbackState.value
        if (state.queue.isEmpty()) return
        val nextIndex = if (state.isShuffleEnabled && state.queue.size > 1) {
            val candidates = state.queue.indices.filter { it != state.currentIndex }
            candidates.random()
        } else {
            val next = state.currentIndex + 1
            if (next <= state.queue.lastIndex) next else 0
        }
        startTrackAtIndex(nextIndex, autoPlay = true)
    }

    fun skipPrevious() {
        val state = _playbackState.value
        if (state.queue.isEmpty()) return
        if (state.positionMs > 3000L && mediaPlayer != null) {
            seekTo(0L)
            return
        }
        val prevIndex = if (state.currentIndex > 0) state.currentIndex - 1 else state.queue.lastIndex
        startTrackAtIndex(prevIndex, autoPlay = true)
    }

    fun seekTo(positionMs: Long) {
        val state = _playbackState.value
        val clamped = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1L))
        runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun toggleRepeatMode() {
        _playbackState.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        _playbackState.update { it.copy(playbackSpeed = safeSpeed) }
        mediaPlayer?.let { mp ->
            val wasPlaying = _playbackState.value.isPlaying
            applySpeedToPlayer(mp, safeSpeed)
            if (!wasPlaying) {
                runCatching { if (mp.isPlaying) mp.pause() }
            }
        }
    }

    fun setVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetStreamVol = (clamped * max).toInt().coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStreamVol, 0)
        }
        runCatching {
            mediaPlayer?.setVolume(clamped, clamped)
        }
        if (clamped > 0.01f) {
            unmutedVolumeFraction = clamped
        }
        _playbackState.update {
            it.copy(
                volumeFraction = clamped,
                isMuted = clamped <= 0.005f,
            )
        }
    }

    fun toggleMute() {
        val state = _playbackState.value
        if (state.isMuted || state.volumeFraction <= 0.005f) {
            setVolumeFraction(unmutedVolumeFraction.coerceAtLeast(0.4f))
        } else {
            unmutedVolumeFraction = state.volumeFraction
            setVolumeFraction(0f)
        }
    }

    fun applyEqualizerConfig(enabled: Boolean, preset: EqualizerPreset, bandLevelsDb: List<Float>) {
        val normalized = if (bandLevelsDb.size == 5) bandLevelsDb else listOf(0f, 0f, 0f, 0f, 0f)
        _equalizerState.update {
            it.copy(
                isEnabled = enabled,
                preset = preset,
                bandLevelsDb = normalized,
            )
        }
        applyEqualizerToHardware()
    }

    private fun startTrackAtIndex(index: Int, autoPlay: Boolean) {
        val queue = _playbackState.value.queue
        if (index !in queue.indices) return
        val track = queue[index]
        releaseMediaPlayer()

        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            when {
                !track.filePath.isNullOrBlank() -> mp.setDataSource(track.filePath)
                !track.contentUri.isNullOrBlank() -> mp.setDataSource(context, Uri.parse(track.contentUri))
                else -> return
            }
            mp.setOnPreparedListener { prepared ->
                val actualDuration = prepared.duration.toLong().takeIf { it > 0L } ?: track.durationMs
                val vol = _playbackState.value.volumeFraction
                runCatching { prepared.setVolume(vol, vol) }
                attachHardwareEqualizer(prepared.audioSessionId)
                _playbackState.update {
                    it.copy(
                        currentTrack = track,
                        currentIndex = index,
                        durationMs = actualDuration,
                        positionMs = 0L,
                        isPlaying = autoPlay,
                    )
                }
                if (autoPlay) {
                    applySpeedToPlayer(prepared, _playbackState.value.playbackSpeed)
                    prepared.start()
                    onTrackStarted(track.id)
                    startProgressTicker()
                }
            }
            mp.setOnCompletionListener {
                handleTrackCompleted()
            }
            mp.setOnErrorListener { _, _, _ ->
                _playbackState.update { it.copy(isPlaying = false) }
                stopProgressTicker()
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            releaseMediaPlayer()
            _playbackState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = index,
                    durationMs = track.durationMs,
                    positionMs = 0L,
                    isPlaying = false,
                )
            }
        }
    }

    private fun handleTrackCompleted() {
        val state = _playbackState.value
        when (state.repeatMode) {
            RepeatMode.ONE -> {
                startTrackAtIndex(state.currentIndex, autoPlay = true)
            }
            RepeatMode.ALL -> {
                skipNext()
            }
            RepeatMode.OFF -> {
                if (state.isShuffleEnabled && state.queue.size > 1) {
                    skipNext()
                } else if (state.currentIndex < state.queue.lastIndex) {
                    startTrackAtIndex(state.currentIndex + 1, autoPlay = true)
                } else {
                    stopProgressTicker()
                    _playbackState.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                }
            }
        }
    }

    private fun applySpeedToPlayer(mp: MediaPlayer, speed: Float) {
        runCatching {
            val params: PlaybackParams = mp.playbackParams ?: PlaybackParams()
            params.speed = speed
            mp.playbackParams = params
        }
    }

    private fun attachHardwareEqualizer(audioSessionId: Int) {
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            val bands = eq.numberOfBands.toInt().coerceAtMost(5)
            val labels = (0 until bands).map { band ->
                val hz = eq.getCenterFreq(band.toShort()) / 1000
                if (hz >= 1000) "%.1fkHz".format(hz / 1000f) else "${hz}Hz"
            }
            if (labels.size == 5) {
                _equalizerState.update { it.copy(bandFrequenciesLabel = labels) }
            }
            applyEqualizerToHardware()
        }
    }

    private fun applyEqualizerToHardware() {
        val eq = equalizer ?: return
        val eqState = _equalizerState.value
        runCatching {
            eq.enabled = eqState.isEnabled
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val count = eq.numberOfBands.toInt().coerceAtMost(eqState.bandLevelsDb.size)
            for (i in 0 until count) {
                val targetMb = (eqState.bandLevelsDb[i] * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(i.toShort(), targetMb)
            }
        }
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    runCatching {
                        if (mp.isPlaying) {
                            val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                            _playbackState.update { it.copy(positionMs = pos) }
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releaseMediaPlayer() {
        stopProgressTicker()
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        releaseMediaPlayer()
        scope.cancel()
    }
}
