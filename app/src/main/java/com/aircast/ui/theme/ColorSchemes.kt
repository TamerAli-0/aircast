package com.aircast.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

enum class ThemeVariant {
    SYSTEM_DYNAMIC,
    ELECTRIC_CYAN,
    VIOLET_PULSE,
    AMBER_FIRE,
    NEON_MINT,
    PURE_BLACK
}

internal val ElectricCyanColors = darkColorScheme(
    background = Color(0xFF0A0A0F),
    surface = Color(0xFF14141F),
    surfaceVariant = Color(0xFF1E1E2E),
    primary = Color(0xFF00E5FF),
    secondary = Color(0xFF00B8D4),
    tertiary = Color(0xFF80DEEA),
    onBackground = Color(0xFFE0E0E0),
    onSurface = Color(0xFFE0E0E0),
    onPrimary = Color(0xFF000000),
    outline = Color(0xFF2A2A3F),
    outlineVariant = Color(0xFF1A1A2F),
    error = Color(0xFFCF6679),
    onError = Color(0xFF000000),
    primaryContainer = Color(0xFF003844),
    onPrimaryContainer = Color(0xFF00E5FF),
    secondaryContainer = Color(0xFF001F24),
    onSecondaryContainer = Color(0xFF00B8D4),
    surfaceTint = Color(0xFF00E5FF),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE0E0E0),
    inverseOnSurface = Color(0xFF0A0A0F),
    inversePrimary = Color(0xFF006B7A),
    surfaceBright = Color(0xFF1E1E30),
    surfaceContainerLowest = Color(0xFF060608),
    surfaceContainerLow = Color(0xFF0F0F18),
    surfaceContainer = Color(0xFF14141F),
    surfaceContainerHigh = Color(0xFF1A1A28),
    surfaceContainerHighest = Color(0xFF212134)
)

internal val VioletPulseColors = darkColorScheme(
    background = Color(0xFF0D0B1A),
    surface = Color(0xFF1A1530),
    surfaceVariant = Color(0xFF231E3D),
    primary = Color(0xFF7C4DFF),
    secondary = Color(0xFF651FFF),
    tertiary = Color(0xFFB39DDB),
    onBackground = Color(0xFFE8E0FF),
    onSurface = Color(0xFFE8E0FF),
    onPrimary = Color(0xFFFFFFFF),
    outline = Color(0xFF3D3060),
    outlineVariant = Color(0xFF2A2240),
    error = Color(0xFFCF6679),
    onError = Color(0xFF000000),
    primaryContainer = Color(0xFF21005D),
    onPrimaryContainer = Color(0xFFB69EFF),
    secondaryContainer = Color(0xFF1A0050),
    onSecondaryContainer = Color(0xFF9E7FFF),
    surfaceTint = Color(0xFF7C4DFF),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE8E0FF),
    inverseOnSurface = Color(0xFF0D0B1A),
    inversePrimary = Color(0xFF5B2FDB),
    surfaceBright = Color(0xFF28203D),
    surfaceContainerLowest = Color(0xFF080610),
    surfaceContainerLow = Color(0xFF120F22),
    surfaceContainer = Color(0xFF1A1530),
    surfaceContainerHigh = Color(0xFF211B3A),
    surfaceContainerHighest = Color(0xFF2A2244)
)

