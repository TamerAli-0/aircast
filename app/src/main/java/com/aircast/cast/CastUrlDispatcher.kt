package com.aircast.cast

import android.util.Log
import com.aircast.cast.AirPlayProtocol
import com.aircast.cast.CastSessionManager
import com.aircast.cast.ConnectSDKProtocol
import com.aircast.cast.ChromecastProtocol
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.proxy.MediaProxyServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "CastUrlDispatcher"

/**
 * Handles URL proxying and protocol-specific cast dispatch.
 *
 * Extracted from CastSessionCoordinator to keep each class under 200 lines.
 * CastSessionCoordinator delegates all castUrl() calls here.
 */
@Singleton
class CastUrlDispatcher @Inject constructor(
    private val mediaProxyServer: MediaProxyServer,
    private val airPlayProtocol: AirPlayProtocol,
    private val connectSdkProtocol: ConnectSDKProtocol,
    private val castSessionManager: CastSessionManager
) {

    private var _proxyEnabled: Boolean = true

    fun proxyEnabled(enabled: Boolean) {
        _proxyEnabled = enabled
    }

    fun proxyUrl(url: String, mimeType: String? = null): String {
        if (!_proxyEnabled) return url
        if (mediaProxyServer.isProxyUrl(url)) return url
        return mediaProxyServer.register(url, mimeType = mimeType)
    }

    fun castUrl(
        scope: CoroutineScope,
        selectedDevice: CastDevice?,
        url: String,
        title: String,
        pageTitle: String = title,
        mimeType: String? = null,
        startPositionMs: Long = 0L,
        onStateUpdate: (CastUrlResult) -> Unit
    ) {
        val device = selectedDevice
        Log.wtf(TAG, "castUrl: device=${device?.name} protocol=${device?.protocol} url=${url.take(80)}")

        val proxiedUrl = proxyUrl(url, mimeType)

        when (device?.protocol) {
            CastProtocol.AIRPLAY   -> castViaAirPlay(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.DLNA      -> castViaCsdk(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.ROKU      -> castViaCsdk(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.FIRE_TV   -> castViaCsdk(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.WEBOS     -> castViaCsdk(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.SAMSUNG   -> castViaCsdk(scope, device, proxiedUrl, title, startPositionMs, onStateUpdate)
            else -> castViaChromecast(device, proxiedUrl, title, pageTitle, mimeType, startPositionMs, onStateUpdate)
        }
    }

    private fun castViaAirPlay(
        scope: CoroutineScope,
        device: CastDevice,
        url: String,
        title: String,
        startPositionMs: Long,
        onStateUpdate: (CastUrlResult) -> Unit
    ) {
        scope.launch {
            airPlayProtocol.play(device, url, title)
            onStateUpdate(
                CastUrlResult(
                    currentUrl = url, currentTitle = title,
                    isSessionActive = airPlayProtocol.isSessionActive.value,
                    isPlaying = airPlayProtocol.isSessionActive.value,
                    error = null
                )
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                airPlayProtocol.seekTo(startPositionMs)
            }
        }
    }

    private fun castViaCsdk(
        scope: CoroutineScope,
        device: CastDevice,
        url: String,
        title: String,
        startPositionMs: Long,
        onStateUpdate: (CastUrlResult) -> Unit
    ) {
        scope.launch {
            connectSdkProtocol.play(device, url, title)
            onStateUpdate(
                CastUrlResult(
                    currentUrl = url, currentTitle = title,
                    isSessionActive = connectSdkProtocol.isSessionActive.value,
                    isPlaying = connectSdkProtocol.isSessionActive.value,
                    error = connectSdkProtocol.lastError
                )
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                connectSdkProtocol.seekTo(startPositionMs)
            }
        }
    }

    private fun castViaChromecast(
        device: CastDevice?,
        url: String,
        title: String,
        pageTitle: String,
        mimeType: String?,
        startPositionMs: Long,
        onStateUpdate: (CastUrlResult) -> Unit
    ) {
        if (castSessionManager.isConnected.value) {
            Log.wtf(TAG, "castUrl: using Chromecast via RemoteMediaClient, mimeType=$mimeType")
            val success = castSessionManager.castVideo(videoUrl = url, title = title, contentType = mimeType)
            onStateUpdate(
                CastUrlResult(
                    currentUrl = url, currentTitle = title,
                    isSessionActive = success, isPlaying = success,
                    error = if (success) null else "Cast failed — TV didn't accept the stream",
                    startChromecastPolling = success,
                    seekOnStart = if (success && startPositionMs > 0L) startPositionMs else null,
                    triggerAutoSubtitles = if (success) Pair(pageTitle, url) else null
                )
            )
            return
        }

        Log.wtf(TAG, "castUrl: no Cast session and no compatible device")
        onStateUpdate(
            CastUrlResult(
                currentUrl = url, currentTitle = title,
                isSessionActive = false, isPlaying = false,
                error = "No device connected. Select a device first."
            )
        )
    }
}

/**
 * Result data returned from [CastUrlDispatcher.castUrl] callbacks.
 */
data class CastUrlResult(
    val currentUrl: String,
    val currentTitle: String,
    val isSessionActive: Boolean,
    val isPlaying: Boolean,
    val error: String?,
    val startChromecastPolling: Boolean = false,
    val seekOnStart: Long? = null,
    val triggerAutoSubtitles: Pair<String, String>? = null
)
