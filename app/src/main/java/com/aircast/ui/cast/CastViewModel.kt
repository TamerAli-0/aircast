package com.aircast.ui.cast

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aircast.cast.AirPlayProtocol
import com.aircast.cast.CastPlaybackService
import com.aircast.cast.CastRepository
import com.aircast.cast.CastSessionManager
import com.aircast.cast.ChromecastProtocol
import com.aircast.cast.DeviceReachabilityChecker
import com.aircast.cast.ConnectSDKProtocol
import com.aircast.cast.DlnaProtocol
import com.aircast.cast.ICastProtocol
import com.aircast.cast.PlaybackPositionTracker
import com.aircast.proxy.MediaProxyServer
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.domain.model.HistoryEntry
import com.aircast.queue.QueueManager
import com.aircast.queue.QueueRepository
import com.aircast.queue.SleepTimerManager
import com.aircast.subtitle.AutoSubtitleManager
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val TAG = "CastVM"
private const val SESSION_WAIT_ITERATIONS = 15
private const val POLL_INTERVAL_MS = 1_000L
private const val MIN_RESUME_PROGRESS_MS = 5_000L
private const val SUBTITLE_DELAY_MS = 3_000L

data class CastUiState(
    val isPlaying: Boolean = false,
    val currentTitle: String = "",
    val currentUrl: String = "",
    val pageTitle: String = "",
    val artworkUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isSessionActive: Boolean = false,
    val isBuffering: Boolean = false,
    val dlnaTransportStatus: String? = null,
    val volumeLevel: Float = 0.5f,
    val error: String? = null,
    val autoSubtitleStatus: String? = null
)

