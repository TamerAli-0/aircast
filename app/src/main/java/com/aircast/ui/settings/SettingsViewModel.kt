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
        viewModelScope,
        SharingStarted.Eagerly,
        ThemeVariant.ELECTRIC_CYAN
    )

    val authState: StateFlow<AuthState> = authRepository.authState.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AuthState.SignedOut
    )

    val subscriptionTier: StateFlow<SubscriptionTier> = billingRepository.tier.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SubscriptionTier.FREE
    )

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    fun setThemeVariant(variant: ThemeVariant) {
        viewModelScope.launch {
            prefs.setThemeVariant(variant)
        }
    }

    fun signIn(context: Context) {
        viewModelScope.launch {
            val result = authRepository.signIn(context)
            result.onFailure { e ->
                _signInError.value = e.message ?: "Sign-in failed"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun purchasePremium(activity: Activity) {
        billingRepository.launchPurchaseFlow(
            activity,
            BuildConfig.BILLING_PRODUCT_ID_PREMIUM_MONTHLY
        )
    }

    fun clearSignInError() {
        _signInError.value = null
    }

    // Subtitle language
    private val _subtitleLanguage = MutableStateFlow("en")
    val subtitleLanguage: StateFlow<String> = _subtitleLanguage.asStateFlow()

    init {
        viewModelScope.launch {
            _subtitleLanguage.value = prefs.getSubtitleLanguage() ?: "en"
        }
    }

    fun setSubtitleLanguage(lang: String) {
        _subtitleLanguage.value = lang
        viewModelScope.launch { prefs.setSubtitleLanguage(lang) }
    }
}
