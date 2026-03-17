package com.aircast.ui.browser

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPickerSheet(
    videoUrls: List<String>,
    pageTitle: String,
    onCast: (videoUrl: String, title: String) -> Unit,
    onDismiss: () -> Unit,
    hasDevice: Boolean = true,
    onPlayLocal: ((videoUrl: String, title: String) -> Unit)? = null
) {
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
            }
        }
    }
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
