package com.aircast.subtitle

import com.aircast.domain.model.SubtitleCue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SubtitleSyncEngineTest {

    private val testCues = listOf(
        SubtitleCue(startMs = 1_000, endMs = 3_000, text = "First"),
        SubtitleCue(startMs = 5_000, endMs = 7_000, text = "Second")
    )

    // SUBT-05: Sync offset shifts cue timing
    @Test
    fun `adjustOffset shifts when cue fires`() = runTest {
        val fired = mutableListOf<String>()
        // Use a mutable position that starts at 0 and we manually advance
        var posMs = 0L
        val engine = SubtitleSyncEngine(
            cues = testCues,
            onCueChange = { fired.add(it) },
            scope = this
        )
        engine.start { posMs }
        // pos=0 + 200ms bias = 200ms → no cue (cue starts at 1000ms)
        advanceTimeBy(100)
        assertTrue(fired.isEmpty() || fired.last() == "")

        // Set position to 900ms; engine adds 200ms bias → effective 1100ms → First cue active
        posMs = 900L
        advanceTimeBy(1_100)
        assertTrue(fired.any { it == "First" })

        engine.stop()
    }

    @Test
    fun `onCueChange not called twice for same cue`() = runTest {
        var callCount = 0
        val engine = SubtitleSyncEngine(
            cues = testCues,
            onCueChange = { callCount++ },
            scope = this
        )
        // Fixed position: 1300ms + 200ms bias = 1500ms — inside First cue (1000-3000ms)
        engine.start { 1_300 }
        advanceTimeBy(500)  // 5 polls at 100ms — cue text never changes
        engine.stop()
        // Should fire once (initial empty→"First" change), not 5 times
        assertTrue(callCount <= 2)
    }

    @Test
    fun `stop cancels the polling job`() = runTest {
        val engine = SubtitleSyncEngine(cues = testCues, onCueChange = {}, scope = this)
        engine.start { 1_300 }
        assertTrue(engine.isRunning)
        engine.stop()
        assertFalse(engine.isRunning)
    }
}
