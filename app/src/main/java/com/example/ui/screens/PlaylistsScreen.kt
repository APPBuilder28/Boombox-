package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.PlaylistSortOption
import com.example.data.PlaylistSummary
import com.example.data.SmartPlaylistType
import com.example.data.SongSortOption
import com.example.data.formatDuration
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.SortByFilterButton
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem

@Composable
fun PlaylistsTabScreen(
    mostPlayedCount: Int,
    recentlyAddedCount: Int,
    customPlaylists: List<PlaylistSummary>,
    sortOption: PlaylistSortOption,
    onChangeSort: (PlaylistSortOption) -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit,
    onOpenCustomPlaylist: (PlaylistSummary) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (PlaylistSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = "Create Playlist",
            confirmLabel = "Create",
            initialName = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = onCreatePlaylist,
        )
    }

    renamingPlaylist?.let { target ->
        PlaylistNameDialog(
            title = "Rename Playlist",
            confirmLabel = "Save",
            initialName = target.name,
            onDismiss = { renamingPlaylist = null },
            onConfirm = { newName -> onRenamePlaylist(target.id, newName) },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("playlists_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "smart_section_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Smart Auto-Playlists",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SmartPlaylistHeroCard(
                        title = SmartPlaylistType.MOST_PLAYED.title,
                        subtitle = "$mostPlayedCount tracks",
                        icon = Icons.Filled.Whatshot,
                        onClick = { onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED) },
                        testTag = "smart_playlist_most_played",
                        modifier = Modifier.weight(1f),
                    )
                    SmartPlaylistHeroCard(
                        title = SmartPlaylistType.RECENTLY_ADDED.title,
                        subtitle = "$recentlyAddedCount tracks",
                        icon = Icons.Filled.History,
                        onClick = { onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_ADDED) },
                        testTag = "smart_playlist_recently_added",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "custom_section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your Playlists",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${customPlaylists.size} custom ${if (customPlaylists.size == 1) "playlist" else "playlists"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SortByFilterButton(
                        options = PlaylistSortOption.entries,
                        selectedOption = sortOption,
                        labelProvider = { it.label },
                        shortLabelProvider = { it.shortLabel },
                        onSelect = onChangeSort,
                        testTag = "playlists_sort_btn",
                    )

                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("create_playlist_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        if (customPlaylists.isEmpty()) {
            item(key = "custom_playlists_empty") {
                EmptyStateView(
                    icon = Icons.Filled.QueueMusic,
                    title = "Create your first playlist",
                    subtitle = "Group favorite tracks for workouts, late-night drives, or studio focus.",
                    actionLabel = "Create Playlist",
                    onActionClick = { showCreateDialog = true },
                    testTagPrefix = "empty_playlists",
                )
            }
        } else {
            items(customPlaylists, key = { it.id }) { playlist ->
                CustomPlaylistRow(
                    playlist = playlist,
                    onClick = { onOpenCustomPlaylist(playlist) },
                    onRename = { renamingPlaylist = playlist },
                    onDelete = { onDeletePlaylist(playlist) },
                )
            }
        }
    }
}

@Composable
private fun SmartPlaylistHeroCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier
            .height(126.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomPlaylistRow(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("playlist_row_${playlist.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playlist.previewArtworkKeys.isNotEmpty()) {
                TrackArtwork(
                    artworkKey = playlist.previewArtworkKeys.first(),
                    contentDescription = playlist.name,
                    size = 54.dp,
                    cornerRadius = 13.dp,
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("playlist_more_${playlist.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Options for ${playlist.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    title: String,
    subtitle: String,
    isCustomPlaylist: Boolean,
    tracks: List<MusicTrack>,
    sortOption: SongSortOption?,
    onChangeSort: ((SongSortOption) -> Unit)? = null,
    allLibraryTracks: List<MusicTrack>,
    playbackState: PlaybackState,
    showDividers: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (MusicTrack) -> Unit,
    onTrackMore: (MusicTrack) -> Unit,
    onAddTrackToThisPlaylist: ((MusicTrack) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var showAddTracksSheet by remember { mutableStateOf(false) }

    if (showAddTracksSheet && onAddTrackToThisPlaylist != null) {
        val existingIds = remember(tracks) { tracks.map { it.id }.toSet() }
        val candidates = remember(allLibraryTracks, existingIds) {
            allLibraryTracks.filter { it.id !in existingIds }
        }
        ModalBottomSheet(
            onDismissRequest = { showAddTracksSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = "Add Songs to $title",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (candidates.isEmpty()) {
                    Text(
                        text = "All songs from your library are already in this playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp),
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(candidates, key = { it.id }) { candidate ->
                            Surface(
                                onClick = { onAddTrackToThisPlaylist(candidate) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TrackArtwork(
                                        artworkKey = candidate.artworkKey,
                                        contentDescription = candidate.title,
                                        size = 44.dp,
                                        cornerRadius = 10.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = candidate.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add ${candidate.title}",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("playlist_detail_screen"),
        contentPadding = PaddingValues(bottom = 108.dp),
    ) {
        item(key = "playlist_detail_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("playlist_detail_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to playlists",
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (sortOption != null && onChangeSort != null) {
                            SortByFilterButton(
                                options = SongSortOption.entries,
                                selectedOption = sortOption,
                                labelProvider = { it.label },
                                shortLabelProvider = { it.shortLabel },
                                onSelect = onChangeSort,
                                testTag = "playlist_detail_sort_btn",
                            )
                        }
                        if (isCustomPlaylist && onAddTrackToThisPlaylist != null) {
                            FilledTonalButton(
                                onClick = { showAddTracksSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("playlist_add_songs_btn"),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(text = title, style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$subtitle • ${tracks.size} songs • ${formatDuration(tracks.sumOf { it.durationMs })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                onClick = onPlayAll,
                                enabled = tracks.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All")
                            }
                            FilledTonalButton(
                                onClick = onShuffleAll,
                                enabled = tracks.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (tracks.isEmpty()) {
            item(key = "playlist_detail_empty") {
                EmptyStateView(
                    icon = Icons.Filled.QueueMusic,
                    title = "No songs in this playlist",
                    subtitle = if (isCustomPlaylist) {
                        "Tap Add Songs above or use the 3-dot menu on any track."
                    } else {
                        "Start playing tracks across Boombox and they'll appear here automatically."
                    },
                    actionLabel = if (isCustomPlaylist && onAddTrackToThisPlaylist != null) "Add Songs" else null,
                    onActionClick = if (isCustomPlaylist && onAddTrackToThisPlaylist != null) {
                        { showAddTracksSheet = true }
                    } else null,
                    testTagPrefix = "empty_playlist_detail",
                )
            }
        } else {
            itemsIndexed(tracks, key = { _, item -> item.id }) { index, track ->
                val subtitle = when {
                    sortOption == SongSortOption.FILE_NAME_ASC || sortOption == SongSortOption.FILE_NAME_DESC -> track.fileName
                    !isCustomPlaylist && track.playCount > 0 -> "${track.artist} • ${track.playCount} plays"
                    else -> null
                }
                TrackRowItem(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                    onClick = { onPlayTrack(index) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onMoreClick = { onTrackMore(track) },
                    subtitleOverride = subtitle,
                    showDivider = showDividers && index < tracks.lastIndex,
                )
            }
        }
    }
}
