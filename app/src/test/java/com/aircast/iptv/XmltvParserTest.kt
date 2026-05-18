package com.aircast.iptv

import org.junit.Assert.*
import org.junit.Test

class XmltvParserTest {

    private fun loadSampleStream() =
        ClassLoader.getSystemResourceAsStream("sample_epg.xml")!!

    @Test
    fun parsesTwoPrograms() {
        val programs = XmltvParser.parseXmltv(loadSampleStream())
        assertEquals(2, programs.size)
    }

    @Test
    fun parsesProgramTitle() {
        val programs = XmltvParser.parseXmltv(loadSampleStream())
        assertEquals("News Hour", programs[0].title)
    }

    @Test
    fun parsesChannelId() {
        val programs = XmltvParser.parseXmltv(loadSampleStream())
        assertEquals("CH1", programs[0].channelId)
    }

    @Test
    fun parsesDescription() {
        val programs = XmltvParser.parseXmltv(loadSampleStream())
        assertEquals("Top stories", programs[0].description)
    }

    @Test
    fun secondProgramHasNullDescription() {
        val programs = XmltvParser.parseXmltv(loadSampleStream())
        val desc = programs[1].description
        assertTrue("Expected null or empty description", desc == null || desc.isEmpty())
    }
}
