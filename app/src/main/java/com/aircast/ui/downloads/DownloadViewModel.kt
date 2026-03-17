package com.aircast.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.db.DownloadDao
import com.aircast.domain.model.DownloadEntity
import com.aircast.download.DashRepresentation
import com.aircast.download.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val dao: DownloadDao
) : ViewModel() {

    val downloads: StateFlow<List<DownloadEntity>> =
        dao.getAllDownloads()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun pause(id: String) = viewModelScope.launch { repository.pause(id) }
    fun resume(id: String) = viewModelScope.launch { repository.resume(id) }
    fun cancel(id: String) = viewModelScope.launch { repository.cancel(id) }
    fun retry(id: String) = viewModelScope.launch { repository.retry(id) }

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
