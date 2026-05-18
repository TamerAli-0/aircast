package com.aircast.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun AirCastTheme(
    variant: ThemeVariant = ThemeVariant.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        ThemeVariant.SYSTEM_DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(LocalContext.current)
            } else {
                ElectricCyanColors // Fallback on older devices
            }
        }
        ThemeVariant.ELECTRIC_CYAN -> ElectricCyanColors
        ThemeVariant.VIOLET_PULSE -> VioletPulseColors
        ThemeVariant.AMBER_FIRE -> AmberFireColors
        ThemeVariant.NEON_MINT -> NeonMintColors
        ThemeVariant.PURE_BLACK -> PureBlackColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AirCastTypography,
        content = content
    )
}
