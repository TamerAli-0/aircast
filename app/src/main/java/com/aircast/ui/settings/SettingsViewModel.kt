package com.aircast.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aircast.data.datastore.PreferencesRepository
import com.aircast.ui.theme.ThemeVariant
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository
) : ViewModel() {

    val themeVariant: StateFlow<ThemeVariant> = prefs.themeVariant.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ThemeVariant.ELECTRIC_CYAN
    )

    fun setThemeVariant(variant: ThemeVariant) {
        viewModelScope.launch {
            prefs.setThemeVariant(variant)
        }
    }
}
