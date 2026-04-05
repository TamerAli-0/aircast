package com.aircast.ui.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusAlertCardTest {

    private fun adBlockAlertVisible(adBlockEnabled: Boolean) = !adBlockEnabled

    @Test
    fun adBlockOff_alertVisible() {
        assertTrue(adBlockAlertVisible(adBlockEnabled = false))
    }

    @Test
    fun adBlockOn_alertHidden() {
        assertFalse(adBlockAlertVisible(adBlockEnabled = true))
    }
}
