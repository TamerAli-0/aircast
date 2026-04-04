package com.aircast.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusStripVisibilityTest {

    // Mirror the visibility condition from AppNavGraph.kt Live Status Strip
    private fun statusStripVisible(activeDownloadsCount: Int, hasActiveSession: Boolean): Boolean =
        activeDownloadsCount > 0 && !hasActiveSession

    @Test
    fun activeDownloads_noSession_stripVisible() {
        assertTrue(statusStripVisible(activeDownloadsCount = 2, hasActiveSession = false))
    }

    @Test
    fun noDownloads_stripHidden() {
        assertFalse(statusStripVisible(activeDownloadsCount = 0, hasActiveSession = false))
    }

    @Test
    fun activeDownloads_withSession_stripHidden() {
        assertFalse(statusStripVisible(activeDownloadsCount = 3, hasActiveSession = true))
    }

    @Test
    fun singleDownload_noSession_stripVisible() {
        assertTrue(statusStripVisible(activeDownloadsCount = 1, hasActiveSession = false))
    }
}
