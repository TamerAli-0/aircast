package com.aircast.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Hilt module for cast-related dependencies.
 *
 * CastRepository and ChromecastProtocol are both @Singleton with @Inject constructors —
 * Hilt provides them automatically without explicit @Provides methods.
 *
 * This module is kept as a placeholder for Phase 4 DLNA and Phase 6 custom receiver
 * bindings that may need explicit @Provides or @Binds entries.
 */
@Module
@InstallIn(SingletonComponent::class)
object CastModule
