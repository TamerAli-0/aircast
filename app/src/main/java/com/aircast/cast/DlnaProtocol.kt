package com.aircast.cast

import com.aircast.data.discovery.SsdpDiscoverySource
import com.aircast.domain.model.CastDevice
import com.yinnho.upnpcast.DLNACast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ICastProtocol implementation for DLNA via UPnPCast.
 *
 * Uses a cache-first strategy to look up the UPnP Device object by IP address,
 * avoiding a costly 5s re-scan on every cast attempt.
 *
 * Note: DLNACast.init() is NOT called here — it is called once in AirCastApp.onCreate().
 */
@Singleton
class DlnaProtocol @Inject constructor(
    private val discoverySource: SsdpDiscoverySource
) : ICastProtocol {

    override val isAvailable: Boolean = true // DLNA needs no Play Services

    private val _isSessionActive = MutableStateFlow(false)
    override val isSessionActive: StateFlow<Boolean> = _isSessionActive

    // Internal scope — protocol outlives individual ViewModels.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var progressJob: Job? = null

    // Cached volume level (0.0–1.0); updated from polling loop and setVolume().
    private var cachedVolume: Float = 0.5f

    override suspend fun play(device: CastDevice, url: String, title: String) {
        val upnpDevice = discoverySource.getDeviceByIp(device.ipAddress)
            ?: run {
                // Cache miss: run a targeted 3s search (first cast after fresh launch or manual-IP device)
                val found = DLNACast.search(timeout = 3_000)
                found.firstOrNull { it.address.startsWith(device.ipAddress) }
            } ?: return // device not reachable

        val success = DLNACast.castToDevice(upnpDevice, url, title)
        _isSessionActive.value = success
        if (success) startProgressPolling()
    }

    override fun pause() {
        if (!_isSessionActive.value) return
        scope.launch { DLNACast.control(DLNACast.MediaAction.PAUSE) }
    }

    override fun resume() {
        if (!_isSessionActive.value) return
        scope.launch { DLNACast.control(DLNACast.MediaAction.PLAY) }
    }

    override fun seekTo(positionMs: Long) {
        if (!_isSessionActive.value) return
        scope.launch { DLNACast.seek(positionMs) }
    }

    override fun stop() {
        if (!_isSessionActive.value) return
        scope.launch {
            DLNACast.control(DLNACast.MediaAction.STOP)
            _isSessionActive.value = false
            progressJob?.cancel()
            progressJob = null
        }
    }

    override fun setVolume(level: Float) {
        if (!_isSessionActive.value) return
        val clamped = level.coerceIn(0f, 1f)
        cachedVolume = clamped
        val intLevel = (clamped * 100).toInt()
        scope.launch { DLNACast.setVolume(intLevel) }
    }

    override fun getVolume(): Float? = if (_isSessionActive.value) cachedVolume else null

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val state = DLNACast.getState()
                if (!state.isConnected) {
                    _isSessionActive.value = false
                    break
                }
                val vol = state.volume  // Int 0–100; may be 0 if device doesn't report it
                if (vol in 1..100) cachedVolume = vol / 100f
                delay(1_000)
            }
        }
    }
}
