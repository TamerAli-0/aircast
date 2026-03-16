package com.aircast.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// BillingRepository is @Singleton with @Inject constructor — no manual @Provides needed.
// This module exists as a marker for the billing DI group and for future interface bindings.
@Module
@InstallIn(SingletonComponent::class)
object BillingModule
