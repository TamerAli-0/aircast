package com.aircast.ui.cast

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.aircast.cast.CastSessionCoordinator
import com.aircast.cast.CastUrlResult
import com.aircast.cast.PlaybackManager
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.HistoryEntry
import com.aircast.queue.QueueRepository
import com.aircast.queue.SleepTimerManager
import com.aircast.subtitle.AutoSubtitleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "CastVM"
private const val MIN_RESUME_PROGRESS_MS = 5_000L
private const val SUBTITLE_DELAY_MS = 3_000L
private const val POLL_INTERVAL_MS = 1_000L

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
    val coordinator: CastSessionCoordinator,
    private val playbackManager: PlaybackManager,
    private val historyDao: HistoryDao,
    private val sleepTimerManager: SleepTimerManager,
    private val queueRepository: QueueRepository,
    private val prefsRepository: PreferencesRepository,
    private val autoSubtitleManager: AutoSubtitleManager
) : ViewModel() {

    val castAvailable: Boolean = coordinator.castAvailable

    // Expose cast repository for UI screens that need it
    val castRepository get() = coordinator.castRepository

    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    val selectedDevice: StateFlow<CastDevice?> = coordinator.selectedDevice

    private val _resumeEntry = MutableStateFlow<HistoryEntry?>(null)
    val resumeEntry: StateFlow<HistoryEntry?> = _resumeEntry.asStateFlow()

    val historyFlow = historyDao.getAll()
    val sleepTimerRemaining: StateFlow<Long?> = sleepTimerManager.remainingMs

    val player: StateFlow<Player?> = coordinator.player

    private val _autoLoadedCues = MutableStateFlow<AutoSubtitleManager.AutoResult?>(null)
    val autoLoadedCues: StateFlow<AutoSubtitleManager.AutoResult?> = _autoLoadedCues.asStateFlow()

    private val _proxyEnabled = prefsRepository.proxyEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private var chromecastPollingJob: Job? = null

    init {
        Log.wtf(TAG, "init: castAvailable=$castAvailable")

        // Sync proxy preference into coordinator
        viewModelScope.launch {
            _proxyEnabled.collect { enabled ->
                coordinator.proxyEnabled(enabled)
            }
        }

        // Wire coordinator callbacks
        coordinator.onCastUrl = { url, title -> castUrl(url, title) }
        coordinator.onControllerReady = { controller ->
            playbackManager.attachController(controller, viewModelScope) { snapshot ->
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
    }

    // ── Device selection ─────────────────────────────────────────────────────

    fun selectDevice(device: CastDevice?) {
        coordinator.selectDevice(device) { errorMsg ->
            _uiState.value = _uiState.value.copy(error = errorMsg)
        }
    }

    // ── Casting ──────────────────────────────────────────────────────────────

    fun castUrl(url: String, title: String, pageTitle: String = title, mimeType: String? = null, startPositionMs: Long = 0L) {
        recordHistory(url, title)
        coordinator.castUrl(url, title, pageTitle, mimeType, startPositionMs) { result ->
            applyUrlResult(result)
        }
    }

    private fun applyUrlResult(result: CastUrlResult) {
        _uiState.value = _uiState.value.copy(
            currentUrl = result.currentUrl,
            currentTitle = result.currentTitle,
            isSessionActive = result.isSessionActive,
            isPlaying = result.isPlaying,
            error = result.error
        )
        if (result.startChromecastPolling) {
            startChromecastPolling()
        }
        result.seekOnStart?.let { pos ->
            viewModelScope.launch {
                delay(2000L)
                coordinator.castSessionManager_.seekTo(pos)
            }
        }
        result.triggerAutoSubtitles?.let { (pageTitle, videoUrl) ->
            triggerAutoSubtitles(pageTitle, videoUrl)
        }
    }

    fun stopForLocalPlayback(): Long {
        val position = when {
            coordinator.castSessionManager_.isConnected.value -> coordinator.castSessionManager_.getPositionMs()
            else -> _uiState.value.positionMs
        }
        stop()
        return position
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
        player.value?.seekTo(entry.progressMs)
    }

    fun dismissResume() { _resumeEntry.value = null }

    fun deleteHistory(entry: HistoryEntry) = viewModelScope.launch { historyDao.delete(entry) }

    // ── Playback controls ────────────────────────────────────────────────────

    fun pause() = playbackManager.pause()

    fun resume() = playbackManager.resume()

    fun seekTo(positionMs: Long) = playbackManager.seekTo(positionMs)

    fun seekRelative(offsetMs: Long) {
        seekTo((_uiState.value.positionMs + offsetMs).coerceAtLeast(0L))
    }

    fun setVolume(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _uiState.value = _uiState.value.copy(volumeLevel = clamped)
        playbackManager.setVolume(clamped)
    }

    fun stop() {
        val url = _uiState.value.currentUrl
        val pos = if (coordinator.castSessionManager_.isConnected.value) coordinator.castSessionManager_.getPositionMs()
                  else player.value?.currentPosition ?: 0L
        if (url.isNotEmpty() && pos > MIN_RESUME_PROGRESS_MS) {
            viewModelScope.launch { historyDao.updateProgress(url, pos) }
        }
        sleepTimerManager.cancel()
        chromecastPollingJob?.cancel()
        chromecastPollingJob = null
        playbackManager.stop()
        _uiState.value = CastUiState()
    }

    // ── Queue & timers ───────────────────────────────────────────────────────

    fun addToQueue(url: String, title: String) {
        queueRepository.add(
            com.aircast.domain.model.MediaItem(url = url, title = title)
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
                coordinator.castSessionManager_.isPlayingFlow.collect { playing ->
                    if (_uiState.value.currentUrl.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(isPlaying = playing, isSessionActive = true)
                    }
                }
            }
            while (true) {
                if (coordinator.castSessionManager_.isConnected.value && _uiState.value.currentUrl.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        positionMs = coordinator.castSessionManager_.getPositionMs(),
                        durationMs = coordinator.castSessionManager_.getDurationMs(),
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

    override fun onCleared() {
        // coordinator outlives VM — don't release controller here
        super.onCleared()
    }
}
