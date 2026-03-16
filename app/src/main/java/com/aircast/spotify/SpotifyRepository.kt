package com.aircast.spotify

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.aircast.app.BuildConfig
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

data class SpotifyTrack(
    val title: String,
    val artist: String,
    val album: String,
    val imageUri: ImageUri?,
    val durationMs: Long,
    val isPodcast: Boolean
)

data class SpotifyState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val track: SpotifyTrack? = null,
    val positionMs: Long = 0L,
    val error: String? = null
)

@Singleton
class SpotifyRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "SpotifyRepo"
        private const val REDIRECT_URI = "aircast://spotify-auth"
    }

    private var appRemote: SpotifyAppRemote? = null
    private var playerStateSubscription: Subscription<PlayerState>? = null

    private val _state = MutableStateFlow(SpotifyState())
    val state: StateFlow<SpotifyState> = _state.asStateFlow()

    private val _artwork = MutableStateFlow<Bitmap?>(null)
    val artwork: StateFlow<Bitmap?> = _artwork.asStateFlow()

    val isAvailable: Boolean
        get() = BuildConfig.SPOTIFY_CLIENT_ID.isNotBlank()

    val isConnected: Boolean
        get() = appRemote?.isConnected == true

    suspend fun connect(): Result<Unit> {
        if (!isAvailable) {
            return Result.failure(Exception("Spotify Client ID not configured"))
        }
        if (appRemote?.isConnected == true) {
            return Result.success(Unit)
        }
        return try {
            val remote = connectInternal(showAuthView = true)
            appRemote = remote
            subscribeToPlayerState(remote)
            _state.value = _state.value.copy(isConnected = true, error = null)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Spotify connect failed", e)
            val msg = when {
                e.message?.contains("AUTHENTICATION_SERVICE_UNKNOWN") == true ->
                    "Spotify app not installed"
                e.message?.contains("AUTHENTICATION_SERVICE_UNAVAILABLE") == true ->
                    "Spotify app needs update"
                e.message?.contains("UserNotAuthorizedException") == true ->
                    "Please authorize AirCast in Spotify"
                else -> e.message ?: "Connection failed"
            }
            _state.value = _state.value.copy(isConnected = false, error = msg)
            Result.failure(Exception(msg))
        }
    }

    private suspend fun connectInternal(showAuthView: Boolean): SpotifyAppRemote =
        suspendCoroutine { cont ->
            SpotifyAppRemote.connect(
                context,
                ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
                    .setRedirectUri(REDIRECT_URI)
                    .showAuthView(showAuthView)
                    .build(),
                object : Connector.ConnectionListener {
                    override fun onConnected(remote: SpotifyAppRemote) {
                        cont.resume(remote)
                    }
                    override fun onFailure(error: Throwable) {
                        cont.resumeWithException(error)
                    }
                }
            )
        }

    private fun subscribeToPlayerState(remote: SpotifyAppRemote) {
        playerStateSubscription?.cancel()
        playerStateSubscription = remote.playerApi.subscribeToPlayerState()
            ?.setEventCallback { playerState ->
                val track = playerState.track?.let { t ->
                    SpotifyTrack(
                        title = t.name ?: "",
                        artist = t.artist?.name ?: "",
                        album = t.album?.name ?: "",
                        imageUri = t.imageUri,
                        durationMs = t.duration,
                        isPodcast = t.isPodcast
                    )
                }
                _state.value = _state.value.copy(
                    isPlaying = !playerState.isPaused && playerState.track != null,
                    isPaused = playerState.isPaused,
                    track = track,
                    positionMs = playerState.playbackPosition
                )
                // Fetch artwork for current track
                val imageUri = playerState.track?.imageUri
                if (imageUri != null) {
                    remote.imagesApi.getImage(imageUri)
                        .setResultCallback { bitmap -> _artwork.value = bitmap }
                        .setErrorCallback { Log.e(TAG, "Artwork fetch failed", it) }
                }
            }
            ?.setErrorCallback { error ->
                Log.e(TAG, "Player state subscription error", error)
            }
    }

    fun play() {
        appRemote?.playerApi?.resume()
            ?.setErrorCallback { Log.e(TAG, "play failed", it) }
    }

    fun pause() {
        appRemote?.playerApi?.pause()
            ?.setErrorCallback { Log.e(TAG, "pause failed", it) }
    }

    fun skipNext() {
        appRemote?.playerApi?.skipNext()
            ?.setErrorCallback { Log.e(TAG, "skipNext failed", it) }
    }

    fun skipPrevious() {
        appRemote?.playerApi?.skipPrevious()
            ?.setErrorCallback { Log.e(TAG, "skipPrev failed", it) }
    }

    fun seekTo(positionMs: Long) {
        appRemote?.playerApi?.seekTo(positionMs)
            ?.setErrorCallback { Log.e(TAG, "seekTo failed", it) }
    }

    fun playUri(spotifyUri: String) {
        appRemote?.playerApi?.play(spotifyUri)
            ?.setErrorCallback { Log.e(TAG, "playUri failed", it) }
    }

    fun setShuffle(enabled: Boolean) {
        appRemote?.playerApi?.setShuffle(enabled)
            ?.setErrorCallback { Log.e(TAG, "setShuffle failed", it) }
    }

    fun setRepeat(repeatMode: Int) {
        appRemote?.playerApi?.setRepeat(repeatMode)
            ?.setErrorCallback { Log.e(TAG, "setRepeat failed", it) }
    }

    fun disconnect() {
        playerStateSubscription?.cancel()
        playerStateSubscription = null
        appRemote?.let { SpotifyAppRemote.disconnect(it) }
        appRemote = null
        _state.value = SpotifyState()
        _artwork.value = null
    }
}
