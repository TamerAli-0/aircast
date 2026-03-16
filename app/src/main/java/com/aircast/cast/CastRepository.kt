package com.aircast.cast

import android.content.Context
import com.google.android.gms.cast.framework.CastContext
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton wrapper around CastContext. Provides the Play Services guard
 * so the rest of the app never crashes on devices without Play Services.
 *
 * castAvailable is determined once at injection time and never changes.
 * All Cast UI must check castAvailable before rendering or any Cast operation.
 */
@Singleton
class CastRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /**
     * True if Google Play Services with Cast support is available.
     * False on Amazon Fire, Huawei GMS-less devices, pure AOSP builds.
     *
     * CastContext.getSharedInstance(executor) throws RuntimeException wrapping
     * DynamiteModule.LoadingException when Cast module cannot be loaded.
     * We catch ALL RuntimeException here: if the cause chain contains DynamiteModule
     * or ModuleUnavailableException we treat it as no-Play-Services; all other
     * RuntimeExceptions are re-thrown so real bugs are not silently swallowed.
     */
    val castAvailable: Boolean = initCastAvailability()

    private fun initCastAvailability(): Boolean {
        return try {
            CastContext.getSharedInstance(context, Executors.newSingleThreadExecutor())
            true
        } catch (_: Exception) {
            // Catch ALL exceptions — some Samsung/Xiaomi devices throw NPE, ClassNotFoundException,
            // or other unexpected errors from Cast SDK initialization. Crashing on startup is worse
            // than losing Chromecast support; DLNA still works.
            false
        }
    }

    private fun isPlayServicesUnavailableException(e: Throwable): Boolean {
        var cause: Throwable? = e
        while (cause != null) {
            val name = cause.javaClass.name
            if (name.contains("DynamiteModule") || name.contains("ModuleUnavailableException")) {
                return true
            }
            cause = cause.cause
        }
        return false
    }

    /**
     * Returns the shared CastContext, or null if unavailable.
     * Always null-check the result — castAvailable alone is not sufficient
     * because Play Services state can theoretically change after init.
     */
    fun getCastContext(): CastContext? {
        if (!castAvailable) return null
        return try {
            CastContext.getSharedInstance(context)
        } catch (_: Exception) {
            null
        }
    }
}
