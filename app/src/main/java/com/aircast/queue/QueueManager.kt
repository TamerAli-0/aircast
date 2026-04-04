package com.aircast.queue

import androidx.annotation.VisibleForTesting
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wires Player.STATE_ENDED to auto-advance the queue.
 *
 * Call [attach] once the MediaController is available (after CastViewModel's connectToService).
 * QueueManager uses its own SupervisorJob scope so it outlives individual ViewModel instances.
 *
 * CAST-03: isAdvancing guard prevents the double-fire race condition where ExoPlayer emits
 * STATE_ENDED twice in quick succession (e.g. at end of buffered content). Without the guard,
 * both fires would dequeue separate items — silently skipping one. The @Volatile annotation
 * ensures visibility across threads. The finally block resets isAdvancing even if onAdvance
 * throws, so the queue is never permanently blocked.
 */
@Singleton
class QueueManager @Inject constructor(
    private val queueRepository: QueueRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Callback to trigger casting the next item — set by CastViewModel
    var onAdvance: ((url: String, title: String) -> Unit)? = null

    // CAST-03: Guard against double STATE_ENDED fires. @Volatile ensures cross-thread visibility.
    @Volatile private var isAdvancing = false

    fun attach(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    advanceToNext()
                }
            }
        })
    }

    private fun advanceToNext() {
        if (isAdvancing) return
        isAdvancing = true
        val next = queueRepository.dequeue() ?: run { isAdvancing = false; return }
        scope.launch {
            try {
                onAdvance?.invoke(next.mediaItem.url, next.mediaItem.title)
            } finally {
                isAdvancing = false
            }
        }
    }

    /**
     * Test-only entry point for triggering [advanceToNext] without a Player instance.
     * Kept internal to avoid leaking this into production API surface.
     */
    @VisibleForTesting
    internal fun triggerAdvance() = advanceToNext()
}
