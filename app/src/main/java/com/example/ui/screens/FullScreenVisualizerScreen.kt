package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.PlaybackState
import com.example.data.VisualizerFrame
import com.example.data.VisualizerPreset
import com.example.data.formatDuration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class VisualizerPalette(
    val deepCloud: Color,
    val midCloud: Color,
    val brightGlow: Color,
    val hotCore: Color,
    val secondaryAccent: Color,
)

private fun paletteForPreset(preset: VisualizerPreset): VisualizerPalette = when (preset) {
    VisualizerPreset.AMBIENCE_X -> VisualizerPalette(
        deepCloud = Color(0xFF001489),
        midCloud = Color(0xFF005EFF),
        brightGlow = Color(0xFF42D9FF),
        hotCore = Color(0xFFEBFBFF),
        secondaryAccent = Color(0xFF0099FF),
    )
    VisualizerPreset.PLASMA_ALCHEMY -> VisualizerPalette(
        deepCloud = Color(0xFF2E007A),
        midCloud = Color(0xFF8B1FFF),
        brightGlow = Color(0xFF45E8FF),
        hotCore = Color(0xFFFFF0FF),
        secondaryAccent = Color(0xFFFF3FA4),
    )
    VisualizerPreset.SOLAR_FLARE -> VisualizerPalette(
        deepCloud = Color(0xFF6B0A00),
        midCloud = Color(0xFFE84A00),
        brightGlow = Color(0xFFFFB733),
        hotCore = Color(0xFFFFFAE0),
        secondaryAccent = Color(0xFFFF6D00),
    )
    VisualizerPreset.EMERALD_PULSE -> VisualizerPalette(
        deepCloud = Color(0xFF003B2A),
        midCloud = Color(0xFF00A878),
        brightGlow = Color(0xFF4CFFD0),
        hotCore = Color(0xFFE6FFF8),
        secondaryAccent = Color(0xFF00E5FF),
    )
}

