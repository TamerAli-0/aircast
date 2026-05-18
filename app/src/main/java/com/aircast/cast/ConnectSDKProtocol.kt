package com.aircast.cast

import android.content.Context
import android.util.Log
import com.aircast.domain.model.CastDevice
import com.connectsdk.core.MediaInfo
import com.connectsdk.device.ConnectableDevice
import com.connectsdk.device.ConnectableDeviceListener
import com.connectsdk.service.DeviceService
import com.connectsdk.service.capability.MediaPlayer
import com.connectsdk.service.command.ServiceCommandError
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private const val TAG = "ConnectSDKProtocol"
private const val CONNECT_TIMEOUT_MS = 10_000L

@Singleton
class ConnectSDKProtocol @Inject constructor(
    @ApplicationContext private val context: Context
) : ICastProtocol {

    override val isAvailable: Boolean = true

    private val _isSessionActive = MutableStateFlow(false)
    override val isSessionActive: StateFlow<Boolean> = _isSessionActive

    // Internal scope — protocol is @Singleton, outlives individual ViewModels.
    @Suppress("unused")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // The ConnectableDevice currently being used for casting. Set before play() is called.
    @Volatile private var currentDevice: ConnectableDevice? = null

    /** Last error text — read by CastViewModel for UI display */
    var lastError: String? = null
        private set

    /**
     * Attach a ConnectableDevice to this protocol instance before calling play().
     * Called by CastViewModel after resolving the device from DiscoveryManager.
     */
    fun setDevice(device: ConnectableDevice) {
        currentDevice?.takeIf { it !== device }?.disconnect()
        currentDevice = device
    }

    override suspend fun play(castDevice: CastDevice, url: String, title: String) {
        lastError = null
        val connectableDevice = currentDevice
        if (connectableDevice == null) {
            lastError = "No ConnectSDK device — call setDevice() before play()"
            Log.wtf(TAG, lastError)
            return
        }

        Log.wtf(TAG, "play() device=${castDevice.name} url=${url.take(80)}")

        // Connect and wait for onDeviceReady callback
        val ready = try {
            withTimeout(CONNECT_TIMEOUT_MS) {
                connectAndWait(connectableDevice)
            }
        } catch (e: Exception) {
            lastError = "Connection timed out for ${castDevice.name}"
            Log.wtf(TAG, lastError, e)
            _isSessionActive.value = false
            return
        }

        if (!ready) {
            lastError = "Failed to connect to ${castDevice.name}"
            _isSessionActive.value = false
            return
        }

        // Acquire MediaPlayer capability from the connected device
        val mediaPlayer = connectableDevice.getMediaPlayer()
        if (mediaPlayer == null) {
            lastError = "${castDevice.name} does not support MediaPlayer"
            Log.wtf(TAG, lastError)
            _isSessionActive.value = false
            return
        }

        // Determine MIME type from URL
        val mimeType = when {
            url.contains(".m3u8", ignoreCase = true) -> "application/x-mpegurl"
            url.contains(".mp4", ignoreCase = true) -> "video/mp4"
            url.contains(".mkv", ignoreCase = true) -> "video/x-matroska"
            url.contains(".webm", ignoreCase = true) -> "video/webm"
            else -> "video/mp4"
        }

        val mediaInfo = MediaInfo.Builder(url, mimeType)
            .setTitle(title)
            .setDescription("")
            .build()

        // Launch playMedia — ConnectSDK is callback-based; fire and handle result
        mediaPlayer.playMedia(mediaInfo, false, object : MediaPlayer.LaunchListener {
            override fun onSuccess(result: MediaPlayer.MediaLaunchObject?) {
                Log.wtf(TAG, "playMedia onSuccess")
                _isSessionActive.value = true
            }
            override fun onError(error: ServiceCommandError?) {
                lastError = "Cast failed: ${error?.message ?: "unknown error"}"
                Log.wtf(TAG, "playMedia onError: $lastError")
                _isSessionActive.value = false
            }
        })
    }

    override fun pause() {
        if (!_isSessionActive.value) return
        currentDevice?.getMediaControl()?.pause(null)
    }

    override fun resume() {
        if (!_isSessionActive.value) return
        currentDevice?.getMediaControl()?.play(null)
    }

    override fun seekTo(positionMs: Long) {
        if (!_isSessionActive.value) return
        currentDevice?.getMediaControl()?.seek(positionMs, null)
    }

    override fun stop() {
        if (!_isSessionActive.value) return
        currentDevice?.getMediaControl()?.stop(null)
        currentDevice?.disconnect()
        _isSessionActive.value = false
    }

    override fun setVolume(level: Float) {
        if (!_isSessionActive.value) return
        val clamped = level.coerceIn(0f, 1f)
        currentDevice?.getVolumeControl()?.setVolume(clamped, null)
    }

    override fun getVolume(): Float? = null  // VolumeControl.getVolume is async; skip for now

    /**
     * Connect to a ConnectableDevice and suspend until onDeviceReady fires.
     * Returns true if ready, false if connection failed.
     */
    private suspend fun connectAndWait(device: ConnectableDevice): Boolean =
        suspendCancellableCoroutine { cont ->
            val listener = object : ConnectableDeviceListener {
                override fun onDeviceReady(d: ConnectableDevice) {
                    Log.wtf(TAG, "onDeviceReady: ${d.friendlyName}")
                    device.removeListener(this)
                    if (cont.isActive) cont.resume(true)
                }
                override fun onDeviceDisconnected(d: ConnectableDevice) {
                    Log.wtf(TAG, "onDeviceDisconnected: ${d.friendlyName}")
                    _isSessionActive.value = false
                    device.removeListener(this)
                    if (cont.isActive) cont.resume(false)
                }
                override fun onPairingRequired(
                    d: ConnectableDevice,
                    service: DeviceService?,
                    pairingType: DeviceService.PairingType?
                ) {
                    Log.wtf(TAG, "onPairingRequired: ${d.friendlyName} — pairing not handled")
                }
                override fun onCapabilityUpdated(
                    d: ConnectableDevice,
                    added: List<String>?,
                    removed: List<String>?
                ) {}
                override fun onConnectionFailed(d: ConnectableDevice, error: ServiceCommandError?) {
                    Log.wtf(TAG, "onConnectionFailed: ${d.friendlyName} ${error?.message}")
                    device.removeListener(this)
                    if (cont.isActive) cont.resume(false)
                }
            }
            device.addListener(listener)
            device.connect()
            cont.invokeOnCancellation {
                device.removeListener(listener)
            }
        }
}
