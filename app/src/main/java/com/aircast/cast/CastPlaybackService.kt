package com.aircast.cast

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground MediaSessionService for media notification.
 *
 * Chromecast casting is handled by CastSessionManager + RemoteMediaClient directly.
 * This service only provides:
 * - Foreground service notification (required for background playback)
 * - MediaSession for system media controls (lock screen, notification)
 * - ExoPlayer for local playback fallback
 *
 * CastPlayer removed — it conflicts with CastSessionManager by trying to
 * auto-sync the Cast session queue, causing NPE in DefaultMediaItemConverter.
 */
@AndroidEntryPoint
class CastPlaybackService : MediaSessionService() {

    @Inject
    lateinit var castRepository: CastRepository

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val exo = ExoPlayer.Builder(this).build()
        exoPlayer = exo
        mediaSession = MediaSession.Builder(this, exo).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }

    @OptIn(UnstableApi::class)
    override fun onTaskRemoved(rootIntent: Intent?) {
        pauseAllPlayersAndStopSelf()
    }
}
