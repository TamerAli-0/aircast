package com.aircast.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RotationMode { SENSOR, LANDSCAPE, PORTRAIT }

data class LocalPlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
    val rotationMode: RotationMode = RotationMode.SENSOR
)

@HiltViewModel
class LocalPlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: com.aircast.data.datastore.PreferencesRepository
) : ViewModel() {

    /** Skip interval in ms — wired from Settings > Player > Skip Interval */
    val skipIntervalMs: StateFlow<Long> = preferencesRepository.defaultSkipInterval
        .map { it * 1000L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 10_000L)

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    val player: ExoPlayer get() = exoPlayer

    private val _uiState = MutableStateFlow(LocalPlayerUiState())
    val uiState: StateFlow<LocalPlayerUiState> = _uiState.asStateFlow()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val isBuffering = playbackState == Player.STATE_BUFFERING
                _uiState.value = _uiState.value.copy(isBuffering = isBuffering)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.value = _uiState.value.copy(error = error.message)
            }
        })

        viewModelScope.launch {
            while (true) {
                delay(500L)
                if (exoPlayer.isPlaying) {
                    _uiState.value = _uiState.value.copy(
                        positionMs = exoPlayer.currentPosition,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    )
                }
            }
        }
    }

    fun load(url: String, startPositionMs: Long = 0L) {
        val mediaItemBuilder = MediaItem.Builder().setUri(url)
        when {
            url.contains(".m3u8") || url.contains("m3u8") ->
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            url.contains(".mkv") ->
                mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MATROSKA)
        }
        val mediaItem = mediaItemBuilder.build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        if (startPositionMs > 0) exoPlayer.seekTo(startPositionMs)
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs)
    }

    fun seekRelative(offsetMs: Long) {
        exoPlayer.seekTo((exoPlayer.currentPosition + offsetMs).coerceAtLeast(0L))
    }

    fun cycleRotation(): RotationMode {
        val next = when (_uiState.value.rotationMode) {
            RotationMode.SENSOR -> RotationMode.LANDSCAPE
            RotationMode.LANDSCAPE -> RotationMode.PORTRAIT
            RotationMode.PORTRAIT -> RotationMode.SENSOR
        }
        _uiState.value = _uiState.value.copy(rotationMode = next)
        return next
    }

    override fun onCleared() {
        exoPlayer.release()
        super.onCleared()
    }
}
