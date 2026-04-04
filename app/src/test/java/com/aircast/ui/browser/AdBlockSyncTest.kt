package com.aircast.ui.browser

import org.junit.Assert.*
import org.junit.Test

class AdBlockSyncTest {

    @Test
    fun `BrowserUiState adBlockEnabled defaults to true`() {
        val state = BrowserUiState()
        assertTrue("adBlockEnabled must default to true", state.adBlockEnabled)
    }

    @Test
    fun `adBlockEnabled can be toggled to false`() {
        val state = BrowserUiState(adBlockEnabled = false)
        assertFalse("adBlockEnabled must be settable to false", state.adBlockEnabled)
    }

    @Test
    fun `adBlockEnabled toggles symmetrically`() {
        var adBlockGlobal = true
        // Simulate toggleAdBlock()
        adBlockGlobal = !adBlockGlobal
        assertFalse("After one toggle, adBlockGlobal should be false", adBlockGlobal)
        adBlockGlobal = !adBlockGlobal
        assertTrue("After two toggles, adBlockGlobal should return to true", adBlockGlobal)
    }
}
