package com.aircast.data.headers

import android.net.Uri
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton header cache shared across the data and infrastructure layers.
 *
 * Replaces the static BrowserWebViewClient.headerCache companion object so that
 * DownloadRepository and MediaProxyServer no longer import UI layer classes.
 *
 * Keyed by host (scheme+host lowercase) → map of request headers including Cookie.
 * Host-level keying mirrors the existing getCachedHeaders domain-fallback logic while
 * keeping the map small (one entry per site vs one per URL).
 *
 * Thread-safe: backed by ConcurrentHashMap.
 */
@Singleton
class HeaderStore @Inject constructor() {

    private val cache = ConcurrentHashMap<String, Map<String, String>>()

    /**
     * Store [headers] for the host of [url].
     * Silently returns if [url] cannot be parsed.
     */
    fun store(url: String, headers: Map<String, String>) {
        val host = Uri.parse(url).host?.lowercase() ?: return
        cache[host] = headers
    }

    /**
     * Returns cached headers for the host of [url], or an empty map if none cached.
     */
    fun getHeaders(url: String): Map<String, String> {
        val host = Uri.parse(url).host?.lowercase() ?: return emptyMap()
        return cache[host] ?: emptyMap()
    }

    /** Clear all cached headers — call on session reset or sign-out. */
    fun clear() = cache.clear()
}
