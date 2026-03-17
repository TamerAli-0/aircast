package com.aircast.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.db.DownloadDao
import com.aircast.domain.model.DownloadEntity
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
}
