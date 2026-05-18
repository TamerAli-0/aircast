package com.aircast.download

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Represents a single quality variant inside a DASH MPD manifest.
 *
 * Exposed publicly so DownloadRepository and the quality-picker UI can display
 * resolution + bitrate labels and pass the chosen representation to DashDownloadTask.
 *
 * @param id              Representation@id attribute
 * @param width           Horizontal resolution (0 when absent)
 * @param height          Vertical resolution (0 when absent)
 * @param bandwidth       Bits per second from Representation@bandwidth
 * @param mimeType        MIME type; falls back to AdaptationSet@mimeType then "video/mp4"
 * @param segmentUrls     Ordered, absolute segment URLs (media segments only, no init)
 * @param initUrl         Initialization segment URL, null when not present
 */
data class DashRepresentation(
    val id: String,
    val width: Int,
    val height: Int,
    val bandwidth: Int,
    val mimeType: String,
    val segmentUrls: List<String>,
    val initUrl: String?
)

// ---------------------------------------------------------------------------
// MPD parser
// ---------------------------------------------------------------------------

/**
 * Fetch and parse a DASH MPD manifest.
 *
 * Handles three segment addressing modes in priority order:
 *  1. SegmentTemplate + SegmentTimeline — expands $Number$ and $RepresentationID$ tokens
 *  2. SegmentList — collects SegmentURL@media values
 *  3. BaseURL fallback — treats the BaseURL text as a single-segment representation
 *
 * Returns representations sorted by bandwidth descending (highest quality first).
 * Representations with no resolvable segment URLs are omitted.
 *
 * @param okHttpClient  OkHttpClient instance used for the manifest fetch
 * @param mpdUrl        Absolute URL of the MPD manifest
 * @param headers       Optional request headers (cookies, referer, etc.)
 */
