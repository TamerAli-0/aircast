package com.aircast

import android.app.Application
import com.aircast.billing.BillingRepository
import com.google.android.gms.ads.MobileAds
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AirCastApp : Application() {

    @Inject
    lateinit var billingRepository: BillingRepository

    override fun onCreate() {
        super.onCreate()
        // Initialize AdMob off the main thread per Google's recommendation
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@AirCastApp) {}
        }
        // Connect BillingClient on app start so tier state is available immediately
        billingRepository.connect()
    }
}
