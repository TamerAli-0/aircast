package com.aircast.subtitle

import com.aircast.domain.model.SubtitleStyle
import com.aircast.cast.SubtitleChannel
import org.junit.Assert.*
import org.junit.Test

// SUBT-06: Style message serialization roundtrip
class SubtitleStyleTest {

    @Test
    fun `SubtitleStyle default values are sensible`() {
        val style = SubtitleStyle.Default
        assertEquals(32, style.fontSizeSp)
        assertEquals("#FFFFFF", style.colorHex)
        assertEquals(0.10f, style.positionY)
    }

    @Test
    fun `SubtitleChannel buildStyleJson contains type STYLE`() {
        val channel = SubtitleChannel()
        val json = channel.buildStyleJson(fontSize = 40, color = "#FFFF00", positionY = 0.2f)
        assertTrue(json.contains("\"type\":\"STYLE\""))
        assertTrue(json.contains("40"))
        assertTrue(json.contains("#FFFF00"))
    }

    @Test
    fun `SubtitleChannel buildTextJson contains SUBTITLE_TEXT type`() {
        val channel = SubtitleChannel()
        val json = channel.buildTextJson("Hello world")
        assertTrue(json.contains("SUBTITLE_TEXT"))
        assertTrue(json.contains("Hello world"))
    }

    @Test
    fun `SubtitleChannel buildClearJson contains SUBTITLE_CLEAR type`() {
        val channel = SubtitleChannel()
        val json = channel.buildClearJson()
        assertTrue(json.contains("SUBTITLE_CLEAR"))
    }
}
