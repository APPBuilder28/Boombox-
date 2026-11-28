package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
}
