package com.aircast.ui.ads

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Ad banner placeholder — AdMob disabled for now.
 * The AdMob JS engine competes with WebView for memory on low-RAM devices,
 * causing extreme slowness and lowmemorykiller OOM kills.
 * Re-enable when app is monetized with real ad unit IDs.
 */
@Composable
fun AdBannerView(modifier: Modifier = Modifier) {
    // No-op — ads disabled to save RAM
}
