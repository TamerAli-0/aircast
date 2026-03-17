package com.aircast.cast

import android.util.Log
import com.yinnho.upnpcast.DLNACast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "PositionTracker"
private const val TICK_INTERVAL_MS = 1_000L

data class PlaybackSnapshot(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isActive: Boolean = false,
    val volumeLevel: Float? = null,
    val isBuffering: Boolean = false,
    val dlnaTransportStatus: String? = null
)

/**
 * Periodically polls playback position from the active protocol and emits snapshots.
 * Decouples the polling loop from CastViewModel so the VM stays focused on coordination.
 */
@Singleton
class PlaybackPositionTracker @Inject constructor(
    private val chromecastProtocol: ChromecastProtocol,
    private val dlnaProtocol: DlnaProtocol,
    private val airPlayProtocol: AirPlayProtocol
) {
    private var tickJob: Job? = null

    fun start(
        scope: CoroutineScope,
        getControllerPosition: () -> Long,
        getControllerDuration: () -> Long,
        onSnapshot: (PlaybackSnapshot) -> Unit
    ) {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                val snapshot = pollCurrentProtocol(getControllerPosition, getControllerDuration)
                if (snapshot != null) onSnapshot(snapshot)
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        tickJob?.cancel()
        tickJob = null
    }

    private suspend fun pollCurrentProtocol(
        getControllerPosition: () -> Long,
        getControllerDuration: () -> Long
    ): PlaybackSnapshot? = when {
        airPlayProtocol.isSessionActive.value -> PlaybackSnapshot(
            positionMs = airPlayProtocol.getPositionMs(),
            durationMs = airPlayProtocol.getDurationMs(),
            isPlaying = true,
            isActive = true
        )

        dlnaProtocol.isSessionActive.value -> try {
            val (state, posMs, durMs) = withContext(Dispatchers.IO) {
                Triple(
                    DLNACast.getState(),
                    DLNACast.getProgress()?.first ?: 0L,
                    DLNACast.getProgress()?.second ?: 0L
                )
            }
            val transportStatus = when (state.playbackState) {
                DLNACast.PlaybackState.PLAYING -> "Playing"
                DLNACast.PlaybackState.PAUSED -> "Paused"
                DLNACast.PlaybackState.STOPPED -> "Stopped"
                DLNACast.PlaybackState.BUFFERING -> "Buffering"
                DLNACast.PlaybackState.ERROR -> "Error"
                DLNACast.PlaybackState.IDLE -> "Idle"
            }
            PlaybackSnapshot(
                positionMs = posMs.coerceAtLeast(0L),
                durationMs = durMs.coerceAtLeast(0L),
                isPlaying = state.isPlaying,
                isActive = state.isConnected,
                volumeLevel = dlnaProtocol.getVolume(),
                isBuffering = state.playbackState == DLNACast.PlaybackState.BUFFERING,
                dlnaTransportStatus = transportStatus
            )
        } catch (_: Exception) {
            null
        }

        else -> {
            val vol = chromecastProtocol.getVolume()
            PlaybackSnapshot(
                positionMs = getControllerPosition().coerceAtLeast(0L),
                durationMs = getControllerDuration().coerceAtLeast(0L),
                isPlaying = false,
                isActive = true,
                volumeLevel = vol
            )
        }
    }
}
