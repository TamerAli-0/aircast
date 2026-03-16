package com.aircast.queue

import android.util.Log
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
 */
@Singleton
class QueueManager @Inject constructor(
    private val queueRepository: QueueRepository
) {
    companion object {
        private const val TAG = "QueueManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Callback to trigger casting the next item — set by CastViewModel
    var onAdvance: ((url: String, title: String) -> Unit)? = null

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
        val next = queueRepository.dequeue() ?: return
        Log.d(TAG, "Auto-advancing to: ${next.mediaItem.title}")
        scope.launch {
            onAdvance?.invoke(next.mediaItem.url, next.mediaItem.title)
        }
    }
}
