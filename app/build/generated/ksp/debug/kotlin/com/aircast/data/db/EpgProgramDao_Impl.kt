package com.aircast.`data`.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aircast.domain.model.EpgProgramEntity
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
public class EpgProgramDao_Impl(
  __db: RoomDatabase,
) : EpgProgramDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfEpgProgramEntity: EntityInsertAdapter<EpgProgramEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfEpgProgramEntity = object : EntityInsertAdapter<EpgProgramEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `epg_programs` (`id`,`channel_id`,`title`,`start_time`,`end_time`,`description`) VALUES (nullif(?, 0),?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: EpgProgramEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.channelId)
        statement.bindText(3, entity.title)
        statement.bindLong(4, entity.startTime)
        statement.bindLong(5, entity.endTime)
        val _tmpDescription: String? = entity.description
        if (_tmpDescription == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpDescription)
        }
      }
    }
  }

  public override suspend fun insertAll(programs: List<EpgProgramEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfEpgProgramEntity.insert(_connection, programs)
  }

  public override fun getUpcoming(channelId: String, nowMs: Long): Flow<List<EpgProgramEntity>> {
    val _sql: String =
        "SELECT * FROM epg_programs WHERE channel_id = ? AND end_time > ? ORDER BY start_time LIMIT 5"
    return createFlow(__db, false, arrayOf("epg_programs")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, channelId)
        _argIndex = 2
        _stmt.bindLong(_argIndex, nowMs)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfChannelId: Int = getColumnIndexOrThrow(_stmt, "channel_id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfStartTime: Int = getColumnIndexOrThrow(_stmt, "start_time")
        val _columnIndexOfEndTime: Int = getColumnIndexOrThrow(_stmt, "end_time")
        val _columnIndexOfDescription: Int = getColumnIndexOrThrow(_stmt, "description")
        val _result: MutableList<EpgProgramEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: EpgProgramEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpChannelId: String
          _tmpChannelId = _stmt.getText(_columnIndexOfChannelId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpStartTime: Long
          _tmpStartTime = _stmt.getLong(_columnIndexOfStartTime)
          val _tmpEndTime: Long
          _tmpEndTime = _stmt.getLong(_columnIndexOfEndTime)
          val _tmpDescription: String?
          if (_stmt.isNull(_columnIndexOfDescription)) {
            _tmpDescription = null
          } else {
            _tmpDescription = _stmt.getText(_columnIndexOfDescription)
          }
          _item =
              EpgProgramEntity(_tmpId,_tmpChannelId,_tmpTitle,_tmpStartTime,_tmpEndTime,_tmpDescription)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteByPlaylist(pid: Long) {
    val _sql: String =
        "DELETE FROM epg_programs WHERE channel_id IN (SELECT channel_id FROM iptv_channels WHERE playlist_id = ?)"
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

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
