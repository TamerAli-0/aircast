package com.aircast.iptv

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.db.EpgProgramDao
import com.aircast.domain.model.EpgProgramEntity
import com.aircast.domain.model.IptvChannelEntity
import com.aircast.domain.model.IptvPlaylistEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class IptvViewModel @Inject constructor(
    private val repository: IptvRepository,
    private val epgDao: EpgProgramDao
) : ViewModel() {

    val playlists: StateFlow<List<IptvPlaylistEntity>> = repository.getPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    val channels: StateFlow<List<IptvChannelEntity>> = combine(
        _selectedPlaylistId, _searchQuery, _selectedGroup
    ) { pid, query, group -> Triple(pid, query, group) }
        .flatMapLatest { (pid, query, group) ->
            if (pid == null) flowOf(emptyList())
            else when {
                query.isNotBlank() -> repository.searchChannels(pid, query)
                group != null -> repository.getChannels(pid).map { list -> list.filter { it.groupTitle == group } }
                else -> repository.getChannels(pid)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groups: StateFlow<List<String>> = _selectedPlaylistId
        .flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.getGroups(pid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun selectPlaylist(id: Long) {
        _selectedPlaylistId.value = id
        _searchQuery.value = ""
        _selectedGroup.value = null
    }

    fun clearPlaylistSelection() {
        _selectedPlaylistId.value = null
        _searchQuery.value = ""
        _selectedGroup.value = null
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setGroupFilter(group: String?) {
        _selectedGroup.value = group
    }

    /**
     * Returns a Flow of upcoming EPG programs for the given channelId.
     * Used per-channel in ChannelCard to show Now/Next programs.
     */
    fun getEpg(channelId: String): Flow<List<EpgProgramEntity>> =
        if (channelId.isBlank()) flowOf(emptyList())
        else epgDao.getUpcoming(channelId, System.currentTimeMillis())

    fun loadFromUrl(name: String, url: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val id = repository.loadPlaylist(name, url)
                _selectedPlaylistId.value = id
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load playlist"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadFromUri(uri: Uri) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val name = uri.lastPathSegment ?: "Local Playlist"
                val id = repository.loadPlaylistFromUri(name, uri)
                _selectedPlaylistId.value = id
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load playlist"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refreshPlaylist(id: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                repository.refreshPlaylist(id)
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to refresh playlist"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { repository.deletePlaylist(id) }
    }
}
