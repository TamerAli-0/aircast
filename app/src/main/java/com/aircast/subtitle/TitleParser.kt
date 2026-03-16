package com.aircast.subtitle

/**
 * Extracts movie/show metadata from page titles and video URLs.
 * Used by AutoSubtitleManager to search OpenSubtitles without user input.
 *
 * Patterns handled:
 *   "Breaking Bad S01E03 - Pilot" → query="Breaking Bad", season=1, episode=3
 *   "The Matrix (1999)" → query="The Matrix", year=1999
 *   "One Piece Episode 1045" → query="One Piece", episode=1045
 *   "friends.s02e14.720p.mkv" → query="friends", season=2, episode=14
 */
data class ParsedTitle(
    val query: String,
    val season: Int? = null,
    val episode: Int? = null,
    val year: Int? = null
) {
    /** Build a search string optimized for OpenSubtitles */
    fun toSearchQuery(): String = buildString {
        append(query)
        if (season != null && episode != null) {
            append(" S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}")
        }
        if (year != null) append(" $year")
    }
}

object TitleParser {

    // S01E03, s01e03, S1E3
    private val SE_PATTERN = Regex("""[Ss](\d{1,2})[Ee](\d{1,3})""")
    // Season 1 Episode 3, season 2 episode 14
    private val SEASON_EPISODE_PATTERN = Regex("""[Ss]eason\s*(\d{1,2})\s*[Ee]pisode\s*(\d{1,4})""", RegexOption.IGNORE_CASE)
    // 1x03, 2x14
    private val XEP_PATTERN = Regex("""(\d{1,2})x(\d{2,3})""")
    // Episode 1045, Ep 1045, EP1045
    private val EP_ONLY_PATTERN = Regex("""[Ee][Pp](?:isode)?\s*(\d{1,4})""")
    // (1999), (2024)
    private val YEAR_PATTERN = Regex("""\((\d{4})\)""")
    // Year without parens at end: "The Matrix 1999"
    private val YEAR_BARE_PATTERN = Regex("""\b(19\d{2}|20[0-3]\d)\b""")

    // Junk suffixes commonly found in page titles
    private val JUNK_SUFFIXES = listOf(
        "watch online", "free online", "streaming", "full episode",
        "full movie", "hd", "720p", "1080p", "4k", "bluray", "webrip",
        "hdtv", "web-dl", "brrip", "x264", "x265", "hevc", "aac",
        "mp4", "mkv", "avi"
    )

    // Common streaming site names to strip from titles
    val KNOWN_DOMAINS = listOf(
        "solarmovie.to", "123movies.to", "fmovies.to", "gomovies.to",
        "primewire.ag", "yesmovies.to", "soap2day.to", "bflix.to",
        "myflixer.to", "hdtoday.tv", "lookmovie.io", "zoechip.cc",
        "cineb.net", "himovies.to", "attacker.tv", "moviesjoy.to"
    )
    private val SITE_NAMES = listOf(
        "solarmovie", "123movies", "fmovie", "gomovies", "putlocker",
        "primewire", "yesmovies", "cmovies", "bmovies", "flixtor",
        "moviesjoy", "soap2day", "bflix", "myflixer", "hdtoday",
        "lookmovie", "zoechip", "cineb", "himovies", "attacker.tv"
    )

    fun parse(pageTitle: String, videoUrl: String = ""): ParsedTitle {
        // Try page title first, then video URL filename
        val fromTitle = parseString(pageTitle)
        if (fromTitle.query.isNotBlank()) return fromTitle

        // Extract filename from URL
        val filename = videoUrl.substringAfterLast('/').substringBefore('?')
        if (filename.isNotBlank()) {
            val fromUrl = parseString(filename.replace('.', ' ').replace('_', ' '))
            if (fromUrl.query.isNotBlank()) return fromUrl
        }

        return ParsedTitle(query = cleanTitle(pageTitle))
    }

    private fun parseString(input: String): ParsedTitle {
        var text = input

        // Extract season/episode
        var season: Int? = null
        var episode: Int? = null

        SE_PATTERN.find(text)?.let {
            season = it.groupValues[1].toIntOrNull()
            episode = it.groupValues[2].toIntOrNull()
            text = text.substring(0, it.range.first).trim()
        } ?: SEASON_EPISODE_PATTERN.find(text)?.let {
            season = it.groupValues[1].toIntOrNull()
            episode = it.groupValues[2].toIntOrNull()
            text = text.substring(0, it.range.first).trim()
        } ?: XEP_PATTERN.find(text)?.let {
            season = it.groupValues[1].toIntOrNull()
            episode = it.groupValues[2].toIntOrNull()
            text = text.substring(0, it.range.first).trim()
        } ?: EP_ONLY_PATTERN.find(text)?.let {
            episode = it.groupValues[1].toIntOrNull()
            text = text.substring(0, it.range.first).trim()
        }

        // Extract year
        var year: Int? = null
        YEAR_PATTERN.find(text)?.let {
            year = it.groupValues[1].toIntOrNull()
            text = text.replace(it.value, "").trim()
        } ?: run {
            if (season == null) {
                YEAR_BARE_PATTERN.findAll(text).lastOrNull()?.let {
                    val y = it.groupValues[1].toIntOrNull()
                    if (y != null && y in 1950..2030) {
                        year = y
                        text = text.substring(0, it.range.first).trim()
                    }
                }
            }
        }

        val query = cleanTitle(text)
        return ParsedTitle(query = query, season = season, episode = episode, year = year)
    }

    private fun cleanTitle(raw: String): String {
        var text = raw
        // Remove common separators
        text = text.replace(Regex("""[-–—|:·•]"""), " ")
        // Remove site names
        val lower = text.lowercase()
        for (site in SITE_NAMES) {
            val idx = lower.indexOf(site)
            if (idx >= 0) text = text.removeRange(idx, idx + site.length)
        }
        // Remove junk suffixes
        var words = text.trim().split(Regex("""\s+""")).toMutableList()
        while (words.isNotEmpty() && words.last().lowercase() in JUNK_SUFFIXES) {
            words.removeAt(words.lastIndex)
        }
        // Remove leading "Watch" or "Stream"
        if (words.isNotEmpty() && words.first().lowercase() in listOf("watch", "stream", "play")) {
            words.removeAt(0)
        }
        return words.joinToString(" ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }
}
