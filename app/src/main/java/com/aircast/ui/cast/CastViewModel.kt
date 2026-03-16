package com.aircast.ui.cast

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.lifecycle.ViewModel
import com.aircast.cast.CastPlaybackService
import com.aircast.cast.CastRepository
import com.aircast.cast.ChromecastProtocol
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class CastUiState(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentTitle: String = "",
    val currentUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isSessionActive: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class CastViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val castRepository: CastRepository,
    private val chromecastProtocol: ChromecastProtocol
) : ViewModel() {

    /** True if Play Services (Cast SDK) is available on this device. */
    val castAvailable: Boolean = castRepository.castAvailable

    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    // Nullable until MediaController.buildAsync() completes.
    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null

    init {
        if (castAvailable) {
            connectToService()
        }
    }

    private fun connectToService() {
        val token = SessionToken(
            context,
            ComponentName(context, CastPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val controller = future.get()
                _player.value = controller
                chromecastProtocol.setPlayer(controller)
                observePlayerState(controller)
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    /**
     * Listen to player state changes so CastUiState stays in sync.
     * Media3 Player.Listener callbacks fire on the main thread.
     */
    private fun observePlayerState(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
                chromecastProtocol.setSessionActive(isPlaying || controller.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val active = playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING
                _uiState.value = _uiState.value.copy(isSessionActive = active)
                chromecastProtocol.setSessionActive(active)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.value = _uiState.value.copy(error = error.message)
            }
        })
    }

    /**
     * Load [url] and start casting to the currently selected Chromecast.
     * The Cast SDK routes the play command to whatever device is selected in
     * the Cast dialog (MediaRouteButton). [title] appears in the media notification
     * and on the Cast receiver screen.
     *
     * Guard: player must be non-null (service bound). If null, user tapped cast
     * before MediaController finished building — silently no-ops. The UX flow
     * (device picker → cast button) makes a premature call unlikely.
     */
    fun castUrl(url: String, title: String) {
        val p = _player.value ?: return
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .build()
            )
            .build()
        p.setMediaItem(mediaItem)
        p.prepare()
        p.play()
        _uiState.value = _uiState.value.copy(
            currentUrl = url,
            currentTitle = title,
            error = null
        )
    }

    fun pause() = chromecastProtocol.pause()
    fun resume() = chromecastProtocol.resume()
    fun seekTo(positionMs: Long) = chromecastProtocol.seekTo(positionMs)
    fun stop() {
        chromecastProtocol.stop()
        _uiState.value = CastUiState()
    }

    override fun onCleared() {
        // Release the MediaController future to unbind from the service.
        // Not doing this leaks the service binding.
        controllerFuture?.let { MediaController.releaseFuture(it) }
        _player.value = null
        super.onCleared()
    }
}
