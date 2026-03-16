package com.aircast.subtitle

import android.net.Uri
import android.util.Log
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.domain.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatic subtitle loading — zero user interaction required.
 *
 * Flow when a video starts casting:
 * 1. Parse page title → extract movie/show name + season/episode
 * 2. Search OpenSubtitles with user's preferred language
 * 3. Score results: downloads + language match + duration sanity
 * 4. Download best match silently
 * 5. Apply per-domain sync offset if user corrected before
 * 6. Start SubtitleSyncEngine
 *
 * All work runs on Dispatchers.IO — never blocks the main thread.
 */
@Singleton
class AutoSubtitleManager @Inject constructor(
    private val openSubtitlesClient: OpenSubtitlesClient,
    private val subtitleParser: SubtitleParser,
    private val prefsRepository: PreferencesRepository
) {
    companion object {
        private const val TAG = "AutoSubtitle"
    }

    data class AutoResult(
        val cues: List<SubtitleCue>,
        val offsetMs: Long,
        val fileName: String,
        val language: String
    )

    /**
     * Auto-find and load subtitles for the currently casting video.
     * Returns null if nothing suitable was found (user can still load manually).
     *
     * [pageTitle]: the browser page title (e.g. "Breaking Bad S01E03 - SolarMovie")
     * [videoUrl]: the detected video URL
     * [videoDurationMs]: from the cast seek bar — used to reject wrong-duration subs
     *
     * This is a suspend function — call from viewModelScope, never from main thread.
     */
    suspend fun findAndLoad(
        pageTitle: String,
        videoUrl: String,
        videoDurationMs: Long
    ): AutoResult? = withContext(Dispatchers.IO) {
        try {
            // 1. Parse title
            val parsed = TitleParser.parse(pageTitle, videoUrl)
            if (parsed.query.isBlank()) {
                Log.d(TAG, "Could not extract title from: $pageTitle")
                return@withContext null
            }
            Log.d(TAG, "Parsed: query='${parsed.query}' S${parsed.season}E${parsed.episode} year=${parsed.year}")

            // 2. Get preferred language
            val preferredLang = prefsRepository.getSubtitleLanguage() ?: "en"

            // 3. Search
            val searchQuery = parsed.toSearchQuery()
            val results = openSubtitlesClient.search(searchQuery, preferredLang)
            if (results.isEmpty()) {
                Log.d(TAG, "No results for: $searchQuery ($preferredLang)")
                // Fallback: try English if user's language had no results
                if (preferredLang != "en") {
                    val enResults = openSubtitlesClient.search(searchQuery, "en")
                    if (enResults.isEmpty()) return@withContext null
                    return@withContext pickAndLoad(enResults, videoDurationMs, pageTitle)
                }
                return@withContext null
            }

            // 4. Pick best and load
            pickAndLoad(results, videoDurationMs, pageTitle)
        } catch (e: Exception) {
            Log.e(TAG, "Auto-subtitle failed", e)
            null
        }
    }

    private suspend fun pickAndLoad(
        results: List<SubtitleSearchResult>,
        videoDurationMs: Long,
        pageTitle: String
    ): AutoResult? {
        // Score each result
        val scored = results.map { result ->
            var score = 0
            // More downloads = more trusted
            score += (result.downloadCount / 100).coerceAtMost(50)
            // Penalize "hearing impaired" (usually has [music], [door slams] etc.)
            if (result.fileName.contains("HI", ignoreCase = false) ||
                result.fileName.contains("hearing", ignoreCase = true) ||
                result.fileName.contains("SDH", ignoreCase = false)) {
                score -= 20
            }
            // Bonus for matching common release groups in filename
            val videoFilename = pageTitle.lowercase()
            val subFilename = result.fileName.lowercase()
            if (videoFilename.isNotBlank() && subFilename.isNotBlank()) {
                // Simple word overlap scoring
                val videoWords = videoFilename.split(Regex("""[\s._\-]+""")).toSet()
                val subWords = subFilename.split(Regex("""[\s._\-]+""")).toSet()
                val overlap = videoWords.intersect(subWords).size
                score += overlap * 5
            }
            result to score
        }.sortedByDescending { it.second }

        // Try top 3 candidates
        for ((result, _) in scored.take(3)) {
            val content = openSubtitlesClient.download(result.fileId) ?: continue
            val cues = subtitleParser.parseSrt(content)
            if (cues.isEmpty()) continue

            // Duration sanity check — reject if subtitle span is way off
            if (videoDurationMs > 10_000) {
                val subDuration = cues.last().endMs
                val ratio = subDuration.toFloat() / videoDurationMs
                if (ratio < 0.5f || ratio > 2.0f) {
                    Log.d(TAG, "Rejected ${result.fileName}: duration ratio $ratio")
                    continue
                }
            }

            // Get per-domain offset
            val domain = extractDomain(pageTitle)
            val savedOffset = if (domain != null) {
                prefsRepository.getDomainSubtitleOffset(domain)
            } else 0L

            Log.d(TAG, "Auto-loaded: ${result.fileName} (${result.language}, offset=${savedOffset}ms)")

            return AutoResult(
                cues = cues,
                offsetMs = savedOffset,
                fileName = result.fileName,
                language = result.language
            )
        }

        return null
    }

    /**
     * Save user's sync correction for this domain so future videos auto-apply it.
     */
    suspend fun saveDomainOffset(pageUrl: String, offsetMs: Long) {
        val domain = extractDomain(pageUrl) ?: return
        prefsRepository.setDomainSubtitleOffset(domain, offsetMs)
        Log.d(TAG, "Saved offset ${offsetMs}ms for domain $domain")
    }

    private fun extractDomain(input: String): String? {
        // Try to extract domain from URL-like strings or known site names
        return try {
            val uri = Uri.parse(input)
            uri.host?.removePrefix("www.")
        } catch (_: Exception) {
            // Not a URL — try to find site name in the title
            val lower = input.lowercase()
            TitleParser.KNOWN_DOMAINS.firstOrNull { lower.contains(it) }
        }
    }
}
