package com.aircast.ui.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.discovery.DeviceDiscoveryRepository
import com.aircast.data.discovery.ScanState
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PRUNE_INTERVAL_MS = 60_000L

enum class DeviceTypeFilter { ALL, TVS, SPEAKERS }

@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val discoveryRepository: DeviceDiscoveryRepository,
    private val prefsRepository: PreferencesRepository
) : ViewModel() {

    private val _typeFilter = MutableStateFlow(DeviceTypeFilter.ALL)
    val typeFilter: StateFlow<DeviceTypeFilter> = _typeFilter.asStateFlow()

    val scanState: StateFlow<ScanState> = discoveryRepository.scanState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScanState.IDLE)

    val selectedDeviceId: StateFlow<String?> = prefsRepository.selectedDeviceId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Filtered device list: combine raw list with type filter
    val devices: StateFlow<List<CastDevice>> = combine(
        discoveryRepository.devices,
        _typeFilter
    ) { allDevices, filter ->
        // Deduplicate — SSDP and NSD can discover the same device with the same ID
        val dedupedDevices = allDevices.distinctBy { it.id }
        when (filter) {
            DeviceTypeFilter.ALL -> dedupedDevices
            DeviceTypeFilter.TVS -> dedupedDevices.filter { device ->
                device.protocol == CastProtocol.CHROMECAST ||
                device.protocol == CastProtocol.DLNA
            }
            DeviceTypeFilter.SPEAKERS -> dedupedDevices.filter { device ->
                // Chromecast Audio and Google Home identified by name heuristic
                // Phase 3 may refine this with Cast device capabilities
                device.protocol == CastProtocol.CHROMECAST &&
                (device.name.contains("speaker", ignoreCase = true) ||
                 device.name.contains("audio", ignoreCase = true) ||
                 device.name.contains("home", ignoreCase = true) ||
                 device.name.contains("mini", ignoreCase = true) ||
                 device.name.contains("nest", ignoreCase = true))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Manual IP entry state
    private val _manualIpError = MutableStateFlow<String?>(null)
    val manualIpError: StateFlow<String?> = _manualIpError.asStateFlow()

    init {
        // Clear stale device selection from last session — user must explicitly connect
        viewModelScope.launch { prefsRepository.clearSelectedDevice() }
        scan()
        // Prune stale devices every 60 seconds
        viewModelScope.launch {
            while (isActive) {
                delay(PRUNE_INTERVAL_MS)
                discoveryRepository.pruneStaleDevices()
            }
        }
    }

    fun scan() {
        discoveryRepository.startScan(viewModelScope)
    }

    fun setTypeFilter(filter: DeviceTypeFilter) {
        _typeFilter.value = filter
    }

    fun selectDevice(device: CastDevice) {
        viewModelScope.launch {
            prefsRepository.setSelectedDevice(
                id = device.id,
                address = device.ipAddress,
                name = device.name
            )
            // Start keep-alive pings for the selected device
            discoveryRepository.startKeepAlive(viewModelScope, device.id)
        }
    }

    fun deselectDevice() {
        viewModelScope.launch {
            prefsRepository.clearSelectedDevice()
            discoveryRepository.stopKeepAlive()
        }
    }

    fun addManualDevice(ip: String, port: String) {
        val portInt = port.toIntOrNull() ?: 49200
        val success = discoveryRepository.addManualDevice(ip.trim(), portInt)
        if (!success) {
            _manualIpError.value = "Invalid IP address"
        } else {
            _manualIpError.value = null
        }
    }

    fun clearManualIpError() {
        _manualIpError.value = null
    }

    override fun onCleared() {
        super.onCleared()
        discoveryRepository.stopScan()
        discoveryRepository.stopKeepAlive()
    }
}
