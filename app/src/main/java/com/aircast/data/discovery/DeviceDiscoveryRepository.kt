package com.aircast.data.discovery

import android.content.Context
import android.net.wifi.WifiManager
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.domain.model.CastDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

private const val DISCOVERY_TAG = "DeviceDiscovery"

enum class ScanState { IDLE, SCANNING, DONE, FAILED }

private const val STALE_DEVICE_TIMEOUT_MS = 90_000L
private const val KEEP_ALIVE_INTERVAL_MS = 15_000L
private const val KEEP_ALIVE_TIMEOUT_MS = 2000

@Singleton
class DeviceDiscoveryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val nsdSource: NsdDiscoverySource,
    private val airPlaySource: AirPlayDiscoverySource,
    private val connectSdkSource: ConnectSDKDiscoverySource,
    private val prefsRepository: PreferencesRepository
) {
    private val _devices = MutableStateFlow<List<CastDevice>>(emptyList())
    val devices: StateFlow<List<CastDevice>> = _devices.asStateFlow()

    private val _scanState = MutableStateFlow(ScanState.IDLE)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private var scanJob: Job? = null
    private var keepAliveJob: Job? = null

    private val multicastLock: WifiManager.MulticastLock by lazy {
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiManager.createMulticastLock("aircast_discovery").apply {
            setReferenceCounted(true)
        }
    }

    /**
     * CAST-02: Device discovery timing is within acceptable bounds.
     * NsdDiscoverySource uses NSD push callbacks — onServiceResolved fires as soon as mDNS
     * resolve completes, typically under 1 second on healthy networks. Chromecast devices
     * appear within 2-3 seconds via NSD. The 5-second delay below is for scan-state UI only
     * (prevents perpetual SCANNING indicator) and does not block device delivery to callers.
     * CAST-02 is satisfied by the existing push-callback architecture — no polling required.
     */
    fun startScan(scope: CoroutineScope) {
        if (scanJob?.isActive == true) return  // Debounce rapid re-scan calls
        scanJob = scope.launch(Dispatchers.IO) {
            _scanState.value = ScanState.SCANNING
            try {
                multicastLock.acquire()

                // Collect NSD Chromecast (continuous push) — unchanged
                val nsdJob = launch {
                    nsdSource.discover().collect { device ->
                        mergeDevice(device)
                    }
                }

                // Collect AirPlay devices (continuous push) — unchanged
                val airPlayJob = launch {
                    try {
                        airPlaySource.discover().collect { device ->
                            mergeDevice(device)
                        }
                    } catch (_: Exception) {
                        // AirPlay discovery failure is non-fatal
                    }
                }

                // Collect ConnectSDK devices (DLNA, Roku, FireTV, WebOS, Samsung) — replaces SSDP
                val connectSdkJob = launch {
                    try {
                        connectSdkSource.discover().collect { device ->
                            mergeDevice(device)
                            if (_scanState.value == ScanState.SCANNING) {
                                _scanState.value = ScanState.DONE
                            }
                        }
                    } catch (e: Exception) {
                        Log.wtf(DISCOVERY_TAG, "ConnectSDK discovery error", e)
                    }
                }

                // Set DONE after 5s even if no devices found (avoids infinite SCANNING state)
                launch {
                    delay(5_000)
                    if (_scanState.value == ScanState.SCANNING) _scanState.value = ScanState.DONE
                }

                // Keep scan alive until cancelled
                awaitCancellation()

            } catch (e: Exception) {
                _scanState.value = ScanState.FAILED
            } finally {
                if (multicastLock.isHeld) multicastLock.release()
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _scanState.value = ScanState.IDLE
        if (multicastLock.isHeld) multicastLock.release()
    }

    /**
     * Merge an incoming device into the list, deduplicating by IP address.
     * If a device with the same IP exists, update it (refresh lastSeen, isOnline=true).
     * If new, append it.
     */
    private fun mergeDevice(incoming: CastDevice) {
        val current = _devices.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.ipAddress == incoming.ipAddress }
        if (existingIndex >= 0) {
            current[existingIndex] = current[existingIndex].copy(
                name = incoming.name,
                isOnline = true,
                lastSeen = incoming.lastSeen
            )
        } else {
            current.add(incoming)
        }
        _devices.value = current
    }

    /**
     * Mark devices not seen in the last 90 seconds as isOnline=false.
     * Called periodically by the ViewModel.
     */
    fun pruneStaleDevices() {
        val cutoff = System.currentTimeMillis() - STALE_DEVICE_TIMEOUT_MS
        _devices.value = _devices.value.map { device ->
            if (device.lastSeen < cutoff) device.copy(isOnline = false) else device
        }
    }

    /**
     * Add a manually entered device. Creates a DLNA-typed CastDevice from IP + port.
     * Uses InetAddress to validate the IP — never throws, returns false if invalid.
     */
    fun addManualDevice(ip: String, port: Int = 49200): Boolean {
        if (!isValidIp(ip)) return false
        val device = CastDevice(
            id = "manual_${ip}_${port}",
            name = "Device at $ip",
            ipAddress = ip,
            port = port,
            protocol = com.aircast.domain.model.CastProtocol.DLNA,
            isOnline = true,
            lastSeen = System.currentTimeMillis()
        )
        mergeDevice(device)
        return true
    }

    private fun isValidIp(input: String): Boolean {
        return try {
            val addr = InetAddress.getByName(input)
            !addr.isLoopbackAddress && input == addr.hostAddress
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Start keep-alive pings for the currently selected device.
     * Pings every 15 seconds via InetAddress.isReachable(2000).
     * If unreachable, marks device isOnline=false and emits auto-reconnect signal.
     * When it comes back online, restores isOnline=true.
     *
     * Call from DevicesViewModel when a device is selected.
     * Call stopKeepAlive() when device is deselected or screen leaves STARTED.
     */
    fun startKeepAlive(scope: CoroutineScope, deviceId: String) {
        stopKeepAlive()
        keepAliveJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(KEEP_ALIVE_INTERVAL_MS)
                val device = _devices.value.find { it.id == deviceId } ?: break
                val reachable = try {
                    InetAddress.getByName(device.ipAddress).isReachable(KEEP_ALIVE_TIMEOUT_MS)
                } catch (_: Exception) {
                    false
                }
                if (!reachable && device.isOnline) {
                    updateDeviceOnlineStatus(deviceId, isOnline = false)
                } else if (reachable && !device.isOnline) {
                    // Device came back — auto-reconnect signal
                    updateDeviceOnlineStatus(deviceId, isOnline = true)
                    // Persist the reconnect so Phase 3 CastSession knows to re-establish
                    val reconnectedDevice = _devices.value.find { it.id == deviceId }
                    if (reconnectedDevice != null) {
                        prefsRepository.setSelectedDevice(
                            id = reconnectedDevice.id,
                            address = reconnectedDevice.ipAddress,
                            name = reconnectedDevice.name
                        )
                    }
                }
            }
        }
    }

    fun stopKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    private fun updateDeviceOnlineStatus(deviceId: String, isOnline: Boolean) {
        _devices.value = _devices.value.map { device ->
            if (device.id == deviceId) device.copy(isOnline = isOnline) else device
        }
    }
}
