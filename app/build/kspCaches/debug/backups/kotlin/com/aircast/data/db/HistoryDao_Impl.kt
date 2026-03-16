package com.aircast.`data`.db

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aircast.domain.model.HistoryEntry
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class HistoryDao_Impl(
  __db: RoomDatabase,
) : HistoryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfHistoryEntry: EntityInsertAdapter<HistoryEntry>

  private val __deleteAdapterOfHistoryEntry: EntityDeleteOrUpdateAdapter<HistoryEntry>
  init {
    this.__db = __db
    this.__insertAdapterOfHistoryEntry = object : EntityInsertAdapter<HistoryEntry>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `history` (`id`,`pageUrl`,`videoUrl`,`title`,`thumbnailUrl`,`progressMs`,`lastWatchedAt`) VALUES (?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: HistoryEntry) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.pageUrl)
        statement.bindText(3, entity.videoUrl)
        statement.bindText(4, entity.title)
        val _tmpThumbnailUrl: String? = entity.thumbnailUrl
        if (_tmpThumbnailUrl == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpThumbnailUrl)
        }
        statement.bindLong(6, entity.progressMs)
        statement.bindLong(7, entity.lastWatchedAt)
      }
    }
    this.__deleteAdapterOfHistoryEntry = object : EntityDeleteOrUpdateAdapter<HistoryEntry>() {
      protected override fun createQuery(): String = "DELETE FROM `history` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: HistoryEntry) {
        statement.bindText(1, entity.id)
      }
    }
  }

  public override suspend fun insert(entry: HistoryEntry): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfHistoryEntry.insert(_connection, entry)
  }

  public override suspend fun delete(entry: HistoryEntry): Unit = performSuspending(__db, false,
      true) { _connection ->
    __deleteAdapterOfHistoryEntry.handle(_connection, entry)
  }

  public override fun getAll(): Flow<List<HistoryEntry>> {
    val _sql: String = "SELECT * FROM history ORDER BY lastWatchedAt DESC"
    return createFlow(__db, false, arrayOf("history")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfPageUrl: Int = getColumnIndexOrThrow(_stmt, "pageUrl")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfProgressMs: Int = getColumnIndexOrThrow(_stmt, "progressMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: MutableList<HistoryEntry> = mutableListOf()
        while (_stmt.step()) {
          val _item: HistoryEntry
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpPageUrl: String
          _tmpPageUrl = _stmt.getText(_columnIndexOfPageUrl)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpThumbnailUrl: String?
          if (_stmt.isNull(_columnIndexOfThumbnailUrl)) {
            _tmpThumbnailUrl = null
          } else {
            _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          }
          val _tmpProgressMs: Long
          _tmpProgressMs = _stmt.getLong(_columnIndexOfProgressMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _item =
              HistoryEntry(_tmpId,_tmpPageUrl,_tmpVideoUrl,_tmpTitle,_tmpThumbnailUrl,_tmpProgressMs,_tmpLastWatchedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findByVideoUrl(url: String): HistoryEntry? {
    val _sql: String = "SELECT * FROM history WHERE videoUrl = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, url)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfPageUrl: Int = getColumnIndexOrThrow(_stmt, "pageUrl")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfProgressMs: Int = getColumnIndexOrThrow(_stmt, "progressMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: HistoryEntry?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpPageUrl: String
          _tmpPageUrl = _stmt.getText(_columnIndexOfPageUrl)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpThumbnailUrl: String?
          if (_stmt.isNull(_columnIndexOfThumbnailUrl)) {
            _tmpThumbnailUrl = null
          } else {
            _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          }
          val _tmpProgressMs: Long
          _tmpProgressMs = _stmt.getLong(_columnIndexOfProgressMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _result =
              HistoryEntry(_tmpId,_tmpPageUrl,_tmpVideoUrl,_tmpTitle,_tmpThumbnailUrl,_tmpProgressMs,_tmpLastWatchedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findByPageUrl(url: String): HistoryEntry? {
    val _sql: String = "SELECT * FROM history WHERE pageUrl = ? AND videoUrl = '' LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, url)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfPageUrl: Int = getColumnIndexOrThrow(_stmt, "pageUrl")
        val _columnIndexOfVideoUrl: Int = getColumnIndexOrThrow(_stmt, "videoUrl")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfThumbnailUrl: Int = getColumnIndexOrThrow(_stmt, "thumbnailUrl")
        val _columnIndexOfProgressMs: Int = getColumnIndexOrThrow(_stmt, "progressMs")
        val _columnIndexOfLastWatchedAt: Int = getColumnIndexOrThrow(_stmt, "lastWatchedAt")
        val _result: HistoryEntry?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpPageUrl: String
          _tmpPageUrl = _stmt.getText(_columnIndexOfPageUrl)
          val _tmpVideoUrl: String
          _tmpVideoUrl = _stmt.getText(_columnIndexOfVideoUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpThumbnailUrl: String?
          if (_stmt.isNull(_columnIndexOfThumbnailUrl)) {
            _tmpThumbnailUrl = null
          } else {
            _tmpThumbnailUrl = _stmt.getText(_columnIndexOfThumbnailUrl)
          }
          val _tmpProgressMs: Long
          _tmpProgressMs = _stmt.getLong(_columnIndexOfProgressMs)
          val _tmpLastWatchedAt: Long
          _tmpLastWatchedAt = _stmt.getLong(_columnIndexOfLastWatchedAt)
          _result =
              HistoryEntry(_tmpId,_tmpPageUrl,_tmpVideoUrl,_tmpTitle,_tmpThumbnailUrl,_tmpProgressMs,_tmpLastWatchedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAll() {
    val _sql: String = "DELETE FROM history"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateProgress(
    url: String,
    progressMs: Long,
    ts: Long,
  ) {
    val _sql: String = "UPDATE history SET progressMs = ?, lastWatchedAt = ? WHERE videoUrl = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, progressMs)
        _argIndex = 2
        _stmt.bindLong(_argIndex, ts)
        _argIndex = 3
        _stmt.bindText(_argIndex, url)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updatePageVisit(
    url: String,
    title: String,
    ts: Long,
  ) {
    val _sql: String =
        "UPDATE history SET title = ?, lastWatchedAt = ? WHERE pageUrl = ? AND videoUrl = ''"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, title)
        _argIndex = 2
        _stmt.bindLong(_argIndex, ts)
        _argIndex = 3
        _stmt.bindText(_argIndex, url)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
