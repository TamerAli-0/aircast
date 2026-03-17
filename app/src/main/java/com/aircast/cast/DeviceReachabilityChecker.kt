package com.aircast.cast

import com.aircast.domain.model.CastProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.inject.Inject
import javax.inject.Singleton

private const val REACHABILITY_TIMEOUT_MS = 3000
private const val CHROMECAST_PORT = 8008
private const val DEFAULT_DLNA_PORT = 49200

@Singleton
class DeviceReachabilityChecker @Inject constructor() {

    /**
     * Verify a device is reachable on the network via ICMP, falling back to TCP.
     * Runs on IO dispatcher — safe to call from any scope.
     */
    suspend fun isReachable(ipAddress: String, port: Int, protocol: CastProtocol): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val addr = InetAddress.getByName(ipAddress)
                if (addr.isReachable(REACHABILITY_TIMEOUT_MS)) return@withContext true

                // ICMP blocked — fall back to TCP connect on the device's control port
                val tcpPort = when {
                    protocol == CastProtocol.CHROMECAST -> CHROMECAST_PORT
                    port > 0 -> port
                    else -> DEFAULT_DLNA_PORT
                }
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ipAddress, tcpPort), REACHABILITY_TIMEOUT_MS)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

    /**
     * Heuristic: devices at x.x.x.1 or with router-like names are likely gateways,
     * not media renderers. DLNA discovery picks them up because routers often run
     * UPnP media servers for USB storage sharing.
     */
    fun isLikelyRouter(name: String, ipAddress: String): Boolean =
        ipAddress.endsWith(".1") ||
            name.contains("IAD", ignoreCase = true) ||
            name.contains("Gateway", ignoreCase = true) ||
            name.contains("Router", ignoreCase = true)
}
