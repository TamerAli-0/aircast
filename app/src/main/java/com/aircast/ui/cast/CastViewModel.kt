package com.aircast.ui.cast

import android.content.ComponentName
import android.content.Context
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
import com.aircast.cast.DlnaProtocol
import com.aircast.cast.ICastProtocol
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.CastProtocol
import com.aircast.domain.model.HistoryEntry
import com.aircast.queue.QueueManager
import com.aircast.queue.QueueRepository
import com.aircast.queue.SleepTimerManager
import com.aircast.subtitle.AutoSubtitleManager
import android.util.Log
import com.aircast.data.datastore.PreferencesRepository
import com.google.common.util.concurrent.ListenableFuture
import com.yinnho.upnpcast.DLNACast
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
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.inject.Inject

private const val TAG = "CastVM"

private const val REACHABILITY_TIMEOUT_MS = 3000
private const val CHROMECAST_PORT = 8008
private const val DEFAULT_DLNA_PORT = 49200
private const val SESSION_WAIT_ITERATIONS = 15
private const val POSITION_TICK_INTERVAL_MS = 1_000L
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
    val volumeLevel: Float = 0.5f,
    val error: String? = null,
    val autoSubtitleStatus: String? = null // "Loading...", "Loaded: file.srt", null
)

@HiltViewModel
class CastViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val castRepository: CastRepository,
    private val castSessionManager: CastSessionManager,
    private val chromecastProtocol: ChromecastProtocol,
    private val dlnaProtocol: DlnaProtocol,
    private val airPlayProtocol: AirPlayProtocol,
    private val historyDao: HistoryDao,
    private val sleepTimerManager: SleepTimerManager,
    private val queueManager: QueueManager,
    private val queueRepository: QueueRepository,
    private val prefsRepository: PreferencesRepository,
    private val autoSubtitleManager: AutoSubtitleManager
) : ViewModel() {

    /** True if Play Services (Cast SDK) is available on this device. */
    val castAvailable: Boolean = castRepository.castAvailable

    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    private val _selectedDevice = MutableStateFlow<CastDevice?>(null)
    val selectedDevice: StateFlow<CastDevice?> = _selectedDevice.asStateFlow()

    private val _resumeEntry = MutableStateFlow<HistoryEntry?>(null)
    val resumeEntry: StateFlow<HistoryEntry?> = _resumeEntry.asStateFlow()

    /** History flow for LibraryScreen */
    val historyFlow = historyDao.getAll()

    /** Sleep timer remaining ms — null when not running */
    val sleepTimerRemaining: StateFlow<Long?> = sleepTimerManager.remainingMs

    fun selectDevice(device: CastDevice?) {
        if (device == null) {
            Log.wtf(TAG, "selectDevice: disconnecting")
            _selectedDevice.value = null
            _uiState.value = _uiState.value.copy(error = null)
            return
        }
        Log.wtf(TAG, "selectDevice: ${device.name} ${device.ipAddress}:${device.port} ${device.protocol}")

        // Warn if this looks like a router/gateway (not a media renderer)
        val isLikelyRouter = device.ipAddress.endsWith(".1") ||
            device.name.contains("IAD", ignoreCase = true) ||
            device.name.contains("Gateway", ignoreCase = true) ||
            device.name.contains("Router", ignoreCase = true)
        val routerWarning = if (isLikelyRouter && device.protocol == CastProtocol.DLNA)
            "${device.name} looks like a router — it can share files but can't play video"
        else null

        // Verify device is actually reachable before showing status
        val connectingMsg = routerWarning
            ?: if (device.protocol == CastProtocol.DLNA) "Selecting ${device.name}..."
               else "Connecting to ${device.name}..."
        _uiState.value = _uiState.value.copy(error = connectingMsg)
        viewModelScope.launch(Dispatchers.IO) {
            val reachable = try {
                // Use ICMP ping first (works regardless of port/protocol)
                val addr = InetAddress.getByName(device.ipAddress)
                val pingOk = addr.isReachable(REACHABILITY_TIMEOUT_MS)
                if (!pingOk) {
                    // Fallback: try TCP to port 8008 (Chromecast HTTP) or device port
                    val socket = Socket()
                    val port = if (device.protocol == CastProtocol.CHROMECAST) CHROMECAST_PORT
                        else if (device.port > 0) device.port else DEFAULT_DLNA_PORT
                    socket.connect(InetSocketAddress(device.ipAddress, port), REACHABILITY_TIMEOUT_MS)
                    socket.close()
                    true
                } else true
            } catch (e: Exception) {
                Log.wtf(TAG, "selectDevice: unreachable ${device.ipAddress} — ${e.message}")
                false
            }
            withContext(Dispatchers.Main) {
                if (reachable) {
                    _selectedDevice.value = device
                    // For Chromecast devices, establish Cast session via MediaRouter
                    if (device.protocol == CastProtocol.CHROMECAST) {
                        val routeSelected = castSessionManager.connectToDevice(device.ipAddress, device.name)
                        Log.wtf(TAG, "selectDevice: Chromecast route selected=$routeSelected")
                        if (routeSelected) {
                            _uiState.value = _uiState.value.copy(error = "Connecting to ${device.name}...")
                            // Wait for session to actually start, then update UI
                            viewModelScope.launch {
                                for (i in 1..SESSION_WAIT_ITERATIONS) {
                                    delay(POSITION_TICK_INTERVAL_MS)
                                    if (castSessionManager.isConnected.value) {
                                        val friendlyName = castSessionManager.connectedDeviceName.value ?: device.name
                                        Log.wtf(TAG, "selectDevice: Cast session confirmed! TV: $friendlyName")
                                        _selectedDevice.value = device.copy(name = friendlyName)
                                        _uiState.value = _uiState.value.copy(error = null)
                                        return@launch
                                    }
                                }
                                // Timeout
                                _uiState.value = _uiState.value.copy(error = "Connection timed out")
                            }
                        }
                    } else {
                        // DLNA: no persistent session, just "ready" to cast
                        // Keep router warning visible if applicable
                        _uiState.value = _uiState.value.copy(error = routerWarning)
                    }
                    Log.wtf(TAG, "selectDevice: ready — ${device.name}")
                } else {
                    _selectedDevice.value = null
                    _uiState.value = _uiState.value.copy(
                        error = "Can't reach ${device.name} — is it on and on the same WiFi?"
                    )
                }
            }
        }
    }

    fun acceptResume() {
        val entry = _resumeEntry.value ?: return
        _resumeEntry.value = null
        _player.value?.seekTo(entry.progressMs)
    }

    fun dismissResume() {
        _resumeEntry.value = null
    }

    fun deleteHistory(entry: HistoryEntry) = viewModelScope.launch {
        historyDao.delete(entry)
    }

    fun startSleepTimer(durationMs: Long) {
        sleepTimerManager.start(durationMs, viewModelScope) { stop() }
    }

    fun cancelSleepTimer() = sleepTimerManager.cancel()

    // Nullable until MediaController.buildAsync() completes.
    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null

    init {
        Log.wtf(TAG, "init: castAvailable=$castAvailable player=${_player.value}")
        if (castAvailable) {
            connectToService()
        }
        // Observe Cast session state — update UI when session starts/ends
        viewModelScope.launch {
            castSessionManager.isConnected.collect { connected ->
                val deviceName = castSessionManager.connectedDeviceName.value
                if (connected && deviceName != null) {
                    Log.wtf(TAG, "Cast session CONNECTED: $deviceName")
                    _uiState.value = _uiState.value.copy(error = null)
                    // Update selected device name to friendly name from Cast session
                    _selectedDevice.value?.let { dev ->
                        _selectedDevice.value = dev.copy(name = deviceName)
                    }
                } else if (!connected && _uiState.value.error?.startsWith("Connecting") == true) {
                    _uiState.value = _uiState.value.copy(error = "Connection failed")
                }
            }
        }
    }

    private fun connectToService() {
        Log.wtf(TAG, "connectToService: building MediaController...")
        val token = SessionToken(
            context,
            ComponentName(context, CastPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    Log.wtf(TAG, "connectToService: SUCCESS — MediaController bound, player ready")
                    _player.value = controller
                    chromecastProtocol.setPlayer(controller)
                    observePlayerState(controller)
                    queueManager.attach(controller)
                    queueManager.onAdvance = { url, title -> castUrl(url, title) }
                    startPositionTick(controller)
                } catch (e: Exception) {
                    Log.wtf(TAG, "connectToService: FAILED — ${e.javaClass.simpleName}: ${e.message}")
                    // Service failed to bind (GMS missing, service crash, etc.)
                    // App continues without Chromecast — DLNA still works.
                    _uiState.value = _uiState.value.copy(
                        error = "Chromecast unavailable: ${e.message?.take(80)}"
                    )
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    /**
     * Listen to player state changes so CastUiState stays in sync.
     * Media3 Player.Listener callbacks fire on the main thread.
     */
    private fun observePlayerState(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
                chromecastProtocol.setSessionActive(isPlaying || controller.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val active = playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING
                _uiState.value = _uiState.value.copy(isSessionActive = active)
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

    /**
     * Load [url] and start casting to the currently selected device.
     *
     * Dispatches to DLNA when the selected device has protocol == DLNA.
     * Falls through to the Chromecast path (Media3 Player) otherwise.
     *
     * Guard: Chromecast path requires player non-null (service bound). If null,
     * user tapped cast before MediaController finished building — silently no-ops.
     * The UX flow (device picker → cast button) makes a premature call unlikely.
     */
    fun castUrl(url: String, title: String, pageTitle: String = title, mimeType: String? = null) {
        val device = _selectedDevice.value
        Log.wtf(TAG, "castUrl: device=${device?.name} protocol=${device?.protocol} url=${url.take(80)}")

        // Record or resume history
        viewModelScope.launch {
            val existing = historyDao.findByVideoUrl(url)
            if (existing != null && existing.progressMs > MIN_RESUME_PROGRESS_MS) {
                _resumeEntry.value = existing
            } else {
                _resumeEntry.value = null
                historyDao.insert(
                    HistoryEntry(
                        pageUrl = "",
                        videoUrl = url,
                        title = title,
                        thumbnailUrl = null,
                        progressMs = 0L
                    )
                )
            }
        }

        if (device?.protocol == CastProtocol.AIRPLAY) {
            viewModelScope.launch {
                airPlayProtocol.play(device, url, title)
                _uiState.value = _uiState.value.copy(
                    currentUrl = url,
                    currentTitle = title,
                    isSessionActive = airPlayProtocol.isSessionActive.value,
                    isPlaying = airPlayProtocol.isSessionActive.value,
                    error = null
                )
            }
            return
        }
        if (device?.protocol == CastProtocol.DLNA) {
            if (url.startsWith("https://", ignoreCase = true)) {
                _uiState.value = _uiState.value.copy(
                    error = "Warning: DLNA devices may not support HTTPS. Try an HTTP URL."
                )
            }
            viewModelScope.launch {
                dlnaProtocol.play(device, url, title)
                _uiState.value = _uiState.value.copy(
                    currentUrl = url,
                    currentTitle = title,
                    isSessionActive = dlnaProtocol.isSessionActive.value,
                    isPlaying = dlnaProtocol.isSessionActive.value,
                    error = dlnaProtocol.lastError
                )
            }
            return
        }
        // Chromecast path — use CastSessionManager (RemoteMediaClient) if connected
        if (castSessionManager.isConnected.value) {
            Log.wtf(TAG, "castUrl: using Chromecast via RemoteMediaClient, mimeType=$mimeType")
            val success = castSessionManager.castVideo(videoUrl = url, title = title, contentType = mimeType)
            _uiState.value = _uiState.value.copy(
                currentUrl = url,
                currentTitle = title,
                isSessionActive = success,
                isPlaying = success,
                error = if (success) null else "Cast failed — TV didn't accept the stream"
            )
            if (success) startChromecastPolling()
            return
        }

        // Not connected to Chromecast — fall back to DLNA
        Log.wtf(TAG, "castUrl: no Cast session, falling back to DLNA for ${device?.name}")
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(error = "Casting via DLNA...")
            dlnaProtocol.play(device ?: return@launch, url, title)
            _uiState.value = _uiState.value.copy(
                currentUrl = url,
                currentTitle = title,
                isSessionActive = dlnaProtocol.isSessionActive.value,
                isPlaying = dlnaProtocol.isSessionActive.value,
                error = dlnaProtocol.lastError
            )
        }
        _uiState.value = _uiState.value.copy(
            currentUrl = url,
            currentTitle = title,
            pageTitle = pageTitle,
            error = null
        )

        // Auto-subtitle: search and load in background — never blocks casting
        triggerAutoSubtitles(pageTitle, url)
    }

    /** Poll Chromecast position/duration — uses callback-driven state + 1s position refresh */
    private var chromecastPollingJob: Job? = null

    private fun startChromecastPolling() {
        chromecastPollingJob?.cancel()
        chromecastPollingJob = viewModelScope.launch {
            // Collect play state changes in real-time from callback
            launch {
                castSessionManager.isPlayingFlow.collect { playing ->
                    if (_uiState.value.currentUrl.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(isPlaying = playing, isSessionActive = true)
                    }
                }
            }
            // Refresh position every second (approximateStreamPosition updates locally)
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
                delay(POSITION_TICK_INTERVAL_MS)
            }
        }
    }

    private fun triggerAutoSubtitles(pageTitle: String, videoUrl: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(autoSubtitleStatus = "Finding subtitles...")
            delay(SUBTITLE_DELAY_MS)
            val durationMs = _uiState.value.durationMs
            val result = autoSubtitleManager.findAndLoad(pageTitle, videoUrl, durationMs)
            if (result != null) {
                _uiState.value = _uiState.value.copy(
                    autoSubtitleStatus = "Subtitles: ${result.fileName}"
                )
                // The SubtitleViewModel will pick up the cues via a shared state
                // For now, store them so SubtitlePanel can access
                _autoLoadedCues.value = result
            } else {
                _uiState.value = _uiState.value.copy(autoSubtitleStatus = null)
            }
        }
    }

    /** Auto-loaded subtitle cues — consumed by SubtitleViewModel */
    private val _autoLoadedCues = MutableStateFlow<AutoSubtitleManager.AutoResult?>(null)
    val autoLoadedCues: StateFlow<AutoSubtitleManager.AutoResult?> = _autoLoadedCues.asStateFlow()

    /** Seek relative to current position. Negative offsetMs seeks backward. */
    fun seekRelative(offsetMs: Long) {
        val newPosition = (_uiState.value.positionMs + offsetMs).coerceAtLeast(0L)
        seekTo(newPosition)
    }

    /** Set volume via the active protocol. level is 0.0–1.0. */
    fun setVolume(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.value = _uiState.value.copy(volumeLevel = clamped)
        if (dlnaProtocol.isSessionActive.value) {
            dlnaProtocol.setVolume(clamped)
        } else {
            chromecastProtocol.setVolume(clamped)
        }
    }

    /**
     * 1-second tick keeping positionMs/durationMs fresh and volumeLevel in sync.
     * Called from connectToService() after MediaController is built.
     * Also polls DLNA state when a DLNA session is active.
     */
    private fun startPositionTick(controller: MediaController) {
        viewModelScope.launch {
            while (true) {
                if (airPlayProtocol.isSessionActive.value) {
                    // AirPlay — position comes from AirPlayProtocol's internal polling
                    _uiState.value = _uiState.value.copy(
                        positionMs = airPlayProtocol.getPositionMs(),
                        durationMs = airPlayProtocol.getDurationMs(),
                        isSessionActive = true,
                        isPlaying = true
                    )
                } else if (dlnaProtocol.isSessionActive.value) {
                    // DLNA path — poll on IO to avoid ANR (network call)
                    try {
                        val (state, posMs, durMs) = withContext(Dispatchers.IO) {
                            val s = DLNACast.getState()
                            val p = DLNACast.getProgress()
                            Triple(s, p?.first ?: 0L, p?.second ?: 0L)
                        }
                        _uiState.value = _uiState.value.copy(
                            positionMs = posMs.coerceAtLeast(0L),
                            durationMs = durMs.coerceAtLeast(0L),
                            isSessionActive = state.isConnected,
                            isPlaying = state.isPlaying
                        )
                        val dlnaVol = dlnaProtocol.getVolume()
                        if (dlnaVol != null) {
                            _uiState.value = _uiState.value.copy(volumeLevel = dlnaVol)
                        }
                    } catch (_: Exception) {
                        // DLNA state poll can fail — continue
                    }
                } else if (_uiState.value.isSessionActive) {
                    // Chromecast path
                    _uiState.value = _uiState.value.copy(
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.coerceAtLeast(0L)
                    )
                    val vol = chromecastProtocol.getVolume()
                    if (vol != null) {
                        _uiState.value = _uiState.value.copy(volumeLevel = vol)
                    }
                }
                delay(POSITION_TICK_INTERVAL_MS)
            }
        }
    }

    /** Add a video to the play queue. The next item auto-loads when current video ends. */
    fun addToQueue(url: String, title: String) {
        queueRepository.add(
            com.aircast.domain.model.MediaItem( // FQN to avoid clash with Media3 MediaItem
                url = url,
                title = title
            )
        )
    }

    private fun activeProtocol(): ICastProtocol = when {
        airPlayProtocol.isSessionActive.value -> airPlayProtocol
        dlnaProtocol.isSessionActive.value -> dlnaProtocol
        else -> chromecastProtocol
    }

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
    fun stop() {
        val url = _uiState.value.currentUrl
        val pos = if (castSessionManager.isConnected.value) castSessionManager.getPositionMs()
                  else _player.value?.currentPosition ?: 0L
        if (url.isNotEmpty() && pos > 5_000L) {
            viewModelScope.launch { historyDao.updateProgress(url, pos) }
        }
        sleepTimerManager.cancel()
        chromecastPollingJob?.cancel()
        chromecastPollingJob = null
        castSessionManager.unregisterMediaCallback()
        if (castSessionManager.isConnected.value) castSessionManager.stop()
        else activeProtocol().stop()
        _uiState.value = CastUiState()
    }

    override fun onCleared() {
        // Release the MediaController future to unbind from the service.
        // Not doing this leaks the service binding.
        controllerFuture?.let { MediaController.releaseFuture(it) }
        _player.value = null
        super.onCleared()
    }
}
