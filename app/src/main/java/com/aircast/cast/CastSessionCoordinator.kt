package com.aircast.cast

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.discovery.ConnectSDKDiscoverySource
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.queue.QueueManager
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
 * URL proxying and protocol dispatch are delegated to [CastUrlDispatcher].
 */
@Singleton
class CastSessionCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    val castRepository: CastRepository,
    private val castSessionManager: CastSessionManager,
    private val chromecastProtocol: ChromecastProtocol,
    private val connectSdkProtocol: ConnectSDKProtocol,
    private val reachabilityChecker: DeviceReachabilityChecker,
    private val urlDispatcher: CastUrlDispatcher,
    private val queueManager: QueueManager,
    private val preferencesRepository: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _selectedDevice = MutableStateFlow<CastDevice?>(null)
    val selectedDevice: StateFlow<CastDevice?> = _selectedDevice.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _player = MutableStateFlow<androidx.media3.common.Player?>(null)
    val player: StateFlow<androidx.media3.common.Player?> = _player.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    var onControllerReady: ((MediaController) -> Unit)? = null
    var onCastUrl: ((url: String, title: String) -> Unit)? = null

    val castAvailable: Boolean get() = castRepository.castAvailable
    val castSessionManager_: CastSessionManager get() = castSessionManager

    init {
        if (castAvailable) connectToService()
        observeCastSession()
        attemptAutoConnect()
    }

    private fun attemptAutoConnect() {
        scope.launch {
            val autoConnect = preferencesRepository.autoConnectLastDevice.first()
            if (!autoConnect) return@launch
            val address = preferencesRepository.getSelectedDeviceAddress() ?: return@launch
            val name = preferencesRepository.getSelectedDeviceName() ?: return@launch
            val id = preferencesRepository.selectedDeviceId.first() ?: return@launch
            if (address.isBlank()) return@launch
            val device = CastDevice(
                id = id,
                name = name,
                ipAddress = address,
                port = 8009,
                protocol = CastProtocol.CHROMECAST
            )
            selectDevice(device) { /* silent — status handled by observeCastSession */ }
        }
    }

    // ── URL dispatch — delegated to CastUrlDispatcher ────────────────────────

    fun proxyEnabled(enabled: Boolean) = urlDispatcher.proxyEnabled(enabled)
    fun proxyUrl(url: String, mimeType: String? = null) = urlDispatcher.proxyUrl(url, mimeType)

    fun castUrl(
        url: String, title: String, pageTitle: String = title,
        mimeType: String? = null, startPositionMs: Long = 0L,
        onStateUpdate: (CastUrlResult) -> Unit
    ) = urlDispatcher.castUrl(scope, _selectedDevice.value, url, title, pageTitle, mimeType, startPositionMs, onStateUpdate)

    // ── Device selection ─────────────────────────────────────────────────────

    fun selectDevice(device: CastDevice?, onError: (String?) -> Unit) {
        if (device == null) {
            Log.wtf(TAG, "selectDevice: disconnecting")
            _selectedDevice.value = null; onError(null); return
        }
        Log.wtf(TAG, "selectDevice: ${device.name} ${device.ipAddress}:${device.port} ${device.protocol}")

        val routerWarning = if (reachabilityChecker.isLikelyRouter(device.name, device.ipAddress)
            && device.protocol == CastProtocol.DLNA)
            "${device.name} looks like a router — it can share files but can't play video"
        else null

        onError(routerWarning ?: if (device.protocol == CastProtocol.DLNA) "Selecting ${device.name}..."
                                  else "Connecting to ${device.name}...")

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
                ConnectSDKDiscoverySource.deviceRegistry[device.id.removePrefix("csdk_")]
                    ?.let { connectSdkProtocol.setDevice(it) }
            }
            if (device.protocol == CastProtocol.CHROMECAST) establishChromecastSession(device, onError)
            else onError(routerWarning)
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
                    onError(null); return@launch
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
                    _selectedDevice.value?.let { _selectedDevice.value = it.copy(name = deviceName) }
                } else if (!connected && !castSessionManager.isSuspended.value &&
                           _statusMessage.value?.startsWith("Connecting") == true) {
                    _statusMessage.value = "Connection failed"
                }
            }
        }
        scope.launch {
            castSessionManager.isSuspended.collect { suspended ->
                if (suspended) _statusMessage.value = "Reconnecting..."
            }
        }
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
