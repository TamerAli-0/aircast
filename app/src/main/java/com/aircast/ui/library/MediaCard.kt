package com.aircast.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import com.aircast.domain.model.HistoryEntry

@Composable
fun MediaCard(
    thumbnailUrl: String?,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    bottomOverlay: @Composable (BoxScope.() -> Unit)? = null
) {
    Card(
        modifier = modifier.width(160.dp).height(100.dp),
        shape = RoundedCornerShape(8.dp)
    ) {
        Box {
            val placeholderColor = MaterialTheme.colorScheme.surfaceVariant
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                placeholder = ColorPainter(placeholderColor),
                error = ColorPainter(placeholderColor),
                modifier = Modifier.fillMaxSize()
            )
            // Title overlay at bottom
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            bottomOverlay?.invoke(this)
        }
    }
}

// BoxScope alias so callers can use Modifier.align(...)
private typealias BoxScope = androidx.compose.foundation.layout.BoxScope

@Composable
fun ContinueWatchingCard(
    entry: HistoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progressFraction = if (entry.progressMs > 0L)
        (entry.progressMs / (2 * 60 * 60 * 1000f)).coerceIn(0f, 0.95f) else 0f

    MediaCard(
        thumbnailUrl = entry.thumbnailUrl,
        title = entry.title.ifBlank { entry.videoUrl },
        modifier = modifier.clickable(onClick = onClick),
        bottomOverlay = if (progressFraction > 0f) ({
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }) else null
    )
}

@Composable
fun DownloadProgressCard(
    entity: DownloadEntity,
    modifier: Modifier = Modifier
) {
    val progressFraction = if (entity.totalBytes > 0L)
        (entity.downloadedBytes.toFloat() / entity.totalBytes).coerceIn(0f, 1f) else 0f
    val isActive = entity.status == DownloadStatus.DOWNLOADING ||
            entity.status == DownloadStatus.QUEUED

    MediaCard(
        thumbnailUrl = null,
        title = entity.filename.ifBlank { entity.url.substringAfterLast('/') },
        subtitle = when (entity.status) {
            DownloadStatus.QUEUED -> "Queued"
            DownloadStatus.DOWNLOADING -> "Downloading"
            DownloadStatus.PAUSED -> "Paused"
            DownloadStatus.COMPLETED -> "Completed"
            DownloadStatus.FAILED -> "Failed"
        },
        modifier = modifier,
        bottomOverlay = if (isActive) ({
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }) else null
    )
}
