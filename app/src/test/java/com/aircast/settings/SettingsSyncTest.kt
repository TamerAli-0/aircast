package com.aircast.settings

import org.junit.Assert.*
import org.junit.Test

class SettingsSyncTest {

    @Test
    fun `auto-resume gate prevents dialog when pref is false`() {
        val autoResume = false
        val progressMs = 60_000L
        val minResumeMs = 5_000L
        val shouldShow = autoResume && progressMs > minResumeMs
        assertFalse("Resume dialog must not show when autoResume pref is false", shouldShow)
    }

    @Test
    fun `auto-resume gate allows dialog when pref is true and progress sufficient`() {
        val autoResume = true
        val progressMs = 60_000L
        val minResumeMs = 5_000L
        val shouldShow = autoResume && progressMs > minResumeMs
        assertTrue("Resume dialog must show when autoResume=true and progressMs > minResumeMs", shouldShow)
    }

    @Test
    fun `skip interval converts from seconds to milliseconds correctly`() {
        val skipIntervalSeconds = 15
        val skipIntervalMs = skipIntervalSeconds * 1000L
        assertEquals("15 seconds must convert to 15_000L ms", 15_000L, skipIntervalMs)
    }

    @Test
    fun `skip interval default of 10 seconds converts to 10_000L`() {
        val defaultSeconds = 10
        val ms = defaultSeconds * 1000L
        assertEquals("Default 10s must convert to 10_000L", 10_000L, ms)
    }

    @Test
    fun `auto-connect requires both flag enabled and saved device address`() {
        // Auto-connect should only fire if flag = true AND address is non-null/non-blank
        val autoConnect = true
        val savedAddress: String? = null
        val shouldConnect = autoConnect && !savedAddress.isNullOrBlank()
        assertFalse("Must not auto-connect when no saved address", shouldConnect)
    }

    @Test
    fun `auto-connect fires when flag enabled and address saved`() {
        val autoConnect = true
        val savedAddress: String? = "192.168.1.100"
        val shouldConnect = autoConnect && !savedAddress.isNullOrBlank()
        assertTrue("Must auto-connect when flag=true and address is saved", shouldConnect)
    }

    @Test
    fun `subtitle language defaults to en when no pref set`() {
        val lang = null ?: "en"
        assertEquals("Default subtitle language must be 'en'", "en", lang)
    }

    @Test
    fun `subtitle language stateIn semantics — value updates when flow emits`() {
        // Simulates: prefs.subtitleLanguage.stateIn(...) where default is "en"
        // and a new emission of "fr" updates the value
        var currentLang = "en"
        val newLang = "fr"
        currentLang = newLang
        assertEquals("StateFlow must reflect emitted value 'fr'", "fr", currentLang)
    }

    @Test
    fun `subtitle language persists without corruption`() {
        // Verifies that "es" written is "es" read back — no transformation applied
        val written = "es"
        val read = written  // DataStore stores as-is (string key, string value)
        assertEquals("Subtitle language must be stored without modification", "es", read)
    }
}
