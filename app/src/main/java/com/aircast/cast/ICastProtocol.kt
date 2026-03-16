package com.aircast.cast

import com.aircast.domain.model.CastDevice
import kotlinx.coroutines.flow.StateFlow

/**
 * Protocol abstraction for casting. Chromecast implements this in Phase 3.
 * DLNA will implement this in Phase 4 using the same interface.
 */
interface ICastProtocol {
    /** True if this protocol can operate on the current device (e.g., Play Services present for Cast). */
    val isAvailable: Boolean

    /** Emits true while a cast session is actively connected. */
    val isSessionActive: StateFlow<Boolean>

    /**
     * Connect to [device] and start playing [url].
     * [title] is shown in the media notification and on the cast receiver.
     * Safe to call from any coroutine scope; dispatches internally.
     */
    suspend fun play(device: CastDevice, url: String, title: String)

    /** Pause the current cast session. No-op if not playing. */
    fun pause()

    /** Resume after pause. No-op if not paused. */
    fun resume()

    /**
     * Seek to [positionMs] milliseconds from the start.
     * No-op if not in an active session.
     */
    fun seekTo(positionMs: Long)

    /** Stop casting and release the session. No-op if idle. */
    fun stop()

    /**
     * Set volume as a fraction 0.0–1.0.
     * Chromecast: maps to CastPlayer.setDeviceVolume().
     * DLNA: maps to DLNACast.setVolume() (0–100 Int).
     */
    fun setVolume(level: Float)

    /** Current volume as 0.0–1.0. Returns null if unknown. */
    fun getVolume(): Float?
}
