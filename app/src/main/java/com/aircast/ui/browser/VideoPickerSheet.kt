package com.aircast.ui.browser

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import com.aircast.download.DashRepresentation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Returns true if the URL points to an HLS or DASH manifest. */
private fun isStreamUrl(url: String): Boolean {
    val clean = url.substringBefore("?").lowercase()
    return clean.endsWith(".m3u8") || clean.contains("m3u8") ||
        clean.endsWith(".mpd") || (clean.contains("dash") && clean.contains("manifest"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPickerSheet(
    videoUrls: List<String>,
    pageTitle: String,
    onCast: (videoUrl: String, title: String) -> Unit,
    onDismiss: () -> Unit,
    hasDevice: Boolean = true,
    onPlayLocal: ((videoUrl: String, title: String) -> Unit)? = null,
    onDownload: ((url: String, filename: String, segmentCount: Int, folderUri: String) -> Unit)? = null,
    onDownloadStream: ((url: String, filename: String, folderUri: String) -> Unit)? = null,
    defaultSegmentCount: Int = 8,
    onDownloadTapped: (url: String) -> Unit = {}
) {
    // Download dialog state lifted to sheet scope so it overlays the bottom sheet
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showStreamQualityPicker by remember { mutableStateOf(false) }
    var pendingUrl by remember { mutableStateOf("") }
    var pendingTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Text(
            "Cast Video",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Text(
            "Tip: \"Auto Quality\" adapts to your internet speed",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        )

        val sortedUrls = remember(videoUrls) {
            videoUrls.sortedWith(compareBy<String> { url ->
                val fn = url.substringBefore("?").lowercase()
                when {
                    fn.contains("master") || fn.contains("playlist") || fn.contains("manifest") -> 0
                    Regex("\\d{3,4}p|_\\d{3,4}_").containsMatchIn(url) -> 1
                    else -> 2
                }
            }.thenByDescending { url ->
                Regex("(\\d{3,4})").find(url.substringAfterLast('/'))?.groupValues?.get(1)?.toIntOrNull() ?: 0
            })
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            items(sortedUrls) { videoUrl ->
                val (label, subtitle) = remember(videoUrl) { labelVideoUrl(videoUrl) }
                val isAdaptive = label.startsWith("Auto")
                ListItem(
                    headlineContent = {
                        Text("Cast to TV — $label", maxLines = 1,
                            color = if (isAdaptive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface)
                    },
                    supportingContent = {
                        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    },
                    trailingContent = {
                        if (isAdaptive) Text("Recommended",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onCast(videoUrl, pageTitle.ifBlank { label })
                    }
                )
                if (onPlayLocal != null) {
                    ListItem(
                        headlineContent = {
                            Text("Play on Phone", color = MaterialTheme.colorScheme.onSurface)
                        },
                        leadingContent = {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                        },
                        supportingContent = {
                            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        },
                        modifier = Modifier.clickable {
                            onDismiss()
                            onPlayLocal(videoUrl, pageTitle.ifBlank { label })
                        }
                    )
                }
                if (onDownload != null || onDownloadStream != null) {
                    ListItem(
                        headlineContent = {
                            Text("Download", color = MaterialTheme.colorScheme.onSurface)
                        },
                        leadingContent = {
                            Icon(Icons.Default.Download, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                        },
                        supportingContent = {
                            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        },
                        modifier = Modifier.clickable {
                            pendingUrl = videoUrl
                            pendingTitle = pageTitle.ifBlank { label }
                            onDownloadTapped(videoUrl)
                            if (isStreamUrl(videoUrl) && onDownloadStream != null) {
                                showStreamQualityPicker = true
                            } else {
                                showDownloadDialog = true
                            }
                        }
                    )
                }
            }
        }
    }

    if (showDownloadDialog && onDownload != null) {
        val suggestedFilename = pendingTitle
            .ifBlank { Uri.parse(pendingUrl).lastPathSegment ?: "download" }
            .let { if (it.contains('.')) it else "$it.mp4" }

        DownloadDialog(
            url = pendingUrl,
            suggestedFilename = suggestedFilename,
            defaultSegmentCount = defaultSegmentCount,
            onConfirm = { filename, segmentCount, folderUri ->
                showDownloadDialog = false
                onDismiss()
                onDownload(pendingUrl, filename, segmentCount, folderUri)
            },
            onDismiss = { showDownloadDialog = false }
        )
    }

    if (showStreamQualityPicker && onDownloadStream != null) {
        val suggestedFilename = pendingTitle
            .ifBlank { Uri.parse(pendingUrl).lastPathSegment ?: "stream" }
            .let { if (it.contains('.')) it else "$it.mp4" }

        StreamQualityDialog(
            url = pendingUrl,
            suggestedFilename = suggestedFilename,
            representations = emptyList(),  // HLS: no quality list; DASH quality selection is auto (highest bandwidth)
            isLoading = false,
            onConfirm = { filename, _, folderUri ->
                showStreamQualityPicker = false
                onDismiss()
                onDownloadStream(pendingUrl, filename, folderUri)
            },
            onDismiss = { showStreamQualityPicker = false }
        )
    }
}

@Composable
internal fun DownloadDialog(
    url: String,
    suggestedFilename: String,
    defaultSegmentCount: Int = 8,
    onConfirm: (filename: String, segmentCount: Int, folderUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    var filename by remember { mutableStateOf(suggestedFilename) }
    var segmentCount by remember { mutableIntStateOf(defaultSegmentCount) }
    var folderUri by remember { mutableStateOf("") }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) folderUri = uri.toString() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text("Filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Segments: $segmentCount", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = segmentCount.toFloat(),
                    onValueChange = { segmentCount = it.toInt() },
                    valueRange = 1f..32f,
                    steps = 30
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (folderUri.isEmpty()) "Default folder" else "Custom folder",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { folderPicker.launch(null) }) {
                        Text("Choose folder")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(filename, segmentCount, folderUri) },
                enabled = filename.isNotBlank()
            ) { Text("Download") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Quality picker dialog shown when tapping Download on an HLS or DASH URL.
 *
 * - HLS: no quality list shown (variant is already encoded in the master playlist URL);
 *   user only selects filename + optional folder.
 * - DASH: quality list shows each representation as "HEIGHTp — BANDWIDTHkbps".
 *   If [representations] is empty, shows a loading spinner when [isLoading] is true.
 */
@Composable
internal fun StreamQualityDialog(
    url: String,
    suggestedFilename: String,
    representations: List<DashRepresentation>,
    isLoading: Boolean,
    onConfirm: (filename: String, representationId: String?, folderUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDash = url.substringBefore("?").lowercase().let { it.endsWith(".mpd") || it.contains(".mpd") }

    var filename by remember { mutableStateOf(suggestedFilename) }
    var folderUri by remember { mutableStateOf("") }
    var selectedRepId by remember(representations) {
        mutableStateOf(representations.firstOrNull()?.id)
    }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) folderUri = uri.toString() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDash) "DASH Download" else "Stream Download") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    representations.isNotEmpty() -> {
                        Text("Select quality:", style = MaterialTheme.typography.bodySmall)
                        representations.forEach { repr ->
                            val label = when {
                                repr.height > 0 -> "${repr.height}p — ${repr.bandwidth / 1000}kbps"
                                repr.width > 0 -> "${repr.width}x${repr.height} — ${repr.bandwidth / 1000}kbps"
                                else -> "${repr.bandwidth / 1000}kbps"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selectedRepId == repr.id,
                                        onClick = { selectedRepId = repr.id },
                                        role = Role.RadioButton
                                    )
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedRepId == repr.id,
                                    onClick = { selectedRepId = repr.id }
                                )
                                Text(label, style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                    else -> {
                        Text(
                            "The stream will be downloaded automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text("Filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (folderUri.isEmpty()) "Default folder" else "Custom folder",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { folderPicker.launch(null) }) {
                        Text("Choose folder")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(filename, selectedRepId, folderUri) },
                enabled = filename.isNotBlank() && !isLoading
            ) { Text("Download") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

internal fun labelVideoUrl(url: String): Pair<String, String> {
    val clean = url.substringBefore("?").substringBefore("#").lowercase()
    val filename = clean.substringAfterLast('/')
    val qualityRegex = Regex("(\\d{3,4})p|_(\\d{3,4})_|-(\\d{3,4})-|/(\\d{3,4})/", RegexOption.IGNORE_CASE)
    val qualityMatch = qualityRegex.find(url)
    val quality = qualityMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.let { "${it}p" }
    val format = when {
        clean.endsWith(".m3u8") || url.contains("m3u8", ignoreCase = true) -> "HLS"
        clean.endsWith(".mpd") || url.contains("dash", ignoreCase = true) -> "DASH"
        clean.endsWith(".mp4") -> "MP4"
        clean.endsWith(".webm") -> "WebM"
        clean.endsWith(".mkv") -> "MKV"
        else -> "Video"
    }
    val isAdaptive = filename.contains("master") || filename.contains("playlist") ||
        filename.contains("manifest") || url.contains("master", ignoreCase = true)
    val label = when {
        isAdaptive && format == "HLS" -> "Auto Quality (Adaptive HLS)"
        isAdaptive && format == "DASH" -> "Auto Quality (Adaptive DASH)"
        isAdaptive -> "Auto Quality (Adaptive)"
        quality != null -> "$quality $format"
        format == "HLS" -> "Stream (HLS)"
        format == "DASH" -> "Stream (DASH)"
        else -> "$format Stream"
    }
    val host = Uri.parse(url).host ?: ""
    val shortHost = host.removePrefix("www.")
    val subtitle = if (quality != null) "$shortHost · $format" else shortHost
    return label to subtitle
}
