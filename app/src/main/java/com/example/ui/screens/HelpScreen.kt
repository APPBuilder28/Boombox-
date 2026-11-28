package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private data class HelpGuideItem(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

private val HelpItems = listOf(
    HelpGuideItem(
        icon = Icons.Filled.Swipe,
        title = "Swipe to Skip Tracks",
        description = "Swipe left or right directly on the Mini-Player bar or the large Now Playing album artwork to jump to the next or previous track.",
    ),
    HelpGuideItem(
        icon = Icons.Filled.Folder,
        title = "Folder Browsing & Device Storage",
        description = "Browse music organized exactly by folder. Tap Add in the Folders tab to link any folder on your device securely, or hide folders in Settings.",
    ),
    HelpGuideItem(
        icon = Icons.Filled.Refresh,
        title = "Pull-to-Refresh Media Scan",
        description = "Pull down on the Folders or Songs list—or tap Scan Media in the navigation drawer—to refresh track counts and metadata.",
    ),
    HelpGuideItem(
        icon = Icons.Filled.QueueMusic,
        title = "Smart & Custom Playlists",
        description = "Most Played and Recently Added update automatically as you listen. Create, rename, and curate custom playlists from the Playlists tab or any track's 3-dot menu.",
    ),
    HelpGuideItem(
        icon = Icons.Filled.Equalizer,
        title = "5-Band Audio Equalizer & Speed",
        description = "Fine-tune bass, vocals, and treble from the Equalizer screen, and adjust playback speed between 0.5x and 2.0x inside Now Playing.",
    ),
    HelpGuideItem(
        icon = Icons.Filled.Palette,
        title = "Light, Dark & Custom Accents",
        description = "Use the top bar icon to instantly flip between Light and Dark modes, or visit Settings to customize your accent color palette.",
    ),
)

@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("help_screen"),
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
                        .testTag("help_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Help & Tips",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(HelpItems) { item ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
