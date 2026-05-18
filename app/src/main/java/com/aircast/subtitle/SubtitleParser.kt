package com.aircast.subtitle

import com.aircast.domain.model.SubtitleCue
import com.aircast.domain.model.SubtitleFormat
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubtitleParser @Inject constructor() {

    fun parse(content: String, format: SubtitleFormat): List<SubtitleCue> = when (format) {
        SubtitleFormat.SRT -> parseSrt(content)
        SubtitleFormat.VTT -> parseVtt(content)
        SubtitleFormat.ASS -> parseAss(content)
    }

    fun parseSrt(content: String): List<SubtitleCue> {
        val timeRegex = Regex("""(\d{2}):(\d{2}):(\d{2}),(\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2}),(\d{3})""")
        val cues = mutableListOf<SubtitleCue>()
        val blocks = content.trim().split(Regex("""\r?\n\r?\n"""))
        for (block in blocks) {
            val lines = block.trim().lines()
            val timeLine = lines.firstOrNull { timeRegex.containsMatchIn(it) } ?: continue
            val match = timeRegex.find(timeLine) ?: continue
            val (h1, m1, s1, ms1, h2, m2, s2, ms2) = match.destructured
            val startMs = h1.toLong() * 3_600_000 + m1.toLong() * 60_000 + s1.toLong() * 1_000 + ms1.toLong()
            val endMs   = h2.toLong() * 3_600_000 + m2.toLong() * 60_000 + s2.toLong() * 1_000 + ms2.toLong()
            val text = lines.dropWhile { !timeRegex.containsMatchIn(it) }
                .drop(1)
                .joinToString("\n")
                .trim()
            if (text.isNotEmpty()) cues.add(SubtitleCue(startMs, endMs, text))
        }
        return cues
    }

    fun parseVtt(content: String): List<SubtitleCue> {
        // VTT uses HH:MM:SS.mmm --> format (dot not comma)
        val timeRegex = Regex("""(\d{2}):(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2})\.(\d{3})""")
        // Strip WEBVTT header line + NOTE/REGION/STYLE blocks, then parse as SRT-like blocks
        val body = content.lines()
            .dropWhile { it.startsWith("WEBVTT") }
            .joinToString("\n")
        val blocks = body.trim().split(Regex("""\r?\n\r?\n"""))
            .filter { block ->
                val first = block.trim().lines().firstOrNull() ?: ""
                !first.startsWith("NOTE") && !first.startsWith("REGION") && !first.startsWith("STYLE")
            }
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.trim().lines()
            val timeLine = lines.firstOrNull { timeRegex.containsMatchIn(it) } ?: continue
            val match = timeRegex.find(timeLine) ?: continue
            val (h1, m1, s1, ms1, h2, m2, s2, ms2) = match.destructured
            val startMs = h1.toLong() * 3_600_000 + m1.toLong() * 60_000 + s1.toLong() * 1_000 + ms1.toLong()
            val endMs   = h2.toLong() * 3_600_000 + m2.toLong() * 60_000 + s2.toLong() * 1_000 + ms2.toLong()
            val text = lines.dropWhile { !timeRegex.containsMatchIn(it) }
                .drop(1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")  // strip VTT inline tags like <c.colorFFFFFF>
                .trim()
            if (text.isNotEmpty()) cues.add(SubtitleCue(startMs, endMs, text))
        }
        return cues
    }

    fun parseAss(content: String): List<SubtitleCue> {
        // ASS/SSA: locate [Events] section, parse Dialogue lines
        // Format: Dialogue: Layer,Start,End,Style,Name,MarginL,MarginR,MarginV,Effect,Text
        // Start/End format: H:MM:SS.cc (centiseconds, not milliseconds)
        val timeRegex = Regex("""(\d):(\d{2}):(\d{2})\.(\d{2})""")
        val cues = mutableListOf<SubtitleCue>()
        val lines = content.lines()
        var inEvents = false
        var textIndex = -1

        for (line in lines) {
            when {
                line.trim() == "[Events]" -> {
                    inEvents = true
                    textIndex = -1
                }
                inEvents && line.startsWith("Format:") -> {
                    // Determine which comma-delimited field index is "Text"
                    val fields = line.removePrefix("Format:").split(",").map { it.trim() }
                    textIndex = fields.indexOf("Text")
                }
                inEvents && line.startsWith("Dialogue:") && textIndex >= 0 -> {
                    // Split on commas but only for the first (textIndex) fields; rest is text
                    val parts = line.removePrefix("Dialogue:").split(",", limit = textIndex + 1)
                    if (parts.size < textIndex + 1) continue
                    // Start is index 1, End is index 2 in standard ASS format
                    val startMatch = timeRegex.find(parts.getOrElse(1) { "" }) ?: continue
                    val endMatch   = timeRegex.find(parts.getOrElse(2) { "" }) ?: continue
                    fun toMs(m: MatchResult): Long {
                        val (h, min, s, cs) = m.destructured
                        return h.toLong() * 3_600_000 + min.toLong() * 60_000 + s.toLong() * 1_000 + cs.toLong() * 10
                    }
                    val rawText = parts[textIndex].trim()
                    val text = rawText
                        .replace(Regex("""\{[^}]*\}"""), "")   // strip override tags {\an8}, {\pos(x,y)}, etc.
                        .replace("""\N""", "\n")                // ASS hard line break
                        .replace("""\n""", "\n")                // ASS soft line break
                        .replace("""\h""", "\u00A0")             // ASS hard space
                        .trim()
                    if (text.isNotEmpty()) cues.add(SubtitleCue(toMs(startMatch), toMs(endMatch), text))
                }
            }
        }
        return cues
    }

    /**
     * Convert SRT content to VTT so NanoHTTPD always serves text/vtt to the Cast receiver.
     * Cast receiver can render VTT natively via MediaTrack, but for the custom channel approach
     * the conversion is also needed when passing cue text via SUBTITLE_TEXT messages.
     */
    fun srtToVtt(srt: String): String {
        val header = "WEBVTT\n\n"
        val converted = srt
            .replace(Regex("""(\d{2}:\d{2}:\d{2}),(\d{3})"""), "$1.$2")  // comma → dot in timestamps
            .replace(Regex("""(?m)^\d+\s*$"""), "")                        // remove cue index lines
            .trim()
        return header + converted
    }
}
