package com.aircast.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * A card with a frosted glass background.
 *
 * The hazeSource must be applied on a parent composable (typically in AppNavGraph).
 * GlassCard only applies hazeEffect — it reads from the shared HazeState via LocalHazeState.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val hazeState = LocalHazeState.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    Card(
        modifier = modifier.hazeEffect(state = hazeState) {
            backgroundColor = surfaceColor
            blurRadius = 20.dp
            tints = listOf(HazeTint(surfaceColor.copy(alpha = 0.55f)))
            noiseFactor = 0.10f
        },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp),
        content = content
    )
}

/**
 * A surface with a frosted glass background, suitable for nav bars, bottom sheets, overlays.
 *
 * The hazeSource must be applied on a parent composable.
 * GlassSurface only applies hazeEffect — it reads from the shared HazeState via LocalHazeState.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val hazeState = LocalHazeState.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.hazeEffect(state = hazeState) {
            backgroundColor = surfaceColor
            blurRadius = 24.dp
            tints = listOf(
                HazeTint(surfaceColor.copy(alpha = 0.45f)),
                HazeTint(primaryColor.copy(alpha = 0.08f))
            )
            noiseFactor = 0.12f
        },
        content = content
    )
}
