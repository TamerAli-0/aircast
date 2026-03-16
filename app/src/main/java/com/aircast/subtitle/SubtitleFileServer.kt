package com.aircast.subtitle

import android.content.Context
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubtitleFileServer @Inject constructor(
    @ApplicationContext private val context: Context
) : NanoHTTPD(0) {  // port 0 = OS assigns random available port

    private var subtitleContent: String = ""

    /**
     * Start (or replace content on) the subtitle server.
     * Returns the URL the Cast receiver should fetch.
     * Must be called from a coroutine (IO dispatcher) — NanoHTTPD.start() blocks.
     */
    suspend fun serve(vttContent: String): String = withContext(Dispatchers.IO) {
        subtitleContent = vttContent
        if (!isAlive) {
            start(SOCKET_READ_TIMEOUT, false)
        }
        val ip = getWifiIp()
        "http://$ip:$listeningPort/subtitle.vtt"
    }

    override fun serve(session: IHTTPSession?): Response {
        val response = newFixedLengthResponse(subtitleContent)
        response.mimeType = "text/vtt"
        response.addHeader("Access-Control-Allow-Origin", "*")  // MANDATORY for Cast receiver
        response.addHeader("Cache-Control", "no-cache")
        return response
    }

    fun stopServer() {
        if (isAlive) stop()
    }

    private fun getWifiIp(): String {
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ipInt = wifiManager.connectionInfo.ipAddress
        return String.format(
            "%d.%d.%d.%d",
            ipInt and 0xff,
            ipInt shr 8 and 0xff,
            ipInt shr 16 and 0xff,
            ipInt shr 24 and 0xff
        )
    }
}
