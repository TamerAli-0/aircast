package com.aircast.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers AirPlay devices via mDNS (_airplay._tcp).
 *
 * AirPlay devices advertise on port 7000 (Apple TV) or custom ports.
 * TXT records contain device capabilities (features, model, etc.)
 * but we only need IP + port for AirPlay v1 video casting.
 */
@Singleton
class AirPlayDiscoverySource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val SERVICE_TYPE = "_airplay._tcp"
    }

    fun discover(): Flow<CastDevice> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}

            override fun onServiceFound(service: NsdServiceInfo) {
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        val host = serviceInfo.host ?: return
                        val device = CastDevice(
                            id = "airplay_${host.hostAddress}_${serviceInfo.port}",
                            name = serviceInfo.serviceName ?: "AirPlay Device",
                            ipAddress = host.hostAddress ?: return,
                            port = serviceInfo.port,
                            protocol = CastProtocol.AIRPLAY,
                            isOnline = true,
                            lastSeen = System.currentTimeMillis()
                        )
                        trySend(device)
                    }

                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                })
            }

            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) { channel.close() }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                channel.close()
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)

        awaitClose {
            try { nsdManager.stopServiceDiscovery(discoveryListener) }
            catch (_: Exception) {}
        }
    }
}
