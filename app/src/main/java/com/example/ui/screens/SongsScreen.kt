package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.SongSortOption
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SortByFilterButton
import com.example.ui.components.TrackRowItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsTabScreen(
    songs: List<MusicTrack>,
    playbackState: PlaybackState,
    sortOption: SongSortOption,
    showDividers: Boolean = false,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onChangeSort: (SongSortOption) -> Unit,
    onPlaySongAtIndex: (Int) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (MusicTrack) -> Unit,
    onTrackMore: (MusicTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("songs_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "songs_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All Songs",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "${songs.size} tracks available",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SortByFilterButton(
                            options = SongSortOption.entries,
                            selectedOption = sortOption,
                            labelProvider = { it.label },
                            shortLabelProvider = { it.shortLabel },
                            onSelect = onChangeSort,
                            testTag = "songs_sort_btn",
                        )
                    }

                    if (songs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                onClick = onPlayAll,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("songs_play_all_btn"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All")
                            }
                            FilledTonalButton(
                                onClick = onShuffleAll,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("songs_shuffle_btn"),
                            ) {
                                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            if (songs.isEmpty()) {
                item(key = "songs_empty") {
                    EmptyStateView(
                        icon = Icons.Filled.MusicOff,
                        title = "No songs found",
                        subtitle = "Pull down to rescan media or add a music folder from the Folders tab.",
                        actionLabel = "Scan Media",
                        onActionClick = onRefresh,
                        testTagPrefix = "empty_songs",
                    )
                }
            } else {
                itemsIndexed(songs, key = { _, item -> item.id }) { index, track ->
                    val subtitle = if (sortOption == SongSortOption.FILE_NAME_ASC || sortOption == SongSortOption.FILE_NAME_DESC) {
                        track.fileName
                    } else null
                    TrackRowItem(
                        track = track,
                        isCurrentTrack = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                        onClick = { onPlaySongAtIndex(index) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onMoreClick = { onTrackMore(track) },
                        subtitleOverride = subtitle,
                        showDivider = showDividers && index < songs.lastIndex,
                    )
                }
            }
        }
    }
}
