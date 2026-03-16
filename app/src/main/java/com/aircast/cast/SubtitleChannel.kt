package com.aircast.cast

import android.util.Log
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.CastDevice
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SubtitleStyleMessage(
    val type: String,
    val fontSize: Int? = null,
    val color: String? = null,
    val bgColor: String? = null,
    val positionY: Float? = null
)

@Serializable
data class SubtitleTextMessage(
    val type: String,   // "SUBTITLE_TEXT" or "SUBTITLE_CLEAR"
    val text: String? = null
)

@Singleton
class SubtitleChannel @Inject constructor() : Cast.MessageReceivedCallback {

    companion object {
        const val NAMESPACE = "urn:x-cast:com.aircast.subtitles"
        private const val TAG = "SubtitleChannel"
    }

    override fun onMessageReceived(castDevice: CastDevice, namespace: String, message: String) {
        // Receiver acknowledgements (not used in current protocol) — log only
        Log.d(TAG, "Message from receiver: $message")
    }

    fun buildStyleJson(
        fontSize: Int? = null,
        color: String? = null,
        bgColor: String? = null,
        positionY: Float? = null
    ): String = Json.encodeToString(
        SubtitleStyleMessage(type = "STYLE", fontSize = fontSize, color = color, bgColor = bgColor, positionY = positionY)
    )

    fun buildTextJson(text: String): String =
        Json.encodeToString(SubtitleTextMessage(type = "SUBTITLE_TEXT", text = text))

    fun buildClearJson(): String =
        Json.encodeToString(SubtitleTextMessage(type = "SUBTITLE_CLEAR"))
}
