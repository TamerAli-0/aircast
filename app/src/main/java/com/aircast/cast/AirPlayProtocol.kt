package com.aircast.cast

import android.util.Log
import com.aircast.domain.model.CastDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AirPlay v1 protocol implementation for casting video URLs to Apple TV
 * and AirPlay-enabled devices.
 *
 * Protocol reference: https://nto.github.io/AirPlay.html
 *
 * AirPlay v1 video is pure HTTP — the sender tells the receiver to fetch a URL.
 * No encryption, no pairing for video playback (AirPlay 2 mirroring is different).
 *
 * Supported devices: Apple TV (all generations), AirPlay-enabled smart TVs (Samsung,
 * LG, Sony 2019+), HomePod (audio only), AirPort Express.
 */
@Singleton
class AirPlayProtocol @Inject constructor(
    private val httpClient: OkHttpClient
) : ICastProtocol {

    companion object {
        private const val TAG = "AirPlayProtocol"
    }

    override val isAvailable: Boolean = true // No special hardware needed

    private val _isSessionActive = MutableStateFlow(false)
    override val isSessionActive: StateFlow<Boolean> = _isSessionActive

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var progressJob: Job? = null
    private var activeDeviceUrl: String? = null

    // Cached playback state from polling
    private var cachedPositionMs: Long = 0L
    private var cachedDurationMs: Long = 0L
    private var cachedVolume: Float = 0.5f

    // Shorter timeouts for local network calls
    private val airplayClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private fun deviceUrl(device: CastDevice): String =
        "http://${device.ipAddress}:${device.port}"

    override suspend fun play(device: CastDevice, url: String, title: String) {
        val baseUrl = deviceUrl(device)
        activeDeviceUrl = baseUrl

        // AirPlay v1 video: POST /play with Content-Type: text/parameters
        // Body format is key-value pairs separated by newlines
        val body = buildString {
            append("Content-Location: $url\n")
            append("Start-Position: 0\n")
        }

        val request = Request.Builder()
            .url("$baseUrl/play")
            .post(body.toRequestBody("text/parameters".toMediaType()))
            .header("User-Agent", "AirCast/1.0")
            .build()

        try {
            val response = airplayClient.newCall(request).execute()
            val success = response.isSuccessful || response.code == 101
            response.close()

            _isSessionActive.value = success
            if (success) {
                Log.d(TAG, "AirPlay: playing $url on ${device.name}")
                startProgressPolling(baseUrl)
            } else {
                Log.e(TAG, "AirPlay play failed: ${response.code}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "AirPlay play exception", e)
            _isSessionActive.value = false
        }
    }

    override fun pause() {
        val base = activeDeviceUrl ?: return
        scope.launch {
            sendCommand("$base/rate?value=0.000000")
        }
    }

    override fun resume() {
        val base = activeDeviceUrl ?: return
        scope.launch {
            sendCommand("$base/rate?value=1.000000")
        }
    }

    override fun seekTo(positionMs: Long) {
        val base = activeDeviceUrl ?: return
        val seconds = positionMs / 1000.0
        scope.launch {
            sendCommand("$base/scrub?position=$seconds")
        }
    }

    override fun stop() {
        val base = activeDeviceUrl ?: return
        scope.launch {
            sendCommand("$base/stop")
            _isSessionActive.value = false
            progressJob?.cancel()
            progressJob = null
            activeDeviceUrl = null
        }
    }

    override fun setVolume(level: Float) {
        // AirPlay v1 doesn't have a direct volume API — volume is controlled
        // by the receiving device (Apple TV remote / TV remote).
        // Cache the value for UI consistency.
        cachedVolume = level.coerceIn(0f, 1f)
    }

    override fun getVolume(): Float? =
        if (_isSessionActive.value) cachedVolume else null

    /** Position in ms — updated by progress polling */
    fun getPositionMs(): Long = cachedPositionMs

    /** Duration in ms — updated by progress polling */
    fun getDurationMs(): Long = cachedDurationMs

    private fun startProgressPolling(baseUrl: String) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && _isSessionActive.value) {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/scrub")
                        .get()
                        .header("User-Agent", "AirCast/1.0")
                        .build()
                    val response = airplayClient.newCall(request).execute()
                    val body = response.body?.string() ?: ""
                    response.close()

                    // Response format:
                    // duration: 123.456
                    // position: 45.678
                    val duration = parseValue(body, "duration")
                    val position = parseValue(body, "position")
                    if (duration != null) cachedDurationMs = (duration * 1000).toLong()
                    if (position != null) cachedPositionMs = (position * 1000).toLong()

                    // Check if playback ended
                    if (duration != null && position != null && position >= duration - 0.5) {
                        // Near end — check playback info for stopped state
                        val infoReq = Request.Builder()
                            .url("$baseUrl/playback-info")
                            .get()
                            .header("User-Agent", "AirCast/1.0")
                            .build()
                        val infoResp = airplayClient.newCall(infoReq).execute()
                        val infoBody = infoResp.body?.string() ?: ""
                        infoResp.close()
                        if (infoBody.contains("<key>rate</key>") &&
                            infoBody.contains("<real>0")) {
                            _isSessionActive.value = false
                            break
                        }
                    }
                } catch (e: Exception) {
                    // Device unreachable — session lost
                    Log.e(TAG, "AirPlay progress poll failed", e)
                    _isSessionActive.value = false
                    break
                }
                delay(1_000)
            }
        }
    }

    private fun parseValue(body: String, key: String): Double? {
        val regex = Regex("$key:\\s*([\\d.]+)")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private suspend fun sendCommand(url: String): Boolean {
        return try {
            val request = Request.Builder()
                .url(url)
                .post("".toRequestBody(null))
                .header("User-Agent", "AirCast/1.0")
                .build()
            val response = airplayClient.newCall(request).execute()
            val ok = response.isSuccessful
            response.close()
            ok
        } catch (e: Exception) {
            Log.e(TAG, "AirPlay command failed: $url", e)
            false
        }
    }
}
