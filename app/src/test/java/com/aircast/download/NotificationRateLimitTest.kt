package com.aircast.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests the shouldNotifyProgress rate gate function used by DownloadService
 * to limit notification updates to at most once per second during active downloads.
 *
 * Completion notifications are NOT gated — this function is only consulted on
 * the progress path (when activeDownloads is non-empty).
 */
class NotificationRateLimitTest {

    @Test fun `returns false when 500ms elapsed`() =
        assertFalse(shouldNotifyProgress(lastNotifyMs = 0L, now = 500L))

    @Test fun `returns true when 1001ms elapsed`() =
        assertTrue(shouldNotifyProgress(lastNotifyMs = 0L, now = 1_001L))

    @Test fun `returns false when 999ms elapsed from non-zero base`() =
        assertFalse(shouldNotifyProgress(lastNotifyMs = 5_000L, now = 5_999L))

    @Test fun `returns true when 1001ms elapsed from non-zero base`() =
        assertTrue(shouldNotifyProgress(lastNotifyMs = 5_000L, now = 6_001L))

    @Test fun `exactly 1000ms is the boundary — returns true`() =
        assertTrue(shouldNotifyProgress(lastNotifyMs = 0L, now = 1_000L))
}
