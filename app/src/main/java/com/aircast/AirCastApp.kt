package com.aircast

import android.app.Application
import com.aircast.billing.BillingRepository
import com.google.android.gms.ads.MobileAds
import com.connectsdk.discovery.DiscoveryManager
import com.yinnho.upnpcast.DLNACast
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AirCastApp : Application() {

    @Inject
    lateinit var billingRepository: BillingRepository

    @Inject
    lateinit var castSessionManager: com.aircast.cast.CastSessionManager

    override fun onCreate() {
        super.onCreate()
        // Initialize UPnPCast for DLNA discovery (must be before any DLNACast.search() call)
        DLNACast.init(this)
        // Initialize ConnectSDK DiscoveryManager (Phase 18)
        // Must be called in Application.onCreate before any discovery or device access.
        // DiscoveryManager is a singleton — init(context) sets up the context,
        // subsequent getInstance() calls return the same instance.
        DiscoveryManager.init(this)
        // Initialize Cast session manager (listens for Chromecast sessions)
        castSessionManager.initialize()
        // AdMob disabled — JS engine competes with WebView for RAM on low-end devices
        // Re-enable when monetizing with real ad unit IDs
        // CoroutineScope(Dispatchers.IO).launch {
        //     MobileAds.initialize(this@AirCastApp) {}
        // }
        // Connect BillingClient on app start so tier state is available immediately
        billingRepository.connect()
    }
}
