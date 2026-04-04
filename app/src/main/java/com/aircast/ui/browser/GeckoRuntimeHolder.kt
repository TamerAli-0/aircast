package com.aircast.ui.browser

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import com.aircast.app.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeckoRuntimeHolder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val runtime: GeckoRuntime by lazy {
        GeckoRuntime.create(
            context,
            buildRuntimeSettings()
        )
    }

    companion object {
        fun buildRuntimeSettings(): GeckoRuntimeSettings =
            GeckoRuntimeSettings.Builder()
                .fissionEnabled(true)           // GPU crash containment — Mali BAD_ALLOC fix (Fission = multi-process isolation)
                .javaScriptEnabled(true)
                .remoteDebuggingEnabled(BuildConfig.DEBUG)
                .consoleOutput(BuildConfig.DEBUG)
                .build()
    }
}
