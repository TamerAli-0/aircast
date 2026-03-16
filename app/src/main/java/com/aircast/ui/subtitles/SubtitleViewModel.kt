package com.aircast.ui.subtitles

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.cast.SubtitleChannel
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.domain.model.SubtitleCue
import com.aircast.domain.model.SubtitleStyle
import com.aircast.subtitle.SubtitleRepository
import com.aircast.subtitle.SubtitleSearchResult
import com.aircast.subtitle.SubtitleSyncEngine
import com.aircast.cast.CastRepository
import com.aircast.subtitle.AutoSubtitleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

data class SubtitleUiState(
    val isLoading: Boolean = false,
    val hasSubtitles: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SubtitleSearchResult> = emptyList(),
    val style: SubtitleStyle = SubtitleStyle.Default,
    val offsetMs: Long = 0L,
    val error: String? = null,
    val showDlnaWarning: Boolean = false
)

@HiltViewModel
class SubtitleViewModel @Inject constructor(
    private val subtitleRepository: SubtitleRepository,
    private val subtitleChannel: SubtitleChannel,
    private val preferencesRepository: PreferencesRepository,
    private val castRepository: CastRepository,
    private val autoSubtitleManager: AutoSubtitleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubtitleUiState())
    val uiState: StateFlow<SubtitleUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private var syncEngine: SubtitleSyncEngine? = null

    companion object { private const val TAG = "SubtitleViewModel" }

    init {
        // Restore persisted style
        viewModelScope.launch {
            preferencesRepository.subtitleStyle.collect { style ->
                _uiState.value = _uiState.value.copy(style = style)
            }
        }
        // Debounced search
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            _searchQuery
                .debounce(500)
                .collect { query ->
                    if (query.length >= 3) performSearch(query)
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    private suspend fun performSearch(query: String) {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        val results = subtitleRepository.openSubtitlesClient.search(query)
        _uiState.value = _uiState.value.copy(isLoading = false, searchResults = results)
    }

    fun loadSubtitleFromUri(uri: Uri, getPositionMs: () -> Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val loaded = subtitleRepository.loadFromUri(uri)
                startSyncEngine(loaded.cues, getPositionMs)
                _uiState.value = _uiState.value.copy(isLoading = false, hasSubtitles = true)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load subtitle from URI", e)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to load file: ${e.message}"
                )
            }
        }
    }

    fun loadOpenSubtitlesResult(fileId: Int, getPositionMs: () -> Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val loaded = subtitleRepository.loadOpenSubtitlesResult(fileId)
            if (loaded == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Download failed. Check API key or daily limit."
                )
                return@launch
            }
            startSyncEngine(loaded.cues, getPositionMs)
            _uiState.value = _uiState.value.copy(isLoading = false, hasSubtitles = true)
        }
    }

    private fun startSyncEngine(
        cues: List<SubtitleCue>,
        getPositionMs: () -> Long
    ) {
        syncEngine?.stop()
        syncEngine = SubtitleSyncEngine(
            cues = cues,
            onCueChange = { text -> sendSubtitleText(text) },
            scope = viewModelScope
        ).also { it.start(getPositionMs) }
    }

    fun adjustSyncOffset(deltaMs: Long) {
        syncEngine?.adjustOffset(deltaMs)
        _uiState.value = _uiState.value.copy(offsetMs = syncEngine?.offsetMs ?: 0L)
    }

    /**
     * Load auto-found subtitles from AutoSubtitleManager result.
     * Called by CastControlScreen when auto-loaded cues become available.
     */
    fun loadAutoResult(
        result: AutoSubtitleManager.AutoResult,
        getPositionMs: () -> Long
    ) {
        startSyncEngine(result.cues, getPositionMs)
        syncEngine?.let {
            // Apply saved per-domain offset
            if (result.offsetMs != 0L) {
                it.adjustOffset(result.offsetMs)
            }
        }
        _uiState.value = _uiState.value.copy(
            hasSubtitles = true,
            offsetMs = result.offsetMs
        )
    }

    /**
     * Save the current sync offset for this domain so it auto-applies next time.
     */
    fun saveDomainOffset(pageUrl: String) {
        val offset = syncEngine?.offsetMs ?: return
        viewModelScope.launch {
            autoSubtitleManager.saveDomainOffset(pageUrl, offset)
        }
    }

    fun updateStyle(style: SubtitleStyle) {
        _uiState.value = _uiState.value.copy(style = style)
        viewModelScope.launch { preferencesRepository.setSubtitleStyle(style) }
        sendStyleToReceiver(style)
    }

    private fun sendStyleToReceiver(style: SubtitleStyle) {
        val session = castRepository.getCastContext()
            ?.sessionManager?.currentCastSession ?: return
        val msg = subtitleChannel.buildStyleJson(
            fontSize = style.fontSizeSp,
            color = style.colorHex,
            bgColor = style.bgColorHex,
            positionY = style.positionY
        )
        try {
            session.sendMessage(SubtitleChannel.NAMESPACE, msg)
        } catch (e: IOException) {
            Log.e(TAG, "Failed to send style message", e)
        }
    }

    private fun sendSubtitleText(text: String) {
        val session = castRepository.getCastContext()
            ?.sessionManager?.currentCastSession ?: return
        val msg = if (text.isEmpty()) subtitleChannel.buildClearJson()
                  else subtitleChannel.buildTextJson(text)
        try {
            session.sendMessage(SubtitleChannel.NAMESPACE, msg)
        } catch (e: IOException) {
            Log.e(TAG, "Failed to send subtitle text", e)
        }
    }

    fun setDlnaWarning(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDlnaWarning = show)
    }

    fun clearError() { _uiState.value = _uiState.value.copy(error = null) }

    override fun onCleared() {
        syncEngine?.stop()
        subtitleRepository.stopServer()
        super.onCleared()
    }
}
