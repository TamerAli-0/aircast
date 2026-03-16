package com.aircast.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.aircast.ui.theme.ThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val THEME_VARIANT_KEY = stringPreferencesKey("theme_variant")
        val SELECTED_DEVICE_ID_KEY = stringPreferencesKey("selected_device_id")
        val SELECTED_DEVICE_ADDRESS_KEY = stringPreferencesKey("selected_device_address")
        val SELECTED_DEVICE_NAME_KEY = stringPreferencesKey("selected_device_name")
    }

    val themeVariant: Flow<ThemeVariant> = dataStore.data.map { prefs ->
        when (prefs[THEME_VARIANT_KEY]) {
            ThemeVariant.VIOLET_PULSE.name -> ThemeVariant.VIOLET_PULSE
            ThemeVariant.AMBER_FIRE.name -> ThemeVariant.AMBER_FIRE
            ThemeVariant.NEON_MINT.name -> ThemeVariant.NEON_MINT
            else -> ThemeVariant.ELECTRIC_CYAN
        }
    }

    suspend fun setThemeVariant(variant: ThemeVariant) {
        dataStore.edit { prefs ->
            prefs[THEME_VARIANT_KEY] = variant.name
        }
    }

    val selectedDeviceId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_ID_KEY]
    }

    val selectedDeviceAddress: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_ADDRESS_KEY]
    }

    val selectedDeviceName: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_DEVICE_NAME_KEY]
    }

    suspend fun setSelectedDevice(id: String, address: String, name: String) {
        dataStore.edit { prefs ->
            prefs[SELECTED_DEVICE_ID_KEY] = id
            prefs[SELECTED_DEVICE_ADDRESS_KEY] = address
            prefs[SELECTED_DEVICE_NAME_KEY] = name
        }
    }

    suspend fun clearSelectedDevice() {
        dataStore.edit { prefs ->
            prefs.remove(SELECTED_DEVICE_ID_KEY)
            prefs.remove(SELECTED_DEVICE_ADDRESS_KEY)
            prefs.remove(SELECTED_DEVICE_NAME_KEY)
        }
    }
}
