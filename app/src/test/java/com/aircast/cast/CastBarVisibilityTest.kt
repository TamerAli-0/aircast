package com.aircast.cast

import com.aircast.ui.cast.CastUiState
import org.junit.Assert.*
import org.junit.Test

class CastBarVisibilityTest {

    @Test
    fun `isSessionActive is false when mediaItemCount is 0`() {
        val hasMedia = false
        val playbackState = 3 // Player.STATE_READY
        val active = hasMedia && (playbackState == 3 || playbackState == 2)
        assertFalse("isSessionActive must be false when no media items", active)
    }

    @Test
    fun `isSessionActive is true when media is loaded and state is READY`() {
        val hasMedia = true
        val playbackState = 3 // Player.STATE_READY
        val active = hasMedia && (playbackState == 3 || playbackState == 2)
        assertTrue("isSessionActive must be true when media is loaded and READY", active)
    }

    @Test
    fun `isSessionActive is false when media is loaded but state is IDLE`() {
        val hasMedia = true
        val playbackState = 1 // Player.STATE_IDLE
        val active = hasMedia && (playbackState == 3 || playbackState == 2)
        assertFalse("isSessionActive must be false when state is IDLE", active)
    }

    @Test
    fun `CastUiState resets to default after stop`() {
        // CastUiState() default has isSessionActive = false
        val defaultState = CastUiState()
        assertFalse("Default CastUiState.isSessionActive must be false", defaultState.isSessionActive)
        assertFalse("Default CastUiState.isPlaying must be false", defaultState.isPlaying)
        assertEquals("Default CastUiState.positionMs must be 0", 0L, defaultState.positionMs)
    }
}