suspend fun parseMpd(
    okHttpClient: OkHttpClient,
    mpdUrl: String,
    headers: Map<String, String> = emptyMap()
): List<DashRepresentation> = withContext(Dispatchers.IO) {

    // --- Fetch manifest ---
    val requestBuilder = Request.Builder().url(mpdUrl)
    for ((key, value) in headers) requestBuilder.header(key, value)
    val response = okHttpClient.newCall(requestBuilder.build()).awaitDash()
    val bodyBytes = response.use { resp ->
        if (resp.code != 200) throw IOException("HTTP ${resp.code} fetching MPD: $mpdUrl")
        resp.body?.bytes() ?: throw IOException("Empty MPD body: $mpdUrl")
    }

    // --- Parse with XmlPullParser ---
    val parser = Xml.newPullParser()
    parser.setInput(ByteArrayInputStream(bodyBytes), "UTF-8")

    val representations = mutableListOf<DashRepresentation>()

    // State carried across tag boundaries
    var adaptationSetMimeType: String? = null
    var mpdBaseUrl: String? = null              // <BaseURL> directly under <MPD>

    // SegmentTemplate fields (set at AdaptationSet or Representation level)
    var templateMedia: String? = null
    var templateInit: String? = null
    var templateStartNumber: Int = 1

    // SegmentTimeline entries: list of (t: Long, d: Long, r: Int)
    data class TimelineEntry(val t: Long, val d: Long, val r: Int)
    val timeline = mutableListOf<TimelineEntry>()
    var lastTimelineT: Long = 0

    // Fields for the Representation currently being built
    var repId = ""
    var repWidth = 0
    var repHeight = 0
    var repBandwidth = 0
    var repMimeType: String? = null
    var repBaseUrl: String? = null
    var repSegmentUrls = mutableListOf<String>()
    var repInitUrl: String? = null

    // Tracks where the template/list/BaseURL came from so lower scopes inherit
    var adaptationTemplateMedia: String? = null
    var adaptationTemplateInit: String? = null
    var adaptationTemplateStart: Int = 1
    val adaptationTimeline = mutableListOf<TimelineEntry>()

    var insideRepresentation = false
    var insideSegmentList = false
    var captureText = false
    var insideAdaptationSet = false

    var eventType = parser.eventType
    while (eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
        when (eventType) {
            org.xmlpull.v1.XmlPullParser.START_TAG -> {
                val tag = parser.name ?: ""
                when (tag) {
                    "MPD" -> { /* nothing */ }

                    "BaseURL" -> {
                        captureText = true
                    }

                    "AdaptationSet" -> {
                        insideAdaptationSet = true
                        adaptationSetMimeType = parser.getAttributeValue(null, "mimeType")
                        // Reset adaptation-level template state
                        adaptationTemplateMedia = null
                        adaptationTemplateInit = null
                        adaptationTemplateStart = 1
                        adaptationTimeline.clear()
                    }

                    "SegmentTemplate" -> {
                        val media = parser.getAttributeValue(null, "media")
                        val init = parser.getAttributeValue(null, "initialization")
                        val start = parser.getAttributeValue(null, "startNumber")?.toIntOrNull() ?: 1
                        if (insideRepresentation) {
                            templateMedia = media
                            templateInit = init
                            templateStartNumber = start
                        } else if (insideAdaptationSet) {
                            adaptationTemplateMedia = media
                            adaptationTemplateInit = init
                            adaptationTemplateStart = start
                        }
                        lastTimelineT = 0
                    }

                    "S" -> {
                        // SegmentTimeline entry: <S t="..." d="..." r="..."/>
                        val t = parser.getAttributeValue(null, "t")?.toLongOrNull() ?: lastTimelineT
                        val d = parser.getAttributeValue(null, "d")?.toLongOrNull() ?: 0L
                        val r = parser.getAttributeValue(null, "r")?.toIntOrNull() ?: 0
                        val entry = TimelineEntry(t, d, r)
                        lastTimelineT = t + d * (r + 1)
                        if (insideRepresentation) {
                            timeline.add(entry)
                        } else if (insideAdaptationSet) {
                            adaptationTimeline.add(entry)
                        }
                    }

                    "Representation" -> {
                        insideRepresentation = true
                        repId = parser.getAttributeValue(null, "id") ?: ""
                        repWidth = parser.getAttributeValue(null, "width")?.toIntOrNull() ?: 0
                        repHeight = parser.getAttributeValue(null, "height")?.toIntOrNull() ?: 0
                        repBandwidth = parser.getAttributeValue(null, "bandwidth")?.toIntOrNull() ?: 0
                        repMimeType = parser.getAttributeValue(null, "mimeType")
                        repBaseUrl = null
                        repSegmentUrls = mutableListOf()
                        repInitUrl = null
                        templateMedia = null
                        templateInit = null
                        templateStartNumber = 1
                        timeline.clear()
                        insideSegmentList = false
                    }

                    "SegmentList" -> {
                        insideSegmentList = true
                    }

                    "Initialization" -> {
                        val src = parser.getAttributeValue(null, "sourceURL")
                        if (src != null && insideRepresentation) {
                            repInitUrl = resolveUrl(mpdUrl, src)
                        }
                    }

                    "SegmentURL" -> {
                        val media = parser.getAttributeValue(null, "media")
                        if (media != null && insideRepresentation) {
                            repSegmentUrls.add(resolveUrl(mpdUrl, media))
                        }
                    }
                }
            }

            org.xmlpull.v1.XmlPullParser.TEXT -> {
                if (captureText) {
                    val text = parser.text?.trim() ?: ""
                    if (text.isNotEmpty()) {
                        if (insideRepresentation) {
                            repBaseUrl = text
                        } else if (insideAdaptationSet) {
                            // AdaptationSet BaseURL (rare, treat as MPD-level)
                        } else {
                            mpdBaseUrl = text
                        }
                    }
                    captureText = false
                }
            }

            org.xmlpull.v1.XmlPullParser.END_TAG -> {
                val tag = parser.name ?: ""
                when (tag) {
                    "BaseURL" -> captureText = false

                    "SegmentList" -> insideSegmentList = false

                    "AdaptationSet" -> {
                        insideAdaptationSet = false
                        adaptationSetMimeType = null
                        adaptationTemplateMedia = null
                        adaptationTemplateInit = null
                        adaptationTemplateStart = 1
                        adaptationTimeline.clear()
                    }

                    "Representation" -> {
                        // Resolve segment URLs from whichever strategy applies
                        val finalMime = repMimeType ?: adaptationSetMimeType ?: "video/mp4"

                        // Strategy 1: SegmentTemplate (representation-level overrides adaptation-level)
                        val effectiveTemplateMedia = templateMedia ?: adaptationTemplateMedia
                        val effectiveTemplateInit = templateInit ?: adaptationTemplateInit
                        val effectiveStart = if (templateMedia != null) templateStartNumber else adaptationTemplateStart
                        val effectiveTimeline = if (timeline.isNotEmpty()) timeline else adaptationTimeline

                        val finalSegmentUrls: List<String>
                        val finalInitUrl: String?

                        if (effectiveTemplateMedia != null && effectiveTimeline.isNotEmpty()) {
                            // Expand timeline into numbered segment URLs
                            finalInitUrl = effectiveTemplateInit?.let { tmpl ->
                                resolveUrl(mpdUrl, expandTemplate(tmpl, repId, -1))
                            } ?: repInitUrl
                            val expanded = mutableListOf<String>()
                            var segNum = effectiveStart
                            for (entry in effectiveTimeline) {
                                val repeat = entry.r + 1  // r=0 means 1 segment, r=N means N+1
                                repeat(repeat) {
                                    expanded.add(resolveUrl(mpdUrl, expandTemplate(effectiveTemplateMedia, repId, segNum)))
                                    segNum++
                                }
                            }
                            finalSegmentUrls = expanded
                        } else if (repSegmentUrls.isNotEmpty()) {
                            // Strategy 2: SegmentList (already collected above)
                            finalSegmentUrls = repSegmentUrls.toList()
                            finalInitUrl = repInitUrl
                        } else {
                            // Strategy 3: BaseURL fallback
                            val base = repBaseUrl ?: mpdBaseUrl
                            if (base != null) {
                                finalSegmentUrls = listOf(resolveUrl(mpdUrl, base))
                            } else {
                                finalSegmentUrls = emptyList()
                            }
                            finalInitUrl = repInitUrl
                        }

                        if (finalSegmentUrls.isNotEmpty()) {
                            representations.add(
                                DashRepresentation(
                                    id = repId,
                                    width = repWidth,
                                    height = repHeight,
                                    bandwidth = repBandwidth,
                                    mimeType = finalMime,
                                    segmentUrls = finalSegmentUrls,
                                    initUrl = finalInitUrl
                                )
                            )
                        }

                        insideRepresentation = false
                        timeline.clear()
                    }
                }
            }
        }
        eventType = parser.next()
    }

    // Sort highest quality first
    representations.sortedByDescending { it.bandwidth }
}

