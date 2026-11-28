package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Studio Alabaster Light Surfaces
val LightBackground = Color(0xFFF7F6F2)
val LightSurface = Color(0xFFF7F6F2)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF2F0EA)
val LightSurfaceContainer = Color(0xFFECE9E1)
val LightSurfaceContainerHigh = Color(0xFFE5E1D8)
val LightSurfaceContainerHighest = Color(0xFFDDD8CE)
val LightOnSurface = Color(0xFF151820)
val LightOnSurfaceVariant = Color(0xFF5A6070)
val LightOutline = Color(0xFF8B909E)
val LightOutlineVariant = Color(0xFFDAD7CE)

// Studio Obsidian Dark Surfaces
val DarkBackground = Color(0xFF0D0F14)
val DarkSurface = Color(0xFF0D0F14)
val DarkSurfaceContainerLowest = Color(0xFF090B0F)
val DarkSurfaceContainerLow = Color(0xFF141720)
val DarkSurfaceContainer = Color(0xFF1A1E29)
val DarkSurfaceContainerHigh = Color(0xFF222736)
val DarkSurfaceContainerHighest = Color(0xFF2B3143)
val DarkOnSurface = Color(0xFFF3F4F7)
val DarkOnSurfaceVariant = Color(0xFFA2A8B8)
val DarkOutline = Color(0xFF6B7285)
val DarkOutlineVariant = Color(0xFF2A3040)

