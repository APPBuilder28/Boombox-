package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MainTab
import com.example.data.MusicTrack
import com.example.data.SmartPlaylistType
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.DeleteTrackDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackContextMenuSheet
import com.example.ui.components.TrackPropertiesDialog
import com.example.ui.screens.DabRadioTabScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FavoritesTabScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.FoldersTabScreen
import com.example.ui.screens.FullScreenVisualizerScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.LockScreenPlayerOverlay
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsTabScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongsTabScreen
import com.example.viewmodel.BoomboxViewModel
import kotlinx.coroutines.launch

private sealed interface FullScreenOverlay {
    data object None : FullScreenOverlay
    data object NowPlaying : FullScreenOverlay
    data object Visualizer : FullScreenOverlay
    data object Search : FullScreenOverlay
    data object Settings : FullScreenOverlay
    data object Equalizer : FullScreenOverlay
    data object Help : FullScreenOverlay
}

private sealed interface ActivePlaylistDetail {
    data class Smart(val type: SmartPlaylistType) : ActivePlaylistDetail
    data class Custom(val playlistId: Long) : ActivePlaylistDetail
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoomboxApp(
    viewModel: BoomboxViewModel,
    isDarkTheme: Boolean,
    showLockScreenOverlay: Boolean = false,
    onShowLockScreenOverlay: () -> Unit = {},
    onDismissLockScreenOverlay: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val visualizerFrame by viewModel.visualizerFrame.collectAsStateWithLifecycle()
    val dabStations by viewModel.dabStations.collectAsStateWithLifecycle()
    val dabSearchQuery by viewModel.dabSearchQuery.collectAsStateWithLifecycle()
    val isScanningDab by viewModel.isScanningDab.collectAsStateWithLifecycle()
    val showDividers = !preferences.hideDividingLines
    val visibleFolders by viewModel.visibleFolders.collectAsStateWithLifecycle()
    val allFolders by viewModel.allFoldersIncludingHidden.collectAsStateWithLifecycle()
    val visibleSongs by viewModel.visibleSongs.collectAsStateWithLifecycle()
    val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
    val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsStateWithLifecycle()
    val recentlyAddedSongs by viewModel.recentlyAddedSongs.collectAsStateWithLifecycle()
    val customPlaylists by viewModel.customPlaylists.collectAsStateWithLifecycle()
    val playlistTrackIdsMap by viewModel.playlistTrackIdsMap.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.FOLDERS) }
    var activeFolderPath by remember { mutableStateOf<String?>(null) }
    var activePlaylistDetail by remember { mutableStateOf<ActivePlaylistDetail?>(null) }
    var playlistDetailSort by remember { mutableStateOf(com.example.data.SongSortOption.TITLE_ASC) }
    var overlay by remember { mutableStateOf<FullScreenOverlay>(FullScreenOverlay.None) }
    var returnOverlayAfterEq by remember { mutableStateOf<FullScreenOverlay>(FullScreenOverlay.None) }
    var returnOverlayAfterVisualizer by remember { mutableStateOf<FullScreenOverlay>(FullScreenOverlay.NowPlaying) }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    // Track context menu & modal states
    var contextMenuTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var contextMenuPlaylistId by remember { mutableStateOf<Long?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var propertiesTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var deleteConfirmTrack by remember { mutableStateOf<MusicTrack?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    // Politely request POST_NOTIFICATIONS on Android 13+ when playback begins so background media controls appear
    LaunchedEffect(playbackState.isPlaying, playbackState.isBuffering) {
        if ((playbackState.isPlaying || playbackState.isBuffering) &&
            !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            askedNotificationPermission = true
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.onDeviceFolderSelected(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openTrackMenu: (MusicTrack, Long?) -> Unit = { track, playlistId ->
        contextMenuTrack = track
        contextMenuPlaylistId = playlistId
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = overlay == FullScreenOverlay.None,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.width(304.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_boombox_icon_1795906733127),
                            contentDescription = "Boombox logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Boombox",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "${visibleSongs.size} songs • ${visibleFolders.size} folders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    NavigationDrawerItem(
                        label = { Text("Settings") },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        selected = overlay == FullScreenOverlay.Settings,
                        onClick = {
                            scope.launch { drawerState.close() }
                            overlay = FullScreenOverlay.Settings
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_settings"),
                    )
                    NavigationDrawerItem(
                        label = { Text("Equalizer") },
                        icon = { Icon(Icons.Outlined.Equalizer, contentDescription = null) },
                        selected = overlay == FullScreenOverlay.Equalizer,
                        onClick = {
                            scope.launch { drawerState.close() }
                            returnOverlayAfterEq = FullScreenOverlay.None
                            overlay = FullScreenOverlay.Equalizer
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_equalizer"),
                    )
                    NavigationDrawerItem(
                        label = { Text("Scan Media") },
                        icon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.rescanMedia(showToast = true)
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_scan_media"),
                    )
                    NavigationDrawerItem(
                        label = { Text("Add Device Folder") },
                        icon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            folderPickerLauncher.launch(null)
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_add_folder"),
                    )
                    NavigationDrawerItem(
                        label = { Text("Help") },
                        icon = { Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null) },
                        selected = overlay == FullScreenOverlay.Help,
                        onClick = {
                            scope.launch { drawerState.close() }
                            overlay = FullScreenOverlay.Help
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_help"),
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Surface(
                        onClick = { viewModel.toggleQuickLightDark(isDarkTheme) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .testTag("drawer_theme_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (isDarkTheme) "Switch to Light Theme" else "Switch to Dark Theme",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val isDetailOpen = (selectedTab == MainTab.FOLDERS && activeFolderPath != null) ||
                    (selectedTab == MainTab.PLAYLISTS && activePlaylistDetail != null)

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (!isDetailOpen) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                                ),
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("top_bar_drawer_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = "Open navigation menu",
                                        )
                                    }
                                },
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "Boombox",
                                            style = MaterialTheme.typography.headlineMedium,
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { viewModel.toggleQuickLightDark(isDarkTheme) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("top_bar_theme_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                            contentDescription = if (isDarkTheme) "Switch to light theme" else "Switch to dark theme",
                                        )
                                    }
                                    IconButton(
                                        onClick = { overlay = FullScreenOverlay.Search },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("top_bar_search_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = "Search music",
                                        )
                                    }
                                },
                            )
                        }
                    },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = playbackState.currentTrack != null,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenNowPlaying = { overlay = FullScreenOverlay.NowPlaying },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onToggleFavorite = {
                                        playbackState.currentTrack?.let { current ->
                                            if (playbackState.isLiveStream) {
                                                viewModel.toggleDabFavorite(current.id)
                                            } else {
                                                viewModel.toggleFavorite(current)
                                            }
                                        }
                                    },
                                    onSwipeNext = viewModel::skipNext,
                                    onSwipePrevious = viewModel::skipPrevious,
                                )
                            }

                            if (!useNavigationRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 2.dp,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val isSelected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                selectedTab = tab
                                                if (tab != MainTab.FOLDERS) activeFolderPath = null
                                                if (tab != MainTab.PLAYLISTS) activePlaylistDetail = null
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, isSelected),
                                                    contentDescription = tab.title,
                                                )
                                            },
                                            label = { Text(tab.title) },
                                            modifier = Modifier.testTag("bottom_tab_${tab.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))
                                MainTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = isSelected,
                                        onClick = {
                                            selectedTab = tab
                                            if (tab != MainTab.FOLDERS) activeFolderPath = null
                                            if (tab != MainTab.PLAYLISTS) activePlaylistDetail = null
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, isSelected),
                                                contentDescription = tab.title,
                                            )
                                        },
                                        label = { Text(tab.title) },
                                    )
                                }
                            }
                        }

                        val contentKey = Triple(selectedTab, activeFolderPath, activePlaylistDetail)
                        AnimatedContent(
                            targetState = contentKey,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "main_content_transition",
                            modifier = Modifier.weight(1f),
                        ) { (tab, folderPath, playlistDetail) ->
                            when (tab) {
                                MainTab.FOLDERS -> {
                                    val openedFolder = folderPath?.let { path ->
                                        visibleFolders.firstOrNull { it.folderPath == path }
                                    }
                                    if (openedFolder != null) {
                                        val folderTracks = remember(visibleSongs, openedFolder.folderPath) {
                                            visibleSongs.filter { it.folderPath == openedFolder.folderPath }
                                        }
                                        FolderDetailScreen(
                                            folder = openedFolder,
                                            tracks = folderTracks,
                                            sortOption = preferences.songSortOption,
                                            onChangeSort = viewModel::setSongSort,
                                            playbackState = playbackState,
                                            showDividers = showDividers,
                                            onBack = { activeFolderPath = null },
                                            onPlayTrack = { idx ->
                                                viewModel.playTrackList(folderTracks, idx, openedFolder.folderName)
                                            },
                                            onPlayAll = {
                                                viewModel.playTrackList(folderTracks, 0, openedFolder.folderName)
                                            },
                                            onShuffleAll = {
                                                viewModel.playTrackList(folderTracks, 0, openedFolder.folderName, shuffle = true)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onTrackMore = { openTrackMenu(it, null) },
                                            onHideFolder = {
                                                viewModel.setFolderHidden(openedFolder, true)
                                                activeFolderPath = null
                                            },
                                        )
                                    } else {
                                        FoldersTabScreen(
                                            folders = visibleFolders,
                                            sortOption = preferences.folderSortOption,
                                            useGridView = preferences.albumGridView,
                                            isRefreshing = isScanning,
                                            onRefresh = { viewModel.rescanMedia(showToast = true) },
                                            onChangeSort = viewModel::setFolderSort,
                                            onOpenFolder = { activeFolderPath = it.folderPath },
                                            onQuickPlayFolder = { viewModel.playFolder(it) },
                                            onAddDeviceFolder = { folderPickerLauncher.launch(null) },
                                        )
                                    }
                                }

                                MainTab.SONGS -> {
                                    SongsTabScreen(
                                        songs = visibleSongs,
                                        playbackState = playbackState,
                                        sortOption = preferences.songSortOption,
                                        showDividers = showDividers,
                                        isRefreshing = isScanning,
                                        onRefresh = { viewModel.rescanMedia(showToast = true) },
                                        onChangeSort = viewModel::setSongSort,
                                        onPlaySongAtIndex = { idx ->
                                            viewModel.playTrackList(visibleSongs, idx, "All Songs")
                                        },
                                        onPlayAll = {
                                            viewModel.playTrackList(visibleSongs, 0, "All Songs")
                                        },
                                        onShuffleAll = {
                                            viewModel.playTrackList(visibleSongs, 0, "All Songs", shuffle = true)
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onTrackMore = { openTrackMenu(it, null) },
                                    )
                                }

                                MainTab.FAVORITES -> {
                                    FavoritesTabScreen(
                                        favorites = favoriteSongs,
                                        sortOption = preferences.favoritesSortOption,
                                        onChangeSort = viewModel::setFavoritesSort,
                                        playbackState = playbackState,
                                        showDividers = showDividers,
                                        onPlayIndex = { idx ->
                                            viewModel.playTrackList(favoriteSongs, idx, "Favorites")
                                        },
                                        onPlayAll = {
                                            viewModel.playTrackList(favoriteSongs, 0, "Favorites")
                                        },
                                        onShuffleAll = {
                                            viewModel.playTrackList(favoriteSongs, 0, "Favorites", shuffle = true)
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onTrackMore = { openTrackMenu(it, null) },
                                        onBrowseSongs = { selectedTab = MainTab.SONGS },
                                    )
                                }

                                MainTab.PLAYLISTS -> {
                                    when (playlistDetail) {
                                        is ActivePlaylistDetail.Smart -> {
                                            val rawSmartTracks = when (playlistDetail.type) {
                                                SmartPlaylistType.MOST_PLAYED -> mostPlayedSongs
                                                SmartPlaylistType.RECENTLY_ADDED -> recentlyAddedSongs
                                            }
                                            PlaylistDetailScreen(
                                                title = playlistDetail.type.title,
                                                subtitle = playlistDetail.type.subtitle,
                                                isCustomPlaylist = false,
                                                tracks = rawSmartTracks,
                                                sortOption = null,
                                                allLibraryTracks = visibleSongs,
                                                playbackState = playbackState,
                                                showDividers = showDividers,
                                                onBack = { activePlaylistDetail = null },
                                                onPlayTrack = { idx ->
                                                    viewModel.playTrackList(rawSmartTracks, idx, playlistDetail.type.title)
                                                },
                                                onPlayAll = {
                                                    viewModel.playTrackList(rawSmartTracks, 0, playlistDetail.type.title)
                                                },
                                                onShuffleAll = {
                                                    viewModel.playTrackList(rawSmartTracks, 0, playlistDetail.type.title, shuffle = true)
                                                },
                                                onToggleFavorite = viewModel::toggleFavorite,
                                                onTrackMore = { openTrackMenu(it, null) },
                                            )
                                        }

                                        is ActivePlaylistDetail.Custom -> {
                                            val pl = customPlaylists.firstOrNull { it.id == playlistDetail.playlistId }
                                            if (pl != null) {
                                                val plTracks = remember(playlistTrackIdsMap, visibleSongs, pl.id, playlistDetailSort) {
                                                    viewModel.sortTracksWithOption(
                                                        viewModel.getTracksForPlaylist(pl.id),
                                                        playlistDetailSort,
                                                    )
                                                }
                                                PlaylistDetailScreen(
                                                    title = pl.name,
                                                    subtitle = "Custom Playlist",
                                                    isCustomPlaylist = true,
                                                    tracks = plTracks,
                                                    sortOption = playlistDetailSort,
                                                    onChangeSort = { playlistDetailSort = it },
                                                    allLibraryTracks = visibleSongs,
                                                    playbackState = playbackState,
                                                    showDividers = showDividers,
                                                    onBack = { activePlaylistDetail = null },
                                                    onPlayTrack = { idx ->
                                                        viewModel.playTrackList(plTracks, idx, pl.name)
                                                    },
                                                    onPlayAll = {
                                                        viewModel.playTrackList(plTracks, 0, pl.name)
                                                    },
                                                    onShuffleAll = {
                                                        viewModel.playTrackList(plTracks, 0, pl.name, shuffle = true)
                                                    },
                                                    onToggleFavorite = viewModel::toggleFavorite,
                                                    onTrackMore = { openTrackMenu(it, pl.id) },
                                                    onAddTrackToThisPlaylist = { track ->
                                                        viewModel.addTrackToPlaylist(pl, track)
                                                    },
                                                )
                                            } else {
                                                activePlaylistDetail = null
                                            }
                                        }

                                        null -> {
                                            PlaylistsTabScreen(
                                                mostPlayedCount = mostPlayedSongs.size,
                                                recentlyAddedCount = recentlyAddedSongs.size,
                                                customPlaylists = customPlaylists,
                                                sortOption = preferences.playlistSortOption,
                                                onChangeSort = viewModel::setPlaylistSort,
                                                onOpenSmartPlaylist = {
                                                    activePlaylistDetail = ActivePlaylistDetail.Smart(it)
                                                },
                                                onOpenCustomPlaylist = {
                                                    activePlaylistDetail = ActivePlaylistDetail.Custom(it.id)
                                                },
                                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                                onRenamePlaylist = viewModel::renamePlaylist,
                                                onDeletePlaylist = viewModel::deletePlaylist,
                                            )
                                        }
                                    }
                                }

                                MainTab.DAB -> {
                                    DabRadioTabScreen(
                                        stations = dabStations,
                                        playbackState = playbackState,
                                        searchQuery = dabSearchQuery,
                                        isScanning = isScanningDab,
                                        showDividers = showDividers,
                                        onSearchQueryChange = viewModel::updateDabSearchQuery,
                                        onScanLiveStations = { viewModel.scanLiveDabStations() },
                                        onTuneStation = { station, list -> viewModel.tuneDabStation(station, list) },
                                        onToggleFavorite = viewModel::toggleDabFavorite,
                                        onAddCustomStation = viewModel::addCustomDabStation,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onSkipNext = viewModel::skipNext,
                                        onSkipPrevious = viewModel::skipPrevious,
                                        onOpenVisualizer = {
                                            returnOverlayAfterVisualizer = FullScreenOverlay.None
                                            overlay = FullScreenOverlay.Visualizer
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full-Screen Animated Overlays
            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.NowPlaying,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                NowPlayingScreen(
                    playbackState = playbackState,
                    sleepTimerState = sleepTimerState,
                    onCancelSleepTimer = viewModel::cancelSleepTimer,
                    onOpenFullScreenVisualizer = {
                        returnOverlayAfterVisualizer = FullScreenOverlay.NowPlaying
                        overlay = FullScreenOverlay.Visualizer
                    },
                    onClose = { overlay = FullScreenOverlay.None },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onSeekTo = viewModel::seekTo,
                    onToggleRepeat = viewModel::toggleRepeatMode,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onToggleFavorite = { track ->
                        if (playbackState.isLiveStream) {
                            viewModel.toggleDabFavorite(track.id)
                        } else {
                            viewModel.toggleFavorite(track)
                        }
                    },
                    onVolumeChange = viewModel::setVolumeFraction,
                    onToggleMute = viewModel::toggleMute,
                    onSpeedChange = viewModel::setPlaybackSpeed,
                    onOpenEqualizer = {
                        returnOverlayAfterEq = FullScreenOverlay.NowPlaying
                        overlay = FullScreenOverlay.Equalizer
                    },
                    onAddToPlaylist = { addToPlaylistTrack = it },
                    onOpenTrackMenu = { openTrackMenu(it, null) },
                )
            }

            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.Visualizer,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                FullScreenVisualizerScreen(
                    playbackState = playbackState,
                    visualizerFrame = visualizerFrame,
                    onExitFullScreen = { overlay = returnOverlayAfterVisualizer },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                )
            }

            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.Search,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                SearchScreen(
                    query = searchQuery,
                    filter = searchFilter,
                    results = searchResults,
                    playbackState = playbackState,
                    showDividers = showDividers,
                    onQueryChange = viewModel::updateSearchQuery,
                    onFilterChange = viewModel::updateSearchFilter,
                    onClose = { overlay = FullScreenOverlay.None },
                    onPlayTrack = { tracks, idx ->
                        viewModel.playTrackList(tracks, idx, "Search Results")
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onTrackMore = { openTrackMenu(it, null) },
                    onOpenFolder = { folder ->
                        overlay = FullScreenOverlay.None
                        selectedTab = MainTab.FOLDERS
                        activeFolderPath = folder.folderPath
                    },
                    onPlayArtist = { artist ->
                        val artistTracks = viewModel.getTracksForArtist(artist)
                        viewModel.playTrackList(artistTracks, 0, artist)
                    },
                    onPlayAlbum = { album ->
                        val albumTracks = viewModel.getTracksForAlbum(album)
                        viewModel.playTrackList(albumTracks, 0, album)
                    },
                )
            }

            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.Settings,
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut(),
            ) {
                SettingsScreen(
                    preferences = preferences,
                    sleepTimerState = sleepTimerState,
                    isDarkActive = isDarkTheme,
                    allFolders = allFolders,
                    onBack = { overlay = FullScreenOverlay.None },
                    onSelectThemeMode = viewModel::setThemeMode,
                    onSelectAccent = viewModel::setAccentPalette,
                    onToggleFolderHidden = viewModel::setFolderHidden,
                    onSelectFolderSort = viewModel::setFolderSort,
                    onSelectSongSort = viewModel::setSongSort,
                    onSelectAudioFocus = viewModel::setAudioFocusBehavior,
                    onSelectLanguage = viewModel::setAppLanguage,
                    onSelectHideShortSongsSec = viewModel::setHideShortSongsSec,
                    onStartSleepTimerMinutes = viewModel::startSleepTimerMinutes,
                    onStartSleepTimerEndOfSong = viewModel::startSleepTimerEndOfSong,
                    onCancelSleepTimer = viewModel::cancelSleepTimer,
                    onToggleFadeOnTrackEnd = viewModel::setFadeOnTrackEnd,
                    onToggleShakeToSkip = viewModel::setShakeToSkip,
                    onToggleAlbumGridView = viewModel::setAlbumGridView,
                    onToggleDisallowBluetoothAutoPlay = viewModel::setDisallowBluetoothAutoPlay,
                    onToggleCustomLockScreen = viewModel::setCustomLockScreen,
                    onPreviewLockScreen = onShowLockScreenOverlay,
                    onToggleHideDividingLines = viewModel::setHideDividingLines,
                    onToggleGaplessPlayback = viewModel::setGaplessPlayback,
                    onOpenEqualizer = {
                        returnOverlayAfterEq = FullScreenOverlay.Settings
                        overlay = FullScreenOverlay.Equalizer
                    },
                    onRescanMedia = { viewModel.rescanMedia(showToast = true) },
                    onAddDeviceFolder = { folderPickerLauncher.launch(null) },
                )
            }

            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.Equalizer,
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut(),
            ) {
                EqualizerScreen(
                    eqState = equalizerState,
                    onBack = { overlay = returnOverlayAfterEq },
                    onToggleEnabled = viewModel::setEqEnabled,
                    onSelectPreset = viewModel::selectEqPreset,
                    onUpdateBand = viewModel::updateEqBand,
                )
            }

            AnimatedVisibility(
                visible = overlay == FullScreenOverlay.Help,
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut(),
            ) {
                HelpScreen(
                    onBack = { overlay = FullScreenOverlay.None },
                )
            }

            // Custom Lock Screen Player Overlay
            AnimatedVisibility(
                visible = showLockScreenOverlay,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                LockScreenPlayerOverlay(
                    playbackState = playbackState,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onUnlock = onDismissLockScreenOverlay,
                )
            }
        }
    }

    // Track 3-dot context menu sheet
    contextMenuTrack?.let { track ->
        val currentTrackLatest = visibleSongs.firstOrNull { it.id == track.id } ?: track
        val plId = contextMenuPlaylistId
        TrackContextMenuSheet(
            track = currentTrackLatest,
            canRemoveFromPlaylist = plId != null,
            onDismiss = {
                contextMenuTrack = null
                contextMenuPlaylistId = null
            },
            onAddToPlaylist = { addToPlaylistTrack = currentTrackLatest },
            onToggleFavorite = { viewModel.toggleFavorite(currentTrackLatest) },
            onShare = {
                runCatching {
                    context.startActivity(viewModel.buildShareIntent(currentTrackLatest))
                }
            },
            onProperties = { propertiesTrack = currentTrackLatest },
            onDelete = { deleteConfirmTrack = currentTrackLatest },
            onRemoveFromPlaylist = if (plId != null) {
                { viewModel.removeTrackFromPlaylist(plId, currentTrackLatest) }
            } else null,
        )
    }

    // Add to playlist sheet
    addToPlaylistTrack?.let { track ->
        AddToPlaylistSheet(
            track = track,
            playlists = customPlaylists,
            onDismiss = { addToPlaylistTrack = null },
            onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl, track) },
            onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, initialTrackId = track.id) },
        )
    }

    // Properties dialog
    propertiesTrack?.let { track ->
        TrackPropertiesDialog(
            track = track,
            onDismiss = { propertiesTrack = null },
        )
    }

    // Delete confirmation dialog
    deleteConfirmTrack?.let { track ->
        DeleteTrackDialog(
            track = track,
            onDismiss = { deleteConfirmTrack = null },
            onConfirmDelete = { viewModel.deleteTrack(track) },
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.FOLDERS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
    MainTab.SONGS -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
    MainTab.FAVORITES -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    MainTab.PLAYLISTS -> if (selected) Icons.Filled.QueueMusic else Icons.Outlined.QueueMusic
    MainTab.DAB -> if (selected) Icons.Filled.Radio else Icons.Outlined.Radio
}
