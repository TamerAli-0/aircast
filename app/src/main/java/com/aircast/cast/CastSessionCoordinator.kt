package com.aircast.cast

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aircast.cast.AirPlayProtocol
import com.aircast.cast.CastPlaybackService
import com.aircast.cast.CastSessionManager
import com.aircast.cast.ChromecastProtocol
import com.aircast.cast.ConnectSDKProtocol
import com.aircast.cast.DeviceReachabilityChecker
import com.aircast.data.discovery.ConnectSDKDiscoverySource
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.proxy.MediaProxyServer
import com.aircast.queue.QueueManager
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "CastCoordinator"
private const val SESSION_WAIT_ITERATIONS = 15
private const val POLL_INTERVAL_MS = 1_000L

/**
 * Singleton coordinator for cast device selection and session lifecycle.
 *
 * Outlives the ViewModel — cast state persists across screen navigations.
 * CastViewModel delegates device/session/URL operations here.
 */
@Singleton
class CastSessionCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    val castRepository: CastRepository,
    private val castSessionManager: CastSessionManager,
    private val chromecastProtocol: ChromecastProtocol,
    private val connectSdkProtocol: ConnectSDKProtocol,
    private val airPlayProtocol: AirPlayProtocol,
    private val reachabilityChecker: DeviceReachabilityChecker,
    private val mediaProxyServer: MediaProxyServer,
    private val queueManager: QueueManager
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _selectedDevice = MutableStateFlow<CastDevice?>(null)
    val selectedDevice: StateFlow<CastDevice?> = _selectedDevice.asStateFlow()

    // UI error/status feedback — shared with CastViewModel._uiState
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Player reference — set by connectToService, read by callers
    private val _player = MutableStateFlow<androidx.media3.common.Player?>(null)
    val player: StateFlow<androidx.media3.common.Player?> = _player.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null

    // Callback invoked after the MediaController is bound; allows VM to wire up listeners
    var onControllerReady: ((MediaController) -> Unit)? = null

    // Callback to drive castUrl from QueueManager
    var onCastUrl: ((url: String, title: String) -> Unit)? = null

    val castAvailable: Boolean get() = castRepository.castAvailable
    val castSessionManager_: CastSessionManager get() = castSessionManager

    init {
        if (castAvailable) connectToService()
        observeCastSession()
    }

    // ── Device selection ─────────────────────────────────────────────────────

    fun selectDevice(
        device: CastDevice?,
        onError: (String?) -> Unit
    ) {
        if (device == null) {
            Log.wtf(TAG, "selectDevice: disconnecting")
            _selectedDevice.value = null
            onError(null)
            return
        }
        Log.wtf(TAG, "selectDevice: ${device.name} ${device.ipAddress}:${device.port} ${device.protocol}")

        val routerWarning = if (reachabilityChecker.isLikelyRouter(device.name, device.ipAddress)
            && device.protocol == CastProtocol.DLNA)
            "${device.name} looks like a router — it can share files but can't play video"
        else null

        val connectingMsg = routerWarning
            ?: if (device.protocol == CastProtocol.DLNA) "Selecting ${device.name}..."
               else "Connecting to ${device.name}..."
        onError(connectingMsg)

        scope.launch {
            val reachable = reachabilityChecker.isReachable(device.ipAddress, device.port, device.protocol)
            if (!reachable) {
                Log.wtf(TAG, "selectDevice: unreachable ${device.ipAddress}")
                _selectedDevice.value = null
                onError("Can't reach ${device.name} — is it on and on the same WiFi?")
                return@launch
            }

            _selectedDevice.value = device

            if (device.protocol != CastProtocol.CHROMECAST && device.protocol != CastProtocol.AIRPLAY) {
                val connectableDevice = ConnectSDKDiscoverySource.deviceRegistry[device.id.removePrefix("csdk_")]
                if (connectableDevice != null) {
                    connectSdkProtocol.setDevice(connectableDevice)
                }
            }

            if (device.protocol == CastProtocol.CHROMECAST) {
                establishChromecastSession(device, onError)
            } else {
                onError(routerWarning)
            }
            Log.wtf(TAG, "selectDevice: ready — ${device.name}")
        }
    }

    private fun establishChromecastSession(device: CastDevice, onError: (String?) -> Unit) {
        val routeSelected = castSessionManager.connectToDevice(device.ipAddress, device.name)
        Log.wtf(TAG, "selectDevice: Chromecast route selected=$routeSelected")
        if (!routeSelected) return

        onError("Connecting to ${device.name}...")
        scope.launch {
            for (i in 1..SESSION_WAIT_ITERATIONS) {
                delay(POLL_INTERVAL_MS)
                if (castSessionManager.isConnected.value) {
                    val friendlyName = castSessionManager.connectedDeviceName.value ?: device.name
                    Log.wtf(TAG, "selectDevice: Cast session confirmed! TV: $friendlyName")
                    _selectedDevice.value = device.copy(name = friendlyName)
                    onError(null)
                    return@launch
                }
            }
            onError("Connection timed out")
        }
    }

    private fun observeCastSession() {
        scope.launch {
            castSessionManager.isConnected.collect { connected ->
                val deviceName = castSessionManager.connectedDeviceName.value
                if (connected && deviceName != null) {
                    Log.wtf(TAG, "Cast session CONNECTED: $deviceName")
                    _statusMessage.value = null
                    _selectedDevice.value?.let { dev ->
                        _selectedDevice.value = dev.copy(name = deviceName)
                    }
                } else if (!connected && !castSessionManager.isSuspended.value &&
                           _statusMessage.value?.startsWith("Connecting") == true) {
                    _statusMessage.value = "Connection failed"
                }
            }
        }
        scope.launch {
            castSessionManager.isSuspended.collect { suspended ->
                if (suspended) {
                    _statusMessage.value = "Reconnecting..."
                }
            }
        }
    }

    // ── URL proxying + casting dispatch ──────────────────────────────────────

    fun proxyEnabled(enabled: Boolean) {
        _proxyEnabledValue = enabled
    }

    private var _proxyEnabledValue: Boolean = true

    fun proxyUrl(url: String, mimeType: String? = null): String {
        if (!_proxyEnabledValue) return url
        if (mediaProxyServer.isProxyUrl(url)) return url
        return mediaProxyServer.register(url, mimeType = mimeType)
    }

    fun castUrl(
        url: String,
        title: String,
        pageTitle: String = title,
        mimeType: String? = null,
        startPositionMs: Long = 0L,
        onStateUpdate: (CastUrlResult) -> Unit
    ) {
        val device = _selectedDevice.value
        Log.wtf(TAG, "castUrl: device=${device?.name} protocol=${device?.protocol} url=${url.take(80)}")

        val proxiedUrl = proxyUrl(url, mimeType)

        when (device?.protocol) {
            CastProtocol.AIRPLAY   -> castViaAirPlay(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.DLNA      -> castViaCsdk(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.ROKU      -> castViaCsdk(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.FIRE_TV   -> castViaCsdk(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.WEBOS     -> castViaCsdk(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            CastProtocol.SAMSUNG   -> castViaCsdk(device, proxiedUrl, title, startPositionMs, onStateUpdate)
            else -> castViaChromecast(device, proxiedUrl, title, pageTitle, mimeType, startPositionMs, onStateUpdate)
        }
    }

    private fun castViaAirPlay(
        device: CastDevice, url: String, title: String, startPositionMs: Long,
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
        device: CastDevice, url: String, title: String, startPositionMs: Long,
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
        device: CastDevice?, url: String, title: String, pageTitle: String, mimeType: String?,
        startPositionMs: Long, onStateUpdate: (CastUrlResult) -> Unit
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

    // ── Media3 service binding ───────────────────────────────────────────────

    fun connectToService() {
        Log.wtf(TAG, "connectToService: building MediaController...")
        val token = SessionToken(context, ComponentName(context, CastPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val controller = future.get()
                Log.wtf(TAG, "connectToService: SUCCESS — MediaController bound")
                _player.value = controller
                chromecastProtocol.setPlayer(controller)
                queueManager.attach(controller)
                queueManager.onAdvance = { url, title -> onCastUrl?.invoke(url, title) }
                onControllerReady?.invoke(controller)
            } catch (e: Exception) {
                Log.wtf(TAG, "connectToService: FAILED — ${e.javaClass.simpleName}: ${e.message}")
                _statusMessage.value = "Chromecast unavailable: ${e.message?.take(80)}"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun releaseController() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        _player.value = null
    }
}

/**
 * Result data returned from [CastSessionCoordinator.castUrl] callbacks.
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
