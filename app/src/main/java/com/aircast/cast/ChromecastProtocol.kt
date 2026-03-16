package com.aircast.cast

import android.content.Context
import androidx.media3.common.Player
import com.aircast.domain.model.CastDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ICastProtocol implementation for Chromecast.
 *
 * Delegates all play/pause/seek/stop operations to the Player reference
 * managed by CastViewModel. CastViewModel holds the MediaController bound to
 * CastPlaybackService; this class receives that player via setPlayer().
 *
 * Phase 4 will add DlnaProtocol implementing the same ICastProtocol interface.
 */
@Singleton
class ChromecastProtocol @Inject constructor(
    @ApplicationContext private val context: Context,
    private val castRepository: CastRepository
) : ICastProtocol {

    override val isAvailable: Boolean
        get() = castRepository.castAvailable

    private val _isSessionActive = MutableStateFlow(false)
    override val isSessionActive: StateFlow<Boolean> = _isSessionActive

    // Injected by CastViewModel after MediaController is built.
    // Nullable because MediaController.buildAsync() is asynchronous.
    private var player: Player? = null

    // Cached volume level (0.0–1.0); updated on setVolume and read by getVolume.
    private var volumeLevel: Float = 0.5f

    fun setPlayer(player: Player?) {
        this.player = player
    }

    fun setSessionActive(active: Boolean) {
        _isSessionActive.value = active
    }

    override suspend fun play(device: CastDevice, url: String, title: String) {
        // MediaItem construction and player dispatch handled in CastViewModel.castUrl().
        // This method exists to satisfy ICastProtocol — ViewModel calls it after
        // building the MediaItem directly for efficiency.
    }

    override fun pause() {
        player?.pause()
    }

    override fun resume() {
        player?.play()
    }

    override fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs)
    }

    override fun stop() {
        player?.stop()
        _isSessionActive.value = false
    }

    override fun setVolume(level: Float) {
        val p = player ?: return
        val clamped = level.coerceIn(0f, 1f)
        volumeLevel = clamped
        if (p.isCommandAvailable(Player.COMMAND_SET_DEVICE_VOLUME)) {
            p.setDeviceVolume(
                (clamped * p.deviceInfo.maxVolume).toInt(),
                0 // flags: 0 = no notification
            )
        } else {
            // Fallback: stream volume (signal level, not speaker)
            p.volume = clamped
        }
    }

    override fun getVolume(): Float? {
        val p = player ?: return null
        return if (p.isCommandAvailable(Player.COMMAND_GET_VOLUME)) {
            val range = p.deviceInfo.maxVolume - p.deviceInfo.minVolume
            if (range > 0) (p.deviceVolume - p.deviceInfo.minVolume).toFloat() / range else volumeLevel
        } else p.volume
    }
}
