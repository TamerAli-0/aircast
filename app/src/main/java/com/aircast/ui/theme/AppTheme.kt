package com.aircast.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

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
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AirCastTypography,
        content = content
    )
}
