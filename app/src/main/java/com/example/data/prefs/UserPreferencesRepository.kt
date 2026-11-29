package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AppLanguage
import com.example.data.AudioFocusBehavior
import com.example.data.EqualizerPreset
import com.example.data.FolderSortOption
import com.example.data.PlaylistSortOption
import com.example.data.SongSortOption
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.boomboxDataStore: DataStore<Preferences> by preferencesDataStore(name = "boombox_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.CORAL,
    val folderSortOption: FolderSortOption = FolderSortOption.NAME_ASC,
    val songSortOption: SongSortOption = SongSortOption.TITLE_ASC,
    val favoritesSortOption: SongSortOption = SongSortOption.DATE_ADDED_DESC,
    val playlistSortOption: PlaylistSortOption = PlaylistSortOption.DATE_CREATED_DESC,
    val persistedTreeUris: Set<String> = emptySet(),
    val eqEnabled: Boolean = true,
    val eqPreset: EqualizerPreset = EqualizerPreset.FLAT,
    val eqBandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val gaplessPlayback: Boolean = true,
    val audioFocusBehavior: AudioFocusBehavior = AudioFocusBehavior.PAUSE_AND_DUCK,
    val appLanguage: AppLanguage = AppLanguage.EN_GB,
    val hideShortSongsSec: Int = 10,
    val fadeOnTrackEnd: Boolean = false,
    val shakeToSkip: Boolean = false,
    val albumGridView: Boolean = false,
    val disallowBluetoothAutoPlay: Boolean = false,
    val customLockScreen: Boolean = false,
    val hideDividingLines: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FOLDER_SORT = stringPreferencesKey("folder_sort")
        val SONG_SORT = stringPreferencesKey("song_sort")
        val FAVORITES_SORT = stringPreferencesKey("favorites_sort")
        val PLAYLIST_SORT = stringPreferencesKey("playlist_sort")
        val TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val AUDIO_FOCUS = stringPreferencesKey("audio_focus_behavior")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val HIDE_SHORT_SONGS_SEC = intPreferencesKey("hide_short_songs_sec")
        val FADE_ON_END = booleanPreferencesKey("fade_on_track_end")
        val SHAKE_TO_SKIP = booleanPreferencesKey("shake_to_skip")
        val ALBUM_GRID_VIEW = booleanPreferencesKey("album_grid_view")
        val DISALLOW_BT_AUTOPLAY = booleanPreferencesKey("disallow_bt_autoplay")
        val CUSTOM_LOCK_SCREEN = booleanPreferencesKey("custom_lock_screen")
        val HIDE_DIVIDING_LINES = booleanPreferencesKey("hide_dividing_lines")
    }

    val preferencesFlow: Flow<UserPreferences> = context.boomboxDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)

        UserPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.key),
            accentPalette = AccentPalette.fromKey(prefs[Keys.ACCENT_PALETTE]),
            folderSortOption = FolderSortOption.fromKey(prefs[Keys.FOLDER_SORT]),
            songSortOption = SongSortOption.fromKey(prefs[Keys.SONG_SORT]),
            favoritesSortOption = SongSortOption.fromKey(prefs[Keys.FAVORITES_SORT] ?: SongSortOption.DATE_ADDED_DESC.key),
            playlistSortOption = PlaylistSortOption.fromKey(prefs[Keys.PLAYLIST_SORT]),
            persistedTreeUris = prefs[Keys.TREE_URIS] ?: emptySet(),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqPreset = EqualizerPreset.fromKey(prefs[Keys.EQ_PRESET]),
            eqBandLevelsDb = rawBands,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            audioFocusBehavior = AudioFocusBehavior.fromKey(prefs[Keys.AUDIO_FOCUS]),
            appLanguage = AppLanguage.fromTag(prefs[Keys.APP_LANGUAGE]),
            hideShortSongsSec = prefs[Keys.HIDE_SHORT_SONGS_SEC] ?: 10,
            fadeOnTrackEnd = prefs[Keys.FADE_ON_END] ?: false,
            shakeToSkip = prefs[Keys.SHAKE_TO_SKIP] ?: false,
            albumGridView = prefs[Keys.ALBUM_GRID_VIEW] ?: false,
            disallowBluetoothAutoPlay = prefs[Keys.DISALLOW_BT_AUTOPLAY] ?: false,
            customLockScreen = prefs[Keys.CUSTOM_LOCK_SCREEN] ?: false,
            hideDividingLines = prefs[Keys.HIDE_DIVIDING_LINES] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.boomboxDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.boomboxDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.key }
    }

    suspend fun setFolderSort(option: FolderSortOption) {
        context.boomboxDataStore.edit { it[Keys.FOLDER_SORT] = option.key }
    }

    suspend fun setSongSort(option: SongSortOption) {
        context.boomboxDataStore.edit { it[Keys.SONG_SORT] = option.key }
    }

    suspend fun setFavoritesSort(option: SongSortOption) {
        context.boomboxDataStore.edit { it[Keys.FAVORITES_SORT] = option.key }
    }

    suspend fun setPlaylistSort(option: PlaylistSortOption) {
        context.boomboxDataStore.edit { it[Keys.PLAYLIST_SORT] = option.key }
    }

    suspend fun addTreeUri(uriString: String) {
        context.boomboxDataStore.edit { prefs ->
            val current = prefs[Keys.TREE_URIS] ?: emptySet()
            prefs[Keys.TREE_URIS] = current + uriString
        }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPresetAndBands(preset: EqualizerPreset, bandLevels: List<Float>) {
        context.boomboxDataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = preset.key
            prefs[Keys.EQ_BANDS] = bandLevels.joinToString(",") { "%.1f".format(it) }
        }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setAudioFocusBehavior(behavior: AudioFocusBehavior) {
        context.boomboxDataStore.edit { it[Keys.AUDIO_FOCUS] = behavior.key }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.boomboxDataStore.edit { it[Keys.APP_LANGUAGE] = language.tag }
    }

    suspend fun setHideShortSongsSec(seconds: Int) {
        context.boomboxDataStore.edit { it[Keys.HIDE_SHORT_SONGS_SEC] = seconds.coerceAtLeast(0) }
    }

    suspend fun setFadeOnTrackEnd(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.FADE_ON_END] = enabled }
    }

    suspend fun setShakeToSkip(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.SHAKE_TO_SKIP] = enabled }
    }

    suspend fun setAlbumGridView(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.ALBUM_GRID_VIEW] = enabled }
    }

    suspend fun setDisallowBluetoothAutoPlay(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.DISALLOW_BT_AUTOPLAY] = enabled }
    }

    suspend fun setCustomLockScreen(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.CUSTOM_LOCK_SCREEN] = enabled }
    }

    suspend fun setHideDividingLines(enabled: Boolean) {
        context.boomboxDataStore.edit { it[Keys.HIDE_DIVIDING_LINES] = enabled }
    }
}
