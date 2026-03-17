package com.aircast.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "site_settings")
data class SiteSettingsEntity(
    @PrimaryKey val domain: String,          // e.g. "example.com" — no scheme, no www
    val userAgent: String? = null,           // null means use WebView default
    val maxThreads: Int? = null              // null means use global default (8)
)
