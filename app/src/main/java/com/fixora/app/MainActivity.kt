package com.fixora.app

import android.os.Bundle
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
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
            FixoraTheme(dark) {
                val background = MaterialTheme.colorScheme.background
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) { CopyProvider(current.language) {
                when (prefs) {
                    Load.Loading -> LoadingScreen()
                    Load.Failed -> FailureScreen(vm::retryPreferences)
                    is Load.Ready -> if (!current.onboarded) Onboarding(current, saving, error, vm::language, vm::finishOnboarding, vm::dismissError)
                    else {
                        val reports by vm.reports.collectAsStateWithLifecycle()
                        val scan by vm.scan.collectAsStateWithLifecycle()
                        FixoraShell(current, reports, saving, error, vm::language, vm::theme, vm::dismissError, vm::retryHistory, scan, vm::startScan, vm::cancelScan, vm::details)
                    }
                }
                } }
            }
        }
    }
}
