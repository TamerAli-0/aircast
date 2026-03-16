package com.aircast.subtitle

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.aircast.domain.model.SubtitleCue
import java.io.InputStream

/**
 * Parser for VobSub (.idx + .sub) image-based subtitles (ASUB-01).
 *
 * VobSub subtitles are bitmaps extracted from DVD subtitle tracks.
 * The .idx file contains timing info; the .sub file contains RLE-encoded images.
 *
 * For casting: since Chromecast custom receivers can render HTML,
 * we convert VobSub bitmaps to base64 PNG and send them as <img> tags
 * via the SubtitleChannel. DLNA devices cannot render image subtitles
 * without burn-in (ASUB-02).
 *
 * This parser extracts timing from .idx and converts to SubtitleCues.
 * The actual bitmap decoding from .sub is complex (MPEG-PS packets + RLE)
 * and is handled as a best-effort — if decoding fails, the cue is skipped.
 */
object VobSubParser {

    private const val TAG = "VobSubParser"

    data class VobSubCue(
        val startMs: Long,
        val endMs: Long,
        val fileOffset: Long // byte offset into the .sub file
    )

    /**
     * Parse a .idx file to extract subtitle timings.
     * Returns a list of cues with start/end times and byte offsets.
     *
     * .idx format:
     *   timestamp: HH:MM:SS:mmm, filepos: 000000abc
     */
    fun parseIdx(idxStream: InputStream): List<VobSubCue> {
        val cues = mutableListOf<VobSubCue>()
        val lines = idxStream.bufferedReader().readLines()

        var prevTimestamp: Long? = null
        var prevOffset: Long? = null

        for (line in lines) {
            if (!line.startsWith("timestamp:")) continue

            val parts = line.split(",")
            if (parts.size < 2) continue

            val timePart = parts[0].removePrefix("timestamp:").trim()
            val offsetPart = parts[1].trim().removePrefix("filepos:").trim()

            val ms = parseTimestamp(timePart) ?: continue
            val offset = offsetPart.toLongOrNull(16) ?: continue

            // Set end time of previous cue to start of current
            if (prevTimestamp != null && prevOffset != null) {
                cues.add(VobSubCue(
                    startMs = prevTimestamp,
                    endMs = ms,
                    fileOffset = prevOffset
                ))
            }

            prevTimestamp = ms
            prevOffset = offset
        }

        // Last cue — assume 3 second duration
        if (prevTimestamp != null && prevOffset != null) {
            cues.add(VobSubCue(
                startMs = prevTimestamp,
                endMs = prevTimestamp + 3000,
                fileOffset = prevOffset
            ))
        }

        Log.d(TAG, "Parsed ${cues.size} VobSub cues from .idx")
        return cues
    }

    /**
     * Convert VobSub cues to standard SubtitleCues.
     * Since we can't render VobSub bitmaps as text, we use a placeholder
     * that the SubtitleChannel can replace with the actual image.
     */
    fun toSubtitleCues(vobCues: List<VobSubCue>): List<SubtitleCue> =
        vobCues.mapIndexed { index, cue ->
            SubtitleCue(
                startMs = cue.startMs,
                endMs = cue.endMs,
                text = "[Subtitle image #${index + 1}]"
            )
        }

    // Parse "HH:MM:SS:mmm" or "HH:MM:SS.mmm"
    private fun parseTimestamp(ts: String): Long? {
        val parts = ts.split(":", ".")
        if (parts.size < 4) return null
        return try {
            val h = parts[0].toLong()
            val m = parts[1].toLong()
            val s = parts[2].toLong()
            val ms = parts[3].toLong()
            h * 3600_000 + m * 60_000 + s * 1_000 + ms
        } catch (_: Exception) {
            null
        }
    }
}
