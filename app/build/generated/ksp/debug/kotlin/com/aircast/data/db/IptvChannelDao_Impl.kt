package com.aircast.`data`.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aircast.domain.model.IptvChannelEntity
import javax.`annotation`.processing.Generated
import kotlin.Boolean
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
public class IptvChannelDao_Impl(
  __db: RoomDatabase,
) : IptvChannelDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfIptvChannelEntity: EntityInsertAdapter<IptvChannelEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfIptvChannelEntity = object : EntityInsertAdapter<IptvChannelEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `iptv_channels` (`id`,`channel_id`,`name`,`logo_url`,`stream_url`,`group_title`,`epg_id`,`playlist_id`,`is_favorite`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: IptvChannelEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.channelId)
        statement.bindText(3, entity.name)
        val _tmpLogoUrl: String? = entity.logoUrl
        if (_tmpLogoUrl == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpLogoUrl)
        }
        statement.bindText(5, entity.streamUrl)
        val _tmpGroupTitle: String? = entity.groupTitle
        if (_tmpGroupTitle == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpGroupTitle)
        }
        val _tmpEpgId: String? = entity.epgId
        if (_tmpEpgId == null) {
          statement.bindNull(7)
        } else {
          statement.bindText(7, _tmpEpgId)
        }
        statement.bindLong(8, entity.playlistId)
        val _tmp: Int = if (entity.isFavorite) 1 else 0
        statement.bindLong(9, _tmp.toLong())
      }
    }
  }

  public override suspend fun insertAll(channels: List<IptvChannelEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfIptvChannelEntity.insert(_connection, channels)
  }

  public override fun getByPlaylist(pid: Long): Flow<List<IptvChannelEntity>> {
    val _sql: String = "SELECT * FROM iptv_channels WHERE playlist_id = ? ORDER BY name"
    return createFlow(__db, false, arrayOf("iptv_channels")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, pid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channel_id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfLogoUrl: Int = getColumnIndexOrThrow(_stmt, "logo_url")
        val _columnIndexOfStreamUrl: Int = getColumnIndexOrThrow(_stmt, "stream_url")
        val _columnIndexOfGroupTitle: Int = getColumnIndexOrThrow(_stmt, "group_title")
        val _columnIndexOfEpgId: Int = getColumnIndexOrThrow(_stmt, "epg_id")
        val _columnIndexOfPlaylistId: Int = getColumnIndexOrThrow(_stmt, "playlist_id")
        val _columnIndexOfIsFavorite: Int = getColumnIndexOrThrow(_stmt, "is_favorite")
        val _result: MutableList<IptvChannelEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: IptvChannelEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpLogoUrl: String?
          if (_stmt.isNull(_columnIndexOfLogoUrl)) {
            _tmpLogoUrl = null
          } else {
            _tmpLogoUrl = _stmt.getText(_columnIndexOfLogoUrl)
          }
          val _tmpStreamUrl: String
          _tmpStreamUrl = _stmt.getText(_columnIndexOfStreamUrl)
          val _tmpGroupTitle: String?
          if (_stmt.isNull(_columnIndexOfGroupTitle)) {
            _tmpGroupTitle = null
          } else {
            _tmpGroupTitle = _stmt.getText(_columnIndexOfGroupTitle)
          }
          val _tmpEpgId: String?
          if (_stmt.isNull(_columnIndexOfEpgId)) {
            _tmpEpgId = null
          } else {
            _tmpEpgId = _stmt.getText(_columnIndexOfEpgId)
          }
          val _tmpPlaylistId: Long
          _tmpPlaylistId = _stmt.getLong(_columnIndexOfPlaylistId)
          val _tmpIsFavorite: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsFavorite).toInt()
          _tmpIsFavorite = _tmp != 0
          _item =
              IptvChannelEntity(_tmpId,_tmpChannelId,_tmpName,_tmpLogoUrl,_tmpStreamUrl,_tmpGroupTitle,_tmpEpgId,_tmpPlaylistId,_tmpIsFavorite)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun search(pid: Long, q: String): Flow<List<IptvChannelEntity>> {
    val _sql: String =
        "SELECT * FROM iptv_channels WHERE playlist_id = ? AND name LIKE '%' || ? || '%' ORDER BY name"
    return createFlow(__db, false, arrayOf("iptv_channels")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, pid)
        _argIndex = 2
        _stmt.bindText(_argIndex, q)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channel_id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfLogoUrl: Int = getColumnIndexOrThrow(_stmt, "logo_url")
        val _columnIndexOfStreamUrl: Int = getColumnIndexOrThrow(_stmt, "stream_url")
        val _columnIndexOfGroupTitle: Int = getColumnIndexOrThrow(_stmt, "group_title")
        val _columnIndexOfEpgId: Int = getColumnIndexOrThrow(_stmt, "epg_id")
        val _columnIndexOfPlaylistId: Int = getColumnIndexOrThrow(_stmt, "playlist_id")
        val _columnIndexOfIsFavorite: Int = getColumnIndexOrThrow(_stmt, "is_favorite")
        val _result: MutableList<IptvChannelEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: IptvChannelEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpLogoUrl: String?
          if (_stmt.isNull(_columnIndexOfLogoUrl)) {
            _tmpLogoUrl = null
          } else {
            _tmpLogoUrl = _stmt.getText(_columnIndexOfLogoUrl)
          }
          val _tmpStreamUrl: String
          _tmpStreamUrl = _stmt.getText(_columnIndexOfStreamUrl)
          val _tmpGroupTitle: String?
          if (_stmt.isNull(_columnIndexOfGroupTitle)) {
            _tmpGroupTitle = null
          } else {
            _tmpGroupTitle = _stmt.getText(_columnIndexOfGroupTitle)
          }
          val _tmpEpgId: String?
          if (_stmt.isNull(_columnIndexOfEpgId)) {
            _tmpEpgId = null
          } else {
            _tmpEpgId = _stmt.getText(_columnIndexOfEpgId)
          }
          val _tmpPlaylistId: Long
          _tmpPlaylistId = _stmt.getLong(_columnIndexOfPlaylistId)
          val _tmpIsFavorite: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsFavorite).toInt()
          _tmpIsFavorite = _tmp != 0
          _item =
              IptvChannelEntity(_tmpId,_tmpChannelId,_tmpName,_tmpLogoUrl,_tmpStreamUrl,_tmpGroupTitle,_tmpEpgId,_tmpPlaylistId,_tmpIsFavorite)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getGroups(pid: Long): Flow<List<String>> {
    val _sql: String =
        "SELECT DISTINCT group_title FROM iptv_channels WHERE playlist_id = ? AND group_title IS NOT NULL ORDER BY group_title"
    return createFlow(__db, false, arrayOf("iptv_channels")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, pid)
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getByGroup(pid: Long, group: String): Flow<List<IptvChannelEntity>> {
    val _sql: String =
        "SELECT * FROM iptv_channels WHERE playlist_id = ? AND group_title = ? ORDER BY name"
    return createFlow(__db, false, arrayOf("iptv_channels")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, pid)
        _argIndex = 2
        _stmt.bindText(_argIndex, group)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channel_id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfLogoUrl: Int = getColumnIndexOrThrow(_stmt, "logo_url")
        val _columnIndexOfStreamUrl: Int = getColumnIndexOrThrow(_stmt, "stream_url")
        val _columnIndexOfGroupTitle: Int = getColumnIndexOrThrow(_stmt, "group_title")
        val _columnIndexOfEpgId: Int = getColumnIndexOrThrow(_stmt, "epg_id")
        val _columnIndexOfPlaylistId: Int = getColumnIndexOrThrow(_stmt, "playlist_id")
        val _columnIndexOfIsFavorite: Int = getColumnIndexOrThrow(_stmt, "is_favorite")
        val _result: MutableList<IptvChannelEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: IptvChannelEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpLogoUrl: String?
          if (_stmt.isNull(_columnIndexOfLogoUrl)) {
            _tmpLogoUrl = null
          } else {
            _tmpLogoUrl = _stmt.getText(_columnIndexOfLogoUrl)
          }
          val _tmpStreamUrl: String
          _tmpStreamUrl = _stmt.getText(_columnIndexOfStreamUrl)
          val _tmpGroupTitle: String?
          if (_stmt.isNull(_columnIndexOfGroupTitle)) {
            _tmpGroupTitle = null
          } else {
            _tmpGroupTitle = _stmt.getText(_columnIndexOfGroupTitle)
          }
          val _tmpEpgId: String?
          if (_stmt.isNull(_columnIndexOfEpgId)) {
            _tmpEpgId = null
          } else {
            _tmpEpgId = _stmt.getText(_columnIndexOfEpgId)
          }
          val _tmpPlaylistId: Long
          _tmpPlaylistId = _stmt.getLong(_columnIndexOfPlaylistId)
          val _tmpIsFavorite: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsFavorite).toInt()
          _tmpIsFavorite = _tmp != 0
          _item =
              IptvChannelEntity(_tmpId,_tmpChannelId,_tmpName,_tmpLogoUrl,_tmpStreamUrl,_tmpGroupTitle,_tmpEpgId,_tmpPlaylistId,_tmpIsFavorite)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteByPlaylist(pid: Long) {
    val _sql: String = "DELETE FROM iptv_channels WHERE playlist_id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, pid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun setFavorite(id: Long, fav: Boolean) {
    val _sql: String = "UPDATE iptv_channels SET is_favorite = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (fav) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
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
