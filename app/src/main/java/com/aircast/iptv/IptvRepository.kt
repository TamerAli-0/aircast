package com.aircast.iptv

import com.aircast.data.db.EpgProgramDao
import com.aircast.data.db.IptvChannelDao
import com.aircast.data.db.IptvPlaylistDao
import com.aircast.domain.model.IptvChannelEntity
import com.aircast.domain.model.IptvPlaylistEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IptvRepository @Inject constructor(
    private val fetcher: M3UFetcher,
    private val okHttpClient: OkHttpClient,
    private val playlistDao: IptvPlaylistDao,
    private val channelDao: IptvChannelDao,
    private val epgDao: EpgProgramDao
) {
    fun getPlaylists(): Flow<List<IptvPlaylistEntity>> = playlistDao.getAll()
    fun getChannels(playlistId: Long): Flow<List<IptvChannelEntity>> = channelDao.getByPlaylist(playlistId)
    fun searchChannels(playlistId: Long, query: String): Flow<List<IptvChannelEntity>> = channelDao.search(playlistId, query)
    fun getGroups(playlistId: Long): Flow<List<String>> = channelDao.getGroups(playlistId)

    /**
     * Load a playlist from a remote URL. Uses a single OkHttp response body read:
     * - Scans each line for #EXTM3U to extract url-tvg (epgUrl)
     * - Continues parsing EXTINF + stream URL pairs via M3UParser.parseM3U
     * Channels inserted in batches of 500. EPG load is triggered separately via [loadEpg].
     * Returns the new playlist's Room row id.
     */
    suspend fun loadPlaylist(name: String, sourceUrl: String): Long = withContext(Dispatchers.IO) {
        val playlistId = playlistDao.insert(IptvPlaylistEntity(name = name, sourceUrl = sourceUrl))

        val response = okHttpClient.newCall(Request.Builder().url(sourceUrl).build()).execute()
        if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")

        var epgUrl: String? = null
        val batch = mutableListOf<IptvChannelEntity>()
        var currentExtinf: String? = null

        response.body!!.byteStream().bufferedReader().use { reader ->
            for (line in reader.lineSequence()) {
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("#EXTM3U") -> {
                        if (epgUrl == null) epgUrl = M3UParser.extractEpgUrl(trimmed)
                    }
                    trimmed.startsWith("#EXTINF:") -> {
                        currentExtinf = trimmed
                    }
                    trimmed.isNotBlank() && !trimmed.startsWith("#") && currentExtinf != null -> {
                        // Build channel inline (same logic as M3UParser.parseChannel but with real playlistId)
                        val attrRe = Regex("""([\w-]+)="([^"]*)"""")
                        val attrs = attrRe.findAll(currentExtinf!!).associate { it.groupValues[1] to it.groupValues[2] }
                        val channelName = currentExtinf!!.substringAfterLast(",").trim()
                        batch += IptvChannelEntity(
                            channelId = attrs["tvg-id"]?.takeIf { it.isNotBlank() } ?: trimmed.hashCode().toString(),
                            name = attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: channelName,
                            logoUrl = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                            streamUrl = trimmed,
                            groupTitle = attrs["group-title"]?.takeIf { it.isNotBlank() },
                            epgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
                            playlistId = playlistId
                        )
                        currentExtinf = null
                        if (batch.size >= 500) {
                            channelDao.insertAll(batch.toList())
                            batch.clear()
                        }
                    }
                }
            }
        }
        if (batch.isNotEmpty()) channelDao.insertAll(batch)

        val count = channelDao.getByPlaylist(playlistId).first().size
        playlistDao.updateStats(playlistId, count, System.currentTimeMillis())

        playlistId
    }

    /**
     * Load a playlist from a local file URI (SAF). Same single-pass approach.
     * Returns the new playlist's Room row id.
     */
    suspend fun loadPlaylistFromUri(name: String, uri: android.net.Uri): Long = withContext(Dispatchers.IO) {
        val playlistId = playlistDao.insert(IptvPlaylistEntity(name = name, sourceUrl = uri.toString()))

        val batch = mutableListOf<IptvChannelEntity>()
        var currentExtinf: String? = null
        val attrRe = Regex("""([\w-]+)="([^"]*)"""")

        fetcher.openFromUri(uri).use { reader ->
            for (line in reader.lineSequence()) {
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("#EXTINF:") -> currentExtinf = trimmed
                    trimmed.isNotBlank() && !trimmed.startsWith("#") && currentExtinf != null -> {
                        val attrs = attrRe.findAll(currentExtinf!!).associate { it.groupValues[1] to it.groupValues[2] }
                        val channelName = currentExtinf!!.substringAfterLast(",").trim()
                        batch += IptvChannelEntity(
                            channelId = attrs["tvg-id"]?.takeIf { it.isNotBlank() } ?: trimmed.hashCode().toString(),
                            name = attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: channelName,
                            logoUrl = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                            streamUrl = trimmed,
                            groupTitle = attrs["group-title"]?.takeIf { it.isNotBlank() },
                            epgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
                            playlistId = playlistId
                        )
                        currentExtinf = null
                        if (batch.size >= 500) {
                            channelDao.insertAll(batch.toList())
                            batch.clear()
                        }
                    }
                }
            }
        }
        if (batch.isNotEmpty()) channelDao.insertAll(batch)

        val count = channelDao.getByPlaylist(playlistId).first().size
        playlistDao.updateStats(playlistId, count, System.currentTimeMillis())
        playlistId
    }

    /**
     * Load and persist EPG data from a remote XMLTV URL.
     * Should be called after [loadPlaylist] returns. Inserts in batches of 500.
     */
    suspend fun loadEpg(playlistId: Long, epgUrl: String) = withContext(Dispatchers.IO) {
        val response = okHttpClient.newCall(Request.Builder().url(epgUrl).build()).execute()
        if (!response.isSuccessful) return@withContext
        val programs = XmltvParser.parseXmltv(response.body!!.byteStream())
        programs.chunked(500).forEach { batch -> epgDao.insertAll(batch) }
    }

    suspend fun refreshPlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getAll().first().find { it.id == playlistId } ?: return@withContext
        epgDao.deleteByPlaylist(playlistId)
        channelDao.deleteByPlaylist(playlistId)
        loadPlaylist(playlist.name, playlist.sourceUrl)
    }

    suspend fun deletePlaylist(id: Long) = withContext(Dispatchers.IO) {
        epgDao.deleteByPlaylist(id)
        channelDao.deleteByPlaylist(id)
        playlistDao.delete(id)
    }
}
