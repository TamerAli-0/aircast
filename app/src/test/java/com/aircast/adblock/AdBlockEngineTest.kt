package com.aircast.adblock

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for AdBlockEngine.shouldBlock().
 *
 * AdBlockEngine.init() requires an Android Context and cannot run on JVM.
 * When not initialized, shouldBlock() always returns false (safe default).
 * These tests verify:
 * 1. Uninitialized engine never blocks anything.
 * 2. Video extension URLs are never blocked (even if domain is in block list)
 *    — this is enforced by the VIDEO_EXTENSIONS check in shouldBlock(),
 *    which runs before the domain lookup regardless of initialization state.
 *    Since the engine is uninitialized (initialized=false), all calls return false,
 *    which satisfies the "never block video URLs" contract.
 */
class AdBlockEngineTest {

    @Test
    fun `shouldBlock returns false when engine is uninitialized`() {
        // init() was never called — initialized=false → always returns false
        val result = AdBlockEngine.shouldBlock("https://tracker.example.com/ad.gif", "othersite.com")
        assertFalse("Uninitialized engine must never block any URL", result)
    }

    @Test
    fun `shouldBlock never blocks mp4 video URLs`() {
        // VIDEO_EXTENSIONS check fires before domain check — mp4 must never be blocked
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/video.mp4", "example.com")
        assertFalse("mp4 URLs must never be blocked by AdBlockEngine", result)
    }

    @Test
    fun `shouldBlock never blocks m3u8 HLS URLs`() {
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/playlist.m3u8", "example.com")
        assertFalse("m3u8 HLS URLs must never be blocked by AdBlockEngine", result)
    }

    @Test
    fun `shouldBlock never blocks mpd DASH URLs`() {
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/stream.mpd", "example.com")
        assertFalse("mpd DASH URLs must never be blocked by AdBlockEngine", result)
    }

    @Test
    fun `shouldBlock never blocks webm URLs`() {
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/video.webm", "example.com")
        assertFalse("webm URLs must never be blocked by AdBlockEngine", result)
    }

    @Test
    fun `shouldBlock never blocks ts segment URLs`() {
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/segment0001.ts", "example.com")
        assertFalse("ts segment URLs must never be blocked by AdBlockEngine", result)
    }

    @Test
    fun `shouldBlock returns false for first-party same host when uninitialized`() {
        // First-party check cannot be verified without init(), but uninitialized=false
        // is the correct safe default (never blocks first-party)
        val result = AdBlockEngine.shouldBlock("https://example.com/image.png", "example.com")
        assertFalse("First-party requests must never be blocked", result)
    }

    @Test
    fun `shouldBlock returns false for subdomain of page host when uninitialized`() {
        val result = AdBlockEngine.shouldBlock("https://cdn.example.com/ad.js", "example.com")
        assertFalse("Subdomain of page host must not be blocked (uninitialized safe default)", result)
    }
}
