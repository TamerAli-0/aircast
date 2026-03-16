package com.aircast.`data`.db

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AirCastDatabase_Impl : AirCastDatabase() {
  private val _historyDao: Lazy<HistoryDao> = lazy {
    HistoryDao_Impl(this)
  }

  private val _bookmarkDao: Lazy<BookmarkDao> = lazy {
    BookmarkDao_Impl(this)
  }

  private val _iptvPlaylistDao: Lazy<IptvPlaylistDao> = lazy {
    IptvPlaylistDao_Impl(this)
  }

  private val _iptvChannelDao: Lazy<IptvChannelDao> = lazy {
    IptvChannelDao_Impl(this)
  }

  private val _epgProgramDao: Lazy<EpgProgramDao> = lazy {
    EpgProgramDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(3,
        "ef143270fdbd64475fdc2a061d98b4f9", "d87f625f0ca431f2cc6d995b5c4b1d85") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `history` (`id` TEXT NOT NULL, `pageUrl` TEXT NOT NULL, `videoUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `thumbnailUrl` TEXT, `progressMs` INTEGER NOT NULL, `lastWatchedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_history_videoUrl` ON `history` (`videoUrl`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` (`url` TEXT NOT NULL, `title` TEXT NOT NULL, `faviconUrl` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`url`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `iptv_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `source_url` TEXT NOT NULL, `channel_count` INTEGER NOT NULL, `last_refreshed` INTEGER)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `iptv_channels` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `channel_id` TEXT NOT NULL, `name` TEXT NOT NULL, `logo_url` TEXT, `stream_url` TEXT NOT NULL, `group_title` TEXT, `epg_id` TEXT, `playlist_id` INTEGER NOT NULL, `is_favorite` INTEGER NOT NULL)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_playlist_id` ON `iptv_channels` (`playlist_id`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_group_title` ON `iptv_channels` (`group_title`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_name` ON `iptv_channels` (`name`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `epg_programs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `channel_id` TEXT NOT NULL, `title` TEXT NOT NULL, `start_time` INTEGER NOT NULL, `end_time` INTEGER NOT NULL, `description` TEXT)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_channel_id` ON `epg_programs` (`channel_id`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_start_time` ON `epg_programs` (`start_time`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'ef143270fdbd64475fdc2a061d98b4f9')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `history`")
        connection.execSQL("DROP TABLE IF EXISTS `bookmarks`")
        connection.execSQL("DROP TABLE IF EXISTS `iptv_playlists`")
        connection.execSQL("DROP TABLE IF EXISTS `iptv_channels`")
        connection.execSQL("DROP TABLE IF EXISTS `epg_programs`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection):
          RoomOpenDelegate.ValidationResult {
        val _columnsHistory: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHistory.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("pageUrl", TableInfo.Column("pageUrl", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("videoUrl", TableInfo.Column("videoUrl", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("title", TableInfo.Column("title", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("thumbnailUrl", TableInfo.Column("thumbnailUrl", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("progressMs", TableInfo.Column("progressMs", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsHistory.put("lastWatchedAt", TableInfo.Column("lastWatchedAt", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHistory: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHistory: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesHistory.add(TableInfo.Index("index_history_videoUrl", false, listOf("videoUrl"),
            listOf("ASC")))
        val _infoHistory: TableInfo = TableInfo("history", _columnsHistory, _foreignKeysHistory,
            _indicesHistory)
        val _existingHistory: TableInfo = read(connection, "history")
        if (!_infoHistory.equals(_existingHistory)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |history(com.aircast.domain.model.HistoryEntry).
              | Expected:
              |""".trimMargin() + _infoHistory + """
              |
              | Found:
              |""".trimMargin() + _existingHistory)
        }
        val _columnsBookmarks: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsBookmarks.put("url", TableInfo.Column("url", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsBookmarks.put("title", TableInfo.Column("title", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsBookmarks.put("faviconUrl", TableInfo.Column("faviconUrl", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsBookmarks.put("addedAt", TableInfo.Column("addedAt", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysBookmarks: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesBookmarks: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoBookmarks: TableInfo = TableInfo("bookmarks", _columnsBookmarks,
            _foreignKeysBookmarks, _indicesBookmarks)
        val _existingBookmarks: TableInfo = read(connection, "bookmarks")
        if (!_infoBookmarks.equals(_existingBookmarks)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |bookmarks(com.aircast.domain.model.Bookmark).
              | Expected:
              |""".trimMargin() + _infoBookmarks + """
              |
              | Found:
              |""".trimMargin() + _existingBookmarks)
        }
        val _columnsIptvPlaylists: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsIptvPlaylists.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvPlaylists.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvPlaylists.put("source_url", TableInfo.Column("source_url", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvPlaylists.put("channel_count", TableInfo.Column("channel_count", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvPlaylists.put("last_refreshed", TableInfo.Column("last_refreshed", "INTEGER",
            false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysIptvPlaylists: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesIptvPlaylists: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoIptvPlaylists: TableInfo = TableInfo("iptv_playlists", _columnsIptvPlaylists,
            _foreignKeysIptvPlaylists, _indicesIptvPlaylists)
        val _existingIptvPlaylists: TableInfo = read(connection, "iptv_playlists")
        if (!_infoIptvPlaylists.equals(_existingIptvPlaylists)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |iptv_playlists(com.aircast.domain.model.IptvPlaylistEntity).
              | Expected:
              |""".trimMargin() + _infoIptvPlaylists + """
              |
              | Found:
              |""".trimMargin() + _existingIptvPlaylists)
        }
        val _columnsIptvChannels: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsIptvChannels.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("channel_id", TableInfo.Column("channel_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("logo_url", TableInfo.Column("logo_url", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("stream_url", TableInfo.Column("stream_url", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("group_title", TableInfo.Column("group_title", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("epg_id", TableInfo.Column("epg_id", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("playlist_id", TableInfo.Column("playlist_id", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsIptvChannels.put("is_favorite", TableInfo.Column("is_favorite", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysIptvChannels: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesIptvChannels: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesIptvChannels.add(TableInfo.Index("index_iptv_channels_playlist_id", false,
            listOf("playlist_id"), listOf("ASC")))
        _indicesIptvChannels.add(TableInfo.Index("index_iptv_channels_group_title", false,
            listOf("group_title"), listOf("ASC")))
        _indicesIptvChannels.add(TableInfo.Index("index_iptv_channels_name", false, listOf("name"),
            listOf("ASC")))
        val _infoIptvChannels: TableInfo = TableInfo("iptv_channels", _columnsIptvChannels,
            _foreignKeysIptvChannels, _indicesIptvChannels)
        val _existingIptvChannels: TableInfo = read(connection, "iptv_channels")
        if (!_infoIptvChannels.equals(_existingIptvChannels)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |iptv_channels(com.aircast.domain.model.IptvChannelEntity).
              | Expected:
              |""".trimMargin() + _infoIptvChannels + """
              |
              | Found:
              |""".trimMargin() + _existingIptvChannels)
        }
        val _columnsEpgPrograms: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsEpgPrograms.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsEpgPrograms.put("channel_id", TableInfo.Column("channel_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsEpgPrograms.put("title", TableInfo.Column("title", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsEpgPrograms.put("start_time", TableInfo.Column("start_time", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsEpgPrograms.put("end_time", TableInfo.Column("end_time", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsEpgPrograms.put("description", TableInfo.Column("description", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysEpgPrograms: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesEpgPrograms: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesEpgPrograms.add(TableInfo.Index("index_epg_programs_channel_id", false,
            listOf("channel_id"), listOf("ASC")))
        _indicesEpgPrograms.add(TableInfo.Index("index_epg_programs_start_time", false,
            listOf("start_time"), listOf("ASC")))
        val _infoEpgPrograms: TableInfo = TableInfo("epg_programs", _columnsEpgPrograms,
            _foreignKeysEpgPrograms, _indicesEpgPrograms)
        val _existingEpgPrograms: TableInfo = read(connection, "epg_programs")
        if (!_infoEpgPrograms.equals(_existingEpgPrograms)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |epg_programs(com.aircast.domain.model.EpgProgramEntity).
              | Expected:
              |""".trimMargin() + _infoEpgPrograms + """
              |
              | Found:
              |""".trimMargin() + _existingEpgPrograms)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "history", "bookmarks",
        "iptv_playlists", "iptv_channels", "epg_programs")
  }

  public override fun clearAllTables() {
    super.performClear(false, "history", "bookmarks", "iptv_playlists", "iptv_channels",
        "epg_programs")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(HistoryDao::class, HistoryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(BookmarkDao::class, BookmarkDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(IptvPlaylistDao::class, IptvPlaylistDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(IptvChannelDao::class, IptvChannelDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(EpgProgramDao::class, EpgProgramDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override
      fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>):
      List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    _autoMigrations.add(AirCastDatabase_AutoMigration_1_2_Impl())
    _autoMigrations.add(AirCastDatabase_AutoMigration_2_3_Impl())
    return _autoMigrations
  }

  public override fun historyDao(): HistoryDao = _historyDao.value

  public override fun bookmarkDao(): BookmarkDao = _bookmarkDao.value

  public override fun iptvPlaylistDao(): IptvPlaylistDao = _iptvPlaylistDao.value

  public override fun iptvChannelDao(): IptvChannelDao = _iptvChannelDao.value

  public override fun epgProgramDao(): EpgProgramDao = _epgProgramDao.value
}
