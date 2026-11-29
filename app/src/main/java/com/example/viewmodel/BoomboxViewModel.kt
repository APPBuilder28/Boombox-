package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLanguage
import com.example.data.AudioFocusBehavior
import com.example.data.DabStation
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.FolderSortOption
import com.example.data.MusicFolder
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.PlaylistSortOption
import com.example.data.PlaylistSummary
import com.example.data.SearchFilter
import com.example.data.SleepTimerState
import com.example.data.SmartPlaylistType
import com.example.data.SongSortOption
import com.example.data.VisualizerFrame
import com.example.data.local.BoomboxDatabase
import com.example.data.media.AudioSynthesizerAndScanner
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.radio.DabRadioRepository
import com.example.data.repository.MusicRepository
import com.example.player.BoomboxPlayerRegistry
import com.example.player.ShakeAndAudioDeviceController
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchResults(
    val tracks: List<MusicTrack> = emptyList(),
    val folders: List<MusicFolder> = emptyList(),
    val artists: List<Pair<String, Int>> = emptyList(),
    val albums: List<Pair<String, Int>> = emptyList(),
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && folders.isEmpty() && artists.isEmpty() && albums.isEmpty()
}

class BoomboxViewModel(application: Application) : AndroidViewModel(application) {
    private val database = BoomboxDatabase.getInstance(application)
    private val scanner = AudioSynthesizerAndScanner(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val repository = MusicRepository(database, scanner, prefsRepo)
    private val dabRepository = DabRadioRepository()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()
    private var sleepTimerJob: Job? = null

    private val _dabStations = MutableStateFlow(dabRepository.defaultStations())
    val dabStations: StateFlow<List<DabStation>> = _dabStations.asStateFlow()

    private val _isScanningDab = MutableStateFlow(false)
    val isScanningDab: StateFlow<Boolean> = _isScanningDab.asStateFlow()

    private val _dabSearchQuery = MutableStateFlow("")
    val dabSearchQuery: StateFlow<String> = _dabSearchQuery.asStateFlow()

    private val audioPlayer = BoomboxPlayerRegistry.getOrCreate(
        context = application,
        onTrackStarted = { trackId ->
            viewModelScope.launch { repository.recordTrackPlayed(trackId) }
        },
        shouldStopAfterCurrentSong = { _sleepTimerState.value.isActive && _sleepTimerState.value.stopAtEndOfSong },
        onStoppedAtEndOfSong = {
            _sleepTimerState.value = SleepTimerState()
            emitMessage("Sleep timer finished — playback paused")
        },
    )

    private val hardwareController = ShakeAndAudioDeviceController(
        context = application,
        onShakeDetected = {
            if (playbackState.value.currentTrack != null) {
                audioPlayer.skipNext()
                emitMessage("Skipped to next song by shaking")
            }
        },
        onAudioBecomingNoisy = {
            if (playbackState.value.isPlaying) {
                audioPlayer.pausePlayback()
            }
        },
        onBluetoothAudioConnected = {
            if (preferences.value.disallowBluetoothAutoPlay) {
                audioPlayer.enforceBluetoothAutoPlayBlock()
            }
        },
    )

    val playbackState: StateFlow<PlaybackState> = audioPlayer.playbackState
    val equalizerState: StateFlow<EqualizerState> = audioPlayer.equalizerState
    val visualizerFrame: StateFlow<VisualizerFrame> = audioPlayer.visualizerFrame

    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(),
    )

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val allTracksRaw: StateFlow<List<MusicTrack>> = repository.allTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val hiddenFolderPaths: StateFlow<Set<String>> = repository.hiddenFoldersFlow
        .combine(MutableStateFlow(Unit)) { list, _ -> list.map { it.folderPath }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val allFoldersIncludingHidden: StateFlow<List<MusicFolder>> = combine(
        allTracksRaw,
        hiddenFolderPaths,
        preferences,
    ) { tracks, hiddenPaths, prefs ->
        val minDurationMs = prefs.hideShortSongsSec * 1000L
        val nonShort = if (minDurationMs > 0L) tracks.filter { it.durationMs >= minDurationMs } else tracks
        buildSortedFolders(nonShort, hiddenPaths, prefs.folderSortOption, includeHidden = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleFolders: StateFlow<List<MusicFolder>> = combine(
        allTracksRaw,
        hiddenFolderPaths,
        preferences,
    ) { tracks, hiddenPaths, prefs ->
        val minDurationMs = prefs.hideShortSongsSec * 1000L
        val nonShort = if (minDurationMs > 0L) tracks.filter { it.durationMs >= minDurationMs } else tracks
        buildSortedFolders(nonShort, hiddenPaths, prefs.folderSortOption, includeHidden = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleSongs: StateFlow<List<MusicTrack>> = combine(
        allTracksRaw,
        hiddenFolderPaths,
        preferences,
    ) { tracks, hiddenPaths, prefs ->
        val minDurationMs = prefs.hideShortSongsSec * 1000L
        val filtered = tracks.filter {
            it.folderPath !in hiddenPaths && (minDurationMs <= 0L || it.durationMs >= minDurationMs)
        }
        sortSongs(filtered, prefs.songSortOption)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSongs: StateFlow<List<MusicTrack>> = combine(
        visibleSongs,
        preferences,
    ) { songs, prefs ->
        sortSongs(songs.filter { it.isFavorite }, prefs.favoritesSortOption)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayedSongs: StateFlow<List<MusicTrack>> = visibleSongs
        .combine(MutableStateFlow(Unit)) { songs, _ ->
            songs.filter { it.playCount > 0 }
                .sortedWith(compareByDescending<MusicTrack> { it.playCount }.thenByDescending { it.lastPlayedAt })
                .take(15)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAddedSongs: StateFlow<List<MusicTrack>> = visibleSongs
        .combine(MutableStateFlow(Unit)) { songs, _ ->
            songs.sortedByDescending { it.dateAddedEpochSec }.take(15)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customPlaylists: StateFlow<List<PlaylistSummary>> = combine(
        repository.playlistsFlow,
        preferences,
    ) { playlists, prefs ->
        sortPlaylists(playlists, prefs.playlistSortOption)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val playlistTrackIdsMap: StateFlow<Map<Long, List<String>>> = repository.playlistTrackIdsMapFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap(),
    )

    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery,
        _searchFilter,
        visibleSongs,
        visibleFolders,
    ) { query, filter, songs, folders ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            SearchResults()
        } else {
            val matchedTracks = if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                songs.filter {
                    it.title.lowercase().contains(q) ||
                        it.artist.lowercase().contains(q) ||
                        it.album.lowercase().contains(q) ||
                        it.folderName.lowercase().contains(q)
                }
            } else emptyList()

            val matchedFolders = if (filter == SearchFilter.ALL || filter == SearchFilter.FOLDERS) {
                folders.filter {
                    it.folderName.lowercase().contains(q) || it.folderPath.lowercase().contains(q)
                }
            } else emptyList()

            val matchedArtists = if (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) {
                songs.groupBy { it.artist }
                    .filterKeys { it.lowercase().contains(q) }
                    .map { (artist, list) -> artist to list.size }
                    .sortedBy { it.first.lowercase() }
            } else emptyList()

            val matchedAlbums = if (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) {
                songs.groupBy { it.album }
                    .filterKeys { it.lowercase().contains(q) }
                    .map { (album, list) -> album to list.size }
                    .sortedBy { it.first.lowercase() }
            } else emptyList()

            SearchResults(
                tracks = matchedTracks,
                folders = matchedFolders,
                artists = matchedArtists,
                albums = matchedAlbums,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    init {
        hardwareController.startAudioDeviceMonitoring()
        viewModelScope.launch {
            rescanMedia(showToast = false)
        }
        viewModelScope.launch {
            visibleSongs.collect { songs ->
                audioPlayer.syncUpdatedTracks(songs)
                if (songs.isNotEmpty() && audioPlayer.playbackState.value.currentTrack == null) {
                    audioPlayer.loadTrackIfIdle(songs, sourceLabel = "Library")
                }
            }
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                audioPlayer.applyEqualizerConfig(prefs.eqEnabled, prefs.eqPreset, prefs.eqBandLevelsDb)
                audioPlayer.setGaplessPlaybackEnabled(prefs.gaplessPlayback)
                audioPlayer.setFadeOnTrackEndEnabled(prefs.fadeOnTrackEnd)
                audioPlayer.setAudioFocusBehavior(prefs.audioFocusBehavior)
                hardwareController.setShakeEnabled(prefs.shakeToSkip)
            }
        }
    }

    fun getTracksForFolder(folderPath: String): List<MusicTrack> =
        visibleSongs.value.filter { it.folderPath == folderPath }

    fun getTracksForPlaylist(playlistId: Long): List<MusicTrack> {
        val ids = playlistTrackIdsMap.value[playlistId].orEmpty()
        val byId = allTracksRaw.value.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun getTracksForSmartPlaylist(type: SmartPlaylistType): List<MusicTrack> = when (type) {
        SmartPlaylistType.MOST_PLAYED -> mostPlayedSongs.value
        SmartPlaylistType.RECENTLY_ADDED -> recentlyAddedSongs.value
    }

    fun getTracksForArtist(artist: String): List<MusicTrack> =
        visibleSongs.value.filter { it.artist == artist }

    fun getTracksForAlbum(album: String): List<MusicTrack> =
        visibleSongs.value.filter { it.album == album }

    fun rescanMedia(showToast: Boolean = true) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val count = repository.scanAndSyncLibrary()
            _isScanning.value = false
            if (showToast) {
                emitMessage("Media scan complete — $count tracks ready")
            }
        }
    }

    fun onDeviceFolderSelected(uri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val total = repository.addDeviceFolderUri(uri.toString())
            _isScanning.value = false
            emitMessage("Folder linked — $total tracks in library")
        }
    }

    // Playback actions
    fun playTrackList(tracks: List<MusicTrack>, startIndex: Int = 0, sourceLabel: String, shuffle: Boolean = false) {
        audioPlayer.playQueue(tracks, startIndex, sourceLabel, shuffle)
    }

    fun playFolder(folder: MusicFolder, shuffle: Boolean = false) {
        val tracks = getTracksForFolder(folder.folderPath)
        if (tracks.isNotEmpty()) {
            audioPlayer.playQueue(tracks, 0, sourceLabel = folder.folderName, shuffle = shuffle)
        }
    }

    fun togglePlayPause() = audioPlayer.togglePlayPause()
    fun skipNext() = audioPlayer.skipNext()
    fun skipPrevious() = audioPlayer.skipPrevious()
    fun seekTo(ms: Long) = audioPlayer.seekTo(ms)
    fun toggleRepeatMode() = audioPlayer.toggleRepeatMode()
    fun toggleShuffle() = audioPlayer.toggleShuffle()
    fun setPlaybackSpeed(speed: Float) = audioPlayer.setPlaybackSpeed(speed)
    fun setVolumeFraction(fraction: Float) = audioPlayer.setVolumeFraction(fraction)
    fun toggleMute() = audioPlayer.toggleMute()

    // Favorites
    fun toggleFavorite(track: MusicTrack) {
        viewModelScope.launch {
            val nextFav = !track.isFavorite
            repository.toggleFavorite(track.id, nextFav)
            emitMessage(if (nextFav) "Added \"${track.title}\" to Favorites" else "Removed from Favorites")
        }
    }

    // Delete track
    fun deleteTrack(track: MusicTrack) {
        viewModelScope.launch {
            repository.deleteTrack(track.id)
            emitMessage("Deleted \"${track.title}\"")
        }
    }

    // Share intent builder
    fun buildShareIntent(track: MusicTrack): Intent {
        val app = getApplication<Application>()
        val shareIntent = Intent(Intent.ACTION_SEND)
        val uri: Uri? = when {
            !track.contentUri.isNullOrBlank() -> Uri.parse(track.contentUri)
            !track.filePath.isNullOrBlank() -> runCatching {
                FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", File(track.filePath))
            }.getOrNull()
            else -> null
        }

        if (uri != null) {
            shareIntent.type = track.mimeType
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri)
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "${track.title} — ${track.artist}")
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            shareIntent.type = "text/plain"
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Listening to ${track.title} by ${track.artist} on Boombox")
        }
        return Intent.createChooser(shareIntent, "Share \"${track.title}\"")
    }

    // Playlists
    fun createPlaylist(name: String, initialTrackId: String? = null) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (id > 0L) {
                if (initialTrackId != null) {
                    repository.addTrackToPlaylist(id, initialTrackId)
                    emitMessage("Created \"$name\" and added track")
                } else {
                    emitMessage("Created playlist \"$name\"")
                }
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            emitMessage("Renamed playlist to \"$newName\"")
        }
    }

    fun deletePlaylist(playlist: PlaylistSummary) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            emitMessage("Deleted playlist \"${playlist.name}\"")
        }
    }

    fun addTrackToPlaylist(playlist: PlaylistSummary, track: MusicTrack) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlist.id, track.id)
            emitMessage("Added \"${track.title}\" to ${playlist.name}")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, track: MusicTrack) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, track.id)
            emitMessage("Removed \"${track.title}\" from playlist")
        }
    }

    // Search
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    // Settings & Preferences
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun toggleQuickLightDark(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
        emitMessage(if (next == ThemeMode.DARK) "Dark theme enabled" else "Light theme enabled")
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { repository.setAccentPalette(palette) }
    }

    fun setFolderSort(option: FolderSortOption) {
        viewModelScope.launch { repository.setFolderSort(option) }
    }

    fun setSongSort(option: SongSortOption) {
        viewModelScope.launch { repository.setSongSort(option) }
    }

    fun setFavoritesSort(option: SongSortOption) {
        viewModelScope.launch { repository.setFavoritesSort(option) }
    }

    fun setPlaylistSort(option: PlaylistSortOption) {
        viewModelScope.launch { repository.setPlaylistSort(option) }
    }

    fun setFolderHidden(folder: MusicFolder, hidden: Boolean) {
        viewModelScope.launch {
            repository.setFolderHidden(folder.folderPath, folder.folderName, hidden)
            emitMessage(if (hidden) "Hidden folder \"${folder.folderName}\"" else "Restored folder \"${folder.folderName}\"")
        }
    }

    // Equalizer & Audio Playback Settings
    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGaplessPlayback(enabled)
            emitMessage(if (enabled) "Gapless playback enabled" else "Gapless playback turned off")
        }
    }

    fun setAudioFocusBehavior(behavior: AudioFocusBehavior) {
        viewModelScope.launch {
            repository.setAudioFocusBehavior(behavior)
            emitMessage("Audio focus: ${behavior.label}")
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
            emitMessage("Language set to ${language.displayName}")
        }
    }

    fun setHideShortSongsSec(seconds: Int) {
        viewModelScope.launch {
            repository.setHideShortSongsSec(seconds)
            emitMessage(if (seconds == 0) "Showing songs of all lengths" else "Hiding songs shorter than ${seconds}s")
        }
    }

    fun setFadeOnTrackEnd(enabled: Boolean) {
        viewModelScope.launch {
            repository.setFadeOnTrackEnd(enabled)
            emitMessage(if (enabled) "End-of-song sound fade enabled" else "End-of-song fade disabled")
        }
    }

    fun setShakeToSkip(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShakeToSkip(enabled)
            emitMessage(if (enabled) "Shake device to change song enabled" else "Shake-to-skip disabled")
        }
    }

    fun setAlbumGridView(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAlbumGridView(enabled)
        }
    }

    fun setDisallowBluetoothAutoPlay(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDisallowBluetoothAutoPlay(enabled)
            emitMessage(if (enabled) "Bluetooth auto-play blocked" else "Bluetooth auto-play allowed")
        }
    }

    fun setCustomLockScreen(enabled: Boolean) {
        viewModelScope.launch {
            repository.setCustomLockScreen(enabled)
            emitMessage(if (enabled) "Boombox custom lock screen enabled" else "Custom lock screen disabled")
        }
    }

    fun setHideDividingLines(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHideDividingLines(enabled)
        }
    }

    // Sleep Timer
    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _sleepTimerState.value = SleepTimerState(isActive = true, remainingMs = totalMs, stopAtEndOfSong = false)
        audioPlayer.refreshGaplessNextTrack()
        emitMessage("Sleep timer set for $minutes min")
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _sleepTimerState.value = SleepTimerState(isActive = true, remainingMs = remaining, stopAtEndOfSong = false)
            }
            _sleepTimerState.value = SleepTimerState()
            audioPlayer.fadeOutAndPause()
            emitMessage("Sleep timer finished — playback paused")
        }
    }

    fun startSleepTimerEndOfSong() {
        sleepTimerJob?.cancel()
        _sleepTimerState.value = SleepTimerState(isActive = true, remainingMs = 0L, stopAtEndOfSong = true)
        audioPlayer.refreshGaplessNextTrack()
        emitMessage("Sleep timer set — will pause after this song")
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerState.value = SleepTimerState()
        audioPlayer.refreshGaplessNextTrack()
        emitMessage("Sleep timer turned off")
    }

    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setEqEnabled(enabled) }
    }

    fun selectEqPreset(preset: EqualizerPreset) {
        viewModelScope.launch {
            repository.setEqPresetAndBands(preset, preset.bandLevelsDb)
        }
    }

    fun updateEqBand(bandIndex: Int, levelDb: Float) {
        val current = equalizerState.value.bandLevelsDb.toMutableList()
        if (bandIndex !in current.indices) return
        current[bandIndex] = levelDb.coerceIn(-10f, 10f)
        viewModelScope.launch {
            repository.setEqPresetAndBands(EqualizerPreset.CUSTOM, current)
        }
    }

    private fun emitMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    private fun buildSortedFolders(
        tracks: List<MusicTrack>,
        hiddenPaths: Set<String>,
        sortOption: FolderSortOption,
        includeHidden: Boolean,
    ): List<MusicFolder> {
        val grouped = tracks.groupBy { it.folderPath }
        val folders = grouped.mapNotNull { (path, folderTracks) ->
            val isHidden = path in hiddenPaths
            if (!includeHidden && isHidden) return@mapNotNull null
            MusicFolder(
                folderPath = path,
                folderName = folderTracks.first().folderName,
                trackCount = folderTracks.size,
                totalDurationMs = folderTracks.sumOf { it.durationMs },
                latestModifiedEpochSec = folderTracks.maxOfOrNull { it.dateAddedEpochSec } ?: 0L,
                previewArtworkKeys = folderTracks.map { it.artworkKey }.distinct().take(4),
                isHidden = isHidden,
            )
        }
        return when (sortOption) {
            FolderSortOption.NAME_ASC -> folders.sortedBy { it.folderName.lowercase() }
            FolderSortOption.NAME_DESC -> folders.sortedByDescending { it.folderName.lowercase() }
            FolderSortOption.DATE_DESC -> folders.sortedByDescending { it.latestModifiedEpochSec }
            FolderSortOption.DATE_ASC -> folders.sortedBy { it.latestModifiedEpochSec }
            FolderSortOption.TRACK_COUNT_DESC -> folders.sortedByDescending { it.trackCount }
            FolderSortOption.TRACK_COUNT_ASC -> folders.sortedBy { it.trackCount }
        }
    }

    fun sortTracksWithOption(tracks: List<MusicTrack>, sortOption: SongSortOption): List<MusicTrack> =
        sortSongs(tracks, sortOption)

    private fun sortSongs(tracks: List<MusicTrack>, sortOption: SongSortOption): List<MusicTrack> =
        when (sortOption) {
            SongSortOption.TITLE_ASC -> tracks.sortedBy { it.title.lowercase() }
            SongSortOption.TITLE_DESC -> tracks.sortedByDescending { it.title.lowercase() }
            SongSortOption.FILE_NAME_ASC -> tracks.sortedBy { it.fileName.lowercase() }
            SongSortOption.FILE_NAME_DESC -> tracks.sortedByDescending { it.fileName.lowercase() }
            SongSortOption.ARTIST_ASC -> tracks.sortedWith(compareBy<MusicTrack> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
            SongSortOption.DATE_ADDED_DESC -> tracks.sortedByDescending { it.dateAddedEpochSec }
            SongSortOption.DATE_ADDED_ASC -> tracks.sortedBy { it.dateAddedEpochSec }
            SongSortOption.DURATION_DESC -> tracks.sortedByDescending { it.durationMs }
            SongSortOption.DURATION_ASC -> tracks.sortedBy { it.durationMs }
            SongSortOption.MOST_PLAYED -> tracks.sortedWith(compareByDescending<MusicTrack> { it.playCount }.thenBy { it.title.lowercase() })
        }

    private fun sortPlaylists(playlists: List<PlaylistSummary>, sortOption: PlaylistSortOption): List<PlaylistSummary> =
        when (sortOption) {
            PlaylistSortOption.DATE_CREATED_DESC -> playlists.sortedByDescending { it.createdAt }
            PlaylistSortOption.DATE_CREATED_ASC -> playlists.sortedBy { it.createdAt }
            PlaylistSortOption.NAME_ASC -> playlists.sortedBy { it.name.lowercase() }
            PlaylistSortOption.NAME_DESC -> playlists.sortedByDescending { it.name.lowercase() }
            PlaylistSortOption.TRACK_COUNT_DESC -> playlists.sortedWith(compareByDescending<PlaylistSummary> { it.trackCount }.thenBy { it.name.lowercase() })
        }

    // DAB Radio Controls & Station Discovery
    fun updateDabSearchQuery(query: String) {
        _dabSearchQuery.value = query
    }

    fun tuneDabStation(station: DabStation, stationList: List<DabStation> = _dabStations.value) {
        val idx = stationList.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
        audioPlayer.playDabStation(stationList, idx) { errorMsg ->
            emitMessage(errorMsg)
        }
    }

    fun toggleDabFavorite(stationId: String) {
        _dabStations.value = _dabStations.value.map { st ->
            if (st.id == stationId) st.copy(isFavorite = !st.isFavorite) else st
        }
    }

    fun scanLiveDabStations(query: String = _dabSearchQuery.value) {
        if (_isScanningDab.value) return
        viewModelScope.launch {
            _isScanningDab.value = true
            val found = dabRepository.searchLiveDabStations(query)
            if (found.isNotEmpty()) {
                val existingUrls = _dabStations.value.map { it.streamUrl }.toSet()
                val newOnes = found.filter { it.streamUrl !in existingUrls }
                _dabStations.value = _dabStations.value + newOnes
                emitMessage("DAB scan complete • ${found.size} live stations available")
            } else {
                emitMessage("No new DAB streams found — check internet connection")
            }
            _isScanningDab.value = false
        }
    }

    fun addCustomDabStation(name: String, streamUrl: String, genre: String) {
        val cleanName = name.trim()
        val cleanUrl = streamUrl.trim()
        if (cleanName.isBlank() || cleanUrl.isBlank()) return
        val custom = DabStation(
            id = "custom_dab_${System.currentTimeMillis()}",
            name = cleanName,
            ensemble = "Custom DAB+ Stream",
            frequencyChannel = "Custom URL",
            genre = genre.trim().ifBlank { "Digital Radio" },
            bitrateLabel = "Live Stream",
            streamUrl = cleanUrl,
            artworkKey = "midnight_synth",
            isFavorite = true,
        )
        _dabStations.value = listOf(custom) + _dabStations.value
        tuneDabStation(custom, _dabStations.value)
        emitMessage("Added and tuned to $cleanName")
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        hardwareController.release()
        // Intentionally do NOT release audioPlayer here so background playback
        // keeps running seamlessly via BoomboxPlaybackService!
    }
}
