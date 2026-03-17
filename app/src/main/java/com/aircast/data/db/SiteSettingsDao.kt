package com.aircast.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.aircast.domain.model.SiteSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SiteSettingsDao {
    @Upsert
    suspend fun upsert(entity: SiteSettingsEntity)

    @Query("SELECT * FROM site_settings WHERE domain = :domain LIMIT 1")
    suspend fun getByDomain(domain: String): SiteSettingsEntity?

    @Query("DELETE FROM site_settings WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("SELECT * FROM site_settings ORDER BY domain ASC")
    fun getAll(): Flow<List<SiteSettingsEntity>>
}
