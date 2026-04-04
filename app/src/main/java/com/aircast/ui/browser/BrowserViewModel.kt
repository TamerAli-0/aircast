package com.aircast.ui.browser

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.BookmarkDao
import com.aircast.data.db.HistoryDao
import com.aircast.data.headers.HeaderStore
import com.aircast.data.repository.SiteSettingsRepository
import com.aircast.domain.model.Bookmark
import com.aircast.domain.model.HistoryEntry
import com.aircast.domain.model.SiteSettingsEntity
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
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
    val adBlockEnabled: Boolean = true,
    val showSiteSettingsSheet: Boolean = false,
    val siteSettingsDomain: String = "",
    val siteSettingsUserAgent: String = "",
    val currentCustomUserAgent: String? = null
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val preferencesRepository: PreferencesRepository,
    private val siteSettingsRepository: SiteSettingsRepository,
    val headerStore: HeaderStore,
    val geckoRuntime: GeckoRuntime,
    private val geckoRuntimeHolder: GeckoRuntimeHolder
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks = bookmarkDao.getAll()

    /** O(1) dedup set — mirrors detectedVideoUrls list. Cleared on navigation. */
    private val detectedUrlSet = mutableSetOf<String>()

    private val _disabledDomains = MutableStateFlow<Set<String>>(emptySet())
    /** In-memory mirror updated synchronously on toggle — eliminates DataStore race. */
    private val _localDisabledDomains = mutableSetOf<String>()

    // ── Settings flows (wired to SettingsScreen preferences) ──────────

    private var _adBlockGlobal = true
    private var _desktopMode = false
    private var _jsEnabled = true

    val searchEngine: StateFlow<String> = preferencesRepository.searchEngine
        .stateIn(viewModelScope, SharingStarted.Eagerly, "google")
    val desktopMode: StateFlow<Boolean> = preferencesRepository.desktopMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val browserJavascript: StateFlow<Boolean> = preferencesRepository.browserJavascript
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mseDisableEnabled: StateFlow<Boolean> = preferencesRepository.mseDisableEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    init {
        // Wire video detection callback: extension → BrowserViewModel
        geckoRuntimeHolder.videoDetectedCallback = { url -> onVideoDetected(url) }

        viewModelScope.launch {
            preferencesRepository.adBlockDisabledDomains.collect { disabled ->
                _disabledDomains.value = disabled
                _localDisabledDomains.clear()
                _localDisabledDomains.addAll(disabled)
                updateAdBlockState()
            }
        }
        viewModelScope.launch {
            preferencesRepository.adBlockGlobal.collect { global ->
                _adBlockGlobal = global
                updateAdBlockState()
            }
        }
        viewModelScope.launch {
            preferencesRepository.desktopMode.collect { _desktopMode = it }
        }
        viewModelScope.launch {
            preferencesRepository.browserJavascript.collect { _jsEnabled = it }
        }
    }

    private fun updateAdBlockState() {
        _uiState.value = _uiState.value.copy(adBlockEnabled = _adBlockGlobal)
    }

    fun toggleAdBlock() {
        // Global toggle — synced with Settings "Ad Blocker" switch
        _adBlockGlobal = !_adBlockGlobal
        updateAdBlockState()
        // Two-layer sync: ContentBlocking ETP at engine level + extension port message
        geckoRuntimeHolder.setAdBlockEnabled(_adBlockGlobal)
        viewModelScope.launch {
            preferencesRepository.setAdBlockGlobal(_adBlockGlobal)
        }
    }

    fun toggleDesktopMode() {
        viewModelScope.launch {
            preferencesRepository.setDesktopMode(!desktopMode.value)
        }
    }

    /** Called by GeckoSessionAdapter navigation delegate — replaces BrowserWebViewClient callbacks */
    fun onPageChanged(url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        detectedUrlSet.clear()
        val domain = extractDomain(url)
        viewModelScope.launch {
            val ua = domain?.let { siteSettingsRepository.getSettings(it)?.userAgent }
            _uiState.value = _uiState.value.copy(
                currentUrl = url,
                currentTitle = title,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                detectedVideoUrls = emptyList(), // clear detections on every navigation
                currentCustomUserAgent = ua
            )
            updateAdBlockState()
        }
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

    fun openSiteSettings(bookmarkUrl: String) {
        val domain = extractDomain(bookmarkUrl) ?: return
        viewModelScope.launch {
            val settings = siteSettingsRepository.getSettings(domain)
            _uiState.value = _uiState.value.copy(
                showSiteSettingsSheet = true,
                siteSettingsDomain = domain,
                siteSettingsUserAgent = settings?.userAgent ?: ""
            )
        }
    }

    fun saveSiteUserAgent(userAgent: String) {
        val domain = _uiState.value.siteSettingsDomain.ifBlank { return }
        viewModelScope.launch {
            val existing = siteSettingsRepository.getSettings(domain)
            siteSettingsRepository.upsert(
                (existing ?: SiteSettingsEntity(domain)).copy(
                    userAgent = userAgent.trim().ifBlank { null }
                )
            )
            _uiState.value = _uiState.value.copy(showSiteSettingsSheet = false)
        }
    }

    fun clearSiteUserAgent() {
        val domain = _uiState.value.siteSettingsDomain.ifBlank { return }
        viewModelScope.launch {
            val existing = siteSettingsRepository.getSettings(domain)
            if (existing != null) {
                siteSettingsRepository.upsert(existing.copy(userAgent = null))
            }
            _uiState.value = _uiState.value.copy(showSiteSettingsSheet = false)
        }
    }

    fun dismissSiteSettings() {
        _uiState.value = _uiState.value.copy(showSiteSettingsSheet = false)
    }

    private fun extractDomain(url: String): String? =
        runCatching { android.net.Uri.parse(url).host?.lowercase()?.removePrefix("www.") }
            .getOrNull()?.ifBlank { null }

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

    /** Normalize user input to a loadable URL, using the configured search engine */
    fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") -> "https://$trimmed"
            else -> {
                val q = Uri.encode(trimmed)
                when (searchEngine.value) {
                    "duckduckgo" -> "https://duckduckgo.com/?q=$q"
                    "bing" -> "https://www.bing.com/search?q=$q"
                    "yahoo" -> "https://search.yahoo.com/search?p=$q"
                    else -> "https://www.google.com/search?q=$q"
                }
            }
        }
    }
}
