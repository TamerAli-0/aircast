package com.aircast.iptv

import org.junit.Assert.*
import org.junit.Test

class M3UParserTest {

    private fun loadSampleReader() =
        javaClass.classLoader!!.getResourceAsStream("sample.m3u")!!.bufferedReader()

    @Test
    fun parsesChannelName() {
        val channels = M3UParser.parseM3U(loadSampleReader()).toList()
        assertEquals("Channel One", channels[0].name)
    }

    @Test
    fun extractsLogoUrl() {
        val channels = M3UParser.parseM3U(loadSampleReader()).toList()
        assertEquals("http://logos.example.com/1.png", channels[0].logoUrl)
    }

    @Test
    fun extractsGroupTitle() {
        val channels = M3UParser.parseM3U(loadSampleReader()).toList()
        assertEquals("Sports", channels[1].groupTitle)
    }

    @Test
    fun handlesBlankTvgName() {
        val channels = M3UParser.parseM3U(loadSampleReader()).toList()
        // Third entry has tvg-name="" — should fall back to comma-suffix name
        assertEquals("Nameless", channels[2].name)
    }

    @Test
    fun extractsEpgUrl() {
        val result = M3UParser.extractEpgUrl("#EXTM3U url-tvg=\"http://epg.example.com/epg.xml\"")
        assertEquals("http://epg.example.com/epg.xml", result)
    }

    @Test
    fun returnsNullEpgUrlWhenAbsent() {
        val result = M3UParser.extractEpgUrl("#EXTM3U")
        assertNull(result)
    }
}
