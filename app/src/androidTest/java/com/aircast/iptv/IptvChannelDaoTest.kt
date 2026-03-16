package com.aircast.iptv

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aircast.data.db.AirCastDatabase
import com.aircast.data.db.IptvChannelDao
import com.aircast.domain.model.IptvChannelEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IptvChannelDaoTest {

    private lateinit var db: AirCastDatabase
    private lateinit var dao: IptvChannelDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AirCastDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.iptvChannelDao()
    }

    @After
    fun teardown() { db.close() }

    private fun channel(name: String, group: String?, playlistId: Long) = IptvChannelEntity(
        channelId = name.hashCode().toString(),
        name = name,
        logoUrl = null,
        streamUrl = "http://stream.example.com/${name.lowercase()}.m3u8",
        groupTitle = group,
        epgId = null,
        playlistId = playlistId
    )

    @Test
    fun searchReturnsMatchingChannels() = runTest {
        dao.insertAll(listOf(
            channel("Channel One", "News", playlistId = 1L),
            channel("Channel Two", "Sports", playlistId = 1L)
        ))
        val results = dao.search(1L, "One").first()
        assertEquals(1, results.size)
        assertEquals("Channel One", results[0].name)
    }

    @Test
    fun getByPlaylistFiltersCorrectly() = runTest {
        dao.insertAll(listOf(
            channel("Playlist1 Channel A", "News", playlistId = 1L),
            channel("Playlist1 Channel B", "Sports", playlistId = 1L),
            channel("Playlist2 Channel X", "Movies", playlistId = 2L)
        ))
        val results = dao.getByPlaylist(1L).first()
        assertEquals(2, results.size)
        assertTrue(results.all { it.playlistId == 1L })
    }

    @Test
    fun getGroupsReturnsDistinct() = runTest {
        dao.insertAll(listOf(
            channel("Ch1", "News", playlistId = 1L),
            channel("Ch2", "Sports", playlistId = 1L),
            channel("Ch3", "Sports", playlistId = 1L)
        ))
        val groups = dao.getGroups(1L).first()
        assertEquals(2, groups.size)
        assertTrue(groups.contains("News"))
        assertTrue(groups.contains("Sports"))
    }
}
