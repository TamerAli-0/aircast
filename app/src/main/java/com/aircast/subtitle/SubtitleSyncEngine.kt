package com.aircast.subtitle

import com.aircast.domain.model.SubtitleCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Polls the Cast player position every 100ms and fires [onCueChange] only when the
 * active cue text changes. Applies [offsetMs] to shift all cue timings.
 *
 * Note: CastPlayer.currentPosition lags actual receiver position by ~100-300ms.
 * A 200ms bias is baked into the offset calculation to compensate.
 *
 * Threading: [onCueChange] is called on the coroutine dispatcher of [scope].
 * Wire the callback to post messages on the main thread if needed.
 */
class SubtitleSyncEngine(
    private val cues: List<SubtitleCue>,
    private val onCueChange: (String) -> Unit,
    private val scope: CoroutineScope
) {
    companion object {
        private const val CAST_LATENCY_BIAS_MS = 200L
        private const val POLL_INTERVAL_MS = 100L
    }

    /** Total offset in ms applied to all cue timings. Positive = show subtitles earlier. */
    var offsetMs: Long = 0L
        private set

    private var job: Job? = null

    fun start(getPositionMs: () -> Long) {
        job?.cancel()
        var lastCueText = ""
        job = scope.launch {
            while (isActive) {
                val pos = getPositionMs() + offsetMs + CAST_LATENCY_BIAS_MS
                val current = cues.firstOrNull { pos in it.startMs..it.endMs }
                val text = current?.text ?: ""
                if (text != lastCueText) {
                    lastCueText = text
                    onCueChange(text)
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    fun adjustOffset(deltaMs: Long) {
        offsetMs += deltaMs
    }

    fun resetOffset() {
        offsetMs = 0L
    }

    val isRunning: Boolean get() = job?.isActive == true
}
