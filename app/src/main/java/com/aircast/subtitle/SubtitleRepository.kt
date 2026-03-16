package com.aircast.subtitle

import android.content.Context
import android.net.Uri
import com.aircast.domain.model.SubtitleCue
import com.aircast.domain.model.SubtitleFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

data class LoadedSubtitles(
    val cues: List<SubtitleCue>,
    val serverUrl: String,   // URL for Cast receiver to fetch (NanoHTTPD)
    val format: SubtitleFormat
)

@Singleton
class SubtitleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val parser: SubtitleParser,
    private val fileServer: SubtitleFileServer,
    val openSubtitlesClient: OpenSubtitlesClient
) {
    /**
     * Load subtitles from a SAF Uri (user picked from file picker).
     * Parses + starts NanoHTTPD + returns cues and server URL.
     */
    suspend fun loadFromUri(uri: Uri): LoadedSubtitles = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri) ?: ""
        val format = when {
            uri.path?.endsWith(".vtt", ignoreCase = true) == true ||
            mimeType.contains("vtt") -> SubtitleFormat.VTT
            uri.path?.endsWith(".ass", ignoreCase = true) == true ||
            uri.path?.endsWith(".ssa", ignoreCase = true) == true -> SubtitleFormat.ASS
            else -> SubtitleFormat.SRT  // default
        }
        val content = context.contentResolver.openInputStream(uri)
            ?.let { BufferedReader(InputStreamReader(it)).readText() }
            ?: throw IllegalStateException("Could not read subtitle file")

        val cues = parser.parse(content, format)
        val vttContent = if (format == SubtitleFormat.SRT) parser.srtToVtt(content) else content
        val serverUrl = fileServer.serve(vttContent)
        LoadedSubtitles(cues = cues, serverUrl = serverUrl, format = format)
    }

    /**
     * Load subtitles from an OpenSubtitles search result (by file_id).
     * Downloads the file, parses it, serves it via NanoHTTPD.
     */
    suspend fun loadOpenSubtitlesResult(fileId: Int): LoadedSubtitles? {
        val content = openSubtitlesClient.download(fileId) ?: return null
        // OpenSubtitles returns SRT by default
        val cues = parser.parseSrt(content)
        val vttContent = parser.srtToVtt(content)
        val serverUrl = fileServer.serve(vttContent)
        return LoadedSubtitles(cues = cues, serverUrl = serverUrl, format = SubtitleFormat.SRT)
    }

    fun stopServer() = fileServer.stopServer()
}
