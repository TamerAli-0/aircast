package com.aircast.data.discovery

import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.yinnho.upnpcast.DLNACast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SsdpDiscoverySource @Inject constructor() {

    companion object {
        private const val SCAN_TIMEOUT_MS = 5_000L
    }

    @Volatile
    private var deviceCache: List<DLNACast.Device> = emptyList()

    /**
     * Returns the cached [DLNACast.Device] whose address starts with [ip].
     * Used by DlnaProtocol to skip a re-scan on every cast attempt.
     */
    fun getDeviceByIp(ip: String): DLNACast.Device? =
        deviceCache.firstOrNull { it.address.startsWith(ip) }

    /**
     * One-shot DLNA device scan using UPnPCast.
     * MUST be called from a coroutine — DLNACast.search() suspends internally.
     * withContext(Dispatchers.IO) is an explicit contract — safe to call from any dispatcher.
     *
     * Returns empty list (never throws) so the repository can always merge results.
     */
    suspend fun scan(): List<CastDevice> = withContext(Dispatchers.IO) {
        try {
            val devices = DLNACast.search(timeout = SCAN_TIMEOUT_MS)
            deviceCache = devices
            devices.map { device ->
                // device.address is "ip:port" string e.g. "192.168.1.42:49200"
                val (ip, portStr) = parseAddress(device.address)
                CastDevice(
                    id = device.id ?: ip,
                    name = device.name ?: "DLNA Device",
                    ipAddress = ip,
                    port = portStr.toIntOrNull() ?: 49200,
                    protocol = CastProtocol.DLNA,
                    isOnline = true,
                    lastSeen = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            // SSDP can fail on mesh WiFi — return empty list, let manual IP entry handle it
            emptyList()
        }
    }

    private fun parseAddress(address: String): Pair<String, String> {
        val lastColon = address.lastIndexOf(':')
        return if (lastColon > 0) {
            address.substring(0, lastColon) to address.substring(lastColon + 1)
        } else {
            address to "49200"
        }
    }
}
