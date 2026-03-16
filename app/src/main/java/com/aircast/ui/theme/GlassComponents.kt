package com.aircast.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * A card with a translucent dark background.
 * Haze GPU blur removed — caused MALI BAD ALLOC OOM on low-end Mali GPUs.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = surfaceColor.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(16.dp),
        content = content
    )
}

/**
 * A surface with a translucent dark background.
 * Haze GPU blur removed — caused MALI BAD ALLOC OOM on low-end Mali GPUs.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier.background(surfaceColor.copy(alpha = 0.75f), shape),
        content = content
    )
}
