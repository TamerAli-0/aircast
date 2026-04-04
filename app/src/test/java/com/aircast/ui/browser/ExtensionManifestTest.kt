package com.aircast.ui.browser

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Unit tests for the AirCast WebExtension manifest.json.
 *
 * Reads the manifest file directly from the filesystem (relative to the
 * project root, which Gradle sets as the working directory for unit tests).
 *
 * Covers BROW-02: Extension manifest has correct permissions for video
 * detection (webRequest, webRequestBlocking) and GeckoView native messaging
 * (nativeMessaging, geckoViewAddons).
 */
class ExtensionManifestTest {

    private val manifestFile = File(
        "src/main/assets/extensions/aircast/manifest.json"
    )

    private val manifestContent: String by lazy { manifestFile.readText() }

    @Test
    fun `manifest file exists`() {
        assertTrue(
            "manifest.json must exist at app/src/main/assets/extensions/aircast/manifest.json",
            manifestFile.exists()
        )
    }

    @Test
    fun `manifest has webRequest permission`() {
        assertTrue(
            "manifest.json must declare webRequest permission",
            manifestContent.contains("\"webRequest\"")
        )
    }

    @Test
    fun `manifest has webRequestBlocking permission`() {
        assertTrue(
            "manifest.json must declare webRequestBlocking permission (required for cancel blocking)",
            manifestContent.contains("\"webRequestBlocking\"")
        )
    }

    @Test
    fun `manifest has nativeMessaging permission`() {
        assertTrue(
            "manifest.json must declare nativeMessaging permission (required for connectNative)",
            manifestContent.contains("\"nativeMessaging\"")
        )
    }

    @Test
    fun `manifest has geckoViewAddons permission`() {
        assertTrue(
            "manifest.json must declare geckoViewAddons permission (required for GeckoView built-in extensions)",
            manifestContent.contains("\"geckoViewAddons\"")
        )
    }

    @Test
    fun `manifest gecko id is aircast@aircast app`() {
        assertTrue(
            "manifest.json gecko id must be aircast@aircast.app (must match ensureBuiltIn second arg in Plan 02)",
            manifestContent.contains("aircast@aircast.app")
        )
    }

    @Test
    fun `manifest background scripts includes background js`() {
        assertTrue(
            "manifest.json must declare background.js as the background script",
            manifestContent.contains("background.js")
        )
    }
}