@HiltViewModel
class CastViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val castRepository: CastRepository,
    private val castSessionManager: CastSessionManager,
    private val chromecastProtocol: ChromecastProtocol,
    private val dlnaProtocol: DlnaProtocol,
    private val connectSdkProtocol: ConnectSDKProtocol,
    private val airPlayProtocol: AirPlayProtocol,
    private val historyDao: HistoryDao,
    private val sleepTimerManager: SleepTimerManager,
    private val queueManager: QueueManager,
    private val queueRepository: QueueRepository,
    private val prefsRepository: PreferencesRepository,
    private val autoSubtitleManager: AutoSubtitleManager,
    private val reachabilityChecker: DeviceReachabilityChecker,
    private val positionTracker: PlaybackPositionTracker,
    private val mediaProxyServer: MediaProxyServer
) : ViewModel() {

    val castAvailable: Boolean = castRepository.castAvailable

    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    private val _selectedDevice = MutableStateFlow<CastDevice?>(null)
    val selectedDevice: StateFlow<CastDevice?> = _selectedDevice.asStateFlow()

    private val _resumeEntry = MutableStateFlow<HistoryEntry?>(null)
    val resumeEntry: StateFlow<HistoryEntry?> = _resumeEntry.asStateFlow()

    val historyFlow = historyDao.getAll()
    val sleepTimerRemaining: StateFlow<Long?> = sleepTimerManager.remainingMs

    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var chromecastPollingJob: Job? = null

    private val _autoLoadedCues = MutableStateFlow<AutoSubtitleManager.AutoResult?>(null)
    val autoLoadedCues: StateFlow<AutoSubtitleManager.AutoResult?> = _autoLoadedCues.asStateFlow()

    init {
        Log.wtf(TAG, "init: castAvailable=$castAvailable player=${_player.value}")
        if (castAvailable) connectToService()
        observeCastSession()
    }

    // ── Device selection ─────────────────────────────────────────────────────

    fun selectDevice(device: CastDevice?) {
        if (device == null) {
            Log.wtf(TAG, "selectDevice: disconnecting")
            _selectedDevice.value = null
            _uiState.value = _uiState.value.copy(error = null)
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
        _uiState.value = _uiState.value.copy(error = connectingMsg)

        viewModelScope.launch {
            val reachable = reachabilityChecker.isReachable(device.ipAddress, device.port, device.protocol)
            if (!reachable) {
                Log.wtf(TAG, "selectDevice: unreachable ${device.ipAddress}")
                _selectedDevice.value = null
                _uiState.value = _uiState.value.copy(
                    error = "Can't reach ${device.name} — is it on and on the same WiFi?"
                )
                return@launch
            }

            _selectedDevice.value = device
            if (device.protocol == CastProtocol.CHROMECAST) {
                establishChromecastSession(device)
            } else {
                _uiState.value = _uiState.value.copy(error = routerWarning)
            }
            Log.wtf(TAG, "selectDevice: ready — ${device.name}")
        }
    }

    private fun establishChromecastSession(device: CastDevice) {
        val routeSelected = castSessionManager.connectToDevice(device.ipAddress, device.name)
        Log.wtf(TAG, "selectDevice: Chromecast route selected=$routeSelected")
        if (!routeSelected) return

        _uiState.value = _uiState.value.copy(error = "Connecting to ${device.name}...")
        viewModelScope.launch {
            for (i in 1..SESSION_WAIT_ITERATIONS) {
                delay(POLL_INTERVAL_MS)
                if (castSessionManager.isConnected.value) {
                    val friendlyName = castSessionManager.connectedDeviceName.value ?: device.name
                    Log.wtf(TAG, "selectDevice: Cast session confirmed! TV: $friendlyName")
                    _selectedDevice.value = device.copy(name = friendlyName)
                    _uiState.value = _uiState.value.copy(error = null)
                    return@launch
                }
            }
            _uiState.value = _uiState.value.copy(error = "Connection timed out")
        }
    }

    private fun observeCastSession() {
        viewModelScope.launch {
            castSessionManager.isConnected.collect { connected ->
                val deviceName = castSessionManager.connectedDeviceName.value
                if (connected && deviceName != null) {
                    Log.wtf(TAG, "Cast session CONNECTED: $deviceName")
                    _uiState.value = _uiState.value.copy(error = null)
                    _selectedDevice.value?.let { dev ->
                        _selectedDevice.value = dev.copy(name = deviceName)
                    }
                } else if (!connected && !castSessionManager.isSuspended.value &&
                           _uiState.value.error?.startsWith("Connecting") == true) {
                    _uiState.value = _uiState.value.copy(error = "Connection failed")
                }
            }
        }
        viewModelScope.launch {
            castSessionManager.isSuspended.collect { suspended ->
                if (suspended && _uiState.value.isSessionActive) {
                    _uiState.value = _uiState.value.copy(
                        error = "Reconnecting..."
                    )
                }
            }
        }
    }

    // ── Casting ──────────────────────────────────────────────────────────────

    /**
     * Single point where raw video URLs become proxy URLs.
     *
     * Registers [url] in MediaProxyServer and returns the http://PHONE_IP:PORT/proxy/{token}/
     * URL. Cast protocols (Chromecast/DLNA/AirPlay) receive only proxy URLs — they never
     * see the real URL, auth headers, or cookies.
     *
     * The double-proxy guard prevents re-proxying URLs that are already proxied (e.g. when
     * QueueManager advances to a URL that was already registered).
     *
     * Note: proxy server is @Singleton, outlives ViewModel. Don't stop here — other sessions
     * may use it.
     */
    private fun proxyUrl(url: String, mimeType: String? = null): String {
        if (mediaProxyServer.isProxyUrl(url)) return url  // already proxied, don't double-proxy
        return mediaProxyServer.register(url, mimeType = mimeType)
    }

    fun castUrl(url: String, title: String, pageTitle: String = title, mimeType: String? = null, startPositionMs: Long = 0L) {
        val device = _selectedDevice.value
        Log.wtf(TAG, "castUrl: device=${device?.name} protocol=${device?.protocol} url=${url.take(80)}")

        recordHistory(url, title)

        val proxiedUrl = proxyUrl(url, mimeType)

        when (device?.protocol) {
            CastProtocol.AIRPLAY   -> castViaAirPlay(device, proxiedUrl, title, startPositionMs)
            CastProtocol.DLNA      -> castViaCsdk(device, proxiedUrl, title, startPositionMs)
            CastProtocol.ROKU      -> castViaCsdk(device, proxiedUrl, title, startPositionMs)
            CastProtocol.FIRE_TV   -> castViaCsdk(device, proxiedUrl, title, startPositionMs)
            CastProtocol.WEBOS     -> castViaCsdk(device, proxiedUrl, title, startPositionMs)
            CastProtocol.SAMSUNG   -> castViaCsdk(device, proxiedUrl, title, startPositionMs)
            else -> castViaChromecast(device, proxiedUrl, title, pageTitle, mimeType, startPositionMs)
        }
    }

    fun stopForLocalPlayback(): Long {
        val position = when {
            castSessionManager.isConnected.value -> castSessionManager.getPositionMs()
            else -> _uiState.value.positionMs
        }
        stop()  // reuses existing stop() which saves history + cancels timers
        return position
    }

    private fun castViaAirPlay(device: CastDevice, url: String, title: String, startPositionMs: Long = 0L) {
        viewModelScope.launch {
            airPlayProtocol.play(device, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url, currentTitle = title,
                isSessionActive = airPlayProtocol.isSessionActive.value,
                isPlaying = airPlayProtocol.isSessionActive.value, error = null
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                airPlayProtocol.seekTo(startPositionMs)
            }
        }
    }

    private fun castViaDlna(device: CastDevice, url: String, title: String, startPositionMs: Long = 0L) {
        // HTTPS warning removed — proxy URL is always http://, HTTPS limitation is solved by proxying
        viewModelScope.launch {
            dlnaProtocol.play(device, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url, currentTitle = title,
                isSessionActive = dlnaProtocol.isSessionActive.value,
                isPlaying = dlnaProtocol.isSessionActive.value,
                error = dlnaProtocol.lastError
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                dlnaProtocol.seekTo(startPositionMs)
            }
        }
    }

    private fun castViaCsdk(device: CastDevice, url: String, title: String, startPositionMs: Long = 0L) {
        viewModelScope.launch {
            connectSdkProtocol.play(device, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url, currentTitle = title,
                isSessionActive = connectSdkProtocol.isSessionActive.value,
                isPlaying = connectSdkProtocol.isSessionActive.value,
                error = connectSdkProtocol.lastError
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                connectSdkProtocol.seekTo(startPositionMs)
            }
        }
    }

    private fun castViaChromecast(
        device: CastDevice?, url: String, title: String, pageTitle: String, mimeType: String?,
        startPositionMs: Long = 0L
    ) {
        if (castSessionManager.isConnected.value) {
            Log.wtf(TAG, "castUrl: using Chromecast via RemoteMediaClient, mimeType=$mimeType")
            val success = castSessionManager.castVideo(videoUrl = url, title = title, contentType = mimeType)
            _uiState.value = _uiState.value.copy(
                currentUrl = url, currentTitle = title,
                isSessionActive = success, isPlaying = success,
                error = if (success) null else "Cast failed — TV didn't accept the stream"
            )
            if (success) {
                startChromecastPolling()
                if (startPositionMs > 0L) {
                    viewModelScope.launch {
                        delay(2000L)
                        castSessionManager.seekTo(startPositionMs)
                    }
                }
            }
            triggerAutoSubtitles(pageTitle, url)
            return
        }

        // No active Cast session — fall back to DLNA
        Log.wtf(TAG, "castUrl: no Cast session, falling back to DLNA for ${device?.name}")
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(error = "Casting via DLNA...")
            dlnaProtocol.play(device ?: return@launch, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url, currentTitle = title,
                isSessionActive = dlnaProtocol.isSessionActive.value,
                isPlaying = dlnaProtocol.isSessionActive.value,
                error = dlnaProtocol.lastError
            )
            if (startPositionMs > 0L) {
                delay(2000L)
                dlnaProtocol.seekTo(startPositionMs)
            }
        }
        _uiState.value = _uiState.value.copy(
            currentUrl = url, currentTitle = title, pageTitle = pageTitle, error = null
        )
        triggerAutoSubtitles(pageTitle, url)
    }

    // ── History ──────────────────────────────────────────────────────────────

    private fun recordHistory(url: String, title: String) {
        viewModelScope.launch {
            val existing = historyDao.findByVideoUrl(url)
            if (existing != null && existing.progressMs > MIN_RESUME_PROGRESS_MS) {
                _resumeEntry.value = existing
            } else {
                _resumeEntry.value = null
                historyDao.insert(HistoryEntry(
                    pageUrl = "", videoUrl = url, title = title,
                    thumbnailUrl = null, progressMs = 0L
                ))
            }
        }
    }

    fun acceptResume() {
        val entry = _resumeEntry.value ?: return
        _resumeEntry.value = null
        _player.value?.seekTo(entry.progressMs)
    }

    fun dismissResume() { _resumeEntry.value = null }

    fun deleteHistory(entry: HistoryEntry) = viewModelScope.launch { historyDao.delete(entry) }

    // ── Playback controls ────────────────────────────────────────────────────

    fun pause() {
        if (castSessionManager.isConnected.value) castSessionManager.pause()
        else activeProtocol().pause()
    }

    fun resume() {
        if (castSessionManager.isConnected.value) castSessionManager.play()
        else activeProtocol().resume()
    }

    fun seekTo(positionMs: Long) {
        if (castSessionManager.isConnected.value) castSessionManager.seekTo(positionMs)
        else activeProtocol().seekTo(positionMs)
    }

    fun seekRelative(offsetMs: Long) {
        seekTo((_uiState.value.positionMs + offsetMs).coerceAtLeast(0L))
    }

    fun setVolume(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.value = _uiState.value.copy(volumeLevel = clamped)
        when {
            connectSdkProtocol.isSessionActive.value -> connectSdkProtocol.setVolume(clamped)
            dlnaProtocol.isSessionActive.value       -> dlnaProtocol.setVolume(clamped)
            else                                     -> chromecastProtocol.setVolume(clamped)
        }
    }

    fun stop() {
        val url = _uiState.value.currentUrl
        val pos = if (castSessionManager.isConnected.value) castSessionManager.getPositionMs()
                  else _player.value?.currentPosition ?: 0L
        if (url.isNotEmpty() && pos > MIN_RESUME_PROGRESS_MS) {
            viewModelScope.launch { historyDao.updateProgress(url, pos) }
        }
        sleepTimerManager.cancel()
        chromecastPollingJob?.cancel()
        chromecastPollingJob = null
        positionTracker.stop()
        castSessionManager.unregisterMediaCallback()
        if (castSessionManager.isConnected.value) castSessionManager.stop()
        else activeProtocol().stop()
        _uiState.value = CastUiState()
    }

    private fun activeProtocol(): ICastProtocol = when {
        airPlayProtocol.isSessionActive.value    -> airPlayProtocol
        connectSdkProtocol.isSessionActive.value -> connectSdkProtocol
        dlnaProtocol.isSessionActive.value       -> dlnaProtocol
        else                                     -> chromecastProtocol
    }

    // ── Queue & timers ───────────────────────────────────────────────────────

    fun addToQueue(url: String, title: String) {
        queueRepository.add(
            com.aircast.domain.model.MediaItem(url = url, title = title) // FQN: avoids Media3 clash
        )
    }

    fun startSleepTimer(durationMs: Long) {
        sleepTimerManager.start(durationMs, viewModelScope) { stop() }
    }

    fun cancelSleepTimer() = sleepTimerManager.cancel()

    // ── Position tracking ────────────────────────────────────────────────────

    private fun startChromecastPolling() {
        chromecastPollingJob?.cancel()
        chromecastPollingJob = viewModelScope.launch {
            launch {
                castSessionManager.isPlayingFlow.collect { playing ->
                    if (_uiState.value.currentUrl.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(isPlaying = playing, isSessionActive = true)
                    }
                }
            }
            while (true) {
                if (castSessionManager.isConnected.value && _uiState.value.currentUrl.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        positionMs = castSessionManager.getPositionMs(),
                        durationMs = castSessionManager.getDurationMs(),
                        isSessionActive = true
                    )
                } else {
                    break
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    // ── Subtitles ────────────────────────────────────────────────────────────

    private fun triggerAutoSubtitles(pageTitle: String, videoUrl: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(autoSubtitleStatus = "Finding subtitles...")
            delay(SUBTITLE_DELAY_MS)
            val result = autoSubtitleManager.findAndLoad(pageTitle, videoUrl, _uiState.value.durationMs)
            if (result != null) {
                _uiState.value = _uiState.value.copy(autoSubtitleStatus = "Subtitles: ${result.fileName}")
                _autoLoadedCues.value = result
            } else {
                _uiState.value = _uiState.value.copy(autoSubtitleStatus = null)
            }
        }
    }

    // ── Media3 service binding ───────────────────────────────────────────────

    private fun connectToService() {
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
                observePlayerState(controller)
                queueManager.attach(controller)
                queueManager.onAdvance = { url, title -> castUrl(url, title) }
                startPositionTick(controller)
            } catch (e: Exception) {
                Log.wtf(TAG, "connectToService: FAILED — ${e.javaClass.simpleName}: ${e.message}")
                _uiState.value = _uiState.value.copy(
                    error = "Chromecast unavailable: ${e.message?.take(80)}"
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun observePlayerState(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
                chromecastProtocol.setSessionActive(isPlaying || controller.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val active = playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING
                val buffering = playbackState == Player.STATE_BUFFERING
                _uiState.value = _uiState.value.copy(
                    isSessionActive = active,
                    isBuffering = buffering
                )
                chromecastProtocol.setSessionActive(active)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.value = _uiState.value.copy(error = error.message)
            }

            override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) {
                val range = controller.deviceInfo.maxVolume - controller.deviceInfo.minVolume
                if (range > 0) {
                    _uiState.value = _uiState.value.copy(
                        volumeLevel = (volume - controller.deviceInfo.minVolume).toFloat() / range
                    )
                }
            }
        })
    }

    private fun startPositionTick(controller: MediaController) {
        positionTracker.start(
            scope = viewModelScope,
            getControllerPosition = { controller.currentPosition },
            getControllerDuration = { controller.duration },
            onSnapshot = { snapshot ->
                if (snapshot.isActive || _uiState.value.isSessionActive) {
                    _uiState.value = _uiState.value.copy(
                        positionMs = snapshot.positionMs,
                        durationMs = snapshot.durationMs,
                        isSessionActive = snapshot.isActive,
                        isPlaying = snapshot.isPlaying,
                        isBuffering = snapshot.isBuffering,
                        dlnaTransportStatus = snapshot.dlnaTransportStatus
                    )
                    snapshot.volumeLevel?.let { vol ->
                        _uiState.value = _uiState.value.copy(volumeLevel = vol)
                    }
                }
            }
        )
    }

    override fun onCleared() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        positionTracker.stop()
        _player.value = null
        super.onCleared()
    }
}
