package com.aircast.subtitle

import android.util.Log
import com.aircast.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class OsSearchResponse(val data: List<OsSubtitleData> = emptyList())

@Serializable
data class OsSubtitleData(
    val id: String,
    val attributes: OsSubtitleAttributes
)

@Serializable
data class OsSubtitleAttributes(
    val language: String = "",
    val download_count: Int = 0,
    val files: List<OsSubtitleFile> = emptyList(),
    val release: String = ""
)

@Serializable
data class OsSubtitleFile(val file_id: Int, val file_name: String = "")

@Serializable
data class OsDownloadRequest(val file_id: Int)

@Serializable
data class OsDownloadResponse(val link: String = "")

data class SubtitleSearchResult(
    val fileId: Int,
    val language: String,
    val fileName: String,
    val downloadCount: Int,
    val release: String
)

@Singleton
class OpenSubtitlesClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val BASE_URL = "https://api.opensubtitles.com/api/v1"
        private const val USER_AGENT = "AirCast v1.0"
        private const val TAG = "OpenSubtitlesClient"
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Search for subtitles by title. Returns empty list on error.
     * Caller should debounce — this fires one API call per invocation.
     */
    suspend fun search(query: String, language: String = "en"): List<SubtitleSearchResult> {
        val apiKey = BuildConfig.OPENSUBTITLES_API_KEY
        if (apiKey.isBlank()) {
            Log.w(TAG, "OPENSUBTITLES_API_KEY not set — subtitle search disabled")
            return emptyList()
        }
        val url = "$BASE_URL/subtitles?query=${query.encodeUrl()}&languages=$language"
        val request = Request.Builder()
            .url(url)
            .header("Api-Key", apiKey)
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return try {
            val response = okHttpClient.newCall(request).executeInCoroutine()
            if (response.code == 429) {
                val retryAfter = response.header("Retry-After")?.toLongOrNull() ?: 10L
                Log.w(TAG, "Rate limited — waiting ${retryAfter}s")
                delay(retryAfter * 1000)
                return emptyList()
            }
            val body = response.body?.string() ?: return emptyList()
            val parsed = json.decodeFromString<OsSearchResponse>(body)
            parsed.data.flatMap { item ->
                item.attributes.files.map { file ->
                    SubtitleSearchResult(
                        fileId = file.file_id,
                        language = item.attributes.language,
                        fileName = file.file_name,
                        downloadCount = item.attributes.download_count,
                        release = item.attributes.release
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Search failed", e)
            emptyList()
        }
    }

    /**
     * Download subtitle content for a given file_id.
     * Returns raw subtitle text (SRT or VTT), or null on failure.
     */
    suspend fun download(fileId: Int): String? {
        val apiKey = BuildConfig.OPENSUBTITLES_API_KEY
        if (apiKey.isBlank()) return null
        // Step 1: get temp download link
        val downloadReqBody = json.encodeToString(OsDownloadRequest(file_id = fileId))
        val linkRequest = Request.Builder()
            .url("$BASE_URL/download")
            .header("Api-Key", apiKey)
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(downloadReqBody.toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            val linkResponse = okHttpClient.newCall(linkRequest).executeInCoroutine()
            if (!linkResponse.isSuccessful) return null
            val linkBody = linkResponse.body?.string() ?: return null
            val downloadResp = json.decodeFromString<OsDownloadResponse>(linkBody)
            if (downloadResp.link.isBlank()) return null
            // Step 2: download the actual file
            val fileRequest = Request.Builder().url(downloadResp.link).get().build()
            okHttpClient.newCall(fileRequest).executeInCoroutine().body?.string()
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for file_id=$fileId", e)
            null
        }
    }

    private fun String.encodeUrl() = java.net.URLEncoder.encode(this, "UTF-8")

    // OkHttp suspend extension — execute on IO dispatcher
    private suspend fun okhttp3.Call.executeInCoroutine(): okhttp3.Response =
        withContext(Dispatchers.IO) { execute() }
}
