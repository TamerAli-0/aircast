package com.aircast.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.aircast.domain.model.SubtitleStyle
import com.aircast.ui.theme.ThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val THEME_VARIANT_KEY = stringPreferencesKey("theme_variant")
        val SELECTED_DEVICE_ID_KEY = stringPreferencesKey("selected_device_id")
        val SELECTED_DEVICE_ADDRESS_KEY = stringPreferencesKey("selected_device_address")
        val SELECTED_DEVICE_NAME_KEY = stringPreferencesKey("selected_device_name")

        // Subtitle auto settings
        val SUBTITLE_LANGUAGE_KEY = stringPreferencesKey("subtitle_language")
        // Domain offsets stored as "domain=offsetMs" pairs in a single string
        val SUBTITLE_DOMAIN_OFFSETS_KEY = stringPreferencesKey("subtitle_domain_offsets")

        // Subtitle style keys
        val SUBTITLE_FONT_SIZE_KEY = intPreferencesKey("subtitle_font_size")
        val SUBTITLE_COLOR_KEY = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BG_COLOR_KEY = stringPreferencesKey("subtitle_bg_color")
        val SUBTITLE_POSITION_Y_KEY = floatPreferencesKey("subtitle_position_y")

        // Ad blocker per-site toggle
        val ADBLOCK_DISABLED_DOMAINS_KEY = stringPreferencesKey("adblock_disabled_domains")
    }

    val themeVariant: Flow<ThemeVariant> = dataStore.data.map { prefs ->
        when (prefs[THEME_VARIANT_KEY]) {
            ThemeVariant.VIOLET_PULSE.name -> ThemeVariant.VIOLET_PULSE
            ThemeVariant.AMBER_FIRE.name -> ThemeVariant.AMBER_FIRE
            ThemeVariant.NEON_MINT.name -> ThemeVariant.NEON_MINT
            else -> ThemeVariant.ELECTRIC_CYAN
        }
    }

    suspend fun setThemeVariant(variant: ThemeVariant) {
        dataStore.edit { prefs ->
            prefs[THEME_VARIANT_KEY] = variant.name
        }
    }

    val selectedDeviceId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_ID_KEY]
    }

    val selectedDeviceAddress: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_ADDRESS_KEY]
    }

    val selectedDeviceName: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_NAME_KEY]
    }

    /** One-shot read for device address — used during CastViewModel init */
    suspend fun getSelectedDeviceAddress(): String? =
        dataStore.data.map { it[SELECTED_DEVICE_ADDRESS_KEY] }.first()

    /** One-shot read for device name — used during CastViewModel init */
    suspend fun getSelectedDeviceName(): String? =
        dataStore.data.map { it[SELECTED_DEVICE_NAME_KEY] }.first()

    suspend fun setSelectedDevice(id: String, address: String, name: String) {
        dataStore.edit { prefs ->
            prefs[SELECTED_DEVICE_ID_KEY] = id
            prefs[SELECTED_DEVICE_ADDRESS_KEY] = address
            prefs[SELECTED_DEVICE_NAME_KEY] = name
        }
    }

    suspend fun clearSelectedDevice() {
        dataStore.edit { prefs ->
            prefs.remove(SELECTED_DEVICE_ID_KEY)
            prefs.remove(SELECTED_DEVICE_ADDRESS_KEY)
            prefs.remove(SELECTED_DEVICE_NAME_KEY)
        }
    }

    val subtitleStyle: Flow<SubtitleStyle> = dataStore.data.map { prefs ->
        SubtitleStyle(
            fontSizeSp = prefs[SUBTITLE_FONT_SIZE_KEY] ?: 32,
            colorHex = prefs[SUBTITLE_COLOR_KEY] ?: "#FFFFFF",
            bgColorHex = prefs[SUBTITLE_BG_COLOR_KEY] ?: "transparent",
            positionY = prefs[SUBTITLE_POSITION_Y_KEY] ?: 0.10f
        )
    }

    // ── Subtitle language ──────────────────────────────────────────────────

    suspend fun getSubtitleLanguage(): String? =
        dataStore.data.map { it[SUBTITLE_LANGUAGE_KEY] }.first()

    suspend fun setSubtitleLanguage(lang: String) {
        dataStore.edit { it[SUBTITLE_LANGUAGE_KEY] = lang }
    }

    // ── Per-domain subtitle offsets ──────────────────────────────────────

    suspend fun getDomainSubtitleOffset(domain: String): Long {
        val raw = dataStore.data.map { it[SUBTITLE_DOMAIN_OFFSETS_KEY] ?: "" }.first()
        return parseOffsets(raw)[domain] ?: 0L
    }

    suspend fun setDomainSubtitleOffset(domain: String, offsetMs: Long) {
        dataStore.edit { prefs ->
            val raw = prefs[SUBTITLE_DOMAIN_OFFSETS_KEY] ?: ""
            val map = parseOffsets(raw).toMutableMap()
            if (offsetMs == 0L) map.remove(domain) else map[domain] = offsetMs
            prefs[SUBTITLE_DOMAIN_OFFSETS_KEY] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    private fun parseOffsets(raw: String): Map<String, Long> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=", limit = 2)
            if (parts.size == 2) parts[0] to (parts[1].toLongOrNull() ?: 0L) else null
        }.toMap()
    }

    // ── Ad blocker per-site toggle ─────────────────────────────────────────────

    /** Flow of domains where ad blocking is disabled. Stored as pipe-separated string. */
    val adBlockDisabledDomains: Flow<Set<String>> = dataStore.data.map { prefs ->
        val raw = prefs[ADBLOCK_DISABLED_DOMAINS_KEY] ?: ""
        if (raw.isBlank()) emptySet()
        else raw.split("|").filter { it.isNotBlank() }.toSet()
    }

    /** Toggle ad blocking for [domain]. If currently disabled → re-enable. If enabled → disable. */
    suspend fun toggleAdBlock(domain: String) {
        dataStore.edit { prefs ->
            val raw = prefs[ADBLOCK_DISABLED_DOMAINS_KEY] ?: ""
            val set = if (raw.isBlank()) mutableSetOf() else raw.split("|").filter { it.isNotBlank() }.toMutableSet()
            if (set.contains(domain)) set.remove(domain) else set.add(domain)
            prefs[ADBLOCK_DISABLED_DOMAINS_KEY] = set.joinToString("|")
        }
    }

    // ── Subtitle style ──────────────────────────────────────────────────

    suspend fun setSubtitleStyle(style: SubtitleStyle) {
        dataStore.edit { prefs ->
            prefs[SUBTITLE_FONT_SIZE_KEY] = style.fontSizeSp
            prefs[SUBTITLE_COLOR_KEY] = style.colorHex
            prefs[SUBTITLE_BG_COLOR_KEY] = style.bgColorHex
            prefs[SUBTITLE_POSITION_Y_KEY] = style.positionY
        }
    }
}
