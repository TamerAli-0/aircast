package com.aircast.ui.downloads

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandIn
import androidx.compose.animation.shrinkOut
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aircast.domain.model.DownloadEntity
import com.aircast.domain.model.DownloadStatus
import java.io.File

private const val WIFI_SENTINEL = "Waiting for WiFi"

internal fun computeStatusLabel(status: DownloadStatus, errorMessage: String?): String =
    when (status) {
        DownloadStatus.QUEUED      -> if (errorMessage == WIFI_SENTINEL) WIFI_SENTINEL else "Queued"
        DownloadStatus.DOWNLOADING -> "Downloading"
        DownloadStatus.PAUSED      -> "Paused"
        DownloadStatus.COMPLETED   -> "Completed"
        DownloadStatus.FAILED      -> "Failed"
    }

@Composable
fun DownloadsScreen(
    viewModel: DownloadViewModel = hiltViewModel()
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val hasCompleted = downloads.any { it.status == DownloadStatus.COMPLETED }
    var selectedFilter by remember { mutableStateOf<DownloadStatus?>(null) }
    val filteredDownloads = remember(downloads, selectedFilter) {
        if (selectedFilter == null) downloads
        else downloads.filter { it.status == selectedFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (downloads.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "No downloads yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tap the Download option in the video picker",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
        } else {
            // Filter chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf(
                    null to "All",
                    DownloadStatus.DOWNLOADING to "Active",
                    DownloadStatus.COMPLETED to "Done",
                    DownloadStatus.FAILED to "Failed"
                )
                filters.forEach { (status, label) ->
                    val selected = selectedFilter == status
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = status },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            AnimatedVisibility(
                                visible = selected,
                                enter = expandIn(expandFrom = Alignment.CenterStart),
                                exit = shrinkOut(shrinkTowards = Alignment.CenterStart)
                            ) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(Modifier.weight(1f))

                // Clear completed
                if (hasCompleted) {
                    TextButton(onClick = { viewModel.clearCompleted() }) {
                        Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredDownloads, key = { it.id }) { download ->
                    DownloadItemCard(
                        download = download,
                        onPause = { viewModel.pause(download.id) },
                        onResume = { viewModel.resume(download.id) },
                        onCancel = { viewModel.cancel(download.id) },
                        onRetry = { viewModel.retry(download.id) },
                        onRemoveFromList = { viewModel.removeFromList(download.id) },
                        onDeleteFile = { viewModel.deleteFile(download) }
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    download: DownloadEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemoveFromList: () -> Unit,
    onDeleteFile: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    val statusColor = when (download.status) {
        DownloadStatus.QUEUED -> MaterialTheme.colorScheme.secondary
        DownloadStatus.DOWNLOADING -> MaterialTheme.colorScheme.primary
        DownloadStatus.PAUSED -> Color(0xFFFFA000)
        DownloadStatus.COMPLETED -> Color(0xFF4CAF50)
        DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
    }

    val statusLabel = computeStatusLabel(download.status, download.errorMessage)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Row 1: filename + status chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = download.filename,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                SuggestionChip(
                    onClick = {},
                    label = { Text(statusLabel, style = MaterialTheme.typography.labelSmall) },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = statusColor.copy(alpha = 0.15f),
                        labelColor = statusColor
                    )
                )
            }

            // Row 2: progress bar — only for non-completed downloads
            if (download.status != DownloadStatus.COMPLETED) {
                Spacer(Modifier.height(6.dp))

                val progress = if (download.totalBytes > 0) {
                    (download.downloadedBytes.toFloat() / download.totalBytes).coerceIn(0f, 1f)
                } else -1f

                if (progress >= 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = statusColor
                    )
                } else if (download.status == DownloadStatus.DOWNLOADING) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = statusColor
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Row 3: info + action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val segmentProgress = download.errorMessage
                        ?.takeIf { it.matches(Regex("^segment \\d+/\\d+$")) }

                    if (segmentProgress != null && download.status == DownloadStatus.DOWNLOADING) {
                        Text(
                            text = "Downloading... $segmentProgress",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                    } else if (download.status == DownloadStatus.DOWNLOADING && download.speedBytesPerSec > 0) {
                        Text(
                            text = formatSpeed(download.speedBytesPerSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        val eta = formatEta(download.totalBytes, download.downloadedBytes, download.speedBytesPerSec)
                        if (eta.isNotEmpty()) {
                            Text(
                                text = "ETA $eta",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    } else if (download.status == DownloadStatus.COMPLETED) {
                        Text(
                            text = formatFileSize(download.totalBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4CAF50).copy(alpha = 0.8f)
                        )
                    } else if (download.status == DownloadStatus.FAILED && !download.errorMessage.isNullOrBlank() && segmentProgress == null) {
                        Text(
                            text = download.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (download.status == DownloadStatus.QUEUED && download.errorMessage == WIFI_SENTINEL) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "WiFi required — download will start automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                // Action buttons
                Row {
                    when (download.status) {
                        DownloadStatus.QUEUED -> {
                            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Cancel, "Cancel",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                        DownloadStatus.DOWNLOADING -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Pause, "Pause",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Cancel, "Cancel",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.PlayArrow, "Resume",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Cancel, "Cancel",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            val fileUri = resolveFileUri(context, download)
                            IconButton(
                                onClick = {
                                    if (fileUri != null) {
                                        val intent = Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(fileUri, download.mimeType)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        context.startActivity(Intent.createChooser(intent, "Open with"))
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.OpenInNew, "Open",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (fileUri != null) {
                                        val intent = Intent(Intent.ACTION_SEND)
                                            .setType(download.mimeType)
                                            .putExtra(Intent.EXTRA_STREAM, fileUri)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        context.startActivity(Intent.createChooser(intent, "Share"))
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Share, "Share",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = { showDeleteDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Delete, "Delete",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Refresh, "Retry",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onRemoveFromList, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Cancel, "Remove",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete download") },
            text = { Text("What would you like to remove?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDeleteFile()
                }) {
                    Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(4.dp))
                    Text("Delete file & remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onRemoveFromList()
                }) {
                    Text("Remove from list only")
                }
            }
        )
    }
}

private fun resolveFileUri(context: android.content.Context, download: DownloadEntity): Uri? {
    return if (download.folderUri.isNotEmpty()) {
        try {
            val treeUri = Uri.parse(download.folderUri)
            DocumentFile.fromTreeUri(context, treeUri)?.findFile(download.filename)?.uri
        } catch (_: Exception) {
            null
        }
    } else {
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        val file = File(downloadsDir, download.filename)
        if (file.exists()) Uri.fromFile(file) else null
    }
}

private fun formatSpeed(bytesPerSec: Long): String = when {
    bytesPerSec > 1_000_000 -> "${"%.1f".format(bytesPerSec / 1_000_000.0)} MB/s"
    bytesPerSec > 1_000 -> "${bytesPerSec / 1000} KB/s"
    else -> "$bytesPerSec B/s"
}

private fun formatFileSize(bytes: Long): String = when {
    bytes > 1_000_000_000 -> "${"%.1f".format(bytes / 1_000_000_000.0)} GB"
    bytes > 1_000_000 -> "${"%.1f".format(bytes / 1_000_000.0)} MB"
    bytes > 1_000 -> "${bytes / 1000} KB"
    bytes > 0 -> "$bytes B"
    else -> ""
}

private fun formatEta(totalBytes: Long, downloadedBytes: Long, speedBytesPerSec: Long): String {
    if (speedBytesPerSec <= 0 || totalBytes <= downloadedBytes) return ""
    val secsLeft = (totalBytes - downloadedBytes) / speedBytesPerSec
    return when {
        secsLeft < 60 -> "${secsLeft}s"
        secsLeft < 3600 -> "${secsLeft / 60}m ${secsLeft % 60}s"
        else -> "${secsLeft / 3600}h ${(secsLeft % 3600) / 60}m"
    }
}
