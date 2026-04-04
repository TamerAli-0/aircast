package com.aircast.ui.cast

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.aircast.cast.CastSessionCoordinator
import com.aircast.cast.PlaybackManager
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.CastDevice
import com.aircast.domain.model.HistoryEntry
import com.aircast.queue.QueueRepository
import com.aircast.queue.SleepTimerManager
import com.aircast.subtitle.AutoSubtitleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "CastVM"
private const val MIN_RESUME_MS = 5_000L
private const val SUBTITLE_DELAY_MS = 3_000L
private const val POLL_MS = 1_000L

data class CastUiState(
    val isPlaying: Boolean = false, val currentTitle: String = "", val currentUrl: String = "",
    val pageTitle: String = "", val artworkUrl: String = "", val positionMs: Long = 0L,
    val durationMs: Long = 0L, val isSessionActive: Boolean = false, val isBuffering: Boolean = false,
    val dlnaTransportStatus: String? = null, val volumeLevel: Float = 0.5f,
    val error: String? = null, val autoSubtitleStatus: String? = null
)

@HiltViewModel
class CastViewModel @Inject constructor(
    val coordinator: CastSessionCoordinator,
    val playbackManager: PlaybackManager,
    private val historyDao: HistoryDao,
    private val sleepTimerManager: SleepTimerManager,
    private val queueRepository: QueueRepository,
    private val prefsRepository: PreferencesRepository,
    private val autoSubtitleManager: AutoSubtitleManager
) : ViewModel() {

    val castAvailable: Boolean = coordinator.castAvailable
    val castRepository get() = coordinator.castRepository

    private val _ui = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _ui.asStateFlow()
    val selectedDevice: StateFlow<CastDevice?> = coordinator.selectedDevice
    val player: StateFlow<Player?> = coordinator.player

    private val _resumeEntry = MutableStateFlow<HistoryEntry?>(null)
    val resumeEntry: StateFlow<HistoryEntry?> = _resumeEntry.asStateFlow()
    val historyFlow = historyDao.getAll()
    val sleepTimerRemaining: StateFlow<Long?> = sleepTimerManager.remainingMs

    private val _autoLoadedCues = MutableStateFlow<AutoSubtitleManager.AutoResult?>(null)
    val autoLoadedCues: StateFlow<AutoSubtitleManager.AutoResult?> = _autoLoadedCues.asStateFlow()

    private val proxyEnabled = prefsRepository.proxyEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val skipIntervalMs: StateFlow<Long> = prefsRepository.defaultSkipInterval
        .map { it * 1000L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 10_000L)

    private val autoResume: StateFlow<Boolean> = prefsRepository.autoResume
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private var pollingJob: Job? = null

    init {
        Log.wtf(TAG, "init: castAvailable=$castAvailable")
        viewModelScope.launch { proxyEnabled.collect { coordinator.proxyEnabled(it) } }
        coordinator.onCastUrl = { url, title -> castUrl(url, title) }
        coordinator.onControllerReady = { controller ->
            playbackManager.onIsPlayingChanged = { _ui.value = _ui.value.copy(isPlaying = it) }
            playbackManager.onPlaybackStateChanged = { active, buf -> _ui.value = _ui.value.copy(isSessionActive = active, isBuffering = buf) }
            playbackManager.onPlayerError = { _ui.value = _ui.value.copy(error = it) }
            playbackManager.onVolumeChanged = { _ui.value = _ui.value.copy(volumeLevel = it) }
            playbackManager.attachController(controller, viewModelScope) { snap ->
                if (snap.isActive || _ui.value.isSessionActive) {
                    _ui.value = _ui.value.copy(positionMs = snap.positionMs, durationMs = snap.durationMs,
                        isSessionActive = snap.isActive, isPlaying = snap.isPlaying,
                        isBuffering = snap.isBuffering, dlnaTransportStatus = snap.dlnaTransportStatus)
                    snap.volumeLevel?.let { _ui.value = _ui.value.copy(volumeLevel = it) }
                }
            }
        }
    }

    fun selectDevice(device: CastDevice?) =
        coordinator.selectDevice(device) { _ui.value = _ui.value.copy(error = it) }

    fun castUrl(url: String, title: String, pageTitle: String = title, mimeType: String? = null, startPositionMs: Long = 0L) {
        recordHistory(url, title)
        coordinator.castUrl(url, title, pageTitle, mimeType, startPositionMs) { r ->
            _ui.value = _ui.value.copy(currentUrl = r.currentUrl, currentTitle = r.currentTitle,
                isSessionActive = r.isSessionActive, isPlaying = r.isPlaying, error = r.error)
            if (r.startChromecastPolling) startPolling()
            r.seekOnStart?.let { pos -> viewModelScope.launch { delay(2000L); coordinator.castSessionManager_.seekTo(pos) } }
            r.triggerAutoSubtitles?.let { (pt, vu) -> triggerSubtitles(pt, vu) }
        }
    }

    fun stopForLocalPlayback(): Long {
        val pos = if (coordinator.castSessionManager_.isConnected.value)
            coordinator.castSessionManager_.getPositionMs() else _ui.value.positionMs
        stop(); return pos
    }

    private fun recordHistory(url: String, title: String) = viewModelScope.launch {
        val existing = historyDao.findByVideoUrl(url)
        if (existing != null && existing.progressMs > MIN_RESUME_MS && autoResume.value) {
            _resumeEntry.value = existing
        } else { _resumeEntry.value = null; historyDao.insert(HistoryEntry(pageUrl = "", videoUrl = url, title = title, thumbnailUrl = null, progressMs = 0L)) }
    }

    fun acceptResume() = _resumeEntry.value?.let { _resumeEntry.value = null; player.value?.seekTo(it.progressMs) }
    fun dismissResume() { _resumeEntry.value = null }
    fun deleteHistory(entry: HistoryEntry) = viewModelScope.launch { historyDao.delete(entry) }

    fun pause() = playbackManager.pause()
    fun resume() = playbackManager.resume()
    fun seekTo(ms: Long) = playbackManager.seekTo(ms)
    fun seekRelative(offset: Long) = seekTo((_ui.value.positionMs + offset).coerceAtLeast(0L))
    fun setVolume(level: Float) { _ui.value = _ui.value.copy(volumeLevel = level.coerceIn(0f, 1f)); playbackManager.setVolume(level.coerceIn(0f, 1f)) }

    fun stop() {
        val url = _ui.value.currentUrl
        val pos = if (coordinator.castSessionManager_.isConnected.value) coordinator.castSessionManager_.getPositionMs() else player.value?.currentPosition ?: 0L
        if (url.isNotEmpty() && pos > MIN_RESUME_MS) viewModelScope.launch { historyDao.updateProgress(url, pos) }
        sleepTimerManager.cancel(); pollingJob?.cancel(); pollingJob = null
        playbackManager.stop(); _ui.value = CastUiState()
    }

    fun addToQueue(url: String, title: String) = queueRepository.add(com.aircast.domain.model.MediaItem(url = url, title = title))
    fun startSleepTimer(ms: Long) = sleepTimerManager.start(ms, viewModelScope) { stop() }
    fun cancelSleepTimer() = sleepTimerManager.cancel()

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            launch { coordinator.castSessionManager_.isPlayingFlow.collect { p -> if (_ui.value.currentUrl.isNotEmpty()) _ui.value = _ui.value.copy(isPlaying = p, isSessionActive = true) } }
            while (true) {
                if (coordinator.castSessionManager_.isConnected.value && _ui.value.currentUrl.isNotEmpty())
                    _ui.value = _ui.value.copy(positionMs = coordinator.castSessionManager_.getPositionMs(), durationMs = coordinator.castSessionManager_.getDurationMs(), isSessionActive = true)
                else break
                delay(POLL_MS)
            }
        }
    }

    private fun triggerSubtitles(pageTitle: String, videoUrl: String) = viewModelScope.launch {
        _ui.value = _ui.value.copy(autoSubtitleStatus = "Finding subtitles...")
        delay(SUBTITLE_DELAY_MS)
        val result = autoSubtitleManager.findAndLoad(pageTitle, videoUrl, _ui.value.durationMs)
        if (result != null) { _ui.value = _ui.value.copy(autoSubtitleStatus = "Subtitles: ${result.fileName}"); _autoLoadedCues.value = result }
        else _ui.value = _ui.value.copy(autoSubtitleStatus = null)
    }
}
