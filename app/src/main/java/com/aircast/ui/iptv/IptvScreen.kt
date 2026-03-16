package com.aircast.ui.iptv

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.aircast.domain.model.EpgProgramEntity
import com.aircast.domain.model.IptvChannelEntity
import com.aircast.domain.model.IptvPlaylistEntity
import com.aircast.iptv.IptvViewModel

// ── Screen root ───────────────────────────────────────────────────────────────

@Composable
fun IptvScreen(
    viewModel: IptvViewModel = hiltViewModel(),
    onCastUrl: (url: String, title: String) -> Unit = { _, _ -> }
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // SAF file launcher — must be declared at composable scope (hard constraint from SAF)
    val m3uFileLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let { viewModel.loadFromUri(it) }
    }

    // Show error in snackbar
    LaunchedEffect(error) {
        if (error != null) snackbarHostState.showSnackbar(error!!)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (selectedPlaylistId == null) {
                AddPlaylistFab(
                    onLoadUrl = { name, url -> viewModel.loadFromUrl(name, url) },
                    onPickFile = {
                        m3uFileLauncher.launch(
                            arrayOf(
                                "audio/x-mpegurl",
                                "application/x-mpegurl",
                                "audio/mpegurl",
                                "*/*"
                            )
                        )
                    }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (selectedPlaylistId == null) {
                PlaylistListView(
                    playlists = playlists,
                    isLoading = isLoading,
                    onSelectPlaylist = { viewModel.selectPlaylist(it.id) },
                    onRefresh = { viewModel.refreshPlaylist(it) },
                    onDelete = { viewModel.deletePlaylist(it) }
                )
            } else {
                val selectedPlaylist = playlists.find { it.id == selectedPlaylistId }
                ChannelBrowserView(
                    playlistName = selectedPlaylist?.name ?: "Channels",
                    channels = channels,
                    groups = groups,
                    searchQuery = searchQuery,
                    selectedGroup = selectedGroup,
                    isLoading = isLoading,
                    viewModel = viewModel,
                    onBack = { viewModel.clearPlaylistSelection() },
                    onCastUrl = onCastUrl
                )
            }
        }
    }
}

// ── Playlist list ─────────────────────────────────────────────────────────────

@Composable
private fun PlaylistListView(
    playlists: List<IptvPlaylistEntity>,
    isLoading: Boolean,
    onSelectPlaylist: (IptvPlaylistEntity) -> Unit,
    onRefresh: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (playlists.isEmpty() && !isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Tv,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No playlists yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tap + to add an M3U playlist",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        onClick = { onSelectPlaylist(playlist) },
                        onRefresh = { onRefresh(playlist.id) },
                        onDelete = { onDelete(playlist.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: IptvPlaylistEntity,
    onClick: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlist.channelCount} channels" +
                        (playlist.lastRefreshed?.let {
                            "  ·  Updated ${java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date(it))}"
                        } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh playlist",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete playlist",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                )
            }
        }
    }
}

// ── Add Playlist FAB + Dialog ─────────────────────────────────────────────────

@Composable
private fun AddPlaylistFab(
    onLoadUrl: (name: String, url: String) -> Unit,
    onPickFile: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    FloatingActionButton(onClick = { showDialog = true }) {
        Icon(Icons.Default.Add, contentDescription = "Add playlist")
    }

    if (showDialog) {
        AddPlaylistDialog(
            onDismiss = { showDialog = false },
            onLoadUrl = { name, url ->
                showDialog = false
                onLoadUrl(name, url)
            },
            onPickFile = {
                showDialog = false
                onPickFile()
            }
        )
    }
}

@Composable
private fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onLoadUrl: (name: String, url: String) -> Unit,
    onPickFile: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add M3U Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("M3U URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("http://...") }
                )
                TextButton(
                    onClick = onPickFile,
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text("Pick local file instead")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (url.isNotBlank()) {
                        onLoadUrl(name.ifBlank { "Playlist" }, url.trim())
                    }
                },
                enabled = url.isNotBlank()
            ) {
                Text("Load")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ── Channel browser ───────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelBrowserView(
    playlistName: String,
    channels: List<IptvChannelEntity>,
    groups: List<String>,
    searchQuery: String,
    selectedGroup: String?,
    isLoading: Boolean,
    viewModel: IptvViewModel,
    onBack: () -> Unit,
    onCastUrl: (url: String, title: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = playlistName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to playlists"
                    )
                }
            }
        )

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            placeholder = { Text("Search channels...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )

        // Group filter chips
        if (groups.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { viewModel.setGroupFilter(null) },
                        label = { Text("All") }
                    )
                }
                items(groups) { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { viewModel.setGroupFilter(group) },
                        label = {
                            Text(
                                text = group,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        // Loading indicator
        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Channel list
        if (!isLoading && channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (searchQuery.isNotBlank()) "No channels match \"$searchQuery\""
                    else "No channels in this playlist",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(channels, key = { it.id }) { channel ->
                    ChannelCard(
                        channel = channel,
                        viewModel = viewModel,
                        onCastUrl = onCastUrl
                    )
                }
            }
        }
    }
}

// ── Channel card ──────────────────────────────────────────────────────────────

@Composable
private fun ChannelCard(
    channel: IptvChannelEntity,
    viewModel: IptvViewModel,
    onCastUrl: (url: String, title: String) -> Unit
) {
    val epgPrograms by viewModel.getEpg(channel.epgId ?: "")
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val nowPlaying = epgPrograms.firstOrNull()
    val upNext = epgPrograms.getOrNull(1)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Channel logo
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    modifier = Modifier.size(48.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Tv,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Channel info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!channel.groupTitle.isNullOrBlank()) {
                    Text(
                        text = channel.groupTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (nowPlaying != null) {
                    Text(
                        text = "Now: ${nowPlaying.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (upNext != null) {
                    Text(
                        text = "Next: ${upNext.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Cast button
            IconButton(onClick = { onCastUrl(channel.streamUrl, channel.name) }) {
                Icon(
                    Icons.Default.Cast,
                    contentDescription = "Cast ${channel.name}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
