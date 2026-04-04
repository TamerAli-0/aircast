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

        // Browser settings
        val SEARCH_ENGINE_KEY = stringPreferencesKey("search_engine") // google, duckduckgo, bing, yahoo
        val DESKTOP_MODE_KEY = stringPreferencesKey("desktop_mode") // "false"
        val BROWSER_JAVASCRIPT_KEY = stringPreferencesKey("browser_javascript") // "true"

        // Download settings
        val DOWNLOAD_FOLDER_URI_KEY = stringPreferencesKey("download_folder_uri")
        val DEFAULT_SEGMENT_COUNT_KEY = intPreferencesKey("default_segment_count")
        val MAX_CONCURRENT_DOWNLOADS_KEY = intPreferencesKey("max_concurrent_downloads")
        val WIFI_ONLY_DOWNLOADS_KEY = stringPreferencesKey("wifi_only_downloads") // "false"

        // Player settings
        val DEFAULT_SKIP_INTERVAL_KEY = intPreferencesKey("default_skip_interval") // seconds
        val AUTO_RESUME_KEY = stringPreferencesKey("auto_resume") // "true"

        // Casting settings
        val AUTO_CONNECT_LAST_DEVICE_KEY = stringPreferencesKey("auto_connect_last_device") // "true"
        val PROXY_ENABLED_KEY = stringPreferencesKey("proxy_enabled") // "true"

        // Detection settings
        val MSE_DISABLE_KEY = stringPreferencesKey("mse_disable") // "true"
        val ADBLOCK_GLOBAL_KEY = stringPreferencesKey("adblock_global") // "true"
    }

    val themeVariant: Flow<ThemeVariant> = dataStore.data.map { prefs ->
        when (prefs[THEME_VARIANT_KEY]) {
            ThemeVariant.SYSTEM_DYNAMIC.name -> ThemeVariant.SYSTEM_DYNAMIC
            ThemeVariant.VIOLET_PULSE.name -> ThemeVariant.VIOLET_PULSE
            ThemeVariant.AMBER_FIRE.name -> ThemeVariant.AMBER_FIRE
            ThemeVariant.NEON_MINT.name -> ThemeVariant.NEON_MINT
            ThemeVariant.PURE_BLACK.name -> ThemeVariant.PURE_BLACK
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

    val subtitleLanguage: Flow<String> = dataStore.data.map { it[SUBTITLE_LANGUAGE_KEY] ?: "en" }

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

    // ── Browser settings ───────────────────────────────────────────────

    val searchEngine: Flow<String> = dataStore.data.map { it[SEARCH_ENGINE_KEY] ?: "google" }
    suspend fun setSearchEngine(engine: String) { dataStore.edit { it[SEARCH_ENGINE_KEY] = engine } }

    val desktopMode: Flow<Boolean> = dataStore.data.map { (it[DESKTOP_MODE_KEY] ?: "false") == "true" }
    suspend fun setDesktopMode(enabled: Boolean) { dataStore.edit { it[DESKTOP_MODE_KEY] = enabled.toString() } }

    val browserJavascript: Flow<Boolean> = dataStore.data.map { (it[BROWSER_JAVASCRIPT_KEY] ?: "true") == "true" }
    suspend fun setBrowserJavascript(enabled: Boolean) { dataStore.edit { it[BROWSER_JAVASCRIPT_KEY] = enabled.toString() } }

    // ── Download settings ────────────────────────────────────────────

    val downloadFolderUri: Flow<String?> = dataStore.data.map { it[DOWNLOAD_FOLDER_URI_KEY] }
    suspend fun setDownloadFolderUri(uri: String?) {
        dataStore.edit { if (uri != null) it[DOWNLOAD_FOLDER_URI_KEY] = uri else it.remove(DOWNLOAD_FOLDER_URI_KEY) }
    }

    val defaultSegmentCount: Flow<Int> = dataStore.data.map { it[DEFAULT_SEGMENT_COUNT_KEY] ?: 8 }
    suspend fun setDefaultSegmentCount(count: Int) { dataStore.edit { it[DEFAULT_SEGMENT_COUNT_KEY] = count } }

    val maxConcurrentDownloads: Flow<Int> = dataStore.data.map { it[MAX_CONCURRENT_DOWNLOADS_KEY] ?: 3 }
    suspend fun setMaxConcurrentDownloads(count: Int) { dataStore.edit { it[MAX_CONCURRENT_DOWNLOADS_KEY] = count } }

    val wifiOnlyDownloads: Flow<Boolean> = dataStore.data.map { (it[WIFI_ONLY_DOWNLOADS_KEY] ?: "false") == "true" }
    suspend fun setWifiOnlyDownloads(enabled: Boolean) { dataStore.edit { it[WIFI_ONLY_DOWNLOADS_KEY] = enabled.toString() } }

    // ── Player settings ──────────────────────────────────────────────

    val defaultSkipInterval: Flow<Int> = dataStore.data.map { it[DEFAULT_SKIP_INTERVAL_KEY] ?: 10 }
    suspend fun setDefaultSkipInterval(seconds: Int) { dataStore.edit { it[DEFAULT_SKIP_INTERVAL_KEY] = seconds } }

    val autoResume: Flow<Boolean> = dataStore.data.map { (it[AUTO_RESUME_KEY] ?: "true") == "true" }
    suspend fun setAutoResume(enabled: Boolean) { dataStore.edit { it[AUTO_RESUME_KEY] = enabled.toString() } }

    // ── Casting settings ─────────────────────────────────────────────

    val autoConnectLastDevice: Flow<Boolean> = dataStore.data.map { (it[AUTO_CONNECT_LAST_DEVICE_KEY] ?: "true") == "true" }
    suspend fun setAutoConnectLastDevice(enabled: Boolean) { dataStore.edit { it[AUTO_CONNECT_LAST_DEVICE_KEY] = enabled.toString() } }

    val proxyEnabled: Flow<Boolean> = dataStore.data.map { (it[PROXY_ENABLED_KEY] ?: "true") == "true" }
    suspend fun setProxyEnabled(enabled: Boolean) { dataStore.edit { it[PROXY_ENABLED_KEY] = enabled.toString() } }

    // ── Detection settings ───────────────────────────────────────────

    val mseDisableEnabled: Flow<Boolean> = dataStore.data.map { (it[MSE_DISABLE_KEY] ?: "true") == "true" }
    suspend fun setMseDisable(enabled: Boolean) { dataStore.edit { it[MSE_DISABLE_KEY] = enabled.toString() } }

    val adBlockGlobal: Flow<Boolean> = dataStore.data.map { (it[ADBLOCK_GLOBAL_KEY] ?: "true") == "true" }
    suspend fun setAdBlockGlobal(enabled: Boolean) { dataStore.edit { it[ADBLOCK_GLOBAL_KEY] = enabled.toString() } }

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
