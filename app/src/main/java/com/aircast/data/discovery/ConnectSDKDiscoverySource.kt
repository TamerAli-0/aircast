package com.aircast.data.discovery

import android.util.Log
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.connectsdk.device.ConnectableDevice
import com.connectsdk.discovery.DiscoveryManager
import com.connectsdk.discovery.DiscoveryManagerListener
import com.connectsdk.service.command.ServiceCommandError
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ConnectSDKDiscovery"

@Singleton
class ConnectSDKDiscoverySource @Inject constructor() {

    companion object {
        /**
         * Keyed by ConnectableDevice.id → used by CastViewModel to call
         * ConnectSDKProtocol.setDevice() when user selects a non-Chromecast device.
         */
        val deviceRegistry = java.util.concurrent.ConcurrentHashMap<String, ConnectableDevice>()
    }

    fun discover(): Flow<CastDevice> = callbackFlow {
        val listener = object : DiscoveryManagerListener {
            override fun onDeviceAdded(manager: DiscoveryManager, device: ConnectableDevice) {
                Log.wtf(TAG, "onDeviceAdded: ${device.friendlyName} @ ${device.ipAddress}")
                deviceRegistry[device.id] = device
                trySend(device.toCastDevice())
            }

            override fun onDeviceUpdated(manager: DiscoveryManager, device: ConnectableDevice) {
                deviceRegistry[device.id] = device
                trySend(device.toCastDevice())
            }

            override fun onDeviceRemoved(manager: DiscoveryManager, device: ConnectableDevice) {
                Log.wtf(TAG, "onDeviceRemoved: ${device.friendlyName}")
                deviceRegistry.remove(device.id)
                // DeviceDiscoveryRepository.pruneStaleDevices() handles removal from UI list
            }

            override fun onDiscoveryFailed(manager: DiscoveryManager, error: ServiceCommandError?) {
                Log.wtf(TAG, "onDiscoveryFailed: ${error?.message}")
            }
        }

        DiscoveryManager.getInstance().addListener(listener)
        DiscoveryManager.getInstance().start()
        Log.wtf(TAG, "ConnectSDK discovery started")

        awaitClose {
            DiscoveryManager.getInstance().removeListener(listener)
            Log.wtf(TAG, "ConnectSDK discovery listener removed")
        }
    }

    private fun ConnectableDevice.toCastDevice(): CastDevice {
        val (protocol, label) = resolveProtocol(this)
        return CastDevice(
            id = "csdk_${id}",
            name = friendlyName ?: ipAddress ?: "Unknown Device",
            ipAddress = ipAddress ?: "",
            port = 49200,  // ConnectSDK handles port internally; 49200 is DLNA default
            protocol = protocol,
            protocolLabel = label,
            isOnline = true,
            lastSeen = System.currentTimeMillis()
        )
    }

    private fun resolveProtocol(device: ConnectableDevice): Pair<CastProtocol, String> {
        val serviceNames = device.getServices()?.mapNotNull { it?.getServiceName() } ?: emptyList()
        return when {
            serviceNames.any { it.contains("webOS", ignoreCase = true) } ->
                CastProtocol.WEBOS to "WebOS"
            serviceNames.any { it.contains("FireTV", ignoreCase = true) } ->
                CastProtocol.FIRE_TV to "Fire TV"
            serviceNames.any { it.contains("Roku", ignoreCase = true) } ->
                CastProtocol.ROKU to "Roku"
            serviceNames.any { it.contains("DIAL", ignoreCase = true) } ->
                CastProtocol.SAMSUNG to "Samsung"
            else ->
                CastProtocol.DLNA to "DLNA"
        }
    }
}
