package com.aircast.`data`.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aircast.domain.model.IptvPlaylistEntity
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class IptvPlaylistDao_Impl(
  __db: RoomDatabase,
) : IptvPlaylistDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfIptvPlaylistEntity: EntityInsertAdapter<IptvPlaylistEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfIptvPlaylistEntity = object : EntityInsertAdapter<IptvPlaylistEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `iptv_playlists` (`id`,`name`,`source_url`,`channel_count`,`last_refreshed`) VALUES (nullif(?, 0),?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: IptvPlaylistEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.name)
        statement.bindText(3, entity.sourceUrl)
        statement.bindLong(4, entity.channelCount.toLong())
        val _tmpLastRefreshed: Long? = entity.lastRefreshed
        if (_tmpLastRefreshed == null) {
          statement.bindNull(5)
        } else {
          statement.bindLong(5, _tmpLastRefreshed)
        }
      }
    }
  }

  public override suspend fun insert(playlist: IptvPlaylistEntity): Long = performSuspending(__db,
      false, true) { _connection ->
    val _result: Long = __insertAdapterOfIptvPlaylistEntity.insertAndReturnId(_connection, playlist)
    _result
  }

  public override fun getAll(): Flow<List<IptvPlaylistEntity>> {
    val _sql: String = "SELECT * FROM iptv_playlists ORDER BY name"
    return createFlow(__db, false, arrayOf("iptv_playlists")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfSourceUrl: Int = getColumnIndexOrThrow(_stmt, "source_url")
        val _columnIndexOfChannelCount: Int = getColumnIndexOrThrow(_stmt, "channel_count")
        val _columnIndexOfLastRefreshed: Int = getColumnIndexOrThrow(_stmt, "last_refreshed")
        val _result: MutableList<IptvPlaylistEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: IptvPlaylistEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpSourceUrl: String
          _tmpSourceUrl = _stmt.getText(_columnIndexOfSourceUrl)
          val _tmpChannelCount: Int
          _tmpChannelCount = _stmt.getLong(_columnIndexOfChannelCount).toInt()
          val _tmpLastRefreshed: Long?
          if (_stmt.isNull(_columnIndexOfLastRefreshed)) {
            _tmpLastRefreshed = null
          } else {
            _tmpLastRefreshed = _stmt.getLong(_columnIndexOfLastRefreshed)
          }
          _item =
              IptvPlaylistEntity(_tmpId,_tmpName,_tmpSourceUrl,_tmpChannelCount,_tmpLastRefreshed)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun delete(id: Long) {
    val _sql: String = "DELETE FROM iptv_playlists WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateStats(
    id: Long,
    count: Int,
    ts: Long,
  ) {
    val _sql: String =
        "UPDATE iptv_playlists SET channel_count = ?, last_refreshed = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, count.toLong())
        _argIndex = 2
        _stmt.bindLong(_argIndex, ts)
        _argIndex = 3
        _stmt.bindLong(_argIndex, id)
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
