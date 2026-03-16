package com.aircast

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.aircast.billing.BillingRepository
import com.aircast.ui.cast.CastViewModel
import com.aircast.ui.navigation.AppNavGraph
import com.aircast.ui.theme.AirCastTheme
import com.aircast.ui.main.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var billingRepository: BillingRepository

    private val viewModel: MainViewModel by viewModels()
    private val castViewModel: CastViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeVariant by viewModel.themeVariant.collectAsState()
            AirCastTheme(variant = themeVariant) {
                AppNavGraph(rememberNavController())
            }
        }

        // API 31+: set autoEnterEnabled reactively when cast session state changes.
        // Collect in a lifecycle-aware coroutine so it stops when Activity is destroyed.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    // Re-apply params on resume in case session state changed while in background
                    updatePipParams()
                }
            })
            // Also observe the StateFlow so params update immediately when session starts/stops
            lifecycleScope.launch {
                castViewModel.uiState.collect { state ->
                    updatePipParams(state.isSessionActive)
                }
            }
        }
    }

    /** Apply PiP params for API 31+. Safe to call multiple times. */
    private fun updatePipParams(isCasting: Boolean = castViewModel.uiState.value.isSessionActive) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val params = PictureInPictureParams.Builder()
                .setAutoEnterEnabled(isCasting)
                // Do NOT call setAspectRatio — browser PiP has no fixed aspect ratio.
                // Android uses the window's current aspect ratio as default. Safe.
                .build()
            setPictureInPictureParams(params)
        }
    }

    /** API 26-30: manually enter PiP when user presses Home during an active cast session. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            if (castViewModel.uiState.value.isSessionActive) {
                val params = PictureInPictureParams.Builder().build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-query on resume to catch purchases completed while app was backgrounded
        // (e.g., Play Store billing flow returns here)
        billingRepository.queryActivePurchases()
    }
}
