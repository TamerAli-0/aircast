package com.aircast.ui.browser

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.db.BookmarkDao
import com.aircast.data.db.HistoryDao
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.HistoryEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrowserUiState(
    val currentUrl: String = "",
    val currentTitle: String = "",
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    // Video URLs detected on the current page — cleared on each navigation
    val detectedVideoUrls: List<String> = emptyList(),
    val showBookmarksSheet: Boolean = false
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks = bookmarkDao.getAll()

    /** Called by BrowserWebViewClient.onPageFinished and doUpdateVisitedHistory */
    fun onPageChanged(url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.value = _uiState.value.copy(
            currentUrl = url,
            currentTitle = title,
            canGoBack = canGoBack,
            canGoForward = canGoForward,
            detectedVideoUrls = emptyList() // clear detections on every navigation
        )
        if (url.isBlank() || url == "about:blank") return
        // Browser page navigations are recorded as page visits (videoUrl="").
        // Only insert if this page URL isn't already the most recent entry to avoid spam.
        viewModelScope.launch {
            val existing = historyDao.findByPageUrl(url)
            if (existing != null) {
                // Update title and timestamp without creating a duplicate
                historyDao.updatePageVisit(url, title.ifBlank { url })
            } else {
                historyDao.insert(
                    HistoryEntry(
                        pageUrl = url,
                        videoUrl = "",
                        title = title.ifBlank { url },
                        thumbnailUrl = null
                    )
                )
            }
        }
    }

    fun onLoadingChanged(loading: Boolean) {
        _uiState.value = _uiState.value.copy(isLoading = loading)
    }

    /** Called from JS bridge and shouldInterceptRequest — main thread only */
    fun onVideoDetected(url: String) {
        val current = _uiState.value.detectedVideoUrls
        if (url !in current) {
            _uiState.value = _uiState.value.copy(detectedVideoUrls = current + url)
        }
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