internal val AmberFireColors = darkColorScheme(
    background = Color(0xFF0F0A00),
    surface = Color(0xFF1A1200),
    surfaceVariant = Color(0xFF2A1E00),
    primary = Color(0xFFFFB020),
    secondary = Color(0xFFFF8C00),
    tertiary = Color(0xFFFFD180),
    onBackground = Color(0xFFFFF3E0),
    onSurface = Color(0xFFFFF3E0),
    onPrimary = Color(0xFF000000),
    outline = Color(0xFF3D2C00),
    outlineVariant = Color(0xFF2A1E00),
    error = Color(0xFFFF4444),
    onError = Color(0xFF000000),
    primaryContainer = Color(0xFF3D2800),
    onPrimaryContainer = Color(0xFFFFD166),
    secondaryContainer = Color(0xFF2A1A00),
    onSecondaryContainer = Color(0xFFFFAB40),
    surfaceTint = Color(0xFFFFB020),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFFFF3E0),
    inverseOnSurface = Color(0xFF0F0A00),
    inversePrimary = Color(0xFF8A5C00),
    surfaceBright = Color(0xFF281E00),
    surfaceContainerLowest = Color(0xFF0A0700),
    surfaceContainerLow = Color(0xFF140E00),
    surfaceContainer = Color(0xFF1A1200),
    surfaceContainerHigh = Color(0xFF221800),
    surfaceContainerHighest = Color(0xFF2C2000)
)

internal val NeonMintColors = darkColorScheme(
    background = Color(0xFF060F0A),
    surface = Color(0xFF0D1A13),
    surfaceVariant = Color(0xFF14261C),
    primary = Color(0xFF00F5A0),
    secondary = Color(0xFF00BFA5),
    tertiary = Color(0xFF80CBC4),
    onBackground = Color(0xFFE0F5EE),
    onSurface = Color(0xFFE0F5EE),
    onPrimary = Color(0xFF000000),
    outline = Color(0xFF1A3328),
    outlineVariant = Color(0xFF0F221A),
    error = Color(0xFFCF6679),
    onError = Color(0xFF000000),
    primaryContainer = Color(0xFF003D2A),
    onPrimaryContainer = Color(0xFF00F5A0),
    secondaryContainer = Color(0xFF002820),
    onSecondaryContainer = Color(0xFF00BFA5),
    surfaceTint = Color(0xFF00F5A0),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE0F5EE),
    inverseOnSurface = Color(0xFF060F0A),
    inversePrimary = Color(0xFF007A52),
    surfaceBright = Color(0xFF14261C),
    surfaceContainerLowest = Color(0xFF030806),
    surfaceContainerLow = Color(0xFF0A130E),
    surfaceContainer = Color(0xFF0D1A13),
    surfaceContainerHigh = Color(0xFF12201A),
    surfaceContainerHighest = Color(0xFF182A22)
)

/** Pure black AMOLED theme — based on Electric Cyan but with true black surfaces */
internal val PureBlackColors = ElectricCyanColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF0A0A0A),
    surfaceBright = Color(0xFF0A0A0A),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color(0xFF050505),
    surfaceContainerHigh = Color(0xFF0A0A0A),
    surfaceContainerHighest = Color(0xFF111111)
)

/**
 * Returns the primary color for a given ThemeVariant.
 * Used for rendering theme picker swatches without hardcoding colors outside ColorSchemes.kt.
 */
fun ThemeVariant.primaryColor(): Color = when (this) {
    ThemeVariant.SYSTEM_DYNAMIC -> Color(0xFF6750A4) // Material default purple as swatch
    ThemeVariant.ELECTRIC_CYAN -> ElectricCyanColors.primary
    ThemeVariant.VIOLET_PULSE -> VioletPulseColors.primary
    ThemeVariant.AMBER_FIRE -> AmberFireColors.primary
    ThemeVariant.NEON_MINT -> NeonMintColors.primary
    ThemeVariant.PURE_BLACK -> Color(0xFF00E5FF) // Same as Electric Cyan
}

/**
 * Human-readable display name for each theme variant.
 */
fun ThemeVariant.displayName(): String = when (this) {
    ThemeVariant.SYSTEM_DYNAMIC -> "System"
    ThemeVariant.ELECTRIC_CYAN -> "Electric Cyan"
    ThemeVariant.VIOLET_PULSE -> "Violet Pulse"
    ThemeVariant.AMBER_FIRE -> "Amber Fire"
    ThemeVariant.NEON_MINT -> "Neon Mint"
    ThemeVariant.PURE_BLACK -> "Pure Black"
}
