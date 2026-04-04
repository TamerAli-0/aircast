package com.aircast.download

import com.aircast.domain.model.DownloadStatus
import com.aircast.ui.downloads.computeStatusLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class WifiQueueLabelTest {
    @Test fun `QUEUED with WiFi sentinel shows Waiting for WiFi`() =
        assertEquals("Waiting for WiFi", computeStatusLabel(DownloadStatus.QUEUED, "Waiting for WiFi"))
    @Test fun `QUEUED with null errorMessage shows Queued`() =
        assertEquals("Queued", computeStatusLabel(DownloadStatus.QUEUED, null))
    @Test fun `QUEUED with other errorMessage shows Queued`() =
        assertEquals("Queued", computeStatusLabel(DownloadStatus.QUEUED, "some error"))
    @Test fun `DOWNLOADING shows Downloading regardless of errorMessage`() =
        assertEquals("Downloading", computeStatusLabel(DownloadStatus.DOWNLOADING, "Waiting for WiFi"))
    @Test fun `FAILED shows Failed`() =
        assertEquals("Failed", computeStatusLabel(DownloadStatus.FAILED, null))
}
