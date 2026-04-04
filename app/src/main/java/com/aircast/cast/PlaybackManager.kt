package com.aircast.cast

import android.util.Log
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.aircast.cast.AirPlayProtocol
import com.aircast.cast.CastSessionManager
import com.aircast.cast.ChromecastProtocol
import com.aircast.cast.ConnectSDKProtocol
import com.aircast.cast.ICastProtocol
import com.aircast.cast.PlaybackPositionTracker
import com.aircast.cast.PlaybackSnapshot
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "PlaybackManager"

/**
 * Singleton managing playback controls and player-state observation.
 *
 * Extracts all playback control logic from CastViewModel so the VM becomes a thin wrapper.
 * Delegates to the appropriate protocol (Chromecast / AirPlay / ConnectSDK) based on session state.
 */
@Singleton
class PlaybackManager @Inject constructor(
    private val castSessionManager: CastSessionManager,
    private val chromecastProtocol: ChromecastProtocol,
    private val connectSdkProtocol: ConnectSDKProtocol,
    private val airPlayProtocol: AirPlayProtocol,
    private val positionTracker: PlaybackPositionTracker
) {

    // ── Controller attachment ────────────────────────────────────────────────

    /**
     * Attach the MediaController after it has been built by [CastSessionCoordinator].
     * Wires up the Player.Listener and starts the position tick.
     *
     * @param onSnapshot Callback for position/state snapshots delivered every second.
     */
    fun attachController(
        controller: MediaController,
        scope: CoroutineScope,
        onSnapshot: (PlaybackSnapshot) -> Unit
    ) {
        observePlayerState(controller)
        startPositionTick(controller, scope, onSnapshot)
    }

    // ── Playback controls ────────────────────────────────────────────────────

    fun pause() {
        Log.wtf(TAG, "pause: chromcast=${castSessionManager.isConnected.value}")
        if (castSessionManager.isConnected.value) castSessionManager.pause()
        else activeProtocol().pause()
    }

    fun resume() {
        if (castSessionManager.isConnected.value) castSessionManager.play()
        else activeProtocol().resume()
    }

    fun seekTo(positionMs: Long) {
        if (castSessionManager.isConnected.value) castSessionManager.seekTo(positionMs)
        else activeProtocol().seekTo(positionMs)
    }

    fun setVolume(level: Float) {
        when {
            connectSdkProtocol.isSessionActive.value -> connectSdkProtocol.setVolume(level)
            else                                     -> chromecastProtocol.setVolume(level)
        }
    }

    fun stop() {
        positionTracker.stop()
        castSessionManager.unregisterMediaCallback()
        if (castSessionManager.isConnected.value) castSessionManager.stop()
        else activeProtocol().stop()
    }

    /**
     * Stop playback and return the current position for local playback handoff.
     * Callers should invoke [stop] directly and capture position before calling.
     */
    fun getPosition(): Long = castSessionManager.getPositionMs()

    // ── Player.Listener ──────────────────────────────────────────────────────

    // Listener callbacks exposed as lambdas — set by the coordinator/VM after attaching
    var onIsPlayingChanged: ((Boolean) -> Unit)? = null
    var onPlaybackStateChanged: ((isSessionActive: Boolean, isBuffering: Boolean) -> Unit)? = null
    var onPlayerError: ((String?) -> Unit)? = null
    var onVolumeChanged: ((Float) -> Unit)? = null

    /**
     * CAST-01 audit conclusion: The protocolActive guard is sufficient to prevent ghost cast bar
     * state when the TV is powered off mid-cast. When the TV powers off, the Cast SDK fires
     * onSessionEnded on CastSessionManager, which immediately sets isConnected = false. By the
     * time the MediaController receives STATE_ENDED and onPlaybackStateChanged fires,
     * castSessionManager.isConnected.value is already false → protocolActive is false →
     * computeIsSessionActive returns false. No additional RemoteMediaClient.mediaStatus null
     * check is required — the StateFlow transition happens before the player state callback.
     */

    /**
     * Pure function that computes whether the cast session should be considered active for UI.
     * Extracted to allow direct unit testing without a live MediaController or player.
     *
     * @param protocolActive true if any cast protocol (Chromecast/AirPlay/ConnectSDK) is connected
     * @param hasMedia true if the player has at least one media item loaded
     * @param playbackState current ExoPlayer state (Player.STATE_READY=3, STATE_BUFFERING=2, etc.)
     * @return true when cast bar should be shown (Now Casting state)
     */
    internal fun computeIsSessionActive(
        protocolActive: Boolean,
        hasMedia: Boolean,
        playbackState: Int
    ): Boolean = protocolActive && hasMedia &&
        (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

    private fun observePlayerState(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                chromecastProtocol.setSessionActive(
                    isPlaying || controller.playbackState == Player.STATE_BUFFERING
                )
                onIsPlayingChanged?.invoke(isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                Log.wtf(TAG, "onPlaybackStateChanged: state=$playbackState")
                val hasMedia = controller.mediaItemCount > 0
                // Dual health check: at least one protocol must be active (Chromecast session
                // connected, AirPlay session active, or ConnectSDK session active) before the
                // cast bar is shown. This prevents false-positive "Now Casting" when the
                // MediaController has stale state from a prior session.
                val protocolActive = castSessionManager.isConnected.value ||
                    airPlayProtocol.isSessionActive.value ||
                    connectSdkProtocol.isSessionActive.value
                val active = computeIsSessionActive(protocolActive, hasMedia, playbackState)
                val buffering = playbackState == Player.STATE_BUFFERING
                chromecastProtocol.setSessionActive(active)
                onPlaybackStateChanged?.invoke(active, buffering)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onPlayerError?.invoke(error.message)
            }

            override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) {
                val range = controller.deviceInfo.maxVolume - controller.deviceInfo.minVolume
                if (range > 0) {
                    val level = (volume - controller.deviceInfo.minVolume).toFloat() / range
                    onVolumeChanged?.invoke(level)
                }
            }
        })
    }

    private fun startPositionTick(
        controller: MediaController,
        scope: CoroutineScope,
        onSnapshot: (PlaybackSnapshot) -> Unit
    ) {
        positionTracker.start(
            scope = scope,
            getControllerPosition = { controller.currentPosition },
            getControllerDuration = { controller.duration },
            onSnapshot = onSnapshot
        )
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private fun activeProtocol(): ICastProtocol = when {
        airPlayProtocol.isSessionActive.value    -> airPlayProtocol
        connectSdkProtocol.isSessionActive.value -> connectSdkProtocol
        else                                     -> chromecastProtocol
    }
}
