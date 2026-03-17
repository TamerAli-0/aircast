package com.aircast.cast

import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages simultaneous casting to multiple devices (ADV-02).
 *
 * Each active session is tracked independently. The primary session
 * (first device) controls the Now Playing UI; secondary sessions
 * just play the same URL on their respective devices.
 *
 * Usage:
 *   multiCastManager.addTarget(device)
 *   multiCastManager.castToAll(url, title, scope)
 *   multiCastManager.stopAll()
 */
data class CastTarget(
    val device: CastDevice,
    val isActive: Boolean = false,
    val error: String? = null
)

@Singleton
class MultiCastManager @Inject constructor(
    private val chromecastProtocol: ChromecastProtocol,
    private val dlnaProtocol: DlnaProtocol,
    private val airPlayProtocol: AirPlayProtocol
) {
    private val _targets = MutableStateFlow<List<CastTarget>>(emptyList())
    val targets: StateFlow<List<CastTarget>> = _targets.asStateFlow()

    val isMultiCastActive: Boolean
        get() = _targets.value.count { it.isActive } > 1

    fun addTarget(device: CastDevice) {
        val current = _targets.value.toMutableList()
        if (current.none { it.device.id == device.id }) {
            current.add(CastTarget(device = device))
            _targets.value = current
        }
    }

    fun removeTarget(deviceId: String) {
        _targets.value = _targets.value.filter { it.device.id != deviceId }
    }

    fun clearTargets() {
        _targets.value = emptyList()
    }

    /**
     * Cast [url] to all registered targets simultaneously.
     * Each target uses its own protocol based on device type.
     */
    fun castToAll(url: String, title: String, scope: CoroutineScope) {
        val current = _targets.value
        current.forEach { target ->
            scope.launch {
                try {
                    val protocol = protocolFor(target.device)
                    protocol.play(target.device, url, title)
                    updateTarget(target.device.id) { it.copy(isActive = true, error = null) }
                } catch (e: Exception) {
                    updateTarget(target.device.id) {
                        it.copy(isActive = false, error = e.message?.take(50))
                    }
                }
            }
        }
    }

    fun stopAll() {
        _targets.value.forEach { target ->
            try {
                protocolFor(target.device).stop()
            } catch (_: Exception) {}
        }
        _targets.value = _targets.value.map { it.copy(isActive = false) }
    }

    private fun protocolFor(device: CastDevice): ICastProtocol = when (device.protocol) {
        CastProtocol.CHROMECAST -> chromecastProtocol
        CastProtocol.DLNA -> dlnaProtocol
        CastProtocol.AIRPLAY -> airPlayProtocol
        // Phase 18 ConnectSDK protocols — full implementations added in Plans 18-02..18-06
        CastProtocol.ROKU,
        CastProtocol.FIRE_TV,
        CastProtocol.WEBOS,
        CastProtocol.SAMSUNG -> dlnaProtocol
    }

    private fun updateTarget(deviceId: String, transform: (CastTarget) -> CastTarget) {
        _targets.value = _targets.value.map {
            if (it.device.id == deviceId) transform(it) else it
        }
    }
}
