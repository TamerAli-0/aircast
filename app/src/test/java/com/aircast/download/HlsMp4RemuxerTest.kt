package com.aircast.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests the isHlsUrl helper function used by DownloadTaskRunner to decide
 * when TS-to-MP4 remux should be attempted.
 *
 * NOTE: remuxTsToMp4 uses Android MediaExtractor (not available in JVM tests).
 * Tests cover the URL-detection logic that gates whether remux runs at all.
 * The success path (valid TS -> valid MP4) and fallback behavior are verified
 * manually on device per DL-02 acceptance criteria.
 */
class HlsMp4RemuxerTest {

    @Test fun `isHlsUrl returns true for m3u8 url`() {
        assertTrue(isHlsUrl("https://example.com/stream.m3u8"))
    }

    @Test fun `isHlsUrl returns true for url with m3u8 in path`() {
        assertTrue(isHlsUrl("https://example.com/hls/m3u8/playlist?token=abc"))
    }

    @Test fun `isHlsUrl returns false for mp4 url`() {
        assertFalse(isHlsUrl("https://example.com/video.mp4"))
    }

    @Test fun `isHlsUrl returns false for mpd url`() {
        assertFalse(isHlsUrl("https://example.com/stream.mpd"))
    }
}
