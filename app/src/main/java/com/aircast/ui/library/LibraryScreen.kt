package com.aircast.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aircast.iptv.IptvViewModel
import com.aircast.localmedia.LocalMediaViewModel
import com.aircast.smb.SmbViewModel
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.downloads.DownloadViewModel

@Composable
fun LibraryScreen(
    castViewModel: CastViewModel = hiltViewModel(),
    downloadViewModel: DownloadViewModel = hiltViewModel(),
    localMediaViewModel: LocalMediaViewModel = hiltViewModel(),
    iptvViewModel: IptvViewModel = hiltViewModel(),
    smbViewModel: SmbViewModel = hiltViewModel(),
    onNavigateToIptv: () -> Unit = {},
    onNavigateToLocalMedia: () -> Unit = {},
    onNavigateToSmb: () -> Unit = {},
    onCastUrl: (url: String, title: String) -> Unit = { _, _ -> }
) {
    val history by castViewModel.historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val downloads by downloadViewModel.downloads.collectAsStateWithLifecycle()
    val videos by localMediaViewModel.videos.collectAsStateWithLifecycle()
    val channels by iptvViewModel.channels.collectAsStateWithLifecycle()
    val activeServer by smbViewModel.activeServer.collectAsStateWithLifecycle()

    val allEmpty = history.isEmpty() && downloads.isEmpty() && videos.isEmpty() &&
            channels.isEmpty() && activeServer == null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Continue Watching
        if (history.isNotEmpty()) {
            item { LibrarySectionHeader("Continue Watching", onSeeAll = { /* no-op for now */ }) }
            item {
                LibraryCarousel(items = history) { entry ->
                    ContinueWatchingCard(
                        entry = entry,
                        onClick = { onCastUrl(entry.videoUrl, entry.title) }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // Downloads
        if (downloads.isNotEmpty()) {
            item { LibrarySectionHeader("Downloads", onSeeAll = { /* no-op for now */ }) }
            item {
                LibraryCarousel(items = downloads) { entity ->
                    DownloadProgressCard(entity = entity)
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // Local Media
        if (videos.isNotEmpty()) {
            item { LibrarySectionHeader("Local Media", onSeeAll = onNavigateToLocalMedia) }
            item {
                LibraryCarousel(items = videos) { mediaItem ->
                    MediaCard(
                        thumbnailUrl = mediaItem.albumArtUri?.toString(),
                        title = mediaItem.displayName,
                        modifier = Modifier.clickable {
                            onCastUrl(mediaItem.contentUri.toString(), mediaItem.displayName)
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // IPTV
        if (channels.isNotEmpty()) {
            item { LibrarySectionHeader("IPTV", onSeeAll = onNavigateToIptv) }
            item {
                LibraryCarousel(items = channels) { channel ->
                    MediaCard(
                        thumbnailUrl = channel.logoUrl,
                        title = channel.name,
                        subtitle = channel.groupTitle,
                        modifier = Modifier.clickable { onCastUrl(channel.streamUrl, channel.name) }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // NAS / SMB
        if (activeServer != null) {
            item { LibrarySectionHeader("NAS", onSeeAll = onNavigateToSmb) }
            item {
                LibraryCarousel(items = listOf(activeServer!!)) { server ->
                    MediaCard(
                        thumbnailUrl = null,
                        title = server.host,
                        subtitle = "NAS Server",
                        modifier = Modifier.clickable { onNavigateToSmb() }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // Full-screen empty state
        if (allEmpty) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Text(
                            "Nothing here yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Browse a site and save videos, or add IPTV channels in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
