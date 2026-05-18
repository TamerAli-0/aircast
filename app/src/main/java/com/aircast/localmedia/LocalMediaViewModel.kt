package com.aircast.localmedia

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Local Media browser.
 *
 * Design: does NOT inject CastViewModel — that would create a cross-ViewModel
 * Hilt dependency. Instead it exposes [pendingCast] SharedFlow; the composable
 * collects it and forwards to CastViewModel.castUrl().
 */
@HiltViewModel
class LocalMediaViewModel @Inject constructor(
    private val repository: LocalMediaRepository,
    private val mediaServer: LocalMediaServer
) : ViewModel() {

    private val _videos = MutableStateFlow<List<LocalMediaItem>>(emptyList())
    val videos: StateFlow<List<LocalMediaItem>> = _videos.asStateFlow()

    private val _audio = MutableStateFlow<List<LocalMediaItem>>(emptyList())
    val audio: StateFlow<List<LocalMediaItem>> = _audio.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _permissionDenied = MutableStateFlow(false)
    val permissionDenied: StateFlow<Boolean> = _permissionDenied.asStateFlow()

    /**
     * Emits (httpUrl, displayName) pairs when a local file is ready to cast.
     * The composable collects this and calls castViewModel.castUrl() + onCastUrl().
     */
    /** Emits (httpUrl, displayName, mimeType) when ready to cast */
    data class CastRequest(val url: String, val title: String, val mimeType: String)
    private val _pendingCast = MutableSharedFlow<CastRequest>(extraBufferCapacity = 1)
    val pendingCast: SharedFlow<CastRequest> = _pendingCast.asSharedFlow()

    /** Load videos and audio from MediaStore. Safe to call multiple times. */
    fun loadMedia() {
        viewModelScope.launch {
            _isLoading.value = true
            _videos.value = repository.queryVideos()
            _audio.value  = repository.queryAudio()
            _isLoading.value = false
        }
    }

    /** Called when the user permanently denies storage permission. */
    fun onPermissionDenied() {
        _permissionDenied.value = true
    }

    /**
     * Register [contentUri] with LocalMediaServer and emit the resulting HTTP
     * URL to [pendingCast]. The composable picks it up and calls castUrl().
     */
    fun castLocalFile(contentUri: Uri, displayName: String, mimeType: String = "video/mp4") {
        viewModelScope.launch {
            val httpUrl = mediaServer.register(contentUri)
            _pendingCast.emit(CastRequest(httpUrl, displayName, mimeType))
        }
    }
}
