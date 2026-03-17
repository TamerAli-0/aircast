package com.aircast.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.db.DownloadDao
import com.aircast.data.repository.SiteSettingsRepository
import com.aircast.domain.model.DownloadEntity
import com.aircast.download.DashRepresentation
import com.aircast.download.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val dao: DownloadDao,
    private val siteSettingsRepository: SiteSettingsRepository
) : ViewModel() {

    val downloads: StateFlow<List<DownloadEntity>> =
        dao.getAllDownloads()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _defaultSegmentCount = MutableStateFlow(8)
    val defaultSegmentCount: StateFlow<Int> = _defaultSegmentCount.asStateFlow()

    fun pause(id: String) = viewModelScope.launch { repository.pause(id) }
    fun resume(id: String) = viewModelScope.launch { repository.resume(id) }
    fun cancel(id: String) = viewModelScope.launch { repository.cancel(id) }
    fun retry(id: String) = viewModelScope.launch { repository.retry(id) }

    /**
     * Loads the per-site maxThreads setting for the given URL's domain.
     * Updates [defaultSegmentCount] so DownloadDialog initialises the slider
     * to the correct value. Falls back to 8 if no setting exists.
     */
    fun loadPerSiteDefault(url: String) {
        viewModelScope.launch {
            val domain = runCatching {
                android.net.Uri.parse(url).host?.lowercase()?.removePrefix("www.")
            }.getOrNull()?.ifBlank { null }
            val threads = domain?.let { siteSettingsRepository.getSettings(it)?.maxThreads }
            _defaultSegmentCount.value = threads ?: 8
        }
    }

    fun enqueue(
        url: String,
        filename: String,
        mimeType: String,
        segmentCount: Int,
        folderUri: String
    ) {
        viewModelScope.launch {
            repository.enqueue(url, filename, mimeType, segmentCount, folderUri)
        }
    }

    /**
     * Enqueue an HLS (.m3u8) or DASH (.mpd) stream download.
     * For HLS, [representation] must be null — the task handles quality internally.
     * For DASH, pass null to auto-select the highest-bandwidth representation.
     */
    fun enqueueStream(
        url: String,
        filename: String,
        representation: DashRepresentation?,
        folderUri: String
    ) {
        viewModelScope.launch {
            repository.enqueueStream(url, filename, representation, folderUri)
        }
    }

    /** Convenience overload accepting representationId as String? (null for HLS). */
    fun enqueueStream(
        url: String,
        filename: String,
        selectedRepresentationId: String?,
        folderUri: String,
        @Suppress("UNUSED_PARAMETER") unused: Unit = Unit  // disambiguate overload
    ) {
        viewModelScope.launch {
            repository.enqueueStream(url, filename, null, folderUri)
        }
    }
}
