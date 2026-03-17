package com.aircast.data.repository

import com.aircast.data.db.SiteSettingsDao
import com.aircast.domain.model.SiteSettingsEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SiteSettingsRepository @Inject constructor(
    private val dao: SiteSettingsDao
) {
    /** Returns settings for [domain], or null if no entry exists. */
    suspend fun getSettings(domain: String): SiteSettingsEntity? = dao.getByDomain(domain)

    /** Create or update settings for [domain]. */
    suspend fun upsert(entity: SiteSettingsEntity) = dao.upsert(entity)

    /** Delete settings for [domain] (resets to defaults). */
    suspend fun deleteSettings(domain: String) = dao.deleteByDomain(domain)

    /** All saved site settings as a Flow. */
    fun getAll(): Flow<List<SiteSettingsEntity>> = dao.getAll()
}
