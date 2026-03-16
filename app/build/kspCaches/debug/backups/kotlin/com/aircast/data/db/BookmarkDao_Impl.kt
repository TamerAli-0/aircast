package com.aircast.`data`.db

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aircast.domain.model.Bookmark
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
public class BookmarkDao_Impl(
  __db: RoomDatabase,
) : BookmarkDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfBookmark: EntityInsertAdapter<Bookmark>

  private val __deleteAdapterOfBookmark: EntityDeleteOrUpdateAdapter<Bookmark>
  init {
    this.__db = __db
    this.__insertAdapterOfBookmark = object : EntityInsertAdapter<Bookmark>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `bookmarks` (`url`,`title`,`faviconUrl`,`addedAt`) VALUES (?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: Bookmark) {
        statement.bindText(1, entity.url)
        statement.bindText(2, entity.title)
        val _tmpFaviconUrl: String? = entity.faviconUrl
        if (_tmpFaviconUrl == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpFaviconUrl)
        }
        statement.bindLong(4, entity.addedAt)
      }
    }
    this.__deleteAdapterOfBookmark = object : EntityDeleteOrUpdateAdapter<Bookmark>() {
      protected override fun createQuery(): String = "DELETE FROM `bookmarks` WHERE `url` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Bookmark) {
        statement.bindText(1, entity.url)
      }
    }
  }

  public override suspend fun insert(b: Bookmark): Unit = performSuspending(__db, false, true) {
      _connection ->
    __insertAdapterOfBookmark.insert(_connection, b)
  }

  public override suspend fun delete(b: Bookmark): Unit = performSuspending(__db, false, true) {
      _connection ->
    __deleteAdapterOfBookmark.handle(_connection, b)
  }

  public override fun getAll(): Flow<List<Bookmark>> {
    val _sql: String = "SELECT * FROM bookmarks ORDER BY addedAt DESC"
    return createFlow(__db, false, arrayOf("bookmarks")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfUrl: Int = getColumnIndexOrThrow(_stmt, "url")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfFaviconUrl: Int = getColumnIndexOrThrow(_stmt, "faviconUrl")
        val _columnIndexOfAddedAt: Int = getColumnIndexOrThrow(_stmt, "addedAt")
        val _result: MutableList<Bookmark> = mutableListOf()
        while (_stmt.step()) {
          val _item: Bookmark
          val _tmpUrl: String
          _tmpUrl = _stmt.getText(_columnIndexOfUrl)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpFaviconUrl: String?
          if (_stmt.isNull(_columnIndexOfFaviconUrl)) {
            _tmpFaviconUrl = null
          } else {
            _tmpFaviconUrl = _stmt.getText(_columnIndexOfFaviconUrl)
          }
          val _tmpAddedAt: Long
          _tmpAddedAt = _stmt.getLong(_columnIndexOfAddedAt)
          _item = Bookmark(_tmpUrl,_tmpTitle,_tmpFaviconUrl,_tmpAddedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
