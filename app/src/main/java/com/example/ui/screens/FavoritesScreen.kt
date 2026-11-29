package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MusicTrack
import com.example.data.PlaybackState
import com.example.data.SongSortOption
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SortByFilterButton
import com.example.ui.components.TrackRowItem

@Composable
fun FavoritesTabScreen(
    favorites: List<MusicTrack>,
    sortOption: SongSortOption,
    onChangeSort: (SongSortOption) -> Unit,
    playbackState: PlaybackState,
    showDividers: Boolean = false,
    onPlayIndex: (Int) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (MusicTrack) -> Unit,
    onTrackMore: (MusicTrack) -> Unit,
    onBrowseSongs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "favorites_header") {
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
                            text = "Favorites",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "${favorites.size} liked ${if (favorites.size == 1) "song" else "songs"}",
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
                        testTag = "favorites_sort_btn",
                    )
                }

                if (favorites.isNotEmpty()) {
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
                                .testTag("favorites_play_all_btn"),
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
                                .testTag("favorites_shuffle_btn"),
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

        if (favorites.isEmpty()) {
            item(key = "favorites_empty") {
                EmptyStateView(
                    icon = Icons.Filled.Favorite,
                    title = stringResource(R.string.empty_favorites_title),
                    subtitle = stringResource(R.string.empty_favorites_subtitle),
                    actionLabel = stringResource(R.string.action_browse_songs),
                    onActionClick = onBrowseSongs,
                    testTagPrefix = "empty_favorites",
                )
            }
        } else {
            itemsIndexed(favorites, key = { _, item -> item.id }) { index, track ->
                val subtitle = if (sortOption == SongSortOption.FILE_NAME_ASC || sortOption == SongSortOption.FILE_NAME_DESC) {
                    track.fileName
                } else null
                TrackRowItem(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying && playbackState.currentTrack?.id == track.id,
                    onClick = { onPlayIndex(index) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onMoreClick = { onTrackMore(track) },
                    subtitleOverride = subtitle,
                    showDivider = showDividers && index < favorites.lastIndex,
                )
            }
        }
    }
}
