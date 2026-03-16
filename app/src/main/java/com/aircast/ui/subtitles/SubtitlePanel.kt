package com.aircast.ui.subtitles

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitlePanel(
    onDismiss: () -> Unit,
    getPositionMs: () -> Long,
    isDlnaSession: Boolean,
    pageUrl: String = "",
    viewModel: SubtitleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(isDlnaSession) { viewModel.setDlnaWarning(isDlnaSession) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.loadSubtitleFromUri(it, getPositionMs) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Subtitles, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Subtitles", style = MaterialTheme.typography.titleLarge)
            }

            Spacer(Modifier.height(16.dp))

            // DLNA warning — subtitles only work on Chromecast
            if (uiState.showDlnaWarning) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        "Subtitles are only supported on Chromecast in this version.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(Modifier.height(12.dp))
                return@Column
            }

            // Load from file button
            OutlinedButton(
                onClick = { filePicker.launch("*/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Load subtitle file (SRT / VTT / ASS)")
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            // OpenSubtitles search
            Text("Search OpenSubtitles", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                placeholder = { Text("Movie or show title\u2026") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (uiState.isLoading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (uiState.searchResults.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 180.dp)) {
                    items(uiState.searchResults) { result ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    result.fileName.ifBlank { result.release },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(
                                    "${result.language.uppercase()} \u2022 ${result.downloadCount} downloads",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            modifier = Modifier.clickable {
                                viewModel.loadOpenSubtitlesResult(result.fileId, getPositionMs)
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }

            if (uiState.hasSubtitles) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Text(
                    "Sync Offset: ${uiState.offsetMs}ms",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { viewModel.adjustSyncOffset(-500) }) { Text("-500ms") }
                    TextButton(onClick = { viewModel.adjustSyncOffset(-100) }) { Text("-100ms") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { viewModel.adjustSyncOffset(100) }) { Text("+100ms") }
                    TextButton(onClick = { viewModel.adjustSyncOffset(500) }) { Text("+500ms") }
                }

                // Save offset for this domain so it auto-applies next time
                if (pageUrl.isNotBlank()) {
                    TextButton(
                        onClick = { viewModel.saveDomainOffset(pageUrl) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Remember offset for this site", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    "Font Size: ${uiState.style.fontSizeSp}sp",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = uiState.style.fontSizeSp.toFloat(),
                    onValueChange = { viewModel.updateStyle(uiState.style.copy(fontSizeSp = it.toInt())) },
                    valueRange = 16f..56f,
                    steps = 19,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Text(
                    "Position (0=bottom, 1=top): ${String.format("%.2f", uiState.style.positionY)}",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = uiState.style.positionY,
                    onValueChange = { viewModel.updateStyle(uiState.style.copy(positionY = it)) },
                    valueRange = 0.02f..0.95f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
