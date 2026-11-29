package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DabStation
import com.example.data.PlaybackState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TrackArtwork

private enum class DabCategoryFilter(val label: String) {
    ALL("All DAB+"),
    FAVORITES("Favorites"),
    CHILL("Chill & Jazz"),
    ELECTRONIC("Electronic"),
    ROCK("Rock & Indie"),
    NEWS("UK & News"),
}

@Composable
fun DabRadioTabScreen(
    stations: List<DabStation>,
    playbackState: PlaybackState,
    searchQuery: String,
    isScanning: Boolean,
    showDividers: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onScanLiveStations: () -> Unit,
    onTuneStation: (DabStation, List<DabStation>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddCustomStation: (String, String, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenVisualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf(DabCategoryFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredStations = remember(stations, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        stations.filter { st ->
            val matchesQuery = q.isEmpty() ||
                st.name.lowercase().contains(q) ||
                st.genre.lowercase().contains(q) ||
                st.ensemble.lowercase().contains(q) ||
                st.frequencyChannel.lowercase().contains(q)

            val g = (st.genre + " " + st.name + " " + st.ensemble).lowercase()
            val matchesCategory = when (selectedFilter) {
                DabCategoryFilter.ALL -> true
                DabCategoryFilter.FAVORITES -> st.isFavorite
                DabCategoryFilter.CHILL -> g.contains("chill") || g.contains("jazz") || g.contains("ambient") || g.contains("lounge") || g.contains("mellow")
                DabCategoryFilter.ELECTRONIC -> g.contains("electronic") || g.contains("synth") || g.contains("house") || g.contains("beat") || g.contains("space")
                DabCategoryFilter.ROCK -> g.contains("rock") || g.contains("indie") || g.contains("pop") || g.contains("eclectic")
                DabCategoryFilter.NEWS -> g.contains("bbc") || g.contains("news") || g.contains("uk") || g.contains("talk")
            }
            matchesQuery && matchesCategory
        }
    }

    if (showAddDialog) {
        AddCustomDabStationDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, url, genre ->
                onAddCustomStation(name, url, genre)
                showAddDialog = false
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dab_radio_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header + Active DAB+ Tuner Card
        item(key = "dab_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DAB+ Digital Radio",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "${stations.size} digital stations • Background play enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("dab_add_custom_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("URL")
                        }
                        Button(
                            onClick = onScanLiveStations,
                            enabled = !isScanning,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("dab_scan_mux_btn"),
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(Icons.Filled.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isScanning) "Scanning" else "Scan DAB")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live DAB Tuner Banner Card
                val activeDab = playbackState.activeDabStation
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (playbackState.isLiveStream && playbackState.isPlaying) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    ) {
                                        Text(
                                            text = when {
                                                playbackState.isLiveStream && playbackState.isBuffering -> "TUNING..."
                                                playbackState.isLiveStream && playbackState.isPlaying -> "ON AIR • DAB+"
                                                else -> "DAB+ TUNER"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (playbackState.isLiveStream && playbackState.isPlaying) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (activeDab != null) {
                                        Text(
                                            text = activeDab.frequencyChannel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SignalCellularAlt,
                                        contentDescription = "Signal strength",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    if (playbackState.isLiveStream) {
                                        IconButton(
                                            onClick = onOpenVisualizer,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("dab_tuner_visualizer_btn"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Fullscreen,
                                                contentDescription = "Full screen visualizer",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeDab?.name ?: "Select a DAB+ Station",
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (activeDab != null) {
                                            "${activeDab.ensemble} • ${activeDab.bitrateLabel}"
                                        } else {
                                            "Tap any station below to stream live in background"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (playbackState.isLiveStream) {
                                    IconButton(
                                        onClick = onSkipPrevious,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous station")
                                    }
                                    Surface(
                                        onClick = onTogglePlayPause,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .testTag("dab_tuner_play_pause_btn"),
                                    ) {
                                        if (playbackState.isBuffering) {
                                            Box(contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.5.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (playbackState.isPlaying) "Stop radio" else "Resume radio",
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onSkipNext,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(Icons.Filled.SkipNext, contentDescription = "Next station")
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Station Search Box
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search DAB stations, UK radio, genre...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dab_search_input"),
                )
            }
        }

        // Category Filter Chips
        item(key = "dab_filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(DabCategoryFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("dab_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (filteredStations.isEmpty()) {
            item(key = "dab_empty") {
                EmptyStateView(
                    icon = Icons.Filled.Radio,
                    title = "No matching DAB stations",
                    subtitle = "Tap Scan DAB above to search thousands of live digital radio streams worldwide.",
                    actionLabel = "Scan Live DAB+",
                    onActionClick = onScanLiveStations,
                    testTagPrefix = "empty_dab",
                )
            }
        } else {
            items(filteredStations, key = { it.id }) { station ->
                val isCurrent = playbackState.isLiveStream && playbackState.activeDabStation?.id == station.id
                val isPlaying = isCurrent && playbackState.isPlaying
                val isBuffering = isCurrent && playbackState.isBuffering

                DabStationRow(
                    station = station,
                    isCurrent = isCurrent,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    showDivider = showDividers,
                    onTune = { onTuneStation(station, filteredStations) },
                    onToggleFavorite = { onToggleFavorite(station.id) },
                )
            }
        }
    }
}

@Composable
private fun DabStationRow(
    station: DabStation,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    showDivider: Boolean,
    onTune: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("dab_station_${station.id}"),
            shape = RoundedCornerShape(18.dp),
            color = if (isCurrent) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (isCurrent) 1.25.dp else 0.75.dp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                },
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onTune)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    TrackArtwork(
                        artworkKey = station.artworkKey,
                        contentDescription = "${station.name} artwork",
                        size = 54.dp,
                        cornerRadius = 13.dp,
                        isPlaying = isPlaying,
                        showPlayingOverlay = isCurrent && !isBuffering,
                    )
                    if (isBuffering) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = station.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isCurrent) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = if (isBuffering) "SYNC" else "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${station.genre} • ${station.ensemble}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${station.frequencyChannel} • ${station.bitrateLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dab_fav_${station.id}"),
                ) {
                    Icon(
                        imageVector = if (station.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (station.isFavorite) "Unfavorite station" else "Favorite station",
                        tint = if (station.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 84.dp, end = 24.dp, top = 6.dp),
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun AddCustomDabStationDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, streamUrl: String, genre: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("https://") }
    var genre by remember { mutableStateOf("Digital Radio") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add DAB / Radio Stream") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Station Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    label = { Text("Stream URL (MP3 / AAC)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, streamUrl, genre) },
                enabled = name.isNotBlank() && streamUrl.startsWith("http"),
            ) {
                Text("Add & Tune")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
