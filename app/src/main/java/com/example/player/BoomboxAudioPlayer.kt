package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import com.example.data.AudioFocusBehavior
import com.example.data.DabStation
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.RepeatMode
import com.example.data.VisualizerFrame
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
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
import kotlinx.coroutines.withContext

class BoomboxAudioPlayer(
    private val context: Context,
    private val onTrackStarted: (String) -> Unit,
    private val shouldStopAfterCurrentSong: () -> Boolean = { false },
    private val onStoppedAtEndOfSong: () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var nextMediaPlayer: MediaPlayer? = null
    private var preparedNextIndex: Int? = null
    private var isNextPrepared: Boolean = false
    private var equalizer: Equalizer? = null
    private var useVlcForCurrentTrack: Boolean = false
    private var pendingVlcTrack: MusicTrack? = null
    private var pendingVlcIndex: Int = -1
    private var pendingVlcAutoPlay: Boolean = true
    private var progressJob: Job? = null
    private var visualizerJob: Job? = null
    private var fadeJob: Job? = null
    private var unmutedVolumeFraction: Float = 0.7f
    private var onStreamErrorCallback: ((String) -> Unit)? = null

    private val vlcBackend: WmaVlcPlayerBackend by lazy {
        WmaVlcPlayerBackend(
            context = context,
            onPreparedOrPlaying = { reportedDurationMs ->
                val track = pendingVlcTrack ?: _playbackState.value.currentTrack ?: return@WmaVlcPlayerBackend
                val actualDuration = reportedDurationMs.takeIf { it > 0L } ?: track.durationMs
                isDucked = false
                applyEffectivePlayerVolume()
                _playbackState.update {
                    it.copy(
                        currentTrack = track,
                        currentIndex = pendingVlcIndex.takeIf { idx -> idx >= 0 } ?: it.currentIndex,
                        durationMs = actualDuration,
                        positionMs = 0L,
                        isPlaying = pendingVlcAutoPlay,
                        isLiveStream = false,
                        isBuffering = false,
                        activeDabStation = null,
                    )
                }
                if (pendingVlcAutoPlay) {
                    onTrackStarted(track.id)
                    syncForegroundService(isPlayingOrBuffering = true)
                    startProgressTicker()
                    startVisualizerTicker()
                }
            },
            onDurationChanged = { reportedDurationMs ->
                if (useVlcForCurrentTrack && reportedDurationMs > 0L) {
                    _playbackState.update { it.copy(durationMs = reportedDurationMs) }
                    if (_playbackState.value.currentTrack != null) {
                        syncForegroundService(isPlayingOrBuffering = _playbackState.value.isPlaying)
                    }
                }
            },
            onCompleted = {
                if (useVlcForCurrentTrack) {
                    handleTrackCompleted()
                }
            },
            onError = {
                if (useVlcForCurrentTrack) {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    stopProgressTicker()
                    stopVisualizerTicker()
                    syncForegroundService(isPlayingOrBuffering = false)
                }
            },
        )
    }

    // WAV PCM direct reader for zero-permission exact waveform & beat analysis
    private var wavFilePath: String? = null
    private var wavSampleRate: Int = 44100
    private var wavChannels: Int = 1
    private var wavDataOffset: Long = 44L
    private var wavDataSize: Long = 0L

    // Playback feature settings
    private var gaplessPlaybackEnabled: Boolean = true
    private var fadeOnTrackEndEnabled: Boolean = false
    private var audioFocusBehavior: AudioFocusBehavior = AudioFocusBehavior.PAUSE_AND_DUCK
    private var isDucked: Boolean = false
    private var pausedByAudioFocus: Boolean = false
    private var bluetoothAutoPlayBlockUntilMs: Long = 0L
    private var liveStreamStartedAtMs: Long = 0L

    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (audioFocusBehavior) {
            AudioFocusBehavior.IGNORE -> Unit
            AudioFocusBehavior.PAUSE_ONLY -> {
                when (focusChange) {
                    AudioManager.AUDIOFOCUS_LOSS,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (_playbackState.value.isPlaying) {
                            pausedByAudioFocus = focusChange != AudioManager.AUDIOFOCUS_LOSS
                            pauseInternal()
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        if (pausedByAudioFocus && System.currentTimeMillis() > bluetoothAutoPlayBlockUntilMs) {
                            pausedByAudioFocus = false
                            resumeInternal()
                        }
                    }
                }
            }
            AudioFocusBehavior.PAUSE_AND_DUCK -> {
                when (focusChange) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        pausedByAudioFocus = false
                        isDucked = false
                        if (_playbackState.value.isPlaying) pauseInternal()
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        if (_playbackState.value.isPlaying) {
                            pausedByAudioFocus = true
                            pauseInternal()
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (_playbackState.value.isPlaying) {
                            isDucked = true
                            applyEffectivePlayerVolume()
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        isDucked = false
                        applyEffectivePlayerVolume()
                        if (pausedByAudioFocus && System.currentTimeMillis() > bluetoothAutoPlayBlockUntilMs) {
                            pausedByAudioFocus = false
                            resumeInternal()
                        }
                    }
                }
            }
        }
    }

    private val _playbackState = MutableStateFlow(
        PlaybackState(volumeFraction = readSystemVolumeFraction()),
    )
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _equalizerState = MutableStateFlow(EqualizerState())
    val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

    private val _visualizerFrame = MutableStateFlow(VisualizerFrame())
    val visualizerFrame: StateFlow<VisualizerFrame> = _visualizerFrame.asStateFlow()

    private fun readSystemVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    private fun syncForegroundService(isPlayingOrBuffering: Boolean) {
        BoomboxPlaybackService.syncService(context, isPlaying = isPlayingOrBuffering)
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
                isLiveStream = false,
                isBuffering = false,
                activeDabStation = null,
                isShuffleEnabled = if (shuffle) true else it.isShuffleEnabled,
            )
        }
        startTrackAtIndex(safeIndex, autoPlay = true)
    }

    fun playDabStation(
        stations: List<DabStation>,
        index: Int,
        onStreamError: (String) -> Unit = {},
    ) {
        if (stations.isEmpty()) return
        onStreamErrorCallback = onStreamError
        val safeIndex = index.coerceIn(0, stations.lastIndex)
        val station = stations[safeIndex]
        val virtualTrack = MusicTrack(
            id = station.id,
            title = station.name,
            artist = "${station.ensemble} • ${station.bitrateLabel}",
            album = "${station.genre} • ${station.frequencyChannel}",
            folderPath = "DAB Radio",
            folderName = "DAB Radio",
            filePath = null,
            contentUri = station.streamUrl,
            durationMs = 0L,
            fileSizeBytes = 0L,
            dateAddedEpochSec = System.currentTimeMillis() / 1000L,
            artworkKey = station.artworkKey,
            isFavorite = station.isFavorite,
            playCount = 0,
            lastPlayedAt = System.currentTimeMillis(),
            mimeType = "audio/mpeg",
        )

        releaseMediaPlayer()
        clearWavMetadata()

        _playbackState.update {
            it.copy(
                currentTrack = virtualTrack,
                isLiveStream = true,
                isBuffering = true,
                isPlaying = false,
                activeDabStation = station,
                dabStations = stations,
                dabIndex = safeIndex,
                positionMs = 0L,
                durationMs = 0L,
                sourceLabel = "DAB+ Live • ${station.frequencyChannel}",
            )
        }
        syncForegroundService(isPlayingOrBuffering = true)

        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            mp.setDataSource(station.streamUrl)
            mp.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) {
                    runCatching { prepared.release() }
                    return@setOnPreparedListener
                }
                isDucked = false
                liveStreamStartedAtMs = System.currentTimeMillis()
                applyEffectivePlayerVolume()
                attachHardwareEqualizer(prepared.audioSessionId)
                requestAudioFocusIfNeeded()
                prepared.start()
                _playbackState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = true,
                    )
                }
                syncForegroundService(isPlayingOrBuffering = true)
                startProgressTicker()
                startVisualizerTicker()
            }
            mp.setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                        _playbackState.update { it.copy(isBuffering = true) }
                        true
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                        _playbackState.update { it.copy(isBuffering = false) }
                        true
                    }
                    else -> false
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                _playbackState.update { it.copy(isBuffering = false, isPlaying = false) }
                stopProgressTicker()
                stopVisualizerTicker()
                syncForegroundService(isPlayingOrBuffering = false)
                onStreamErrorCallback?.invoke("Could not connect to ${station.name}. Try another DAB station.")
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            releaseMediaPlayer()
            _playbackState.update { it.copy(isBuffering = false, isPlaying = false) }
            syncForegroundService(isPlayingOrBuffering = false)
            onStreamErrorCallback?.invoke("Unable to open stream for ${station.name}")
        }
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
                isLiveStream = false,
                isBuffering = false,
                activeDabStation = null,
                sourceLabel = sourceLabel,
                volumeFraction = readSystemVolumeFraction(),
            )
        }
    }

    fun syncUpdatedTracks(updatedTracks: List<MusicTrack>) {
        if (_playbackState.value.isLiveStream) return
        val byId = updatedTracks.associateBy { it.id }
        _playbackState.update { state ->
            val updatedQueue = state.queue.mapNotNull { byId[it.id] }
            val current = state.currentTrack?.let { byId[it.id] }
            if (current == null && state.currentTrack != null) {
                releaseMediaPlayer()
                syncForegroundService(false)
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
        if (state.isLiveStream) {
            if (state.isPlaying || state.isBuffering) {
                pausedByAudioFocus = false
                pauseInternal()
            } else {
                val stations = state.dabStations
                val idx = state.dabIndex
                if (stations.isNotEmpty() && idx in stations.indices) {
                    playDabStation(stations, idx) { msg -> onStreamErrorCallback?.invoke(msg) }
                }
            }
            return
        }

        if (state.currentTrack == null) return
        if (!useVlcForCurrentTrack && mediaPlayer == null) {
            val idx = state.currentIndex.takeIf { it in state.queue.indices } ?: 0
            startTrackAtIndex(idx, autoPlay = true)
            return
        }
        if (state.isPlaying) {
            pausedByAudioFocus = false
            pauseInternal()
        } else {
            resumeInternal()
        }
    }

    fun resumePlayback() {
        val state = _playbackState.value
        if (state.isPlaying) return
        if (state.isLiveStream) {
            val stations = state.dabStations
            val idx = state.dabIndex
            if (stations.isNotEmpty() && idx in stations.indices) {
                playDabStation(stations, idx) { msg -> onStreamErrorCallback?.invoke(msg) }
            }
            return
        }
        if (state.currentTrack == null) return
        if (!useVlcForCurrentTrack && mediaPlayer == null) {
            val idx = state.currentIndex.takeIf { it in state.queue.indices } ?: 0
            startTrackAtIndex(idx, autoPlay = true)
            return
        }
        resumeInternal()
    }

    fun pausePlayback() {
        pausedByAudioFocus = false
        pauseInternal()
    }

    fun enforceBluetoothAutoPlayBlock() {
        bluetoothAutoPlayBlockUntilMs = System.currentTimeMillis() + 5000L
        pausedByAudioFocus = false
        if (!_playbackState.value.isPlaying) {
            runCatching { if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause() }
            if (useVlcForCurrentTrack && vlcBackend.isPlaying) {
                vlcBackend.pause()
            }
        }
    }

    fun fadeOutAndPause() {
        fadeJob?.cancel()
        if (!_playbackState.value.isPlaying || (!useVlcForCurrentTrack && mediaPlayer == null)) {
            pausePlayback()
            return
        }
        fadeJob = scope.launch {
            val startVol = _playbackState.value.volumeFraction.coerceAtLeast(0.1f)
            val steps = 15
            for (i in steps downTo 1) {
                val v = startVol * (i.toFloat() / steps.toFloat())
                if (useVlcForCurrentTrack) {
                    vlcBackend.applyVolume(v)
                } else {
                    runCatching { mediaPlayer?.setVolume(v, v) }
                }
                delay(100L)
            }
            pausePlayback()
            applyEffectivePlayerVolume()
        }
    }

    private fun pauseInternal() {
        fadeJob?.cancel()
        if (_playbackState.value.isLiveStream) {
            releaseMediaPlayer()
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
        } else if (useVlcForCurrentTrack) {
            vlcBackend.pause()
            _playbackState.update { it.copy(isPlaying = false) }
        } else {
            runCatching { mediaPlayer?.pause() }
            _playbackState.update { it.copy(isPlaying = false) }
        }
        stopProgressTicker()
        stopVisualizerTicker()
        syncForegroundService(isPlayingOrBuffering = false)
    }

    private fun resumeInternal() {
        if (_playbackState.value.isLiveStream) {
            val st = _playbackState.value
            if (st.dabStations.isNotEmpty() && st.dabIndex in st.dabStations.indices) {
                playDabStation(st.dabStations, st.dabIndex) { msg -> onStreamErrorCallback?.invoke(msg) }
            }
            return
        }
        if (useVlcForCurrentTrack) {
            requestAudioFocusIfNeeded()
            isDucked = false
            applyEffectivePlayerVolume()
            vlcBackend.applySpeed(_playbackState.value.playbackSpeed)
            vlcBackend.resume()
            _playbackState.update { it.copy(isPlaying = true) }
            syncForegroundService(isPlayingOrBuffering = true)
            startProgressTicker()
            startVisualizerTicker()
            return
        }
        val mp = mediaPlayer ?: return
        requestAudioFocusIfNeeded()
        isDucked = false
        applyEffectivePlayerVolume()
        runCatching {
            applySpeedToPlayer(mp, _playbackState.value.playbackSpeed)
            mp.start()
        }
        _playbackState.update { it.copy(isPlaying = true) }
        syncForegroundService(isPlayingOrBuffering = true)
        startProgressTicker()
        startVisualizerTicker()
    }

    fun skipNext() {
        val state = _playbackState.value
        if (state.isLiveStream && state.dabStations.isNotEmpty()) {
            val nextIdx = (state.dabIndex + 1) % state.dabStations.size
            playDabStation(state.dabStations, nextIdx) { msg -> onStreamErrorCallback?.invoke(msg) }
            return
        }
        if (state.queue.isEmpty()) return
        val nextIndex = if (state.isShuffleEnabled && state.queue.size > 1) {
            state.queue.indices.filter { it != state.currentIndex }.random()
        } else {
            val next = state.currentIndex + 1
            if (next <= state.queue.lastIndex) next else 0
        }
        startTrackAtIndex(nextIndex, autoPlay = true)
    }

    fun skipPrevious() {
        val state = _playbackState.value
        if (state.isLiveStream && state.dabStations.isNotEmpty()) {
            val prevIdx = if (state.dabIndex > 0) state.dabIndex - 1 else state.dabStations.lastIndex
            playDabStation(state.dabStations, prevIdx) { msg -> onStreamErrorCallback?.invoke(msg) }
            return
        }
        if (state.queue.isEmpty()) return
        if (state.positionMs > 3000L && (mediaPlayer != null || useVlcForCurrentTrack)) {
            seekTo(0L)
            return
        }
        val prevIndex = if (state.currentIndex > 0) state.currentIndex - 1 else state.queue.lastIndex
        startTrackAtIndex(prevIndex, autoPlay = true)
    }

    fun seekTo(positionMs: Long) {
        val state = _playbackState.value
        if (state.isLiveStream) return
        val clamped = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1L))
        if (useVlcForCurrentTrack) {
            vlcBackend.seekTo(clamped)
        } else {
            runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
        }
        _playbackState.update { it.copy(positionMs = clamped) }
        applyEffectivePlayerVolume()
        if (state.currentTrack != null) {
            syncForegroundService(isPlayingOrBuffering = state.isPlaying)
        }
    }

    fun toggleRepeatMode() {
        _playbackState.update { it.copy(repeatMode = it.repeatMode.next()) }
        refreshGaplessNextTrack()
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
        refreshGaplessNextTrack()
    }

    fun setGaplessPlaybackEnabled(enabled: Boolean) {
        if (gaplessPlaybackEnabled == enabled) return
        gaplessPlaybackEnabled = enabled
        if (enabled) refreshGaplessNextTrack() else clearNextMediaPlayer()
    }

    fun setFadeOnTrackEndEnabled(enabled: Boolean) {
        fadeOnTrackEndEnabled = enabled
        if (!enabled) applyEffectivePlayerVolume()
    }

    fun setAudioFocusBehavior(behavior: AudioFocusBehavior) {
        audioFocusBehavior = behavior
        if (behavior == AudioFocusBehavior.IGNORE) {
            isDucked = false
            applyEffectivePlayerVolume()
            abandonAudioFocus()
        } else if (_playbackState.value.isPlaying) {
            requestAudioFocusIfNeeded()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        _playbackState.update { it.copy(playbackSpeed = safeSpeed) }
        if (_playbackState.value.isLiveStream) return
        if (useVlcForCurrentTrack) {
            vlcBackend.applySpeed(safeSpeed)
            if (_playbackState.value.currentTrack != null) {
                syncForegroundService(isPlayingOrBuffering = _playbackState.value.isPlaying)
            }
            return
        }
        mediaPlayer?.let { mp ->
            val wasPlaying = _playbackState.value.isPlaying
            applySpeedToPlayer(mp, safeSpeed)
            if (!wasPlaying) {
                runCatching { if (mp.isPlaying) mp.pause() }
            }
        }
        if (_playbackState.value.currentTrack != null) {
            syncForegroundService(isPlayingOrBuffering = _playbackState.value.isPlaying)
        }
    }

    fun setVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetStreamVol = (clamped * max).toInt().coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStreamVol, 0)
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
        applyEffectivePlayerVolume()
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

    private fun applyEffectivePlayerVolume(fadeMultiplier: Float = 1f) {
        val base = _playbackState.value.volumeFraction.coerceIn(0f, 1f)
        val duckMult = if (isDucked) 0.25f else 1.0f
        val effective = (base * duckMult * fadeMultiplier).coerceIn(0f, 1f)
        if (useVlcForCurrentTrack) {
            vlcBackend.applyVolume(effective)
        } else {
            runCatching { mediaPlayer?.setVolume(effective, effective) }
            runCatching { nextMediaPlayer?.setVolume(base * duckMult, base * duckMult) }
        }
    }

    private fun requestAudioFocusIfNeeded() {
        if (audioFocusBehavior == AudioFocusBehavior.IGNORE) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            audioFocusRequest = req
            runCatching { audioManager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req ->
                runCatching { audioManager.abandonAudioFocusRequest(req) }
            }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(audioFocusListener) }
        }
    }

    private fun isWmaOrAsfTrack(track: MusicTrack): Boolean {
        val path = (track.filePath ?: track.contentUri ?: track.fileName).lowercase()
        val mime = track.mimeType.lowercase()
        return path.endsWith(".wma") || path.endsWith(".asf") ||
            mime.contains("wma") || mime.contains("ms-asf")
    }

    private fun startTrackWithVlcBackend(track: MusicTrack, index: Int, autoPlay: Boolean) {
        useVlcForCurrentTrack = true
        pendingVlcTrack = track
        pendingVlcIndex = index
        pendingVlcAutoPlay = autoPlay
        if (autoPlay) requestAudioFocusIfNeeded()

        val eq = _equalizerState.value
        val started = vlcBackend.startTrack(
            track = track,
            autoPlay = autoPlay,
            volumeFraction = _playbackState.value.volumeFraction,
            playbackSpeed = _playbackState.value.playbackSpeed,
            eqEnabled = eq.isEnabled,
            eqBandLevelsDb = eq.bandLevelsDb,
        )
        if (started) {
            _playbackState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = index,
                    durationMs = track.durationMs,
                    positionMs = 0L,
                    isPlaying = autoPlay,
                    isLiveStream = false,
                    isBuffering = false,
                    activeDabStation = null,
                )
            }
            if (autoPlay) {
                syncForegroundService(isPlayingOrBuffering = true)
            }
        } else {
            useVlcForCurrentTrack = false
            _playbackState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = index,
                    durationMs = track.durationMs,
                    positionMs = 0L,
                    isPlaying = false,
                )
            }
            syncForegroundService(isPlayingOrBuffering = false)
        }
    }

    private fun startTrackAtIndex(index: Int, autoPlay: Boolean) {
        val queue = _playbackState.value.queue
        if (index !in queue.indices) return
        val track = queue[index]
        releaseMediaPlayer()
        loadWavMetadata(track.filePath)

        // Route WMA / ASF files directly through the bundled LibVLC decoder
        if (isWmaOrAsfTrack(track)) {
            startTrackWithVlcBackend(track, index, autoPlay)
            return
        }

        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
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
                isDucked = false
                applyEffectivePlayerVolume()
                attachHardwareEqualizer(prepared.audioSessionId)
                _playbackState.update {
                    it.copy(
                        currentTrack = track,
                        currentIndex = index,
                        durationMs = actualDuration,
                        positionMs = 0L,
                        isPlaying = autoPlay,
                        isLiveStream = false,
                        isBuffering = false,
                        activeDabStation = null,
                    )
                }
                if (autoPlay) {
                    requestAudioFocusIfNeeded()
                    applySpeedToPlayer(prepared, _playbackState.value.playbackSpeed)
                    prepared.start()
                    onTrackStarted(track.id)
                    syncForegroundService(isPlayingOrBuffering = true)
                    startProgressTicker()
                    startVisualizerTicker()
                }
                refreshGaplessNextTrack()
            }
            mp.setOnCompletionListener {
                handleTrackCompleted()
            }
            mp.setOnErrorListener { _, _, _ ->
                // Automatic fallback to LibVLC if device's MediaPlayer lacks codec support (e.g. renamed WMA)
                releaseMediaPlayer()
                startTrackWithVlcBackend(track, index, autoPlay)
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            releaseMediaPlayer()
            startTrackWithVlcBackend(track, index, autoPlay)
        }
    }

    private fun resolveNextIndexForCompletion(state: PlaybackState): Int? {
        if (state.isLiveStream || state.queue.isEmpty()) return null
        return when (state.repeatMode) {
            RepeatMode.ONE -> state.currentIndex.takeIf { it in state.queue.indices }
            RepeatMode.ALL -> {
                if (state.isShuffleEnabled && state.queue.size > 1) {
                    state.queue.indices.filter { it != state.currentIndex }.random()
                } else {
                    val next = state.currentIndex + 1
                    if (next <= state.queue.lastIndex) next else 0
                }
            }
            RepeatMode.OFF -> {
                if (state.isShuffleEnabled && state.queue.size > 1) {
                    state.queue.indices.filter { it != state.currentIndex }.random()
                } else if (state.currentIndex < state.queue.lastIndex) {
                    state.currentIndex + 1
                } else {
                    null
                }
            }
        }
    }

    fun refreshGaplessNextTrack() {
        clearNextMediaPlayer()
        if (!gaplessPlaybackEnabled || useVlcForCurrentTrack || _playbackState.value.isLiveStream || shouldStopAfterCurrentSong()) return
        val currentMp = mediaPlayer ?: return
        val state = _playbackState.value
        val nextIndex = resolveNextIndexForCompletion(state) ?: return
        val nextTrack = state.queue.getOrNull(nextIndex) ?: return
        if (isWmaOrAsfTrack(nextTrack)) return

        val nextMp = MediaPlayer()
        nextMediaPlayer = nextMp
        preparedNextIndex = nextIndex
        isNextPrepared = false
        try {
            nextMp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            nextMp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            when {
                !nextTrack.filePath.isNullOrBlank() -> nextMp.setDataSource(nextTrack.filePath)
                !nextTrack.contentUri.isNullOrBlank() -> nextMp.setDataSource(context, Uri.parse(nextTrack.contentUri))
                else -> {
                    clearNextMediaPlayer()
                    return
                }
            }
            nextMp.setOnPreparedListener { preparedNext ->
                if (nextMediaPlayer !== preparedNext || mediaPlayer !== currentMp) {
                    runCatching { preparedNext.release() }
                    return@setOnPreparedListener
                }
                val vol = _playbackState.value.volumeFraction
                runCatching { preparedNext.setVolume(vol, vol) }
                isNextPrepared = true
                runCatching { currentMp.setNextMediaPlayer(preparedNext) }
            }
            nextMp.setOnErrorListener { _, _, _ ->
                clearNextMediaPlayer()
                true
            }
            nextMp.prepareAsync()
        } catch (_: Exception) {
            clearNextMediaPlayer()
        }
    }

    private fun clearNextMediaPlayer() {
        runCatching { mediaPlayer?.setNextMediaPlayer(null) }
        runCatching { nextMediaPlayer?.release() }
        nextMediaPlayer = null
        preparedNextIndex = null
        isNextPrepared = false
    }

    private fun handleTrackCompleted() {
        if (shouldStopAfterCurrentSong()) {
            clearNextMediaPlayer()
            stopProgressTicker()
            stopVisualizerTicker()
            _playbackState.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
            syncForegroundService(isPlayingOrBuffering = false)
            onStoppedAtEndOfSong()
            return
        }

        val state = _playbackState.value
        val promotedPlayer = nextMediaPlayer
        val promotedIndex = preparedNextIndex
        if (gaplessPlaybackEnabled && promotedPlayer != null && isNextPrepared && promotedIndex != null && promotedIndex in state.queue.indices) {
            val finishedPlayer = mediaPlayer
            val nextTrack = state.queue[promotedIndex]

            mediaPlayer = promotedPlayer
            nextMediaPlayer = null
            preparedNextIndex = null
            isNextPrepared = false

            runCatching { finishedPlayer?.release() }
            loadWavMetadata(nextTrack.filePath)

            val actualDuration = runCatching { promotedPlayer.duration.toLong() }
                .getOrDefault(nextTrack.durationMs)
                .takeIf { it > 0L } ?: nextTrack.durationMs
            applyEffectivePlayerVolume(fadeMultiplier = 1f)
            if (abs(_playbackState.value.playbackSpeed - 1.0f) > 0.02f) {
                applySpeedToPlayer(promotedPlayer, _playbackState.value.playbackSpeed)
            }
            promotedPlayer.setOnCompletionListener { handleTrackCompleted() }
            promotedPlayer.setOnErrorListener { _, _, _ ->
                _playbackState.update { it.copy(isPlaying = false) }
                stopProgressTicker()
                stopVisualizerTicker()
                syncForegroundService(isPlayingOrBuffering = false)
                true
            }
            attachHardwareEqualizer(promotedPlayer.audioSessionId)

            _playbackState.update {
                it.copy(
                    currentTrack = nextTrack,
                    currentIndex = promotedIndex,
                    durationMs = actualDuration,
                    positionMs = 0L,
                    isPlaying = true,
                )
            }
            onTrackStarted(nextTrack.id)
            syncForegroundService(isPlayingOrBuffering = true)
            startProgressTicker()
            startVisualizerTicker()
            refreshGaplessNextTrack()
            return
        }

        val fallbackIndex = resolveNextIndexForCompletion(state)
        if (fallbackIndex != null) {
            startTrackAtIndex(fallbackIndex, autoPlay = true)
        } else {
            stopProgressTicker()
            stopVisualizerTicker()
            _playbackState.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
            syncForegroundService(isPlayingOrBuffering = false)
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
        val eqState = _equalizerState.value
        if (useVlcForCurrentTrack) {
            vlcBackend.applyEqualizer(eqState.isEnabled, eqState.bandLevelsDb)
            return
        }
        val eq = equalizer ?: return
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

    // --- Real-Time Beat & Waveform Analyzer ---
    private fun clearWavMetadata() {
        wavFilePath = null
        wavDataSize = 0L
    }

    private fun loadWavMetadata(filePath: String?) {
        clearWavMetadata()
        if (filePath.isNullOrBlank() || !filePath.endsWith(".wav", ignoreCase = true)) return
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) return
        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(44)
                raf.readFully(header)
                val channels = ((header[23].toInt() and 0xFF) shl 8) or (header[22].toInt() and 0xFF)
                val sampleRate = (header[24].toInt() and 0xFF) or
                    ((header[25].toInt() and 0xFF) shl 8) or
                    ((header[26].toInt() and 0xFF) shl 16) or
                    ((header[27].toInt() and 0xFF) shl 24)
                if (channels in 1..2 && sampleRate in 8000..96000) {
                    wavFilePath = filePath
                    wavChannels = channels
                    wavSampleRate = sampleRate
                    wavDataOffset = 44L
                    wavDataSize = (file.length() - 44L).coerceAtLeast(0L)
                }
            }
        }
    }

    private fun startVisualizerTicker() {
        stopVisualizerTicker()
        visualizerJob = scope.launch {
            var smoothedBeat = 0f
            var smoothedBass = 0f
            while (isActive) {
                val st = _playbackState.value
                val mp = mediaPlayer
                if (!st.isPlaying || (!useVlcForCurrentTrack && mp == null)) {
                    _visualizerFrame.value = VisualizerFrame(isActive = false)
                    delay(80L)
                    continue
                }

                val posMs = when {
                    st.isLiveStream -> (System.currentTimeMillis() - liveStreamStartedAtMs).coerceAtLeast(0L)
                    useVlcForCurrentTrack -> vlcBackend.currentPositionMs
                    else -> runCatching { mp?.currentPosition?.toLong() ?: st.positionMs }.getOrDefault(st.positionMs)
                }

                val currentWavPath = wavFilePath
                val frame = if (currentWavPath != null && wavDataSize > 512L) {
                    withContext(Dispatchers.IO) {
                        readWavVisualizerFrame(currentWavPath, posMs, smoothedBeat, smoothedBass)
                    }
                } else {
                    buildRhythmicVisualizerFrame(posMs, st.currentTrack?.id?.hashCode() ?: 0)
                }

                smoothedBeat = smoothedBeat * 0.45f + frame.beatEnergy * 0.55f
                smoothedBass = smoothedBass * 0.40f + frame.bassEnergy * 0.60f

                _visualizerFrame.value = frame.copy(
                    beatEnergy = smoothedBeat.coerceIn(0f, 1f),
                    bassEnergy = smoothedBass.coerceIn(0f, 1f),
                    isActive = true,
                )
                delay(33L)
            }
        }
    }

    private fun readWavVisualizerFrame(
        path: String,
        positionMs: Long,
        prevBeat: Float,
        prevBass: Float,
    ): VisualizerFrame {
        val bytesPerFrame = wavChannels * 2
        val sampleIndex = ((positionMs.toDouble() / 1000.0) * wavSampleRate).toLong()
        val byteOffset = wavDataOffset + (sampleIndex * bytesPerFrame)
        val windowSamples = 512
        val byteCount = windowSamples * bytesPerFrame

        return runCatching {
            val file = File(path)
            if (!file.exists()) return buildRhythmicVisualizerFrame(positionMs, path.hashCode())
            val maxStart = (wavDataOffset + wavDataSize - byteCount).coerceAtLeast(wavDataOffset)
            val safeOffset = byteOffset.coerceIn(wavDataOffset, maxStart)
            val raw = ByteArray(byteCount)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(safeOffset)
                raf.read(raw)
            }

            val samples = FloatArray(windowSamples)
            var sumSq = 0.0
            var lowDiffSum = 0.0
            var highDiffSum = 0.0
            var prevS = 0f

            for (i in 0 until windowSamples) {
                val bi = i * bytesPerFrame
                val lo = raw[bi].toInt() and 0xFF
                val hi = raw[bi + 1].toInt()
                val pcm = ((hi shl 8) or lo).toFloat() / 32768f
                samples[i] = pcm
                sumSq += (pcm * pcm)
                val diff = abs(pcm - prevS)
                highDiffSum += diff
                if (i >= 4) {
                    val avg4 = (samples[i] + samples[i - 1] + samples[i - 2] + samples[i - 3]) * 0.25f
                    lowDiffSum += abs(avg4)
                }
                prevS = pcm
            }

            val rms = sqrt(sumSq / windowSamples).toFloat()
            val bass = ((lowDiffSum / windowSamples).toFloat() * 3.8f).coerceIn(0f, 1f)
            val high = ((highDiffSum / windowSamples).toFloat() * 3.2f).coerceIn(0f, 1f)
            val beat = (rms * 3.4f).coerceIn(0f, 1f)
            val mid = ((beat * 0.6f) + (high * 0.4f)).coerceIn(0f, 1f)

            val downsampled = List(64) { idx ->
                val srcIdx = (idx * windowSamples) / 64
                (samples[srcIdx] * 1.85f).coerceIn(-1f, 1f)
            }

            VisualizerFrame(
                beatEnergy = maxOf(beat, prevBeat * 0.72f),
                bassEnergy = maxOf(bass, prevBass * 0.70f),
                midEnergy = mid,
                highEnergy = high,
                waveform = downsampled,
                isActive = true,
            )
        }.getOrElse {
            buildRhythmicVisualizerFrame(positionMs, path.hashCode())
        }
    }

    private fun buildRhythmicVisualizerFrame(positionMs: Long, seed: Int): VisualizerFrame {
        val t = positionMs / 1000.0
        val bpm = 112.0 + ((abs(seed) % 24).toDouble())
        val beatPhase = (t * (bpm / 60.0)) % 1.0
        val kickPulse = kotlin.math.exp(-beatPhase * 5.2).toFloat()
        val subPulse = (0.5 + 0.5 * sin(t * 2.1 + (seed % 7))).toFloat()
        val bass = (0.28f + 0.72f * kickPulse).coerceIn(0f, 1f)
        val mid = (0.35f + 0.55f * abs(sin(t * 4.7 + 0.6)).toFloat()).coerceIn(0f, 1f)
        val high = (0.25f + 0.65f * abs(cos(t * 9.3 + 1.1)).toFloat()).coerceIn(0f, 1f)
        val beat = (bass * 0.65f + mid * 0.25f + subPulse * 0.10f).coerceIn(0f, 1f)

        val wave = List(64) { i ->
            val u = i / 63.0
            val env = sin(u * PI).toFloat()
            val w1 = sin(u * 14.0 + t * 11.0).toFloat() * (0.45f + bass * 0.55f)
            val w2 = sin(u * 29.0 - t * 17.0).toFloat() * (0.25f + mid * 0.4f)
            val w3 = cos(u * 47.0 + t * 23.0).toFloat() * (high * 0.25f)
            ((w1 + w2 + w3) * (0.35f + 0.65f * env)).coerceIn(-1f, 1f)
        }

        return VisualizerFrame(
            beatEnergy = beat,
            bassEnergy = bass,
            midEnergy = mid,
            highEnergy = high,
            waveform = wave,
            isActive = true,
        )
    }

    private fun stopVisualizerTicker() {
        visualizerJob?.cancel()
        visualizerJob = null
        _visualizerFrame.value = VisualizerFrame(isActive = false)
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val st = _playbackState.value
                if (useVlcForCurrentTrack) {
                    if (vlcBackend.isPlaying) {
                        val pos = vlcBackend.currentPositionMs
                        val dur = vlcBackend.durationMs.takeIf { it > 0L } ?: st.durationMs.coerceAtLeast(1L)
                        _playbackState.update { it.copy(positionMs = pos, durationMs = dur) }
                        if (fadeOnTrackEndEnabled && dur > 5000L) {
                            val remainingMs = (dur - pos).coerceAtLeast(0L)
                            val fadeWindowMs = 3500L
                            if (remainingMs <= fadeWindowMs) {
                                val ratio = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.08f, 1f)
                                applyEffectivePlayerVolume(fadeMultiplier = ratio)
                            } else {
                                applyEffectivePlayerVolume(fadeMultiplier = 1f)
                            }
                        }
                    }
                } else {
                    val mp = mediaPlayer
                    if (mp != null) {
                        runCatching {
                            if (mp.isPlaying) {
                                if (st.isLiveStream) {
                                    val elapsed = (System.currentTimeMillis() - liveStreamStartedAtMs).coerceAtLeast(0L)
                                    _playbackState.update { it.copy(positionMs = elapsed) }
                                } else {
                                    val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                                    val dur = st.durationMs.coerceAtLeast(1L)
                                    _playbackState.update { it.copy(positionMs = pos) }

                                    if (fadeOnTrackEndEnabled && dur > 5000L) {
                                        val remainingMs = (dur - pos).coerceAtLeast(0L)
                                        val fadeWindowMs = 3500L
                                        if (remainingMs <= fadeWindowMs) {
                                            val ratio = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.08f, 1f)
                                            applyEffectivePlayerVolume(fadeMultiplier = ratio)
                                        } else {
                                            applyEffectivePlayerVolume(fadeMultiplier = 1f)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                delay(150L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releaseMediaPlayer() {
        fadeJob?.cancel()
        stopProgressTicker()
        stopVisualizerTicker()
        clearNextMediaPlayer()
        if (useVlcForCurrentTrack) {
            vlcBackend.stopAndCloseMedia()
            useVlcForCurrentTrack = false
        }
        pendingVlcTrack = null
        pendingVlcIndex = -1
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        abandonAudioFocus()
        releaseMediaPlayer()
        runCatching { vlcBackend.release() }
        syncForegroundService(isPlayingOrBuffering = false)
        scope.cancel()
    }
}