@Composable
fun FullScreenVisualizerScreen(
    playbackState: PlaybackState,
    visualizerFrame: VisualizerFrame,
    onExitFullScreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onExitFullScreen)

    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    var preset by remember { mutableStateOf(VisualizerPreset.AMBIENCE_X) }
    var showHud by remember { mutableStateOf(true) }
    var phaseTime by remember { mutableFloatStateOf(0f) }
    var swipeDragX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.06f)
                    val speedBoost = if (playbackState.isPlaying) {
                        1.0f + visualizerFrame.beatEnergy * 1.4f
                    } else {
                        0.22f
                    }
                    phaseTime += dt * speedBoost
                }
                lastNanos = frameNanos
            }
        }
    }

    val palette = remember(preset) { paletteForPreset(preset) }
    val track = playbackState.currentTrack
    val titleText = when {
        playbackState.isLiveStream && playbackState.activeDabStation != null -> playbackState.activeDabStation.name
        track != null -> track.title
        else -> "Boombox Visualizer"
    }
    val artistText = when {
        playbackState.isLiveStream && playbackState.activeDabStation != null ->
            "DAB+ LIVE • ${playbackState.activeDabStation.ensemble}"
        track != null -> track.artist
        else -> "Play any track or DAB station"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            swipeDragX < -100f -> onSkipNext()
                            swipeDragX > 100f -> onSkipPrevious()
                        }
                        swipeDragX = 0f
                    },
                    onDragCancel = { swipeDragX = 0f },
                    onHorizontalDrag = { _, dragAmount -> swipeDragX += dragAmount },
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { showHud = !showHud }
            .testTag("fullscreen_visualizer_screen"),
    ) {
        // Real-time Beat-Synced Plasma & Oscilloscope Lightning Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color.Black)
            drawWmpAmbienceEffects(
                preset = preset,
                palette = palette,
                frame = visualizerFrame,
                phase = phaseTime,
                isPlaying = playbackState.isPlaying,
            )
        }

        // Classic WMP Top-Left Artist / Title Display (always subtle & readable)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            AnimatedVisibility(visible = showHud, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    Surface(
                        onClick = { preset = preset.previous() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("visualizer_prev_preset_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous effect",
                            tint = Color.White,
                            modifier = Modifier.padding(5.dp),
                        )
                    }
                    Surface(
                        onClick = { preset = preset.next() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("visualizer_next_preset_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next effect",
                            tint = Color.White,
                            modifier = Modifier.padding(5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(0.75.dp, palette.brightGlow.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (playbackState.isLiveStream) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radio,
                        contentDescription = null,
                        tint = palette.brightGlow,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = artistText,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = artistText,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = titleText,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Top-Right Exit Full-Screen Button
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(14.dp),
        ) {
            Surface(
                onClick = onExitFullScreen,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.52f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("visualizer_exit_fullscreen_btn"),
            ) {
                Icon(
                    imageVector = Icons.Filled.FullscreenExit,
                    contentDescription = "Exit full screen visualizer",
                    tint = Color.White,
                    modifier = Modifier.padding(11.dp),
                )
            }
        }

        // Bottom Translucent Transport Controls
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, palette.brightGlow.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (playbackState.isLiveStream) {
                                "LIVE DAB+ • ${formatDuration(playbackState.positionMs)}"
                            } else {
                                "${formatDuration(playbackState.positionMs)} / ${formatDuration(playbackState.durationMs)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.brightGlow,
                        )
                        Text(
                            text = "Tap screen to hide controls • Swipe to skip",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("visualizer_prev_track_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = palette.midCloud,
                            contentColor = Color.White,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("visualizer_play_pause_btn"),
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("visualizer_next_track_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawWmpAmbienceEffects(
    preset: VisualizerPreset,
    palette: VisualizerPalette,
    frame: VisualizerFrame,
    phase: Float,
    isPlaying: Boolean,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.5f
    val minDim = min(w, h)
    val beat = if (isPlaying) frame.beatEnergy.coerceIn(0f, 1f) else 0.14f
    val bass = if (isPlaying) frame.bassEnergy.coerceIn(0f, 1f) else 0.12f
    val mid = if (isPlaying) frame.midEnergy.coerceIn(0f, 1f) else 0.10f
    val high = if (isPlaying) frame.highEnergy.coerceIn(0f, 1f) else 0.08f
    val wave = frame.waveform

    // 1. Volumetric Swirling Plasma Nebula Clouds (like WMP Ambience smoke plumes)
    val cloudCount = 7
    for (i in 0 until cloudCount) {
        val angle = (i * (2.0 * PI / cloudCount)) + phase * (0.28 + (i % 3) * 0.11)
        val driftRadius = minDim * (0.14f + 0.16f * sin(phase * 0.7f + i * 1.3f)) * (0.85f + bass * 0.65f)
        val cloudCenter = Offset(
            x = cx + cos(angle).toFloat() * driftRadius * (w / minDim * 0.85f),
            y = cy + sin(angle).toFloat() * driftRadius * (h / minDim * 0.72f),
        )
        val cloudRadius = minDim * (0.42f + (i % 3) * 0.14f + beat * 0.24f)
        val primaryTint = if (i % 2 == 0) palette.midCloud else palette.deepCloud
        val innerTint = if (i % 3 == 0) palette.brightGlow else palette.secondaryAccent
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to innerTint.copy(alpha = (0.30f + beat * 0.28f).coerceIn(0f, 0.75f)),
                    0.42f to primaryTint.copy(alpha = (0.34f + bass * 0.25f).coerceIn(0f, 0.72f)),
                    1.0f to Color.Transparent,
                ),
                center = cloudCenter,
                radius = cloudRadius,
            ),
            radius = cloudRadius,
            center = cloudCenter,
            blendMode = BlendMode.Screen,
        )
    }

    // 2. Central Beat-Synced Plasma Core Glow
    val coreRadius = minDim * (0.32f + bass * 0.30f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to palette.hotCore.copy(alpha = (0.65f + beat * 0.35f).coerceIn(0f, 1f)),
                0.22f to palette.brightGlow.copy(alpha = (0.52f + beat * 0.32f).coerceIn(0f, 0.9f)),
                0.55f to palette.midCloud.copy(alpha = (0.28f + bass * 0.22f).coerceIn(0f, 0.6f)),
                1.0f to Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = coreRadius,
        ),
        radius = coreRadius,
        center = Offset(cx, cy),
        blendMode = BlendMode.Screen,
    )

    // 3. Optional Shockwave Rings for Alchemy / Solar Flare / Emerald presets
    if (preset != VisualizerPreset.AMBIENCE_X) {
        for (ring in 0..2) {
            val ringProgress = ((phase * 0.45f + ring * 0.33f) % 1f)
            val ringRadius = minDim * (0.12f + ringProgress * (0.58f + bass * 0.25f))
            val alpha = ((1f - ringProgress) * (0.35f + beat * 0.45f)).coerceIn(0f, 0.8f)
            drawCircle(
                color = if (ring % 2 == 0) palette.brightGlow.copy(alpha = alpha) else palette.secondaryAccent.copy(alpha = alpha),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = (3.dp.toPx() + beat * 5.dp.toPx()) * (1f - ringProgress * 0.5f)),
                blendMode = BlendMode.Screen,
            )
        }
    }

    // 4. Electric Oscilloscope Lightning Beams ("X Marks the Spot" Horizontal + Vertical + Cross Arcs!)
    val ampHorizontal = h * (0.12f + beat * 0.16f)
    val ampVertical = w * (0.13f + bass * 0.17f)

    // Main Horizontal Lightning Waveform
    val horizontalPath = buildElectricWavePath(
        count = 64,
        wave = wave,
        phase = phase * 3.2f,
        isPlaying = isPlaying,
        turbulence = 0.28f + high * 0.72f,
    ) { i, u, sample ->
        val envelope = sin(u * PI).toFloat()
        val x = u * w
        val y = cy + sample * ampHorizontal * (0.35f + 0.65f * envelope)
        Offset(x, y)
    }

    // Main Vertical Lightning Waveform (forming the glowing X/Cross center!)
    val verticalPath = buildElectricWavePath(
        count = 64,
        wave = wave,
        phase = -phase * 2.7f + 1.4f,
        isPlaying = isPlaying,
        turbulence = 0.32f + mid * 0.68f,
    ) { i, u, sample ->
        val envelope = sin(u * PI).toFloat()
        val y = u * h
        val x = cx + sample * ampVertical * (0.35f + 0.65f * envelope)
        Offset(x, y)
    }

    // Secondary Diagonal Electric Filaments crossing the hot center
    val diagTilt = if (preset == VisualizerPreset.AMBIENCE_X) 0.42f else 0.78f
    val diagPath1 = buildElectricWavePath(
        count = 48,
        wave = wave,
        phase = phase * 4.4f + 2.2f,
        isPlaying = isPlaying,
        turbulence = 0.35f + beat * 0.65f,
    ) { _, u, sample ->
        val centered = (u - 0.5f) * 2f
        val env = sin(u * PI).toFloat()
        val baseX = cx + centered * (w * 0.46f)
        val baseY = cy + centered * (h * 0.42f * diagTilt)
        val jitter = sample * minDim * (0.07f + beat * 0.11f) * env
        Offset(baseX - jitter * 0.55f, baseY + jitter)
    }

    val diagPath2 = buildElectricWavePath(
        count = 48,
        wave = wave,
        phase = -phase * 3.9f + 0.8f,
        isPlaying = isPlaying,
        turbulence = 0.35f + high * 0.65f,
    ) { _, u, sample ->
        val centered = (u - 0.5f) * 2f
        val env = sin(u * PI).toFloat()
        val baseX = cx + centered * (w * 0.46f)
        val baseY = cy - centered * (h * 0.42f * diagTilt)
        val jitter = sample * minDim * (0.07f + bass * 0.11f) * env
        Offset(baseX + jitter * 0.55f, baseY + jitter)
    }

    // Draw multi-pass plasma glow for each lightning beam
    drawGlowingBolt(diagPath1, palette, beat, thicknessScale = 0.72f)
    drawGlowingBolt(diagPath2, palette, beat, thicknessScale = 0.72f)
    drawGlowingBolt(horizontalPath, palette, beat, thicknessScale = 1.0f)
    drawGlowingBolt(verticalPath, palette, beat, thicknessScale = 1.0f)

    // 5. Beat-Synced Radiant Spark Particles Bursting from Center
    val sparkCount = 26
    for (s in 0 until sparkCount) {
        val sparkAngle = (s * 2.39996f) + phase * 0.35f
        val cycle = ((phase * (0.35f + (s % 4) * 0.12f) + s * 0.19f) % 1f)
        val dist = minDim * (0.05f + cycle * (0.48f + beat * 0.25f))
        val pos = Offset(
            x = cx + cos(sparkAngle) * dist,
            y = cy + sin(sparkAngle) * dist,
        )
        val sparkAlpha = ((1f - cycle) * (0.35f + beat * 0.65f)).coerceIn(0f, 1f)
        val sparkRadius = (1.8f + (s % 3) * 1.1f + beat * 3.2f).dp.toPx() * (1f - cycle * 0.4f)
        drawCircle(
            color = if (s % 3 == 0) palette.hotCore.copy(alpha = sparkAlpha) else palette.brightGlow.copy(alpha = sparkAlpha),
            radius = sparkRadius,
            center = pos,
            blendMode = BlendMode.Screen,
        )
    }
}

private fun buildElectricWavePath(
    count: Int,
    wave: List<Float>,
    phase: Float,
    isPlaying: Boolean,
    turbulence: Float,
    pointAt: (index: Int, fraction: Float, sample: Float) -> Offset,
): Path {
    val path = Path()
    val safeSize = wave.size.coerceAtLeast(1)
    for (i in 0 until count) {
        val u = i.toFloat() / (count - 1).coerceAtLeast(1).toFloat()
        val rawSample = if (isPlaying && wave.isNotEmpty()) {
            wave[(i * safeSize / count).coerceIn(0, safeSize - 1)]
        } else {
            sin(u * 10f + phase) * 0.16f
        }
        val crackle = sin(u * 38f + phase * 2.1f) * 0.24f * turbulence +
            cos(u * 61f - phase * 1.7f) * 0.16f * turbulence
        val combined = (rawSample * 0.95f + crackle * if (isPlaying) 1f else 0.25f).coerceIn(-1.4f, 1.4f)
        val pt = pointAt(i, u, combined)
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    return path
}

private fun DrawScope.drawGlowingBolt(
    path: Path,
    palette: VisualizerPalette,
    beat: Float,
    thicknessScale: Float,
) {
    val boost = (1f + beat * 0.9f) * thicknessScale
    // Pass 1: Wide outer electric blue haze
    drawPath(
        path = path,
        color = palette.midCloud.copy(alpha = (0.32f + beat * 0.28f).coerceIn(0f, 0.7f)),
        style = Stroke(width = 16.dp.toPx() * boost, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Screen,
    )
    // Pass 2: Bright cyan plasma aura
    drawPath(
        path = path,
        color = palette.brightGlow.copy(alpha = (0.55f + beat * 0.35f).coerceIn(0f, 0.95f)),
        style = Stroke(width = 5.5.dp.toPx() * boost, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Screen,
    )
    // Pass 3: White-hot electric core
    drawPath(
        path = path,
        color = palette.hotCore.copy(alpha = (0.78f + beat * 0.22f).coerceIn(0f, 1f)),
        style = Stroke(width = 1.9.dp.toPx() * boost, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Screen,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
