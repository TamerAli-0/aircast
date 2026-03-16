package com.aircast.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aircast.domain.model.HistoryEntry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// QUEUE-03 + QUEUE-04: HistoryDao instrumented test (requires Android runtime for Room in-memory DB)
@RunWith(AndroidJUnit4::class)
class HistoryDaoTest {

    private lateinit var db: AirCastDatabase
    private lateinit var dao: HistoryDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AirCastDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.historyDao()
    }

    @After
    fun teardown() { db.close() }

    private fun entry(url: String, progress: Long = 0L) = HistoryEntry(
        pageUrl = "https://example.com",
        videoUrl = url,
        title = "Test Video",
        thumbnailUrl = null,
        progressMs = progress
    )

    // QUEUE-03: History upsert — same videoUrl updates progressMs
    @Test
    fun updateProgress_updates_existing_entry() = runTest {
        dao.insert(entry("https://video.com/1.mp4", progress = 0L))
        dao.updateProgress("https://video.com/1.mp4", progressMs = 120_000L)
        val found = dao.findByVideoUrl("https://video.com/1.mp4")
        assertNotNull(found)
        assertEquals(120_000L, found!!.progressMs)
    }

    // QUEUE-04: History resume — findByVideoUrl returns correct entry
    @Test
    fun findByVideoUrl_returns_correct_entry() = runTest {
        dao.insert(entry("https://video.com/a.mp4"))
        dao.insert(entry("https://video.com/b.mp4"))
        val found = dao.findByVideoUrl("https://video.com/a.mp4")
        assertNotNull(found)
        assertEquals("https://video.com/a.mp4", found!!.videoUrl)
    }

    @Test
    fun findByVideoUrl_returns_null_for_unknown_url() = runTest {
        assertNull(dao.findByVideoUrl("https://does-not-exist.com/video.mp4"))
    }
}
