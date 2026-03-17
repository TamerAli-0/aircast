package com.aircast.ui.localmedia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.video.VideoFrameDecoder
import com.aircast.localmedia.LocalMediaItem
import com.aircast.localmedia.LocalMediaViewModel

// ── Permission helpers ────────────────────────────────────────────────────────

private fun android.content.Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private val storagePermissions: Array<String>
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
    else
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Local media browser: Videos + Audio tabs with cast button per file.
 *
 * [onCastUrl] is called with (httpUrl, title) when the user taps cast on a file.
 * The parent (LibraryScreen) passes its own onCastUrl lambda here so
 * LocalMediaScreen stays decoupled from CastViewModel.
 */
@Composable
fun LocalMediaScreen(
    viewModel: LocalMediaViewModel = hiltViewModel(),
    onCastUrl: (url: String, title: String) -> Unit = { _, _ -> },
    onCastUrlWithMime: ((url: String, title: String, mimeType: String) -> Unit)? = null
) {
    val context = LocalContext.current

    val videos      by viewModel.videos.collectAsStateWithLifecycle()
    val audio       by viewModel.audio.collectAsStateWithLifecycle()
    val isLoading   by viewModel.isLoading.collectAsStateWithLifecycle()
    val permDenied  by viewModel.permissionDenied.collectAsStateWithLifecycle()

    var localTab by remember { mutableIntStateOf(0) }

    // ── Permission launcher ──────────────────────────────────────────────────
    val permissionLauncher = rememberLauncherForActivityResult(RequestMultiplePermissions()) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) viewModel.loadMedia() else viewModel.onPermissionDenied()
    }

    // ── Load or request permissions on first composition ────────────────────
    LaunchedEffect(Unit) {
        val perms = storagePermissions
        val allGranted = perms.all { context.hasPermission(it) }
        if (allGranted) viewModel.loadMedia() else permissionLauncher.launch(perms)
    }

    // ── Collect pendingCast from ViewModel ───────────────────────────────────
    LaunchedEffect(Unit) {
        viewModel.pendingCast.collect { request ->
            if (onCastUrlWithMime != null) {
                onCastUrlWithMime(request.url, request.title, request.mimeType)
            } else {
                onCastUrl(request.url, request.title)
            }
        }
    }

    // ── Permission-denied state ──────────────────────────────────────────────
    if (permDenied) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp)
            ) {
                Text(
                    text = "Storage permission required to browse local files",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) {
                    Text("Open Settings")
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // ── Tab row ─────────────────────────────────────────────────────────
        TabRow(selectedTabIndex = localTab) {
            Tab(
                selected = localTab == 0,
                onClick  = { localTab = 0 },
                text     = { Text("Videos") }
            )
            Tab(
                selected = localTab == 1,
                onClick  = { localTab = 1 },
                text     = { Text("Audio") }
            )
        }

        // ── Loading indicator ────────────────────────────────────────────────
        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // ── File list ────────────────────────────────────────────────────────
        val currentList = if (localTab == 0) videos else audio
        val isVideo     = localTab == 0

        if (!isLoading && currentList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text  = if (isVideo) "No video files found" else "No audio files found",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        } else {
            LazyColumn(
                contentPadding     = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(currentList, key = { it.contentUri.toString() }) { item ->
                    MediaFileCard(
                        item    = item,
                        isVideo = isVideo,
                        onCast  = { viewModel.castLocalFile(item.contentUri, item.displayName, item.mimeType) }
                    )
                }
            }
        }
    }
}

// ── Media file card ───────────────────────────────────────────────────────────

@Composable
private fun MediaFileCard(
    item: LocalMediaItem,
    isVideo: Boolean,
    onCast: () -> Unit
) {
    Card(
        onClick = onCast,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail — bigger for visibility
            val thumbShape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
            val context = LocalContext.current
            var thumbFailed by remember { mutableStateOf(false) }
            if (!thumbFailed) {
                val model = if (isVideo) {
                    ImageRequest.Builder(context)
                        .data(item.contentUri)
                        .decoderFactory(VideoFrameDecoder.Factory())
                        .size(240, 160)
                        .build()
                } else {
                    item.albumArtUri ?: item.contentUri
                }
                AsyncImage(
                    model = model,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = (if (isVideo) Modifier.size(100.dp, 64.dp) else Modifier.size(56.dp))
                        .clip(thumbShape),
                    onError = { thumbFailed = true }
                )
            } else {
                Box(
                    modifier = (if (isVideo) Modifier.size(100.dp, 64.dp) else Modifier.size(56.dp))
                        .clip(thumbShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Default.Movie else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${formatMs(item.durationMs)}  ·  ${formatBytes(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

// ── Formatters ────────────────────────────────────────────────────────────────

private fun formatMs(ms: Long): String {
    val totalSeconds = ms / 1_000
    val hours        = totalSeconds / 3600
    val minutes      = (totalSeconds % 3600) / 60
    val seconds      = totalSeconds % 60
    return if (hours > 0)
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    else
        String.format("%d:%02d", minutes, seconds)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format("%.1f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L     -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1_024L         -> String.format("%d KB", bytes / 1_024)
    else                    -> "$bytes B"
}
