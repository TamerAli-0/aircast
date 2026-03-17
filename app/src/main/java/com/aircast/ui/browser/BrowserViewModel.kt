package com.aircast.ui.browser

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.BookmarkDao
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.HistoryEntry
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "BrowserVM"

data class BrowserUiState(
    val currentUrl: String = "",
    val currentTitle: String = "",
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val detectedVideoUrls: List<String> = emptyList(),
    val showBookmarksSheet: Boolean = false,
    val slowLoadWarning: Boolean = false,
    val adBlockEnabled: Boolean = true
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks = bookmarkDao.getAll()

    /** O(1) dedup set — mirrors detectedVideoUrls list. Cleared on navigation. */
    private val detectedUrlSet = mutableSetOf<String>()

    private val _disabledDomains = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            preferencesRepository.adBlockDisabledDomains.collect { disabled ->
                _disabledDomains.value = disabled
                updateAdBlockState()
            }
        }
    }

    private fun updateAdBlockState() {
        val host = android.net.Uri.parse(_uiState.value.currentUrl).host?.lowercase()?.removePrefix("www.") ?: ""
        val enabled = host.isBlank() || !_disabledDomains.value.contains(host)
        _uiState.value = _uiState.value.copy(adBlockEnabled = enabled)
    }

    fun toggleAdBlock() {
        val host = android.net.Uri.parse(_uiState.value.currentUrl).host?.lowercase()?.removePrefix("www.") ?: return
        if (host.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.toggleAdBlock(host)
            // _disabledDomains collector will pick up the change and call updateAdBlockState()
        }
    }

    /** Called by BrowserWebViewClient.onPageFinished and doUpdateVisitedHistory */
    fun onPageChanged(url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        detectedUrlSet.clear()
        BrowserWebViewClient.clearHeadCache() // reset HEAD-checked URLs on navigation
        _uiState.value = _uiState.value.copy(
            currentUrl = url,
            currentTitle = title,
            canGoBack = canGoBack,
            canGoForward = canGoForward,
            detectedVideoUrls = emptyList() // clear detections on every navigation
        )
        updateAdBlockState() // recheck after URL changes
        // History is only saved when user casts a video (in CastViewModel.castUrl),
        // not on every page navigation — avoids spamming Library with every keystroke.
    }

    private var loadStartTime: Long = 0L

    fun onLoadingChanged(loading: Boolean) {
        if (loading) {
            loadStartTime = System.currentTimeMillis()
            _uiState.value = _uiState.value.copy(isLoading = true, slowLoadWarning = false)
            // Show slow warning after 8 seconds of loading
            viewModelScope.launch {
                kotlinx.coroutines.delay(8_000)
                if (_uiState.value.isLoading) {
                    _uiState.value = _uiState.value.copy(slowLoadWarning = true)
                }
            }
        } else {
            _uiState.value = _uiState.value.copy(isLoading = false, slowLoadWarning = false)
        }
    }

    fun onVideoDetected(url: String) {
        // Normalize: strip fragment and trailing slash
        val normalized = normalizeVideoUrl(url)
        if (normalized.isBlank() || !detectedUrlSet.add(normalized)) return
        Log.wtf(TAG, "Video detected: ${normalized.take(100)}")
        _uiState.value = _uiState.value.copy(
            detectedVideoUrls = _uiState.value.detectedVideoUrls + normalized
        )
    }

    private fun normalizeVideoUrl(url: String): String {
        // Strip fragment
        var clean = url.substringBefore("#")
        // Strip trailing slash
        clean = clean.trimEnd('/')
        // Keep essential params (token, key, sig — often required for playback)
        return clean
    }

    fun bookmarkCurrentPage() {
        val state = _uiState.value
        if (state.currentUrl.isBlank()) return
        val domain = Uri.parse(state.currentUrl).host ?: return
        viewModelScope.launch {
            bookmarkDao.insert(
                Bookmark(
                    url = state.currentUrl,
                    title = state.currentTitle.ifBlank { state.currentUrl },
                    faviconUrl = "https://www.google.com/s2/favicons?domain=$domain&sz=32"
                )
            )
        }
    }

    /** Manual save to history — user explicitly taps save */
    fun saveToHistory() {
        val state = _uiState.value
        if (state.currentUrl.isBlank() || state.currentUrl == "about:blank") return
        val domain = Uri.parse(state.currentUrl).host ?: ""
        val favicon = "https://www.google.com/s2/favicons?domain=$domain&sz=32"
        viewModelScope.launch {
            historyDao.insert(
                HistoryEntry(
                    pageUrl = state.currentUrl,
                    videoUrl = "",
                    title = state.currentTitle.ifBlank { state.currentUrl },
                    thumbnailUrl = favicon,
                    progressMs = 0L
                )
            )
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch {
            bookmarkDao.deleteByUrl(url)
        }
    }

    fun showBookmarks() {
        _uiState.value = _uiState.value.copy(showBookmarksSheet = true)
    }

    fun hideBookmarks() {
        _uiState.value = _uiState.value.copy(showBookmarksSheet = false)
    }

    companion object {
        /** Normalize user input to a loadable URL */
        fun normalizeUrl(input: String): String {
            val trimmed = input.trim()
            return when {
                trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
                trimmed.contains(".") -> "https://$trimmed"
                else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
            }
        }
    }
}
