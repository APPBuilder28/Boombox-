package com.example.data.repository

import com.example.data.AppLanguage
import com.example.data.AudioFocusBehavior
import com.example.data.EqualizerPreset
import com.example.data.FolderSortOption
import com.example.data.MusicTrack
import com.example.data.PlaylistSortOption
import com.example.data.PlaylistSummary
import com.example.data.SongSortOption
import com.example.data.local.BoomboxDatabase
import com.example.data.local.HiddenFolderEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.media.AudioSynthesizerAndScanner
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val database: BoomboxDatabase,
    private val scanner: AudioSynthesizerAndScanner,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val trackDao = database.trackDao()
    private val playlistDao = database.playlistDao()
    private val hiddenFolderDao = database.hiddenFolderDao()

    val preferencesFlow: Flow<UserPreferences> = prefsRepo.preferencesFlow

    val allTracksFlow: Flow<List<MusicTrack>> =
        trackDao.observeAllTracks().map { entities -> entities.map { it.toDomain() } }

    val hiddenFoldersFlow: Flow<List<HiddenFolderEntity>> =
        hiddenFolderDao.observeHiddenFolders()

    val playlistsFlow: Flow<List<PlaylistSummary>> = combine(
        playlistDao.observeAllPlaylists(),
        playlistDao.observeAllPlaylistRefs(),
        allTracksFlow,
    ) { playlists, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.id].orEmpty().mapNotNull { trackMap[it.trackId] }
            PlaylistSummary(
                id = pl.id,
                name = pl.name,
                createdAt = pl.createdAt,
                trackCount = plTracks.size,
                previewArtworkKeys = plTracks.map { it.artworkKey }.distinct().take(4),
            )
        }
    }

    val playlistTrackIdsMapFlow: Flow<Map<Long, List<String>>> =
        playlistDao.observeAllPlaylistRefs().map { refs ->
            refs.groupBy({ it.playlistId }, { it.trackId })
        }

    suspend fun scanAndSyncLibrary(): Int {
        val prefs = prefsRepo.preferencesFlow.first()
        val existingMap = trackDao.getAllTracksOnce().associateBy { it.id }
        val scanned = scanner.scanAllTracks(prefs.persistedTreeUris, existingMap)
        if (scanned.isNotEmpty()) {
            trackDao.upsertTracks(scanned)
            trackDao.deleteTracksNotIn(scanned.map { it.id })
        }
        return scanned.size
    }

    suspend fun addDeviceFolderUri(uriString: String): Int {
        prefsRepo.addTreeUri(uriString)
        return scanAndSyncLibrary()
    }

    suspend fun toggleFavorite(trackId: String, newFavorite: Boolean) {
        trackDao.setFavorite(trackId, newFavorite)
    }

    suspend fun recordTrackPlayed(trackId: String) {
        trackDao.incrementPlayCount(trackId, System.currentTimeMillis())
    }

    suspend fun deleteTrack(trackId: String) {
        val entity = trackDao.getTrackById(trackId)
        if (entity != null) {
            scanner.deleteLocalTrackFile(entity)
        }
        trackDao.deleteTrackById(trackId)
    }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        val nextOrder = playlistDao.getNextSortOrder(playlistId)
        playlistDao.addTrackToPlaylist(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                sortOrder = nextOrder,
            ),
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun setFolderHidden(folderPath: String, folderName: String, hidden: Boolean) {
        if (hidden) {
            hiddenFolderDao.hideFolder(HiddenFolderEntity(folderPath = folderPath, folderName = folderName))
        } else {
            hiddenFolderDao.unhideFolder(folderPath)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = prefsRepo.setThemeMode(mode)
    suspend fun setAccentPalette(palette: AccentPalette) = prefsRepo.setAccentPalette(palette)
    suspend fun setFolderSort(option: FolderSortOption) = prefsRepo.setFolderSort(option)
    suspend fun setSongSort(option: SongSortOption) = prefsRepo.setSongSort(option)
    suspend fun setFavoritesSort(option: SongSortOption) = prefsRepo.setFavoritesSort(option)
    suspend fun setPlaylistSort(option: PlaylistSortOption) = prefsRepo.setPlaylistSort(option)
    suspend fun setEqEnabled(enabled: Boolean) = prefsRepo.setEqEnabled(enabled)
    suspend fun setEqPresetAndBands(preset: EqualizerPreset, bandLevels: List<Float>) =
        prefsRepo.setEqPresetAndBands(preset, bandLevels)
    suspend fun setGaplessPlayback(enabled: Boolean) = prefsRepo.setGaplessPlayback(enabled)
    suspend fun setAudioFocusBehavior(behavior: AudioFocusBehavior) = prefsRepo.setAudioFocusBehavior(behavior)
    suspend fun setAppLanguage(language: AppLanguage) = prefsRepo.setAppLanguage(language)
    suspend fun setHideShortSongsSec(seconds: Int) = prefsRepo.setHideShortSongsSec(seconds)
    suspend fun setFadeOnTrackEnd(enabled: Boolean) = prefsRepo.setFadeOnTrackEnd(enabled)
    suspend fun setShakeToSkip(enabled: Boolean) = prefsRepo.setShakeToSkip(enabled)
    suspend fun setAlbumGridView(enabled: Boolean) = prefsRepo.setAlbumGridView(enabled)
    suspend fun setDisallowBluetoothAutoPlay(enabled: Boolean) = prefsRepo.setDisallowBluetoothAutoPlay(enabled)
    suspend fun setCustomLockScreen(enabled: Boolean) = prefsRepo.setCustomLockScreen(enabled)
    suspend fun setHideDividingLines(enabled: Boolean) = prefsRepo.setHideDividingLines(enabled)
}
