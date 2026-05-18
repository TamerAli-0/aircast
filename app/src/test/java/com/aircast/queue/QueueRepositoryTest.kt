package com.aircast.queue

import com.aircast.domain.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class QueueRepositoryTest {

    private lateinit var repo: QueueRepository

    private fun makeMediaItem(title: String) = MediaItem(
        title = title,
        url = "https://example.com/$title.mp4"
    )

    @Before
    fun setup() {
        repo = QueueRepository()
    }

    // QUEUE-01: Add
    @Test
    fun `add puts item in queue`() {
        repo.add(makeMediaItem("Video 1"))
        assertEquals(1, repo.queue.value.size)
        assertEquals("Video 1", repo.queue.value[0].mediaItem.title)
    }

    // QUEUE-01: Remove
    @Test
    fun `remove deletes item by id`() {
        repo.add(makeMediaItem("Video 1"))
        repo.add(makeMediaItem("Video 2"))
        val id = repo.queue.value[0].id
        repo.remove(id)
        assertEquals(1, repo.queue.value.size)
        assertEquals("Video 2", repo.queue.value[0].mediaItem.title)
    }

    // QUEUE-01: Reorder
    @Test
    fun `move reorders items correctly`() {
        repo.add(makeMediaItem("A"))
        repo.add(makeMediaItem("B"))
        repo.add(makeMediaItem("C"))
        repo.move(0, 2) // A moves to end
        assertEquals("B", repo.queue.value[0].mediaItem.title)
        assertEquals("C", repo.queue.value[1].mediaItem.title)
        assertEquals("A", repo.queue.value[2].mediaItem.title)
    }

    @Test
    fun `positions are re-indexed after remove`() {
        repo.add(makeMediaItem("A"))
        repo.add(makeMediaItem("B"))
        repo.add(makeMediaItem("C"))
        repo.remove(repo.queue.value[1].id)
        assertEquals(listOf(0, 1), repo.queue.value.map { it.position })
    }

    @Test
    fun `dequeue returns first item and removes it`() {
        repo.add(makeMediaItem("First"))
        repo.add(makeMediaItem("Second"))
        val dequeued = repo.dequeue()
        assertEquals("First", dequeued?.mediaItem?.title)
        assertEquals(1, repo.queue.value.size)
        assertEquals("Second", repo.queue.value[0].mediaItem.title)
    }

    @Test
    fun `dequeue on empty queue returns null`() {
        assertNull(repo.dequeue())
    }

    @Test
    fun `clear empties queue`() {
        repo.add(makeMediaItem("A"))
        repo.add(makeMediaItem("B"))
        repo.clear()
        assertTrue(repo.isEmpty)
    }
}
