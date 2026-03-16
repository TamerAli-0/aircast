package com.aircast.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import dev.chrisbanes.haze.HazeState

enum class ThemeVariant {
    ELECTRIC_CYAN,
    VIOLET_PULSE,
    AMBER_FIRE,
    NEON_MINT
}

private val ElectricCyanColors = darkColorScheme(
    background = Color(0xFF0A0A0F),
    surface = Color(0xFF14141F),
    primary = Color(0xFF00E5FF),
    secondary = Color(0xFF00B8D4),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    onPrimary = Color(0xFF003344),
    tertiary = Color(0xFF7C4DFF),
    surfaceVariant = Color(0xFF1E1E2E),
    onSurfaceVariant = Color(0xFFB0B0C0)
)

private val VioletPulseColors = darkColorScheme(
    background = Color(0xFF0D0B1A),
    surface = Color(0xFF1A1530),
    primary = Color(0xFF7C4DFF),
    secondary = Color(0xFF5E35B1),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    onPrimary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF00E5FF),
    surfaceVariant = Color(0xFF221D38),
    onSurfaceVariant = Color(0xFFB0A8C8)
)

private val AmberFireColors = darkColorScheme(
    background = Color(0xFF000000),
    surface = Color(0xFF141210),
    primary = Color(0xFFFFB020),
    secondary = Color(0xFFFF6D00),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    onPrimary = Color(0xFF1A0A00),
    tertiary = Color(0xFFFF4444),
    surfaceVariant = Color(0xFF1E1810),
    onSurfaceVariant = Color(0xFFC0B090)
)

private val NeonMintColors = darkColorScheme(
    background = Color(0xFF101015),
    surface = Color(0xFF181820),
    primary = Color(0xFF00F5A0),
    secondary = Color(0xFF00C880),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    onPrimary = Color(0xFF001A0D),
    tertiary = Color(0xFF64FFDA),
    surfaceVariant = Color(0xFF1A201E),
    onSurfaceVariant = Color(0xFFA0C0B0)
)

val LocalHazeState = compositionLocalOf<HazeState> {
    error("No HazeState provided — wrap with AirCastTheme")
}

@Composable
fun AirCastTheme(
    variant: ThemeVariant = ThemeVariant.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        ThemeVariant.ELECTRIC_CYAN -> ElectricCyanColors
        ThemeVariant.VIOLET_PULSE -> VioletPulseColors
        ThemeVariant.AMBER_FIRE -> AmberFireColors
        ThemeVariant.NEON_MINT -> NeonMintColors
    }
    val hazeState = remember { HazeState() }
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AirCastTypography,
            content = content
        )
    }
}
