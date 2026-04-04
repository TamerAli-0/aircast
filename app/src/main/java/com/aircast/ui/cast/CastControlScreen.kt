package com.aircast.ui.cast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToQueue
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.BitmapImage
import coil3.request.ImageRequest
import com.aircast.domain.model.CastProtocol
import com.aircast.ui.navigation.LocalPlayerRoute
import com.aircast.ui.navigation.RemoteRoute
import com.aircast.ui.subtitles.SubtitlePanel
import com.aircast.util.formatMs
import com.aircast.ui.subtitles.SubtitleViewModel
import androidx.palette.graphics.Palette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastControlScreen(
    navController: NavController,
    viewModel: CastViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resumeEntry by viewModel.resumeEntry.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepTimerRemaining.collectAsStateWithLifecycle()
    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()
    val autoLoadedCues by viewModel.autoLoadedCues.collectAsStateWithLifecycle()
    val skipIntervalMs by viewModel.skipIntervalMs.collectAsStateWithLifecycle()

    // Auto-load subtitles when they become available from AutoSubtitleManager
    val subtitleViewModel: SubtitleViewModel = hiltViewModel()
    LaunchedEffect(autoLoadedCues) {
        val result = autoLoadedCues ?: return@LaunchedEffect
        val player = viewModel.player.value
        subtitleViewModel.loadAutoResult(result) {
            player?.currentPosition ?: 0L
        }
    }

    // Seek bar slider position — local state so dragging feels responsive.
    // Syncs from uiState.positionMs while not being dragged.
    var sliderPosition by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(uiState.positionMs, uiState.durationMs) {
        if (uiState.durationMs > 0) {
            sliderPosition = uiState.positionMs.toFloat() / uiState.durationMs.toFloat()
        }
    }

    var showTimerMenu by remember { mutableStateOf(false) }
    var showSubtitlePanel by remember { mutableStateOf(false) }

    // Palette-driven animated background color
    var dominantColor by remember { mutableStateOf(Color(0xFF0A0A0F)) }
    val animatedBgColor by animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 600),
        label = "bgColor"
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    // Resume dialog — shown when user casts a previously watched video (progress > 5s)
    resumeEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissResume() },
            title = { Text("Resume?") },
            text = { Text("Continue from ${formatMs(entry.progressMs)}?") },
            confirmButton = {
                TextButton(onClick = { viewModel.acceptResume() }) { Text("Resume") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissResume() }) { Text("Start over") }
            }
        )
    }

    // Root Box — 4 layers stacked
    Box(modifier = Modifier.fillMaxSize()) {

        // Layer 1 — Animated background color + artwork
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(animatedBgColor)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(uiState.artworkUrl.ifBlank { null })
                    .size(256, 256) // Downsample for Palette — saves memory, speeds analysis
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { state ->
                    try {
                        val bmp = (state.result.image as? BitmapImage)?.bitmap
                        if (bmp != null) {
                            // generate() callback fires on a background thread —
                            // post color update to main thread to avoid Compose crash
                            val handler = android.os.Handler(android.os.Looper.getMainLooper())
                            Palette.from(bmp).generate { palette: Palette? ->
                                if (palette != null) {
                                    val defaultColor = 0xFF0A0A0F.toInt()
                                    val extracted: Int = palette.getDarkMutedColor(defaultColor)
                                    handler.post { dominantColor = Color(extracted) }
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Graceful degradation — dominantColor stays at dark default
                    }
                }
            )
        }

        // Layer 2 — Dark scrim for readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
        )

        // Layer 3 + 4 — GestureTouchpad (center) and bottom glass panel
        Column(modifier = Modifier.fillMaxSize()) {

            // Layer 3 — GestureTouchpad fills all available space above the bottom panel
            GestureTouchpad(
                onTap = {
                    if (uiState.isPlaying) viewModel.pause() else viewModel.resume()
                },
                onDoubleTapLeft = { viewModel.seekRelative(-skipIntervalMs) },
                onDoubleTapRight = { viewModel.seekRelative(skipIntervalMs) },
                onSeekDelta = { delta ->
                    // Each call = one skip-interval seek unit; sign encodes direction
                    viewModel.seekRelative(if (delta > 0) skipIntervalMs else -skipIntervalMs)
                },
                onVolumeDelta = { normalizedDelta ->
                    // normalizedDelta is ±(dragPx / screenHeight); scale up for usable range
                    val newVol = (uiState.volumeLevel + normalizedDelta * 3f).coerceIn(0f, 1f)
                    viewModel.setVolume(newVol)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // Layer 4 — Bottom glass controls panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(surfaceColor.copy(alpha = 0.85f))
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    // Top bar — back + title + sleep timer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = if (uiState.isSessionActive) {
                                uiState.currentTitle.ifBlank { "Now Casting" }
                            } else {
                                "No active cast session"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Auto-subtitle status indicator
                        uiState.autoSubtitleStatus?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1DB954).copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Sleep timer button — cancels if running, shows menu if not
                        Box {
                            IconButton(onClick = {
                                if (sleepRemaining != null) {
                                    viewModel.cancelSleepTimer()
                                } else {
                                    showTimerMenu = true
                                }
                            }) {
                                Icon(
                                    Icons.Default.Timer,
                                    contentDescription = "Sleep timer",
                                    tint = if (sleepRemaining != null)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        Color.White
                                )
                            }
                            sleepRemaining?.let { remaining ->
                                Badge(
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(formatMs(remaining))
                                }
                            }
                            DropdownMenu(
                                expanded = showTimerMenu,
                                onDismissRequest = { showTimerMenu = false }
                            ) {
                                listOf(
                                    15L to "15 min",
                                    30L to "30 min",
                                    45L to "45 min",
                                    60L to "60 min"
                                ).forEach { (mins, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            viewModel.startSleepTimer(mins * 60_000L)
                                            showTimerMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // DLNA transport status chip — only shown for DLNA sessions
                    uiState.dlnaTransportStatus?.let { status ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val chipColor = when (status) {
                                "Playing" -> Color(0xFF4CAF50)
                                "Paused" -> Color(0xFFFFC107)
                                "Buffering" -> Color(0xFF2196F3)
                                "Stopped" -> Color.White.copy(alpha = 0.5f)
                                "Error" -> MaterialTheme.colorScheme.error
                                else -> Color.White.copy(alpha = 0.5f)
                            }
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelMedium,
                                color = chipColor,
                                modifier = Modifier
                                    .background(
                                        color = chipColor.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Seek bar + time labels — only visible when session active and duration known
                    if (uiState.isSessionActive && uiState.durationMs > 0) {
                        Slider(
                            value = sliderPosition,
                            onValueChange = { sliderPosition = it },
                            onValueChangeFinished = {
                                viewModel.seekTo((sliderPosition * uiState.durationMs).toLong())
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMs(uiState.positionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Text(
                                text = formatMs(uiState.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }

                    // Volume row — VolumeDown icon + Slider + VolumeUp icon
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeDown,
                            contentDescription = "Volume down",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                        Slider(
                            value = uiState.volumeLevel,
                            onValueChange = { viewModel.setVolume(it) },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Volume up",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Controls row — rewind, play/pause, forward, stop, queue, subtitles, remote
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Fast rewind
                        IconButton(
                            onClick = { viewModel.seekRelative(-skipIntervalMs) },
                            enabled = uiState.isSessionActive
                        ) {
                            Icon(
                                imageVector = Icons.Default.FastRewind,
                                contentDescription = "-${skipIntervalMs / 1000}s",
                                modifier = Modifier.size(28.dp),
                                tint = if (uiState.isSessionActive)
                                    Color.White
                                else
                                    Color.White.copy(alpha = 0.38f)
                            )
                        }

                        // Play / Pause toggle
                        IconButton(
                            onClick = {
                                if (uiState.isPlaying) viewModel.pause() else viewModel.resume()
                            },
                            enabled = uiState.isSessionActive,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (uiState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(36.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.dp
                                    )
                                }
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (uiState.isBuffering) "Buffering" else if (uiState.isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(if (uiState.isBuffering) 24.dp else 36.dp),
                                    tint = if (uiState.isSessionActive)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        Color.White.copy(alpha = 0.38f)
                                )
                            }
                        }

                        // Fast forward
                        IconButton(
                            onClick = { viewModel.seekRelative(skipIntervalMs) },
                            enabled = uiState.isSessionActive
                        ) {
                            Icon(
                                imageVector = Icons.Default.FastForward,
                                contentDescription = "+${skipIntervalMs / 1000}s",
                                modifier = Modifier.size(28.dp),
                                tint = if (uiState.isSessionActive)
                                    Color.White
                                else
                                    Color.White.copy(alpha = 0.38f)
                            )
                        }

                        // Stop
                        IconButton(
                            onClick = {
                                viewModel.stop()
                                navController.popBackStack()
                            },
                            enabled = uiState.isSessionActive
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop",
                                modifier = Modifier.size(28.dp),
                                tint = if (uiState.isSessionActive)
                                    MaterialTheme.colorScheme.error
                                else
                                    Color.White.copy(alpha = 0.38f)
                            )
                        }

                        // Add to queue
                        IconButton(
                            onClick = {
                                viewModel.addToQueue(uiState.currentUrl, uiState.currentTitle)
                            },
                            enabled = uiState.currentUrl.isNotEmpty()
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddToQueue,
                                contentDescription = "Add to queue",
                                modifier = Modifier.size(24.dp),
                                tint = if (uiState.currentUrl.isNotEmpty())
                                    Color.White
                                else
                                    Color.White.copy(alpha = 0.38f)
                            )
                        }

                        // Subtitles — opens SubtitlePanel bottom sheet
                        IconButton(onClick = { showSubtitlePanel = true }) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = "Subtitles",
                                modifier = Modifier.size(24.dp),
                                tint = Color.White
                            )
                        }

                        // Remote — navigate to RemoteScreen
                        IconButton(onClick = { navController.navigate(RemoteRoute) }) {
                            Icon(
                                imageVector = Icons.Default.Gamepad,
                                contentDescription = "Remote",
                                modifier = Modifier.size(24.dp),
                                tint = Color.White
                            )
                        }
                    }

                    // Play on phone — stops casting and opens local player at current position
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                val pos = viewModel.stopForLocalPlayback()
                                navController.navigate(
                                    LocalPlayerRoute(
                                        url = uiState.currentUrl,
                                        title = uiState.currentTitle,
                                        startPositionMs = pos
                                    )
                                )
                            },
                            enabled = uiState.isSessionActive
                        ) {
                            Icon(
                                Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("Play on phone", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Error display
                    if (uiState.error != null) {
                        Text(
                            text = "Error: ${uiState.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // Status bar padding overlay at top so content doesn't underlap status bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .align(Alignment.TopStart)
        )
    }

    // Subtitle panel bottom sheet — outside main layout so it overlays correctly
    if (showSubtitlePanel) {
        val player by viewModel.player.collectAsStateWithLifecycle()
        SubtitlePanel(
            onDismiss = { showSubtitlePanel = false },
            getPositionMs = { player?.currentPosition ?: 0L },
            isDlnaSession = selectedDevice?.protocol == CastProtocol.DLNA,
            pageUrl = uiState.pageTitle
        )
    }
}