enum class AccentPalette(
    val key: String,
    val displayName: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
) {
    CORAL(
        key = "coral",
        displayName = "Coral Pulse",
        lightPrimary = Color(0xFFE04F33),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFDDD4),
        lightOnPrimaryContainer = Color(0xFF430F04),
        lightSecondary = Color(0xFF6E5A52),
        lightSecondaryContainer = Color(0xFFF8DFD6),
        lightOnSecondaryContainer = Color(0xFF271812),
        darkPrimary = Color(0xFFFF7A5C),
        darkOnPrimary = Color(0xFF2B0A02),
        darkPrimaryContainer = Color(0xFF561B0D),
        darkOnPrimaryContainer = Color(0xFFFFDBD2),
        darkSecondary = Color(0xFFDDC1B7),
        darkSecondaryContainer = Color(0xFF47352E),
        darkOnSecondaryContainer = Color(0xFFFADFD6),
    ),
    COBALT(
        key = "cobalt",
        displayName = "Electric Cobalt",
        lightPrimary = Color(0xFF285CE0),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD9E3FF),
        lightOnPrimaryContainer = Color(0xFF001947),
        lightSecondary = Color(0xFF545E74),
        lightSecondaryContainer = Color(0xFFD9E2FA),
        lightOnSecondaryContainer = Color(0xFF111B2E),
        darkPrimary = Color(0xFF7BA4FF),
        darkOnPrimary = Color(0xFF002568),
        darkPrimaryContainer = Color(0xFF15388A),
        darkOnPrimaryContainer = Color(0xFFDCE5FF),
        darkSecondary = Color(0xFFBCC6E0),
        darkSecondaryContainer = Color(0xFF343E54),
        darkOnSecondaryContainer = Color(0xFFD9E2FA),
    ),
    EMERALD(
        key = "emerald",
        displayName = "Emerald Synth",
        lightPrimary = Color(0xFF0E8467),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFC5F4E4),
        lightOnPrimaryContainer = Color(0xFF002117),
        lightSecondary = Color(0xFF4B635B),
        lightSecondaryContainer = Color(0xFFCDE8DD),
        lightOnSecondaryContainer = Color(0xFF082019),
        darkPrimary = Color(0xFF45D4AE),
        darkOnPrimary = Color(0xFF003224),
        darkPrimaryContainer = Color(0xFF074E3B),
        darkOnPrimaryContainer = Color(0xFFC7F6E6),
        darkSecondary = Color(0xFFB1CCC2),
        darkSecondaryContainer = Color(0xFF2D453D),
        darkOnSecondaryContainer = Color(0xFFCDE8DD),
    ),
    AMBER(
        key = "amber",
        displayName = "Amber Vinyl",
        lightPrimary = Color(0xFFB86B00),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFE2BE),
        lightOnPrimaryContainer = Color(0xFF331B00),
        lightSecondary = Color(0xFF6B5C49),
        lightSecondaryContainer = Color(0xFFF5E0C7),
        lightOnSecondaryContainer = Color(0xFF241A0B),
        darkPrimary = Color(0xFFFFB44C),
        darkOnPrimary = Color(0xFF3B2000),
        darkPrimaryContainer = Color(0xFF5D3500),
        darkOnPrimaryContainer = Color(0xFFFFE2BE),
        darkSecondary = Color(0xFFD8C3AC),
        darkSecondaryContainer = Color(0xFF4A3D2E),
        darkOnSecondaryContainer = Color(0xFFF5E0C7),
    ),
    VIOLET(
        key = "violet",
        displayName = "Violet Wave",
        lightPrimary = Color(0xFF6C3ED4),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE7DDFF),
        lightOnPrimaryContainer = Color(0xFF22005D),
        lightSecondary = Color(0xFF5E5871),
        lightSecondaryContainer = Color(0xFFE4DDF9),
        lightOnSecondaryContainer = Color(0xFF1B162C),
        darkPrimary = Color(0xFFB592FF),
        darkOnPrimary = Color(0xFF2D0A75),
        darkPrimaryContainer = Color(0xFF47209E),
        darkOnPrimaryContainer = Color(0xFFE8DEFF),
        darkSecondary = Color(0xFFC8C0DC),
        darkSecondaryContainer = Color(0xFF3F3952),
        darkOnSecondaryContainer = Color(0xFFE4DDF9),
    ),
    ROSE(
        key = "rose",
        displayName = "Rose Tempo",
        lightPrimary = Color(0xFFC43767),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFD9E3),
        lightOnPrimaryContainer = Color(0xFF3E001A),
        lightSecondary = Color(0xFF70565E),
        lightSecondaryContainer = Color(0xFFFBDCE4),
        lightOnSecondaryContainer = Color(0xFF28161C),
        darkPrimary = Color(0xFFFF7AA4),
        darkOnPrimary = Color(0xFF47041F),
        darkPrimaryContainer = Color(0xFF6E1537),
        darkOnPrimaryContainer = Color(0xFFFFD9E3),
        darkSecondary = Color(0xFFDDBFC7),
        darkSecondaryContainer = Color(0xFF4F3840),
        darkOnSecondaryContainer = Color(0xFFFBDCE4),
    );

    fun toLightColorScheme(): ColorScheme = lightColorScheme(
        primary = lightPrimary,
        onPrimary = lightOnPrimary,
        primaryContainer = lightPrimaryContainer,
        onPrimaryContainer = lightOnPrimaryContainer,
        secondary = lightSecondary,
        onSecondary = Color.White,
        secondaryContainer = lightSecondaryContainer,
        onSecondaryContainer = lightOnSecondaryContainer,
        tertiary = lightPrimary,
        onTertiary = lightOnPrimary,
        background = LightBackground,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceContainer,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )

    fun toDarkColorScheme(): ColorScheme = darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = darkOnPrimaryContainer,
        secondary = darkSecondary,
        onSecondary = Color(0xFF1F1C24),
        secondaryContainer = darkSecondaryContainer,
        onSecondaryContainer = darkOnSecondaryContainer,
        tertiary = darkPrimary,
        onTertiary = darkOnPrimary,
        background = DarkBackground,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceContainer,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )

    companion object {
        fun fromKey(key: String?): AccentPalette =
            entries.firstOrNull { it.key == key } ?: CORAL
    }
}
