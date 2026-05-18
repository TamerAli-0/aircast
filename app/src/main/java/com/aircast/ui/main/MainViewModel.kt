package com.aircast.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.billing.BillingRepository
import com.aircast.billing.SubscriptionTier
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.ui.theme.ThemeVariant
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val billingRepository: BillingRepository
) : ViewModel() {

    val themeVariant: StateFlow<ThemeVariant> = prefs.themeVariant.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ThemeVariant.ELECTRIC_CYAN
    )

    val subscriptionTier: StateFlow<SubscriptionTier> = billingRepository.tier.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SubscriptionTier.FREE
    )
}
