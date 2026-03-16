package com.aircast.localmedia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * JVM unit tests for [EXTENSION_MIME_MAP].
 * No Android context needed — map is a file-level val in LocalMediaRepository.kt.
 */
class MimeTypeTest {

    @Test fun `mp4 returns video_mp4`() =
        assertEquals("video/mp4", EXTENSION_MIME_MAP["mp4"])

    @Test fun `mkv returns video_x_matroska`() =
        assertEquals("video/x-matroska", EXTENSION_MIME_MAP["mkv"])

    @Test fun `avi returns video_x_msvideo`() =
        assertEquals("video/x-msvideo", EXTENSION_MIME_MAP["avi"])

    @Test fun `webm returns video_webm`() =
        assertEquals("video/webm", EXTENSION_MIME_MAP["webm"])

    @Test fun `mov returns video_quicktime`() =
        assertEquals("video/quicktime", EXTENSION_MIME_MAP["mov"])

    @Test fun `mp3 returns audio_mpeg`() =
        assertEquals("audio/mpeg", EXTENSION_MIME_MAP["mp3"])

    @Test fun `flac returns audio_flac`() =
        assertEquals("audio/flac", EXTENSION_MIME_MAP["flac"])

    @Test fun `unknown extension returns null from map`() =
        assertNull(EXTENSION_MIME_MAP["xyz"])
}
