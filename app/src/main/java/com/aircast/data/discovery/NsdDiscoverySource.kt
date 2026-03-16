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

@Singleton
class NsdDiscoverySource @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val SERVICE_TYPE = "_googlecast._tcp"
    }

    fun discover(): Flow<CastDevice> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}

            override fun onServiceFound(service: NsdServiceInfo) {
                // CRITICAL: New ResolveListener instance per call — reusing causes FAILURE_ALREADY_ACTIVE (error 3)
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        val host = serviceInfo.host ?: return
                        val device = CastDevice(
                            id = serviceInfo.serviceName ?: host.hostAddress ?: return,
                            name = serviceInfo.serviceName ?: "Chromecast",
                            ipAddress = host.hostAddress ?: return,
                            port = serviceInfo.port,
                            protocol = CastProtocol.CHROMECAST,
                            isOnline = true,
                            lastSeen = System.currentTimeMillis()
                        )
                        trySend(device)
                    }

                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        // Log but do not close the channel — other devices may still resolve
                        // errorCode 3 = FAILURE_ALREADY_ACTIVE (ResolveListener reuse — should not happen here)
                    }
                })
            }

            override fun onServiceLost(service: NsdServiceInfo) {}

            override fun onDiscoveryStopped(serviceType: String) {
                channel.close()
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                channel.close(Exception("NSD discovery failed to start: errorCode=$errorCode"))
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)

        awaitClose {
            try {
                nsdManager.stopServiceDiscovery(discoveryListener)
            } catch (_: Exception) {
                // stopServiceDiscovery can throw if discovery never started — safe to ignore
            }
        }
    }
}
