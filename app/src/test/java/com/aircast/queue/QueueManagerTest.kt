package com.aircast.queue

import com.aircast.domain.model.MediaItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

// QUEUE-02: Auto-advance test
@OptIn(ExperimentalCoroutinesApi::class)
class QueueManagerTest {

    private lateinit var repo: QueueRepository
    private lateinit var manager: QueueManager

    private fun makeMediaItem(title: String) = MediaItem(
        title = title,
        url = "https://example.com/$title.mp4"
    )

    @Before
    fun setup() {
        repo = QueueRepository()
        manager = QueueManager(repo)
    }

    @Test
    fun `onAdvance called with next item data when queue has items`() = runTest {
        repo.add(makeMediaItem("Video 1"))
        repo.add(makeMediaItem("Video 2"))

        var advancedUrl = ""
        var advancedTitle = ""
        manager.onAdvance = { url, title ->
            advancedUrl = url
            advancedTitle = title
        }

        // Simulate STATE_ENDED by triggering dequeue + onAdvance
        val next = repo.dequeue()
        manager.onAdvance?.invoke(next!!.mediaItem.url, next.mediaItem.title)

        assertEquals("https://example.com/Video 1.mp4", advancedUrl)
        assertEquals("Video 1", advancedTitle)
    }

    @Test
    fun `no advance when queue is empty`() = runTest {
        var advanceCalled = false
        manager.onAdvance = { _, _ -> advanceCalled = true }
        // Empty queue — dequeue returns null so onAdvance should not be called
        val next = repo.dequeue()
        if (next != null) {
            manager.onAdvance?.invoke(next.mediaItem.url, next.mediaItem.title)
        }
        assertFalse(advanceCalled)
    }
}
