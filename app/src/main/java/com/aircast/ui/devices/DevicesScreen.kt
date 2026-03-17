package com.aircast.ui.devices

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Speaker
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aircast.data.discovery.ScanState
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol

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

            // Device list or empty state — wrapped in pull-to-refresh
            PullToRefreshBox(
                isRefreshing = scanState == ScanState.SCANNING,
                onRefresh = { viewModel.scan() },
                modifier = Modifier.weight(1f)
            ) {
                if (devices.isEmpty() && scanState != ScanState.SCANNING) {
                    // Empty state
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val isSpeakerTab = typeFilter == DeviceTypeFilter.SPEAKERS
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeakerTab) Icons.Default.Speaker else Icons.Default.Tv,
                                contentDescription = null,
                                modifier = Modifier.size(72.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            )
                            Text(
                                text = if (scanState == ScanState.FAILED) "Scan failed"
                                       else if (isSpeakerTab) "No speakers found"
                                       else "No devices found",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isSpeakerTab)
                                    "Make sure your speaker and phone are on\nthe same Wi-Fi network"
                                else
                                    "Make sure your TV and phone are on\nthe same Wi-Fi network",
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
                        modifier = Modifier.fillMaxSize(),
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
        }

        // FAB — manual IP entry
        FloatingActionButton(
            onClick = { showManualIpSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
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
                // Help tips
                Text(
                    text = "How to find your TV's IP address:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "• Samsung: Settings → General → Network → Network Status\n" +
                           "• LG: Settings → Network → Wi-Fi Connection → Advanced\n" +
                           "• Xiaomi/Mi TV: Settings → Network & Internet → Wi-Fi → Connected network\n" +
                           "• Sony: Settings → Network → Network setup → View network status\n\n" +
                           "Both your phone and TV must be on the same Wi-Fi network.\n" +
                           "Port is usually 49200 — leave it as default unless you know otherwise.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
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
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = surfaceColor.copy(alpha = 0.85f)),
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
                    // Clean raw mDNS names for display
                    val displayName = device.name.let { n ->
                        if (n.length > 20 && n.contains("-")) {
                            val parts = n.split("-")
                            if (parts.size >= 2) "${parts[0]}-${parts[1]}" else n.take(20)
                        } else n
                    }
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) primaryColor
                                else MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = "${device.ipAddress}:${device.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        ProtocolBadge(protocol = device.protocol, protocolLabel = device.protocolLabel)
                    }
                    // Router/gateway warning
                    val isLikelyRouter = device.ipAddress.endsWith(".1") ||
                        device.name.contains("IAD", ignoreCase = true) ||
                        device.name.contains("Gateway", ignoreCase = true) ||
                        device.name.contains("Router", ignoreCase = true)
                    if (isLikelyRouter && device.protocol == CastProtocol.DLNA) {
                        Text(
                            text = "This looks like a router — it can't play video",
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

@Composable
private fun ProtocolBadge(protocol: CastProtocol, protocolLabel: String) {
    val label = protocolLabel.ifEmpty {
        when (protocol) {
            CastProtocol.CHROMECAST -> "Cast"
            CastProtocol.DLNA       -> "DLNA"
            CastProtocol.AIRPLAY    -> "AirPlay"
            CastProtocol.ROKU       -> "Roku"
            CastProtocol.FIRE_TV    -> "Fire TV"
            CastProtocol.WEBOS      -> "WebOS"
            CastProtocol.SAMSUNG    -> "Samsung"
        }
    }
    val (bgColor, textColor) = when (protocol) {
        CastProtocol.CHROMECAST -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) to
                                   MaterialTheme.colorScheme.primary
        CastProtocol.DLNA       -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f) to
                                   MaterialTheme.colorScheme.secondary
        CastProtocol.AIRPLAY    -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f) to
                                   MaterialTheme.colorScheme.tertiary
        CastProtocol.ROKU       -> androidx.compose.ui.graphics.Color(0xFF662D91).copy(alpha = 0.2f) to
                                   androidx.compose.ui.graphics.Color(0xFF662D91)
        CastProtocol.FIRE_TV    -> androidx.compose.ui.graphics.Color(0xFFFF9900).copy(alpha = 0.2f) to
                                   androidx.compose.ui.graphics.Color(0xFFFF9900)
        CastProtocol.WEBOS      -> androidx.compose.ui.graphics.Color(0xFFAC0535).copy(alpha = 0.2f) to
                                   androidx.compose.ui.graphics.Color(0xFFAC0535)
        CastProtocol.SAMSUNG    -> androidx.compose.ui.graphics.Color(0xFF1428A0).copy(alpha = 0.2f) to
                                   androidx.compose.ui.graphics.Color(0xFF1428A0)
    }
    Box(
        modifier = Modifier
            .background(
                color = bgColor,
                shape = RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}
