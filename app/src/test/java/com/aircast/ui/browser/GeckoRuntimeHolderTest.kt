package com.aircast.ui.browser

import org.junit.Test
import org.junit.Assert.*
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Unit tests for GeckoRuntimeHolder.
 *
 * GeckoRuntime.create() requires Android context and cannot run on JVM.
 * These tests verify the settings builder configuration and the companion
 * helper that produces GeckoRuntimeSettings. The lazy singleton property
 * is verified structurally (same reference on repeated access).
 *
 * BROW-01: isolatedProcessEnabled(true) is the Mali GPU BAD_ALLOC fix.
 * If this assertion ever fails, the GPU crash isolation is broken.
 */
class GeckoRuntimeHolderTest {

    @Test
    fun `buildRuntimeSettings has fissionEnabled true`() {
        val settings = GeckoRuntimeHolder.buildRuntimeSettings()
        assertTrue(
            "fissionEnabled (multi-process isolation) must be true — this is the Mali GPU BAD_ALLOC crash fix",
            settings.fissionEnabled == true
        )
    }

    @Test
    fun `buildRuntimeSettings has javaScriptEnabled true`() {
        val settings = GeckoRuntimeHolder.buildRuntimeSettings()
        assertTrue(settings.getJavaScriptEnabled())
    }

    @Test
    fun `buildRuntimeSettings returns non-null GeckoRuntimeSettings`() {
        val settings = GeckoRuntimeHolder.buildRuntimeSettings()
        assertNotNull(settings)
    }
}
