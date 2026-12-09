package com.fixora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fixora.app.core.*
import com.fixora.app.core.ui.*
import com.fixora.app.feature.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val saving by vm.saving.collectAsStateWithLifecycle()
            val error by vm.saveError.collectAsStateWithLifecycle()
            val current = (prefs as? Load.Ready)?.value ?: Preferences()
            val dark = isDark(current.theme)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
            }
            FixoraTheme(dark) { CopyProvider(current.language) {
                when (prefs) {
                    Load.Loading -> LoadingScreen()
                    Load.Failed -> FailureScreen(vm::retryPreferences)
                    is Load.Ready -> if (!current.onboarded) Onboarding(current, saving, error, vm::language, vm::finishOnboarding, vm::dismissError)
                    else {
                        val reports by vm.reports.collectAsStateWithLifecycle()
                        FixoraShell(current, reports, saving, error, vm::language, vm::theme, vm::dismissError, vm::retryHistory)
                    }
                }
            } }
        }
    }
}
