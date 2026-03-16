package com.aircast.ui.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aircast.data.discovery.ScanState
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    viewModel: DevicesViewModel = hiltViewModel(),
    onDeviceSelected: (CastDevice?) -> Unit = {}
) {
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val selectedDeviceId by viewModel.selectedDeviceId.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val manualIpError by viewModel.manualIpError.collectAsStateWithLifecycle()

    var showManualIpSheet by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("49200") }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Devices",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (scanState == ScanState.SCANNING) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = { viewModel.scan() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Scan again")
                    }
                }
            }

            // Type filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DeviceTypeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = typeFilter == filter,
                        onClick = { viewModel.setTypeFilter(filter) },
                        label = {
                            Text(
                                text = when (filter) {
                                    DeviceTypeFilter.ALL -> "All"
                                    DeviceTypeFilter.TVS -> "TVs"
                                    DeviceTypeFilter.SPEAKERS -> "Speakers"
                                }
                            )
                        }
                    )
                }
            }

            // Device list or empty state
            if (devices.isEmpty() && scanState != ScanState.SCANNING) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        )
                        Text(
                            text = if (scanState == ScanState.FAILED) "Scan failed" else "No devices found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Make sure your TV and phone are on\nthe same Wi-Fi network",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(onClick = { viewModel.scan() }) {
                            Text("Scan again")
                        }
                        TextButton(onClick = { showManualIpSheet = true }) {
                            Text("Can't find your device? Enter IP manually")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)  // FAB clearance
                ) {
                    items(devices, key = { it.id }) { device ->
                        DeviceCard(
                            device = device,
                            isSelected = device.id == selectedDeviceId,
                            onClick = {
                                if (device.id == selectedDeviceId) {
                                    viewModel.deselectDevice()
                                    onDeviceSelected(null)
                                } else {
                                    viewModel.selectDevice(device)
                                    onDeviceSelected(device)
                                }
                            }
                        )
                    }
                }
            }
        }

        // FAB — manual IP entry
        FloatingActionButton(
            onClick = { showManualIpSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 80.dp)  // 80dp = bottom nav bar clearance
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add device manually")
        }
    }

    // Manual IP entry bottom sheet
    if (showManualIpSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showManualIpSheet = false
                viewModel.clearManualIpError()
                manualIp = ""
                manualPort = "49200"
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Add Device Manually",
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = {
                        manualIp = it
                        viewModel.clearManualIpError()
                    },
                    label = { Text("IP Address") },
                    placeholder = { Text("e.g. 192.168.1.100") },
                    isError = manualIpError != null,
                    supportingText = manualIpError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manualPort,
                    onValueChange = { manualPort = it },
                    label = { Text("Port (optional)") },
                    placeholder = { Text("49200") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = {
                        showManualIpSheet = false
                        viewModel.clearManualIpError()
                        manualIp = ""
                        manualPort = "49200"
                    }) { Text("Cancel") }
                    Button(onClick = {
                        viewModel.addManualDevice(manualIp, manualPort)
                        if (manualIpError == null) {
                            showManualIpSheet = false
                            manualIp = ""
                            manualPort = "49200"
                        }
                    }) { Text("Add Device") }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: CastDevice,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val hazeState = LocalHazeState.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .hazeEffect(state = hazeState) {
                backgroundColor = surfaceColor
                blurRadius = 20.dp
                tints = listOf(HazeTint(surfaceColor.copy(alpha = 0.55f)))
                noiseFactor = 0.10f
            },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp),
        border = if (isSelected) BorderStroke(2.dp, primaryColor) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = if (isSelected) primaryColor
                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp)
                )
                Column {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) primaryColor
                                else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${device.ipAddress}:${device.port} · ${device.protocol.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    if (device.protocol == CastProtocol.DLNA &&
                        device.name.contains("samsung", ignoreCase = true)) {
                        Text(
                            text = "Samsung 2019+ TVs may not support DLNA. Use Chromecast instead.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            Icon(
                imageVector = if (device.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                contentDescription = if (device.isOnline) "Online" else "Offline",
                tint = if (device.isOnline) primaryColor.copy(alpha = 0.7f)
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
