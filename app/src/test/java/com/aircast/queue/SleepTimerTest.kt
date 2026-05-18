package com.aircast.queue

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerTest {

    // QUEUE-05: Timer fires onExpired after duration
    @Test
    fun `timer fires after duration`() = runTest {
        val timer = SleepTimerManager()
        var expired = false
        timer.start(durationMs = 5_000L, scope = this) { expired = true }
        advanceTimeBy(6_000L)
        assertTrue(expired)
        assertNull(timer.remainingMs.value)
    }

    // QUEUE-06: Timer cancel stops countdown
    @Test
    fun `cancel stops timer`() = runTest {
        val timer = SleepTimerManager()
        var expired = false
        timer.start(durationMs = 5_000L, scope = this) { expired = true }
        advanceTimeBy(2_000L)
        timer.cancel()
        advanceTimeBy(5_000L)  // advance past original end time
        assertFalse(expired)
        assertNull(timer.remainingMs.value)
    }

    @Test
    fun `remainingMs decreases while running`() = runTest {
        val timer = SleepTimerManager()
        timer.start(durationMs = 10_000L, scope = this) {}
        advanceTimeBy(3_000L)
        val remaining = timer.remainingMs.value
        assertNotNull(remaining)
        assertTrue(remaining!! < 10_000L)
        timer.cancel()
    }
}
