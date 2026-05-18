package com.aircast.queue

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SleepTimerManager @Inject constructor() {

    // null = timer not running; non-null = ms remaining
    private val _remainingMs = MutableStateFlow<Long?>(null)
    val remainingMs: StateFlow<Long?> = _remainingMs.asStateFlow()

    val isRunning: Boolean get() = _remainingMs.value != null

    private var timerJob: Job? = null

    /**
     * Start or restart the timer.
     * [durationMs]: how long until [onExpired] is called.
     * [onExpired]: called on the coroutine dispatcher of [scope].
     *
     * Uses coroutine delay for countdown so it integrates correctly with
     * kotlinx-coroutines-test advanceTimeBy in unit tests.
     */
    fun start(durationMs: Long, scope: CoroutineScope, onExpired: () -> Unit) {
        timerJob?.cancel()
        timerJob = scope.launch {
            val tickMs = 1_000L
            var remaining = durationMs
            while (isActive && remaining > 0L) {
                _remainingMs.value = remaining
                val tick = minOf(tickMs, remaining)
                delay(tick)
                remaining -= tick
            }
            if (isActive) {
                _remainingMs.value = null
                onExpired()
            }
        }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _remainingMs.value = null
    }
}
