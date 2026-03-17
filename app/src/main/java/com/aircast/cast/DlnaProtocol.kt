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
import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "DlnaProtocol"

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

    /** Last error message — read by CastViewModel to show in UI */
    var lastError: String? = null
        private set

    override suspend fun play(device: CastDevice, url: String, title: String) {
        lastError = null
        Log.wtf(TAG, "play() device=${device.name} ip=${device.ipAddress} url=${url.take(100)}")

        val upnpDevice = discoverySource.getDeviceByIp(device.ipAddress)
            ?: run {
                Log.wtf(TAG, "Cache miss for ${device.ipAddress}, searching 3s...")
                val found = DLNACast.search(timeout = 5_000)
                Log.wtf(TAG, "Search found ${found.size} devices: ${found.map { it.name }}")
                found.firstOrNull { it.address.startsWith(device.ipAddress) }
            }

        if (upnpDevice == null) {
            lastError = "Can't reach ${device.name} — make sure TV is on and on the same WiFi"
            Log.wtf(TAG, "Device not found: ${device.ipAddress}")
            _isSessionActive.value = false
            return
        }

        Log.wtf(TAG, "Casting to ${upnpDevice.name} at ${upnpDevice.address}")
        val success = try {
            DLNACast.castToDevice(upnpDevice, url, title)
        } catch (e: Exception) {
            Log.wtf(TAG, "castToDevice threw", e)
            lastError = "Cast failed: ${e.message?.take(80)}"
            false
        }
        Log.wtf(TAG, "castToDevice result: $success")

        if (!success && lastError == null) {
            lastError = if (url.startsWith("https://", ignoreCase = true)) {
                "Cast failed — your TV may not support HTTPS streams. Try a different video source."
            } else {
                "Cast failed — TV rejected the stream"
            }
        }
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
            var retryCount = 0
            val maxRetries = 3
            val backoffDelays = longArrayOf(1_000L, 2_000L, 4_000L)

            while (isActive) {
                val state = try {
                    DLNACast.getState()
                } catch (e: Exception) {
                    Log.wtf(TAG, "getState() threw during poll", e)
                    null
                }

                if (state == null || !state.isConnected) {
                    // Network failure — retry with backoff
                    retryCount++
                    if (retryCount > maxRetries) {
                        Log.wtf(TAG, "DLNA session lost after $maxRetries retries — ending session")
                        _isSessionActive.value = false
                        break
                    }
                    val backoffMs = backoffDelays[retryCount.coerceAtMost(backoffDelays.size) - 1]
                    Log.wtf(TAG, "DLNA poll failed (retry $retryCount/$maxRetries), backing off ${backoffMs}ms")
                    delay(backoffMs)
                    continue
                }

                // End session on intentional end states (NOT retried)
                if (state.playbackState == DLNACast.PlaybackState.STOPPED ||
                    state.playbackState == DLNACast.PlaybackState.ERROR) {
                    Log.wtf(TAG, "DLNA playback ${state.playbackState} — ending session")
                    _isSessionActive.value = false
                    break
                }

                // Success — reset retry counter
                retryCount = 0

                val vol = state.volume  // Int 0–100; may be 0 if device doesn't report it
                if (vol in 1..100) cachedVolume = vol / 100f
                delay(1_000)
            }
        }
    }
}
