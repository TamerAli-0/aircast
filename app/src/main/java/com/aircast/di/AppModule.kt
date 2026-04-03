package com.aircast.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.data.db.AirCastDatabase
import com.aircast.data.headers.HeaderStore
import com.aircast.data.db.BookmarkDao
import com.aircast.data.db.DownloadDao
import com.aircast.data.db.EpgProgramDao
import com.aircast.data.db.HistoryDao
import com.aircast.data.db.IptvChannelDao
import com.aircast.data.db.IptvPlaylistDao
import com.aircast.data.db.SiteSettingsDao
import com.aircast.data.repository.SiteSettingsRepository
import com.aircast.download.DownloadRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext ctx: Context): AirCastDatabase =
        Room.databaseBuilder(ctx, AirCastDatabase::class.java, "aircast.db").build()

    @Provides
    @Singleton
    fun provideHistoryDao(db: AirCastDatabase): HistoryDao = db.historyDao()

    @Provides
    @Singleton
    fun provideBookmarkDao(db: AirCastDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    @Singleton
    fun provideIptvPlaylistDao(db: AirCastDatabase): IptvPlaylistDao = db.iptvPlaylistDao()

    @Provides
    @Singleton
    fun provideIptvChannelDao(db: AirCastDatabase): IptvChannelDao = db.iptvChannelDao()

    @Provides
    @Singleton
    fun provideEpgProgramDao(db: AirCastDatabase): EpgProgramDao = db.epgProgramDao()

    @Provides
    @Singleton
    fun provideDownloadDao(db: AirCastDatabase): DownloadDao = db.downloadDao()

    @Provides
    @Singleton
    fun provideSiteSettingsDao(db: AirCastDatabase): SiteSettingsDao = db.siteSettingsDao()

    @Provides
    @Singleton
    fun provideSiteSettingsRepository(dao: SiteSettingsDao): SiteSettingsRepository =
        SiteSettingsRepository(dao)

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext ctx: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            ctx.preferencesDataStoreFile("aircast_prefs")
        }

    @Provides
    @Singleton
    fun providePreferencesRepository(dataStore: DataStore<Preferences>): PreferencesRepository =
        PreferencesRepository(dataStore)

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder().build()

    @Provides
    @Singleton
    fun provideDownloadRepository(
        dao: DownloadDao,
        okHttpClient: OkHttpClient,
        @ApplicationContext context: Context,
        preferencesRepository: PreferencesRepository,
        headerStore: HeaderStore
    ): DownloadRepository = DownloadRepository(dao, okHttpClient, context, preferencesRepository, headerStore)
}
