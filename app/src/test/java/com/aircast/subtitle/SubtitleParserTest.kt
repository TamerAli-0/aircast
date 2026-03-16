package com.aircast.subtitle

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SubtitleParserTest {

    private lateinit var parser: SubtitleParser

    @Before
    fun setup() { parser = SubtitleParser() }

    // SUBT-01: SRT parsing
    @Test
    fun `parseSrt returns correct cue count`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            Hello world

            2
            00:00:05,500 --> 00:00:07,000
            Second subtitle
        """.trimIndent()
        val cues = parser.parseSrt(srt)
        assertEquals(2, cues.size)
    }

    @Test
    fun `parseSrt returns accurate start and end milliseconds`() {
        val srt = "1\n00:01:02,500 --> 00:01:05,000\nText"
        val cues = parser.parseSrt(srt)
        assertEquals(62_500L, cues[0].startMs)
        assertEquals(65_000L, cues[0].endMs)
    }

    @Test
    fun `parseSrt extracts plain text`() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nHello world"
        assertEquals("Hello world", parser.parseSrt(srt)[0].text)
    }

    @Test
    fun `parseSrt handles multi-line cue text`() {
        val srt = "1\n00:00:01,000 --> 00:00:03,000\nLine one\nLine two"
        val text = parser.parseSrt(srt)[0].text
        assertTrue(text.contains("Line one"))
        assertTrue(text.contains("Line two"))
    }

    // SUBT-02: VTT parsing
    @Test
    fun `parseVtt returns correct cue count`() {
        val vtt = """
            WEBVTT

            00:00:01.000 --> 00:00:03.000
            Hello world

            00:00:05.500 --> 00:00:07.000
            Second subtitle
        """.trimIndent()
        assertEquals(2, parser.parseVtt(vtt).size)
    }

    @Test
    fun `parseVtt strips inline HTML tags`() {
        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n<c.color>Hello</c>"
        val text = parser.parseVtt(vtt)[0].text
        assertEquals("Hello", text)
    }

    @Test
    fun `parseVtt ignores NOTE blocks`() {
        val vtt = "WEBVTT\n\nNOTE\nThis is a comment\n\n00:00:01.000 --> 00:00:02.000\nHello"
        assertEquals(1, parser.parseVtt(vtt).size)
    }

    // SUBT-03: ASS tag stripping
    @Test
    fun `parseAss strips override tags`() {
        val ass = """
            [Script Info]
            ScriptType: v4.00+

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,{\an8}Hello world
        """.trimIndent()
        val cues = parser.parseAss(ass)
        assertEquals(1, cues.size)
        assertEquals("Hello world", cues[0].text)
    }

    @Test
    fun `parseAss converts backslash-N to newline`() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,Line one\NLine two
        """.trimIndent()
        val text = parser.parseAss(ass)[0].text
        assertTrue(text.contains("\n"))
    }

    // SUBT-09: SRT → VTT conversion
    @Test
    fun `srtToVtt produces WEBVTT header`() {
        val vtt = parser.srtToVtt("1\n00:00:01,000 --> 00:00:02,000\nHello")
        assertTrue(vtt.startsWith("WEBVTT"))
    }

    @Test
    fun `srtToVtt replaces comma with dot in timestamps`() {
        val vtt = parser.srtToVtt("1\n00:00:01,500 --> 00:00:02,000\nHello")
        assertTrue(vtt.contains("00:00:01.500"))
        assertFalse(vtt.contains("00:00:01,500"))
    }
}
