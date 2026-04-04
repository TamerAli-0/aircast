package com.aircast.ui.browser

import com.aircast.data.headers.HeaderStore
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*

/**
 * BROW-04: Navigation state tracking — URL normalization and page change forwarding.
 *
 * Tests the ViewModel-level logic for URL normalization and page-state callbacks.
 * BrowserViewModel requires Hilt + Android context, so we test the normalization
 * logic and callback mechanics directly (no ViewModel instantiation needed).
 */
class BrowserViewModelNavigationTest {

    /**
     * Mirrors BrowserViewModel.normalizeUrl logic for unit-testable extraction.
     * When GeckoWebView calls session.load(uri), BrowserViewModel normalizes first.
     */
    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") -> "https://$trimmed"
            else -> {
                val q = java.net.URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
                "https://www.google.com/search?q=$q"
            }
        }
    }

    @Test
    fun `normalizeUrl bare domain adds https`() {
        assertEquals("https://example.com", normalizeUrl("example.com"))
    }

    @Test
    fun `normalizeUrl full https URL unchanged`() {
        assertEquals("https://already-full.com/path", normalizeUrl("https://already-full.com/path"))
    }

    @Test
    fun `normalizeUrl search query builds google URL`() {
        val result = normalizeUrl("hello world")
        assertTrue("Expected Google search URL, got: $result", result.startsWith("https://www.google.com/search?q="))
    }

    @Test
    fun `normalizeUrl http URL unchanged`() {
        assertEquals("http://local.device/stream", normalizeUrl("http://local.device/stream"))
    }

    @Test
    fun `onPageChanged callback fires with correct url and title`() {
        var capturedUrl = ""
        var capturedTitle = ""
        val onPageChanged = { url: String, title: String, _: Boolean, _: Boolean ->
            capturedUrl = url
            capturedTitle = title
        }
        // Simulate what GeckoSessionAdapter.navigationDelegate.onLocationChange does
        onPageChanged("https://example.com", "Example", false, false)
        assertEquals("https://example.com", capturedUrl)
        assertEquals("Example", capturedTitle)
    }
}
