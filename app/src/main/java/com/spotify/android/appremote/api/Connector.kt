package com.spotify.android.appremote.api

interface Connector {
    interface ConnectionListener {
        fun onConnected(remote: SpotifyAppRemote)
        fun onFailure(error: Throwable)
    }
}
