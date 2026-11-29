package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.AudioFocusBehavior
import com.example.data.FolderSortOption
import com.example.data.MusicFolder
import com.example.data.SleepTimerState
import com.example.data.SongSortOption
import com.example.data.formatDuration
import com.example.data.prefs.UserPreferences
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode

private val ShortSongThresholdOptions = listOf(0, 10, 20, 30, 60, 120)
private val SleepTimerMinutePresets = listOf(5, 10, 15, 30, 45, 60)

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    sleepTimerState: SleepTimerState,
    isDarkActive: Boolean,
    allFolders: List<MusicFolder>,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPalette) -> Unit,
    onToggleFolderHidden: (MusicFolder, Boolean) -> Unit,
    onSelectFolderSort: (FolderSortOption) -> Unit,
    onSelectSongSort: (SongSortOption) -> Unit,
    onSelectAudioFocus: (AudioFocusBehavior) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectHideShortSongsSec: (Int) -> Unit,
    onStartSleepTimerMinutes: (Int) -> Unit,
    onStartSleepTimerEndOfSong: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleFadeOnTrackEnd: (Boolean) -> Unit,
    onToggleShakeToSkip: (Boolean) -> Unit,
    onToggleAlbumGridView: (Boolean) -> Unit,
    onToggleDisallowBluetoothAutoPlay: (Boolean) -> Unit,
    onToggleCustomLockScreen: (Boolean) -> Unit,
    onPreviewLockScreen: () -> Unit,
    onToggleHideDividingLines: (Boolean) -> Unit,
    onToggleGaplessPlayback: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onRescanMedia: () -> Unit,
    onAddDeviceFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showAudioFocusDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHideShortSongsDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    if (showAudioFocusDialog) {
        AudioFocusDialog(
            selected = preferences.audioFocusBehavior,
            onDismiss = { showAudioFocusDialog = false },
            onSelect = {
                onSelectAudioFocus(it)
                showAudioFocusDialog = false
            },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selected = preferences.appLanguage,
            onDismiss = { showLanguageDialog = false },
            onSelect = {
                onSelectLanguage(it)
                showLanguageDialog = false
            },
        )
    }

    if (showHideShortSongsDialog) {
        HideShortSongsDialog(
            selectedSeconds = preferences.hideShortSongsSec,
            onDismiss = { showHideShortSongsDialog = false },
            onSelect = {
                onSelectHideShortSongsSec(it)
                showHideShortSongsDialog = false
            },
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            sleepTimerState = sleepTimerState,
            onDismiss = { showSleepTimerDialog = false },
            onSelectMinutes = { mins ->
                onStartSleepTimerMinutes(mins)
                showSleepTimerDialog = false
            },
            onSelectEndOfSong = {
                onStartSleepTimerEndOfSong()
                showSleepTimerDialog = false
            },
            onCancelTimer = {
                onCancelSleepTimer()
                showSleepTimerDialog = false
            },
        )
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Playback & Controls Section (All screenshot settings!)
                item(key = "sec_playback_controls") {
                    SettingsGroupCard(title = "Playback & Controls") {
                        // 1. Audio Focus / Ducking
                        SettingsActionRow(
                            icon = Icons.Filled.Pause,
                            title = "Audio Focus",
                            subtitle = preferences.audioFocusBehavior.label,
                            testTag = "settings_audio_focus_row",
                            onClick = { showAudioFocusDialog = true },
                        )
                        SettingsRowDivider()

                        // 2. Language
                        SettingsActionRow(
                            icon = Icons.Filled.Language,
                            title = "Language - ${preferences.appLanguage.displayName}",
                            subtitle = "Tap to switch display & formatting language",
                            testTag = "settings_language_row",
                            onClick = { showLanguageDialog = true },
                        )
                        SettingsRowDivider()

                        // 3. Hide short songs (with trailing threshold badge & gear icon)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showHideShortSongsDialog = true }
                                .padding(vertical = 6.dp)
                                .testTag("settings_hide_short_songs_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hide short songs",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (preferences.hideShortSongsSec <= 0) {
                                        "Off • Showing songs of all lengths"
                                    } else {
                                        "Hide songs shorter than ${preferences.hideShortSongsSec} seconds"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (preferences.hideShortSongsSec <= 0) "Off" else "${preferences.hideShortSongsSec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Configure minimum song length",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        SettingsRowDivider()

                        // 4. Sleep timer
                        val sleepSubtitle = when {
                            !sleepTimerState.isActive -> "Off • Automatically pause playback after a set time"
                            sleepTimerState.stopAtEndOfSong -> "Active • Pausing at end of current song"
                            else -> "Active • ${formatDuration(sleepTimerState.remainingMs)} remaining"
                        }
                        SettingsActionRow(
                            icon = Icons.Filled.Timer,
                            title = "Sleep timer",
                            subtitle = sleepSubtitle,
                            highlightSubtitle = sleepTimerState.isActive,
                            testTag = "settings_sleep_timer_row",
                            onClick = { showSleepTimerDialog = true },
                        )
                        SettingsRowDivider()

                        // 5. The sound fades as the song ends
                        SettingsSwitchRow(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            title = "The sound fades as the song ends",
                            subtitle = "Smoothly fade volume out during the final seconds of each track",
                            checked = preferences.fadeOnTrackEnd,
                            onCheckedChange = onToggleFadeOnTrackEnd,
                            rowTag = "settings_fade_end_row",
                            switchTag = "settings_fade_end_switch",
                        )
                        SettingsRowDivider()

                        // 6. Change song by shaking device
                        SettingsSwitchRow(
                            icon = Icons.Filled.Vibration,
                            title = "Change song by shaking device",
                            subtitle = "Uses the motion sensor to skip to the next track when shaken",
                            checked = preferences.shakeToSkip,
                            onCheckedChange = onToggleShakeToSkip,
                            rowTag = "settings_shake_skip_row",
                            switchTag = "settings_shake_skip_switch",
                        )
                        SettingsRowDivider()

                        // 7. Album grid view
                        SettingsSwitchRow(
                            icon = Icons.Filled.GridView,
                            title = "Album grid view",
                            subtitle = "Show folders & albums in a cover-art grid instead of list cards",
                            checked = preferences.albumGridView,
                            onCheckedChange = onToggleAlbumGridView,
                            rowTag = "settings_album_grid_row",
                            switchTag = "settings_album_grid_switch",
                        )
                        SettingsRowDivider()

                        // 8. Disallow auto-playing music
                        SettingsSwitchRow(
                            icon = Icons.Filled.Bluetooth,
                            title = "Disallow auto-playing music",
                            subtitle = "Do not allow car speakers and some headphones to automatically play music when connected via bluetooth",
                            checked = preferences.disallowBluetoothAutoPlay,
                            onCheckedChange = onToggleDisallowBluetoothAutoPlay,
                            rowTag = "settings_disallow_bt_row",
                            switchTag = "settings_disallow_bt_switch",
                        )
                        SettingsRowDivider()

                        // 9. Create own lock screen
                        SettingsSwitchRow(
                            icon = Icons.Filled.Lock,
                            title = "Create own lock screen",
                            subtitle = "If your phone already has a lock screen, you should not turn on this option",
                            checked = preferences.customLockScreen,
                            onCheckedChange = onToggleCustomLockScreen,
                            rowTag = "settings_custom_lock_screen_row",
                            switchTag = "settings_custom_lock_screen_switch",
                        )
                        if (preferences.customLockScreen) {
                            Spacer(modifier = Modifier.height(6.dp))
                            FilledTonalButton(
                                onClick = onPreviewLockScreen,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_preview_lock_screen_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Preview Boombox Lock Screen")
                            }
                        }
                        SettingsRowDivider()

                        // 10. Hide the dividing line
                        SettingsSwitchRow(
                            icon = Icons.Filled.HorizontalRule,
                            title = "Hide the dividing line",
                            subtitle = "In song list and other lists",
                            checked = preferences.hideDividingLines,
                            onCheckedChange = onToggleHideDividingLines,
                            rowTag = "settings_hide_dividers_row",
                            switchTag = "settings_hide_dividers_switch",
                        )
                        SettingsRowDivider()

                        // 11. Gapless playback
                        SettingsSwitchRow(
                            icon = Icons.Filled.SkipNext,
                            title = "Gapless playback",
                            subtitle = "Play the next song without gaps. On some devices, this feature may cause no sound. If this happens, please turn it off",
                            checked = preferences.gaplessPlayback,
                            onCheckedChange = onToggleGaplessPlayback,
                            rowTag = "settings_gapless_row",
                            switchTag = "settings_gapless_switch",
                        )
                    }
                }

                // Appearance Section
                item(key = "sec_appearance") {
                    SettingsGroupCard(title = "Appearance") {
                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThemeModeOption(
                                mode = ThemeMode.LIGHT,
                                icon = Icons.Filled.LightMode,
                                selected = preferences.themeMode == ThemeMode.LIGHT,
                                onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeModeOption(
                                mode = ThemeMode.DARK,
                                icon = Icons.Filled.DarkMode,
                                selected = preferences.themeMode == ThemeMode.DARK,
                                onClick = { onSelectThemeMode(ThemeMode.DARK) },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeModeOption(
                                mode = ThemeMode.SYSTEM,
                                icon = Icons.Filled.SettingsBrightness,
                                selected = preferences.themeMode == ThemeMode.SYSTEM,
                                onClick = { onSelectThemeMode(ThemeMode.SYSTEM) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Accent Color",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = preferences.accentPalette.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AccentPalette.entries.forEach { palette ->
                                val swatchColor = if (isDarkActive) palette.darkPrimary else palette.lightPrimary
                                val isSelected = preferences.accentPalette == palette
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else swatchColor,
                                            shape = CircleShape,
                                        )
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .clickable { onSelectAccent(palette) }
                                        .testTag("accent_swatch_${palette.key}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "${palette.displayName} selected",
                                            tint = if (isDarkActive) palette.darkOnPrimary else palette.lightOnPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Equalizer & Library Tools Section
                item(key = "sec_audio") {
                    SettingsGroupCard(title = "Audio & Library") {
                        SettingsActionRow(
                            icon = Icons.Filled.Equalizer,
                            title = "Equalizer",
                            subtitle = if (preferences.eqEnabled) {
                                "Active • ${preferences.eqPreset.label} preset"
                            } else {
                                "Disabled • Tap to configure 5-band EQ"
                            },
                            testTag = "settings_equalizer_row",
                            onClick = onOpenEqualizer,
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.CreateNewFolder,
                            title = "Add Device Music Folder",
                            subtitle = "Link a local folder using Android Storage Access",
                            testTag = "settings_add_folder_row",
                            onClick = onAddDeviceFolder,
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.Refresh,
                            title = "Scan Media Library",
                            subtitle = "Refresh tracks and folder metadata now",
                            testTag = "settings_rescan_row",
                            onClick = onRescanMedia,
                        )
                    }
                }

                // Sort Options Section
                item(key = "sec_sorting") {
                    SettingsGroupCard(title = "Default Sorting") {
                        Text(
                            text = "Folders Sort Order",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FolderSortOption.entries) { option ->
                                val selected = preferences.folderSortOption == option
                                Surface(
                                    onClick = { onSelectFolderSort(option) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Songs Sort Order",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SongSortOption.entries) { option ->
                                val selected = preferences.songSortOption == option
                                Surface(
                                    onClick = { onSelectSongSort(option) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Hidden Folders Section
                item(key = "sec_hidden_folders") {
                    SettingsGroupCard(title = "Hidden Folders") {
                        Text(
                            text = "Toggle any folder off to hide its tracks from Folders, Songs, and Search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                        allFolders.forEachIndexed { idx, folder ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = if (folder.isHidden) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.folderName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (folder.isHidden) "Hidden • ${folder.trackCount} tracks" else "Visible • ${folder.trackCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = folder.isHidden,
                                    onCheckedChange = { hide -> onToggleFolderHidden(folder, hide) },
                                    modifier = Modifier.testTag("hide_folder_switch_${folder.folderName}"),
                                )
                            }
                        }
                    }
                }

                // About Section
                item(key = "sec_about") {
                    SettingsGroupCard(title = "About Boombox") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_boombox_icon_1795906733127),
                                contentDescription = "Boombox icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Boombox Music Player",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Version 1.0 • Material 3 Folder Audio Engine",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Built for fast, clutter-free folder playback with hardware 5-band EQ, smart auto-playlists, sleep timer, shake-to-skip, gapless playback, and custom palettes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    rowTag: String,
    switchTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag),
        )
    }
}

@Composable
private fun AudioFocusDialog(
    selected: AudioFocusBehavior,
    onDismiss: () -> Unit,
    onSelect: (AudioFocusBehavior) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio Focus Behavior") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AudioFocusBehavior.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("audio_focus_option_${option.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == option,
                            onClick = { onSelect(option) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun LanguagePickerDialog(
    selected: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (AppLanguage) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Language") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppLanguage.entries.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(lang) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("language_option_${lang.tag}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == lang,
                            onClick = { onSelect(lang) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun HideShortSongsDialog(
    selectedSeconds: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hide short songs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Hide audio clips shorter than the selected length from all lists and folders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                ShortSongThresholdOptions.forEach { sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(sec) }
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                            .testTag("hide_short_option_$sec"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedSeconds == sec,
                            onClick = { onSelect(sec) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sec == 0) "Off (show all songs)" else "Shorter than $sec seconds",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SleepTimerDialog(
    sleepTimerState: SleepTimerState,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfSong: () -> Unit,
    onCancelTimer: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sleepTimerState.isActive) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (sleepTimerState.stopAtEndOfSong) {
                                    "Stops at end of song"
                                } else {
                                    "${formatDuration(sleepTimerState.remainingMs)} left"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            TextButton(
                                onClick = onCancelTimer,
                                modifier = Modifier.testTag("sleep_timer_turn_off_btn"),
                            ) {
                                Text("Turn Off")
                            }
                        }
                    }
                }

                Text(
                    text = "Pause music automatically after:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SleepTimerMinutePresets.chunked(3).forEach { rowMinutes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowMinutes.forEach { mins ->
                            Surface(
                                onClick = { onSelectMinutes(mins) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_timer_min_$mins"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$mins min",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    onClick = onSelectEndOfSong,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sleep_timer_end_of_song_btn"),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "End of current song",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ThemeModeOption(
    mode: ThemeMode,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else null,
        modifier = modifier.testTag("theme_mode_${mode.key}"),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    highlightSubtitle: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
