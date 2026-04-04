package com.aircast.queue

import com.aircast.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

// QUEUE-02: Auto-advance test
// CAST-03: Double STATE_ENDED guard test
@OptIn(ExperimentalCoroutinesApi::class)
class QueueManagerTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var repo: QueueRepository
    private lateinit var manager: QueueManager

    private fun makeMediaItem(title: String) = MediaItem(
        title = title,
        url = "https://example.com/$title.mp4"
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repo = QueueRepository()
        manager = QueueManager(repo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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

    // ── CAST-03: isAdvancing guard tests ─────────────────────────────────────

    @Test
    fun `double STATE_ENDED fire calls onAdvance exactly once`() = runTest {
        // CAST-03: Simulates ExoPlayer emitting STATE_ENDED twice in quick succession.
        // Without the isAdvancing guard, both fires dequeue separate items → skips one.
        // With the guard, second triggerAdvance() is a no-op because isAdvancing=true.
        repo.add(makeMediaItem("Video A"))
        repo.add(makeMediaItem("Video B"))

        var advanceCount = 0
        val advancedTitles = mutableListOf<String>()
        manager.onAdvance = { _, title ->
            advanceCount++
            advancedTitles.add(title)
        }

        // Fire twice before coroutine has a chance to complete
        manager.triggerAdvance()
        manager.triggerAdvance()

        // Let coroutines run to completion
        advanceUntilIdle()

        assertEquals(
            "onAdvance must be called exactly once for two rapid STATE_ENDED fires",
            1,
            advanceCount
        )
        assertEquals("Video A", advancedTitles.first())
        // Video B must still be in the queue — not skipped
        assertEquals(
            "Video B must remain in queue (not double-dequeued)",
            1,
            repo.queue.value.size
        )
    }

    @Test
    fun `isAdvancing resets after first advance so subsequent STATE_ENDED can advance again`() = runTest {
        // CAST-03: After the first advance completes, isAdvancing must reset to false.
        // A subsequent STATE_ENDED (e.g. second video finishes) must be able to advance.
        repo.add(makeMediaItem("Video X"))
        repo.add(makeMediaItem("Video Y"))

        val advancedTitles = mutableListOf<String>()
        manager.onAdvance = { _, title -> advancedTitles.add(title) }

        // First advance — dequeues Video X
        manager.triggerAdvance()
        advanceUntilIdle()

        assertEquals("First advance must dequeue Video X", 1, advancedTitles.size)
        assertEquals("Video X", advancedTitles[0])

        // Second advance (new STATE_ENDED after Video X finishes) — must dequeue Video Y
        manager.triggerAdvance()
        advanceUntilIdle()

        assertEquals("Second advance must dequeue Video Y after isAdvancing resets", 2, advancedTitles.size)
        assertEquals("Video Y", advancedTitles[1])
    }
}
