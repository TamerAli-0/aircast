package com.aircast.di

import com.aircast.ui.browser.GeckoRuntimeHolder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.mozilla.geckoview.GeckoRuntime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GeckoModule {

    @Provides
    @Singleton
    fun provideGeckoRuntime(holder: GeckoRuntimeHolder): GeckoRuntime = holder.runtime
}
