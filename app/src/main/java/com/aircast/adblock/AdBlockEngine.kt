package com.aircast.adblock

import android.content.Context
import android.net.Uri
import com.aircast.app.R

/**
 * AdBlockEngine — loaded once from raw assets, used on shouldInterceptRequest background threads.
 *
 * Domain blocking (ADBLK-01):
 * - Loads adblock_domains.txt into a HashSet<String> for O(1) lookup
 * - shouldBlock(url, pageHost) checks the request host against the set
 * - Never blocks first-party: if requestHost == pageHost → skip (ADBLK-05)
 * - Never blocks video MIME URLs (.mp4, .m3u8, .webm, .mpd, .ts): these go to detection pipeline
 *
 * Cosmetic filters (ADBLK-02):
 * - Loads adblock_cosmetic.txt, parses into two maps:
 *   globalRules: List<String> (from lines starting with "##")
 *   domainRules: Map<String, List<String>> (from "domain##selector" lines)
 * - getCosmeticRules(host) returns globalRules + rules matching host or any parent domain
 */
object AdBlockEngine {

    @Volatile private var initialized = false
    private val lock = Any()

    private val blockedDomains = HashSet<String>(131072)
    private val globalCosmeticRules = mutableListOf<String>()
    private val domainCosmeticRules = HashMap<String, MutableList<String>>()

    // Video URL extensions — NEVER block these (ADBLK-05)
    private val VIDEO_EXTENSIONS = setOf(
        ".mp4", ".m3u8", ".webm", ".mpd", ".ts", ".mkv", ".mov", ".m4v", ".avi", ".flv"
    )

    fun init(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            loadDomains(context)
            loadCosmeticRules(context)
            initialized = true
        }
    }

    private fun loadDomains(context: Context) {
        context.resources.openRawResource(R.raw.adblock_domains).bufferedReader().use { reader ->
            reader.lineSequence()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .forEach { blockedDomains.add(it) }
        }
    }

    private fun loadCosmeticRules(context: Context) {
        context.resources.openRawResource(R.raw.adblock_cosmetic).bufferedReader().use { reader ->
            reader.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("!") }
                .forEach { line ->
                    val sep = line.indexOf("##")
                    if (sep == 0) {
                        // Global: ##.selector
                        globalCosmeticRules.add(line.substring(2))
                    } else if (sep > 0) {
                        // Domain-specific: domain##.selector
                        val domain = line.substring(0, sep).lowercase()
                        val selector = line.substring(sep + 2)
                        domainCosmeticRules.getOrPut(domain) { mutableListOf() }.add(selector)
                    }
                }
        }
    }

    /**
     * Returns true if this URL should be blocked.
     *
     * Safety rules (ADBLK-05):
     * - Never block if requestHost == pageHost (first-party)
     * - Never block video extension URLs
     */
    fun shouldBlock(url: String, pageHost: String?): Boolean {
        if (!initialized) return false
        val cleanUrl = url.substringBefore("?").lowercase()
        // Never block video URLs — let detection pipeline handle them
        if (VIDEO_EXTENSIONS.any { cleanUrl.endsWith(it) }) return false

        val requestHost = Uri.parse(url).host?.lowercase() ?: return false

        // Never block first-party requests (ADBLK-05)
        if (pageHost != null && requestHost == pageHost) return false
        if (pageHost != null && (requestHost.endsWith(".$pageHost") || pageHost.endsWith(".$requestHost"))) return false

        // Check exact domain + all parent domains
        return isDomainBlocked(requestHost)
    }

    private fun isDomainBlocked(host: String): Boolean {
        if (blockedDomains.contains(host)) return true
        var remaining = host
        while (true) {
            val dot = remaining.indexOf('.')
            if (dot == -1) return false
            remaining = remaining.substring(dot + 1)
            if (remaining.isEmpty()) return false
            if (blockedDomains.contains(remaining)) return true
        }
    }

    /**
     * Returns CSS selectors to hide for the given page host.
     * Combines global rules with host-specific rules.
     * Called from onPageFinished on main thread — list copy is safe.
     */
    fun getCosmeticRules(host: String): List<String> {
        if (!initialized) return emptyList()
        val result = mutableListOf<String>()
        result.addAll(globalCosmeticRules)
        val cleanHost = host.lowercase().removePrefix("www.")
        domainCosmeticRules[cleanHost]?.let { result.addAll(it) }
        // Also try parent domains
        var remaining = cleanHost
        while (true) {
            val dot = remaining.indexOf('.')
            if (dot == -1) break
            remaining = remaining.substring(dot + 1)
            if (remaining.isEmpty()) break
            domainCosmeticRules[remaining]?.let { result.addAll(it) }
        }
        return result
    }

    /** Returns current block list size — for diagnostics */
    fun domainCount(): Int = blockedDomains.size
}
