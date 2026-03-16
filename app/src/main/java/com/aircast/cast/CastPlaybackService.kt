package com.aircast.cast

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground MediaSessionService that holds the CastPlayer (wrapping ExoPlayer).
 *
 * Lifecycle:
 * - Created when any client calls MediaController.buildAsync() with this service's SessionToken.
 * - Stays alive in the foreground as long as media is playing (auto-managed by MediaSessionService).
 * - Destroyed when onTaskRemoved() fires (user swipes app away) — pauseAllPlayersAndStopSelf()
 *   stops the foreground service cleanly and avoids a phantom notification.
 *
 * Threading: ExoPlayer and CastPlayer must be created on the main thread (enforced by
 * MediaSessionService.onCreate() running on main).
 *
 * Android 14: foregroundServiceType="mediaPlayback" declared in manifest (Task 1).
 */
@AndroidEntryPoint
class CastPlaybackService : MediaSessionService() {

    @Inject
    lateinit var castRepository: CastRepository

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var castPlayer: CastPlayer? = null

    override fun onCreate() {
        super.onCreate()

        // Guard: do not create CastPlayer if Play Services unavailable.
        // MediaSessionService can still run with ExoPlayer-only in that case,
        // but Phase 3 is Chromecast-only so we skip service setup entirely.
        if (!castRepository.castAvailable) return

        val exo = ExoPlayer.Builder(this).build()
        exoPlayer = exo

        val cast = CastPlayer.Builder(this)
            .setLocalPlayer(exo)
            .build()
        castPlayer = cast

        cast.setSessionAvailabilityListener(object : SessionAvailabilityListener {
            override fun onCastSessionAvailable() {
                // CastPlayer now routing to Chromecast — no action needed,
                // CastPlayer.Builder handles the local→remote handoff automatically.
            }

            override fun onCastSessionUnavailable() {
                // Cast session dropped — CastPlayer falls back to ExoPlayer (local).
                // In Phase 3 we stop playback on disconnect rather than fall through to local.
                cast.stop()
            }
        })

        mediaSession = MediaSession.Builder(this, cast).build()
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
        castPlayer = null
        super.onDestroy()
    }

    /**
     * Stop and self-terminate when user swipes the app from recents.
     * Prevents a phantom media notification with no way to dismiss.
     */
    @OptIn(UnstableApi::class)
    override fun onTaskRemoved(rootIntent: Intent?) {
        pauseAllPlayersAndStopSelf()
    }
}
