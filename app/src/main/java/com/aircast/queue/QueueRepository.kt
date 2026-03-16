package com.aircast.queue

import com.aircast.domain.model.MediaItem
import com.aircast.domain.model.QueueItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QueueRepository @Inject constructor() {

    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    fun add(item: MediaItem) {
        val current = _queue.value.toMutableList()
        current.add(
            QueueItem(
                id = UUID.randomUUID().toString(),
                mediaItem = item,
                position = current.size
            )
        )
        _queue.value = current.mapIndexed { i, q -> q.copy(position = i) }
    }

    fun remove(id: String) {
        _queue.value = _queue.value
            .filter { it.id != id }
            .mapIndexed { i, q -> q.copy(position = i) }
    }

    /** Move item at [fromIndex] to [toIndex] — used for drag reorder. */
    fun move(fromIndex: Int, toIndex: Int) {
        val current = _queue.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        _queue.value = current.mapIndexed { i, q -> q.copy(position = i) }
    }

    /** Returns and removes the first item. Returns null if queue is empty. */
    fun dequeue(): QueueItem? {
        val current = _queue.value.toMutableList()
        if (current.isEmpty()) return null
        val first = current.removeAt(0)
        _queue.value = current.mapIndexed { i, q -> q.copy(position = i) }
        return first
    }

    fun peek(): QueueItem? = _queue.value.firstOrNull()

    fun clear() {
        _queue.value = emptyList()
    }

    val isEmpty: Boolean get() = _queue.value.isEmpty()
}
