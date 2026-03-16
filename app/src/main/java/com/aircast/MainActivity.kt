package com.aircast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.rememberNavController
import com.aircast.billing.BillingRepository
import com.aircast.ui.navigation.AppNavGraph
import com.aircast.ui.theme.AirCastTheme
import com.aircast.ui.main.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var billingRepository: BillingRepository

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeVariant by viewModel.themeVariant.collectAsState()
            AirCastTheme(variant = themeVariant) {
                AppNavGraph(rememberNavController())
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
