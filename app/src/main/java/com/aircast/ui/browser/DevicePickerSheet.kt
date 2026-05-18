package com.aircast.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.ui.devices.DevicesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerSheet(
    selectedDevice: CastDevice?,
    onDeviceSelected: (CastDevice) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val devicesViewModel: DevicesViewModel = hiltViewModel()
    val devices by devicesViewModel.devices.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Cast to device", style = MaterialTheme.typography.titleMedium)
                if (selectedDevice != null) {
                    TextButton(onClick = onDisconnect) { Text("Disconnect") }
                }
            }

            selectedDevice?.let { device ->
                val status = if (device.protocol == CastProtocol.DLNA) "Ready" else "Connected"
                ListItem(
                    headlineContent = { Text(device.name, color = MaterialTheme.colorScheme.primary) },
                    supportingContent = { Text("$status · ${device.protocol.name}") },
                    leadingContent = {
                        Icon(Icons.Default.CastConnected, null,
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    },
                    modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

            if (devices.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Tv, null, modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                    Spacer(Modifier.height(8.dp))
                    Text("No devices found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    Text("Make sure your TV is on the same WiFi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { devicesViewModel.scan() }) { Text("Scan again") }
                }
            } else {
                devices.forEach { device ->
                    val isCurrent = device.id == selectedDevice?.id
                    ListItem(
                        headlineContent = {
                            Text(device.name,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface)
                        },
                        supportingContent = { Text("${device.ipAddress} · ${device.protocol.name}") },
                        leadingContent = {
                            Icon(Icons.Default.Tv, null, modifier = Modifier.size(24.dp),
                                tint = if (isCurrent) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        },
                        modifier = Modifier.clickable {
                            onDeviceSelected(device)
                            devicesViewModel.selectDevice(device)
                            onDismiss()
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
