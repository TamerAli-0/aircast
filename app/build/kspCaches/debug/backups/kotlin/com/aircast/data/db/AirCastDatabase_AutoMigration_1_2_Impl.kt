package com.aircast.`data`.db

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Suppress

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
internal class AirCastDatabase_AutoMigration_1_2_Impl : Migration {
  public constructor() : super(1, 2)

  public override fun migrate(connection: SQLiteConnection) {
    connection.execSQL("CREATE TABLE IF NOT EXISTS `iptv_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `source_url` TEXT NOT NULL, `channel_count` INTEGER NOT NULL, `last_refreshed` INTEGER)")
    connection.execSQL("CREATE TABLE IF NOT EXISTS `iptv_channels` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `channel_id` TEXT NOT NULL, `name` TEXT NOT NULL, `logo_url` TEXT, `stream_url` TEXT NOT NULL, `group_title` TEXT, `epg_id` TEXT, `playlist_id` INTEGER NOT NULL, `is_favorite` INTEGER NOT NULL)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_playlist_id` ON `iptv_channels` (`playlist_id`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_group_title` ON `iptv_channels` (`group_title`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_name` ON `iptv_channels` (`name`)")
    connection.execSQL("CREATE TABLE IF NOT EXISTS `epg_programs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `channel_id` TEXT NOT NULL, `title` TEXT NOT NULL, `start_time` INTEGER NOT NULL, `end_time` INTEGER NOT NULL, `description` TEXT)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_channel_id` ON `epg_programs` (`channel_id`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_start_time` ON `epg_programs` (`start_time`)")
    connection.execSQL("CREATE TABLE IF NOT EXISTS `_new_history` (`id` TEXT NOT NULL, `pageUrl` TEXT NOT NULL, `videoUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `thumbnailUrl` TEXT, `progressMs` INTEGER NOT NULL, `lastWatchedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    connection.execSQL("INSERT INTO `_new_history` (`id`,`pageUrl`,`videoUrl`,`title`,`thumbnailUrl`,`progressMs`,`lastWatchedAt`) SELECT `id`,`pageUrl`,`videoUrl`,`title`,`thumbnailUrl`,`progressMs`,`lastWatchedAt` FROM `history`")
    connection.execSQL("DROP TABLE `history`")
    connection.execSQL("ALTER TABLE `_new_history` RENAME TO `history`")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_history_videoUrl` ON `history` (`videoUrl`)")
  }
}
