package com.bambufoodtruck.pos

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bambufoodtruck.pos.core.BambuApplication
import com.bambufoodtruck.pos.presentation.pos.PosScreen
import com.bambufoodtruck.pos.presentation.pos.PosViewModel
import com.bambufoodtruck.pos.ui.theme.BambuPosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BambuApplication
        val sharedPrefs = getSharedPreferences("bambu_pos_prefs", Context.MODE_PRIVATE)

        val viewModelFactory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PosViewModel(
                    app.productRepository,
                    app.orderRepository,
                    app.database.businessConfigDao(),
                    app.database.technicalProfileDao(),
                    app.database.cashMovementDao(),
                    app.database.userDao(),
                    sharedPrefs
                ) as T
            }
        }

        setContent {
            val posViewModel: PosViewModel = viewModel(factory = viewModelFactory)
            val state by posViewModel.uiState.collectAsState()
            val activeThemeMode = state.themeMode
            val activePalette = if (state.isSettingsDialogVisible) state.editBrandPalette else state.brandPalette

            BambuPosTheme(
                themeMode = activeThemeMode,
                brandPalette = activePalette
            ) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PosScreen(
                        viewModel = posViewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}