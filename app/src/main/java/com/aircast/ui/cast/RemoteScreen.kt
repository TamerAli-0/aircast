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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.navigation.NavController
import com.aircast.ui.theme.GlassSurface

/**
 * Traditional D-pad remote control screen.
 *
 * An alternative to GestureTouchpad for users who prefer explicit buttons.
 * All actions route to the same CastViewModel methods used everywhere else.
 *
 * Note: "D-pad" here means playback navigation (seek back/forward, play/pause, volume).
 * Chromecast and DLNA do not support TV cursor navigation, so directional arrow buttons
 * are not included — they would be silent no-ops and confuse users.
 */
@Composable
fun RemoteScreen(
    navController: NavController,
    viewModel: CastViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    GlassSurface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        Icons.Default.ArrowBack, contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Remote",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                // Balance the back button
                Spacer(modifier = Modifier.size(48.dp))
            }

            // Title of currently casting media
            Text(
                text = uiState.currentTitle.ifBlank { "Nothing casting" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Seek row: -30s, -10s, play/pause, +10s, +30s
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // -30s
                IconButton(
                    onClick = { viewModel.seekRelative(-30_000L) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.FastRewind, contentDescription = "-30s",
                        modifier = Modifier.size(32.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                // -10s
                IconButton(
                    onClick = { viewModel.seekRelative(-10_000L) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(
                        "-10s", style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                // Play / Pause
                IconButton(
                    onClick = {
                        if (uiState.isPlaying) viewModel.pause() else viewModel.resume()
                    },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(44.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                // +10s
                IconButton(
                    onClick = { viewModel.seekRelative(10_000L) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(
                        "+10s", style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                // +30s
                IconButton(
                    onClick = { viewModel.seekRelative(30_000L) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.FastForward, contentDescription = "+30s",
                        modifier = Modifier.size(32.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            }

            // Volume row
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.setVolume((uiState.volumeLevel - 0.1f).coerceAtLeast(0f)) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.VolumeDown, contentDescription = "Volume down",
                        modifier = Modifier.size(32.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
                Text(
                    text = "${(uiState.volumeLevel * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = { viewModel.setVolume((uiState.volumeLevel + 0.1f).coerceAtMost(1f)) },
                    enabled = uiState.isSessionActive,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.VolumeUp, contentDescription = "Volume up",
                        modifier = Modifier.size(32.dp),
                        tint = if (uiState.isSessionActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            }

            // Stop button
            IconButton(
                onClick = {
                    viewModel.stop()
                    navController.popBackStack()
                },
                enabled = uiState.isSessionActive,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    Icons.Default.Stop, contentDescription = "Stop",
                    modifier = Modifier.size(32.dp),
                    tint = if (uiState.isSessionActive)
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
