package com.aircast.ui.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToQueue
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.aircast.domain.model.CastProtocol
import com.aircast.ui.subtitles.SubtitlePanel
import com.aircast.ui.theme.GlassSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastControlScreen(
    navController: NavController,
    viewModel: CastViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resumeEntry by viewModel.resumeEntry.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepTimerRemaining.collectAsStateWithLifecycle()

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
    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()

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

    GlassSurface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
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
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Now Casting",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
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
                                MaterialTheme.colorScheme.onSurface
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
                        listOf(15L to "15 min", 30L to "30 min", 45L to "45 min", 60L to "60 min")
                            .forEach { (mins, label) ->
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

            Spacer(modifier = Modifier.height(48.dp))

            // Cast icon — large, centered
            Icon(
                imageVector = Icons.Default.Cast,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = if (uiState.isSessionActive)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Video title
            Text(
                text = if (uiState.isSessionActive) {
                    uiState.currentTitle.ifBlank { uiState.currentUrl }
                } else {
                    "No active cast session"
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Seek bar — only visible when session active and duration is known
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
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = formatMs(uiState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Playback controls — play/pause and stop
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play / Pause toggle
                IconButton(
                    onClick = {
                        if (uiState.isPlaying) viewModel.pause() else viewModel.resume()
                    },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(40.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                // Stop
                IconButton(
                    onClick = {
                        viewModel.stop()
                        navController.popBackStack()
                    },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop",
                        modifier = Modifier.size(40.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                // Add to queue — queues current URL so it plays again after current session ends
                IconButton(
                    onClick = {
                        viewModel.addToQueue(uiState.currentUrl, uiState.currentTitle)
                    },
                    enabled = uiState.currentUrl.isNotEmpty(),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddToQueue,
                        contentDescription = "Add to queue",
                        modifier = Modifier.size(28.dp),
                        tint = if (uiState.currentUrl.isNotEmpty())
                            MaterialTheme.colorScheme.onSurface
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }

                // Subtitles — opens SubtitlePanel bottom sheet
                IconButton(
                    onClick = { showSubtitlePanel = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = "Subtitles",
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Error display
            if (uiState.error != null) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Error: ${uiState.error}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Subtitle panel bottom sheet
    if (showSubtitlePanel) {
        val player by viewModel.player.collectAsStateWithLifecycle()
        SubtitlePanel(
            onDismiss = { showSubtitlePanel = false },
            getPositionMs = { player?.currentPosition ?: 0L },
            isDlnaSession = selectedDevice?.protocol == CastProtocol.DLNA
        )
    }
}

/** Format milliseconds as [h:]m:ss */
private fun formatMs(ms: Long): String {
    val totalSeconds = ms / 1_000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds)
    else String.format("%d:%02d", minutes, seconds)
}
