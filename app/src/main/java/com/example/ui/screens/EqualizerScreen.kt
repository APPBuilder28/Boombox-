package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState

@Composable
fun EqualizerScreen(
    eqState: EqualizerState,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("equalizer_screen"),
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
                        .testTag("equalizer_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = eqState.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .testTag("equalizer_master_switch"),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Frequency Response Curve Visualizer
                val primaryColor = MaterialTheme.colorScheme.primary
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        val midY = size.height / 2f
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 2f,
                        )
                        val levels = eqState.bandLevelsDb
                        if (levels.size >= 2) {
                            val stepX = size.width / (levels.size - 1)
                            val pts = levels.mapIndexed { idx, db ->
                                val norm = if (eqState.isEnabled) (db / 10f).coerceIn(-1f, 1f) else 0f
                                Offset(
                                    x = idx * stepX,
                                    y = midY - (norm * (size.height * 0.42f)),
                                )
                            }
                            val strokePath = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 0 until pts.lastIndex) {
                                    val cX = (pts[i].x + pts[i + 1].x) / 2f
                                    cubicTo(cX, pts[i].y, cX, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(strokePath)
                                lineTo(pts.last().x, size.height)
                                lineTo(pts.first().x, size.height)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = if (eqState.isEnabled) 0.28f else 0.08f),
                                        primaryColor.copy(alpha = 0.0f),
                                    ),
                                ),
                            )
                            drawPath(
                                path = strokePath,
                                color = if (eqState.isEnabled) primaryColor else gridColor,
                                style = Stroke(width = 6f, cap = StrokeCap.Round),
                            )
                            pts.forEach { pt ->
                                drawCircle(
                                    color = if (eqState.isEnabled) primaryColor else gridColor,
                                    radius = 9f,
                                    center = pt,
                                )
                            }
                        }
                    }
                }

                // Preset Chips
                Column {
                    Text(
                        text = "Sound Presets",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        items(EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }) { preset ->
                            FilterChip(
                                selected = eqState.preset == preset,
                                onClick = { onSelectPreset(preset) },
                                enabled = eqState.isEnabled,
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("eq_preset_${preset.key}"),
                            )
                        }
                    }
                }

                // 5-Band Sliders Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "5-Band Frequency Controls",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        eqState.bandLevelsDb.forEachIndexed { index, db ->
                            val freqLabel = eqState.bandFrequenciesLabel.getOrElse(index) { "Band ${index + 1}" }
                            val sign = if (db > 0.05f) "+" else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = freqLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(56.dp),
                                )
                                Slider(
                                    value = db,
                                    onValueChange = { onUpdateBand(index, it) },
                                    valueRange = -10f..10f,
                                    enabled = eqState.isEnabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("eq_band_slider_$index"),
                                )
                                Text(
                                    text = "$sign%.1f dB".format(db),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (eqState.isEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.width(58.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
