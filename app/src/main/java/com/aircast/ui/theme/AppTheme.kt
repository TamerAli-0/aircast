package com.aircast.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import dev.chrisbanes.haze.HazeState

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
