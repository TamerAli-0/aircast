package com.aircast.ui.settings

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.billing.BillingRepository
import com.aircast.billing.SubscriptionTier
import com.aircast.app.BuildConfig
import com.aircast.data.auth.AuthRepository
import com.aircast.data.auth.AuthState
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.ui.theme.ThemeVariant
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val billingRepository: BillingRepository
) : ViewModel() {

    val themeVariant: StateFlow<ThemeVariant> = prefs.themeVariant.stateIn(
        viewModelScope, SharingStarted.Eagerly, ThemeVariant.ELECTRIC_CYAN
    )

    val authState: StateFlow<AuthState> = authRepository.authState.stateIn(
        viewModelScope, SharingStarted.Eagerly, AuthState.SignedOut
    )

    val subscriptionTier: StateFlow<SubscriptionTier> = billingRepository.tier.stateIn(
        viewModelScope, SharingStarted.Eagerly, SubscriptionTier.FREE
    )

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    // ── Browser ──────────────────────────────────────────────────────

    val searchEngine: StateFlow<String> = prefs.searchEngine.stateIn(
        viewModelScope, SharingStarted.Eagerly, "google"
    )
    val desktopMode: StateFlow<Boolean> = prefs.desktopMode.stateIn(
        viewModelScope, SharingStarted.Eagerly, false
    )
    val browserJavascript: StateFlow<Boolean> = prefs.browserJavascript.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    // ── Downloads ────────────────────────────────────────────────────

    val downloadFolderUri: StateFlow<String?> = prefs.downloadFolderUri.stateIn(
        viewModelScope, SharingStarted.Eagerly, null
    )
    val defaultSegmentCount: StateFlow<Int> = prefs.defaultSegmentCount.stateIn(
        viewModelScope, SharingStarted.Eagerly, 8
    )
    val maxConcurrentDownloads: StateFlow<Int> = prefs.maxConcurrentDownloads.stateIn(
        viewModelScope, SharingStarted.Eagerly, 3
    )
    val wifiOnlyDownloads: StateFlow<Boolean> = prefs.wifiOnlyDownloads.stateIn(
        viewModelScope, SharingStarted.Eagerly, false
    )

    // ── Player ───────────────────────────────────────────────────────

    val defaultSkipInterval: StateFlow<Int> = prefs.defaultSkipInterval.stateIn(
        viewModelScope, SharingStarted.Eagerly, 10
    )
    val autoResume: StateFlow<Boolean> = prefs.autoResume.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    // ── Casting ──────────────────────────────────────────────────────

    val autoConnectLastDevice: StateFlow<Boolean> = prefs.autoConnectLastDevice.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )
    val proxyEnabled: StateFlow<Boolean> = prefs.proxyEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    // ── Detection ────────────────────────────────────────────────────

    val mseDisableEnabled: StateFlow<Boolean> = prefs.mseDisableEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )
    val adBlockGlobal: StateFlow<Boolean> = prefs.adBlockGlobal.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    // ── Subtitle ─────────────────────────────────────────────────────

    val subtitleLanguage: StateFlow<String> = prefs.subtitleLanguage
        .stateIn(viewModelScope, SharingStarted.Eagerly, "en")

    // ── Actions ──────────────────────────────────────────────────────

    fun setThemeVariant(variant: ThemeVariant) {
        viewModelScope.launch { prefs.setThemeVariant(variant) }
    }

    fun signIn(context: Context) {
        viewModelScope.launch {
            val result = authRepository.signIn(context)
            result.onFailure { e -> _signInError.value = e.message ?: "Sign-in failed" }
        }
    }

    fun signOut() { viewModelScope.launch { authRepository.signOut() } }

    fun purchasePremium(activity: Activity) {
        billingRepository.launchPurchaseFlow(activity, BuildConfig.BILLING_PRODUCT_ID_PREMIUM_MONTHLY)
    }

    fun clearSignInError() { _signInError.value = null }

    fun setSubtitleLanguage(lang: String) {
        viewModelScope.launch { prefs.setSubtitleLanguage(lang) }
        // StateFlow updates automatically via stateIn — no manual _subtitleLanguage.value = lang needed
    }

    fun setSearchEngine(engine: String) { viewModelScope.launch { prefs.setSearchEngine(engine) } }
    fun setDesktopMode(enabled: Boolean) { viewModelScope.launch { prefs.setDesktopMode(enabled) } }
    fun setBrowserJavascript(enabled: Boolean) { viewModelScope.launch { prefs.setBrowserJavascript(enabled) } }
    fun setDownloadFolderUri(uri: String?) { viewModelScope.launch { prefs.setDownloadFolderUri(uri) } }
    fun setDefaultSegmentCount(count: Int) { viewModelScope.launch { prefs.setDefaultSegmentCount(count) } }
    fun setMaxConcurrentDownloads(count: Int) { viewModelScope.launch { prefs.setMaxConcurrentDownloads(count) } }
    fun setWifiOnlyDownloads(enabled: Boolean) { viewModelScope.launch { prefs.setWifiOnlyDownloads(enabled) } }
    fun setDefaultSkipInterval(seconds: Int) { viewModelScope.launch { prefs.setDefaultSkipInterval(seconds) } }
    fun setAutoResume(enabled: Boolean) { viewModelScope.launch { prefs.setAutoResume(enabled) } }
    fun setAutoConnectLastDevice(enabled: Boolean) { viewModelScope.launch { prefs.setAutoConnectLastDevice(enabled) } }
    fun setProxyEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setProxyEnabled(enabled) } }
    fun setMseDisable(enabled: Boolean) { viewModelScope.launch { prefs.setMseDisable(enabled) } }
    fun setAdBlockGlobal(enabled: Boolean) { viewModelScope.launch { prefs.setAdBlockGlobal(enabled) } }
}
