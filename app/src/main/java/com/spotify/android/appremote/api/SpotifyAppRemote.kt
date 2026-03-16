package com.spotify.android.appremote.api

import android.content.Context
import android.graphics.Bitmap
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState

class SpotifyAppRemote private constructor() {
    val isConnected: Boolean = false

    val playerApi: PlayerApi = PlayerApi()
    val imagesApi: ImagesApi = ImagesApi()

    companion object {
        fun connect(context: Context, params: ConnectionParams, listener: Connector.ConnectionListener) {
            listener.onFailure(Exception("Spotify SDK stub — install real AAR from developer.spotify.com"))
        }

        fun disconnect(remote: SpotifyAppRemote) {}
    }
}

class PlayerApi {
    fun subscribeToPlayerState(): Subscription<PlayerState>? = null
    fun resume(): CallResult<Void?>? = null
    fun pause(): CallResult<Void?>? = null
    fun skipNext(): CallResult<Void?>? = null
    fun skipPrevious(): CallResult<Void?>? = null
    fun seekTo(positionMs: Long): CallResult<Void?>? = null
    fun play(uri: String): CallResult<Void?>? = null
    fun setShuffle(enabled: Boolean): CallResult<Void?>? = null
    fun setRepeat(mode: Int): CallResult<Void?>? = null
}

class ImagesApi {
    fun getImage(uri: ImageUri): CallResult<Bitmap> {
        return object : CallResult<Bitmap> {
            override fun setResultCallback(callback: (Bitmap) -> Unit) = this
            override fun setErrorCallback(callback: (Throwable) -> Unit) = this
        }
    }
}