/** Replace $Number$, $Number%0Nd$, and $RepresentationID$ tokens in a SegmentTemplate pattern. */
private fun expandTemplate(template: String, repId: String, number: Int): String {
    // Handle $Number%0Nd$ style (zero-padded number) — e.g. $Number%05d$ → "00001"
    val paddedNumberRegex = Regex("""\${'$'}Number%(\d+)d\${'$'}""")
    val withPadded = paddedNumberRegex.replace(template) { match ->
        val width = match.groupValues[1].toIntOrNull() ?: 0
        number.toString().padStart(width, '0')
    }
    return withPadded
        .replace("\$RepresentationID\$", repId)
        .replace("\$Number\$", number.toString())
}

/** Resolve a URL that may be relative against a base URL. */
private fun resolveUrl(base: String, url: String): String {
    if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("//")) {
        return if (url.startsWith("//")) "https:$url" else url
    }
    return if (url.startsWith("/")) {
        val proto = base.substringBefore("://")
        val host = base.substringAfter("://").substringBefore("/")
        "$proto://$host$url"
    } else {
        val baseDir = base.substringBeforeLast("/")
        "$baseDir/$url"
    }
}

// ---------------------------------------------------------------------------
// DashDownloadTask
// ---------------------------------------------------------------------------

/**
 * Downloads all segments of a [selectedRepresentation] from a DASH stream and
 * merges them into a single temp file at `{tmpDir}/{downloadId}_merged.tmp`.
 *
 * Segment lifecycle:
 *  - If initUrl is present it is downloaded first (index 0)
 *  - Media segments follow in order
 *  - Each segment written to `{downloadId}_dash{i}.tmp`; deleted after merge
 *  - Resume: segment file existence check skips already-written segments
 *
 * The [onSegmentProgress] callback has the same shape as HlsDownloadTask so
 * DownloadRepository handles both identically.
 */
class DashDownloadTask(
    private val okHttpClient: OkHttpClient,
    private val downloadId: String,
    private val mpdUrl: String,
    private val selectedRepresentation: DashRepresentation,
    private val headers: Map<String, String>,
    private val tmpDir: File,
    private val onSegmentProgress: suspend (completed: Int, total: Int) -> Unit
) {

    /**
     * Download all segments sequentially then merge into `{downloadId}_merged.tmp`.
     * Runs entirely on [kotlinx.coroutines.Dispatchers.IO].
     */
    suspend fun execute(): Unit = withContext(Dispatchers.IO) {

        // Build the ordered segment list: [initUrl?] + segmentUrls
        val segments = buildList<String> {
            selectedRepresentation.initUrl?.let { add(it) }
            addAll(selectedRepresentation.segmentUrls)
        }
        val total = segments.size

        // --- Download phase ---
        segments.forEachIndexed { i, segUrl ->
            ensureActive()

            val segFile = File(tmpDir, "${downloadId}_dash$i.tmp")
            if (segFile.exists()) {
                // Resume: already downloaded in a previous run
                onSegmentProgress(i + 1, total)
                return@forEachIndexed
            }

            val requestBuilder = Request.Builder().url(segUrl)
            for ((key, value) in headers) requestBuilder.header(key, value)

            val response = okHttpClient.newCall(requestBuilder.build()).awaitDash()
            response.use { resp ->
                if (resp.code != 200 && resp.code != 206) {
                    throw IOException("HTTP ${resp.code} for DASH segment $i of $downloadId")
                }
                val bytes = resp.body?.bytes()
                    ?: throw IOException("Empty body for DASH segment $i of $downloadId")
                segFile.writeBytes(bytes)
            }

            onSegmentProgress(i + 1, total)
        }

        // --- Merge phase ---
        val mergedFile = File(tmpDir, "${downloadId}_merged.tmp")
        FileOutputStream(mergedFile).use { out ->
            for (i in 0 until total) {
                val segFile = File(tmpDir, "${downloadId}_dash$i.tmp")
                if (segFile.exists()) {
                    FileInputStream(segFile).use { input ->
                        input.copyTo(out)
                    }
                    segFile.delete()
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// OkHttp coroutine extension (private to this file)
// ---------------------------------------------------------------------------

private suspend fun Call.awaitDash(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            cont.resume(response)
        }

        override fun onFailure(call: Call, e: IOException) {
            cont.resumeWithException(e)
        }
    })
    cont.invokeOnCancellation { cancel() }
}

