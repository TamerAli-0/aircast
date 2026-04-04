package com.aircast.ui.browser

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Composable
internal fun BrowserStatusBar(
    isLoading: Boolean,
    slowLoadWarning: Boolean,
    adBlockEnabled: Boolean,
    desktopMode: Boolean
) {
    AnimatedVisibility(visible = isLoading) {
        Column {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            AnimatedVisibility(visible = slowLoadWarning) {
                Text(
                    text = "Slow connection — page is taking longer than usual",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
    com.aircast.ui.theme.StatusAlertCard(
        visible = !adBlockEnabled,
        icon = Icons.Filled.Security,
        message = "Ad blocker is off",
        color = MaterialTheme.colorScheme.error
    )
    com.aircast.ui.theme.StatusAlertCard(
        visible = desktopMode,
        icon = Icons.Filled.DesktopWindows,
        message = "Desktop mode is on",
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
internal fun SiteInfoCard(
    visible: Boolean,
    currentUrl: String,
    currentTitle: String,
    onEditUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onSave: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        val domain = remember(currentUrl) { Uri.parse(currentUrl).host?.removePrefix("www.") ?: "" }
        val faviconUrl = remember(domain) {
            if (domain.isNotBlank()) "https://www.google.com/s2/favicons?domain=$domain&sz=32" else null
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (faviconUrl != null) {
                    AsyncImage(model = faviconUrl, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(currentTitle.ifBlank { domain }, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(domain, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = onEditUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Edit, "Edit URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onCopyUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.ContentCopy, "Copy URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onShareUrl, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Share, "Share URL", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                IconButton(onClick = onSave, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Bookmark, "Save page", modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SiteSettingsSheet(
    domain: String,
    currentUserAgent: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var uaText by remember(currentUserAgent) { mutableStateOf(currentUserAgent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Site Settings — $domain",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = uaText,
                onValueChange = { uaText = it },
                label = { Text("Custom User Agent") },
                placeholder = { Text("Leave empty to use WebView default") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reset to Default")
                }
                Button(
                    onClick = { onSave(uaText) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun CastFab(
    videoCount: Int,
    onSingleCast: () -> Unit,
    onShowPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = videoCount > 0,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Box {
            FloatingActionButton(
                onClick = { if (videoCount == 1) onSingleCast() else onShowPicker() },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Cast, "Cast detected video")
            }
            if (videoCount > 1) {
                Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                    Text("$videoCount")
                }
            }
        }
    }
}
