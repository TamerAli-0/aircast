package com.aircast.ui.browser

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class VideoDeduplicationTest {

    // Replicate the normalizeVideoUrl logic from BrowserViewModel
    private fun normalizeVideoUrl(url: String): String {
        var clean = url.substringBefore("#")
        clean = clean.trimEnd('/')
        return clean
    }

    private val detectedUrlSet = mutableSetOf<String>()
    private val detectedVideoUrls = mutableListOf<String>()

    @Before
    fun setUp() {
        detectedUrlSet.clear()
        detectedVideoUrls.clear()
    }

    private fun onVideoDetected(url: String) {
        val normalized = normalizeVideoUrl(url)
        if (normalized.isBlank() || !detectedUrlSet.add(normalized)) return
        detectedVideoUrls.add(normalized)
    }

    @Test
    fun `same URL added twice results in one entry`() {
        onVideoDetected("https://example.com/video.mp4")
        onVideoDetected("https://example.com/video.mp4")
        assertEquals("Duplicate URL must not be added twice", 1, detectedVideoUrls.size)
    }

    @Test
    fun `different URLs both added`() {
        onVideoDetected("https://example.com/video1.mp4")
        onVideoDetected("https://example.com/video2.mp4")
        assertEquals("Two distinct URLs must both be added", 2, detectedVideoUrls.size)
    }

    @Test
    fun `URLs differing only by fragment are treated as the same`() {
        onVideoDetected("https://example.com/video.mp4#t=30")
        onVideoDetected("https://example.com/video.mp4#t=60")
        assertEquals("Fragment-only difference must be deduplicated", 1, detectedVideoUrls.size)
    }

    @Test
    fun `URLs differing only by trailing slash are treated as the same`() {
        onVideoDetected("https://example.com/stream/")
        onVideoDetected("https://example.com/stream")
        assertEquals("Trailing slash difference must be deduplicated", 1, detectedVideoUrls.size)
    }
}
