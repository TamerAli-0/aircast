package com.aircast.iptv

import com.aircast.domain.model.IptvChannelEntity
import java.io.BufferedReader

object M3UParser {

    private val ATTR_RE = Regex("""([\w-]+)="([^"]*)"""")
    private val URL_TVG_RE = Regex("""url-tvg="([^"]+)"""")

    fun parseM3U(reader: BufferedReader): Sequence<IptvChannelEntity> = sequence {
        var currentExtinf: String? = null
        val playlistId = 0L  // caller sets this after insert via .copy(playlistId = id)
        for (line in reader.lineSequence()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#EXTINF:") -> currentExtinf = trimmed
                trimmed.isNotBlank() && !trimmed.startsWith("#") && currentExtinf != null -> {
                    yield(parseChannel(currentExtinf!!, streamUrl = trimmed, playlistId = playlistId))
                    currentExtinf = null
                }
            }
        }
    }

    fun extractEpgUrl(extm3uLine: String): String? =
        URL_TVG_RE.find(extm3uLine)?.groupValues?.get(1)

    private fun parseChannel(extinf: String, streamUrl: String, playlistId: Long): IptvChannelEntity {
        val attrs = ATTR_RE.findAll(extinf).associate { it.groupValues[1] to it.groupValues[2] }
        val name = extinf.substringAfterLast(",").trim()
        return IptvChannelEntity(
            channelId = attrs["tvg-id"]?.takeIf { it.isNotBlank() } ?: streamUrl.hashCode().toString(),
            name = attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: name,
            logoUrl = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
            streamUrl = streamUrl,
            groupTitle = attrs["group-title"]?.takeIf { it.isNotBlank() },
            epgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
            playlistId = playlistId
        )
    }
}
