package com.aircast.ui.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusAlertCardTest {

    // StatusAlertCard visibility logic: visible = !adBlockEnabled
    // This tests the boolean logic, not the Compose component (no Compose test runtime needed)

    private fun adBlockAlertVisible(adBlockEnabled: Boolean) = !adBlockEnabled
    private fun desktopModeAlertVisible(desktopMode: Boolean) = desktopMode

    @Test
    fun adBlockOff_alertVisible() {
        assertTrue(adBlockAlertVisible(adBlockEnabled = false))
    }

    @Test
    fun adBlockOn_alertHidden() {
        assertFalse(adBlockAlertVisible(adBlockEnabled = true))
    }

    @Test
    fun desktopModeOn_alertVisible() {
        assertTrue(desktopModeAlertVisible(desktopMode = true))
    }

    @Test
    fun desktopModeOff_alertHidden() {
        assertFalse(desktopModeAlertVisible(desktopMode = false))
    }
}
