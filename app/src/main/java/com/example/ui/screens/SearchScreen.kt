package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MusicFolder
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.SearchFilter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TrackRowItem
import com.example.viewmodel.SearchResults

@Composable
fun SearchScreen(
    query: String,
    filter: SearchFilter,
    results: SearchResults,
    playbackState: PlaybackState,
    showDividers: Boolean = false,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onClose: () -> Unit,
    onPlayTrack: (List<MusicTrack>, Int) -> Unit,
    onToggleFavorite: (MusicTrack) -> Unit,
    onTrackMore: (MusicTrack) -> Unit,
    onOpenFolder: (MusicFolder) -> Unit,
    onPlayArtist: (String) -> Unit,
    onPlayAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("search_screen"),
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("search_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search",
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("search_clear_btn"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_input_field"),
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { onFilterChange(item) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("search_filter_${item.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (query.isBlank()) {
                EmptyStateView(
                    icon = Icons.Filled.Search,
                    title = "Search your library",
                    subtitle = "Instantly filter songs, artists, albums, and device folders as you type.",
                    testTagPrefix = "search_idle",
                )
            } else if (results.isEmpty) {
                EmptyStateView(
                    icon = Icons.Filled.Search,
                    title = "No matches for \"$query\"",
                    subtitle = "Try another song title, artist name, album, or folder.",
                    testTagPrefix = "search_no_results",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (results.tracks.isNotEmpty()) {
                        item(key = "sec_songs") {
                            SearchSectionTitle("Songs (${results.tracks.size})")
                        }
                        itemsIndexed(results.tracks, key = { _, t -> "sr_${t.id}" }) { index, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentTrack = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                                onClick = { onPlayTrack(results.tracks, index) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onMoreClick = { onTrackMore(track) },
                                showDivider = showDividers && index < results.tracks.lastIndex,
                            )
                        }
                    }

                    if (results.folders.isNotEmpty()) {
                        item(key = "sec_folders") {
                            SearchSectionTitle("Folders (${results.folders.size})")
                        }
                        items(results.folders, key = { "sf_${it.folderPath}" }) { folder ->
                            SearchSimpleCard(
                                icon = Icons.Filled.Folder,
                                title = folder.folderName,
                                subtitle = "${folder.folderPath} • ${folder.trackCount} tracks",
                                onClick = { onOpenFolder(folder) },
                            )
                        }
                    }

                    if (results.artists.isNotEmpty()) {
                        item(key = "sec_artists") {
                            SearchSectionTitle("Artists (${results.artists.size})")
                        }
                        items(results.artists, key = { "sa_${it.first}" }) { (artist, count) ->
                            SearchSimpleCard(
                                icon = Icons.Filled.Person,
                                title = artist,
                                subtitle = "$count ${if (count == 1) "song" else "songs"} • Tap to play",
                                onClick = { onPlayArtist(artist) },
                            )
                        }
                    }

                    if (results.albums.isNotEmpty()) {
                        item(key = "sec_albums") {
                            SearchSectionTitle("Albums (${results.albums.size})")
                        }
                        items(results.albums, key = { "sal_${it.first}" }) { (album, count) ->
                            SearchSimpleCard(
                                icon = Icons.Filled.Album,
                                title = album,
                                subtitle = "$count ${if (count == 1) "song" else "songs"} • Tap to play",
                                onClick = { onPlayAlbum(album) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
    )
}

@Composable
private fun SearchSimpleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
