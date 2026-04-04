package com.aircast.download

import com.aircast.ui.browser.computeSizeLabel
import com.aircast.ui.browser.formatFileSize
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadDialogSizeTest {
    @Test fun `null fileSizeBytes shows Fetching size`() =
        assertEquals("Fetching size...", computeSizeLabel(null))
    @Test fun `negative fileSizeBytes shows Unknown size`() =
        assertEquals("Unknown size", computeSizeLabel(-1L))
    @Test fun `142 MB shows correctly`() =
        assertEquals("~142 MB", computeSizeLabel(148_897_792L))
    @Test fun `1 MB shows correctly`() =
        assertEquals("~1 MB", computeSizeLabel(1_048_576L))
    @Test fun `512 bytes shows correctly`() =
        assertEquals("~512 B", computeSizeLabel(512L))
}
