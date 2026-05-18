package com.aircast.smb

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SmbViewModel @Inject constructor(
    private val repository: SmbRepository
) : ViewModel() {

    val servers = repository.servers
    val entries = repository.entries
    val currentPath = repository.currentPath
    val isLoading = repository.isLoading
    val error = repository.error

    private val _activeServer = MutableStateFlow<SmbServer?>(null)
    val activeServer: StateFlow<SmbServer?> = _activeServer.asStateFlow()

    fun addServer(host: String, share: String, username: String, password: String) {
        repository.addServer(host, share, username, password)
    }

    fun removeServer(server: SmbServer) {
        repository.removeServer(server)
    }

    fun openServer(server: SmbServer) {
        _activeServer.value = server
        viewModelScope.launch { repository.browse(server) }
    }

    fun openDirectory(entry: SmbEntry) {
        val server = _activeServer.value ?: return
        if (!entry.isDirectory) return
        viewModelScope.launch { repository.browse(server, entry.path) }
    }

    fun navigateUp(): Boolean {
        val server = _activeServer.value ?: return false
        val went = repository.navigateUp()
        if (went) {
            viewModelScope.launch { repository.browse(server, currentPath.value) }
        }
        return went
    }

    fun goBack() {
        if (!navigateUp()) {
            _activeServer.value = null
        }
    }

    fun isMediaFile(entry: SmbEntry): Boolean = repository.isMediaFile(entry)

    fun getStreamUrl(entry: SmbEntry): String? {
        val server = _activeServer.value ?: return null
        return repository.getSmbStreamUrl(server, entry)
    }
}
