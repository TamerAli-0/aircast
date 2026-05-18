package com.aircast.cast

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    private val connectSdkProtocol: ConnectSDKProtocol,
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

        connectSdkProtocol.isSessionActive.value -> PlaybackSnapshot(
            positionMs = 0L,   // ConnectSDK position polling requires async getPosition() callback — not available synchronously
            durationMs = 0L,
            isPlaying = true,
            isActive = true,
            volumeLevel = connectSdkProtocol.getVolume()
        )

        chromecastProtocol.isSessionActive.value -> {
            val vol = chromecastProtocol.getVolume()
            PlaybackSnapshot(
                positionMs = getControllerPosition().coerceAtLeast(0L),
                durationMs = getControllerDuration().coerceAtLeast(0L),
                isPlaying = false,
                isActive = true,
                volumeLevel = vol
            )
        }

        else -> null
    }
}
