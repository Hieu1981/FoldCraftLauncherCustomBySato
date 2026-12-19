package com.zalithfcl

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tungsten.fcl.setting.Profiles
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.ui.ZalithMainScreen
import com.zalithfcl.ui.theme.ZalithFclTheme
import kotlinx.coroutines.launch

/**
 * Entry launcher Activity presenting the Zalith Launcher 2 Jetpack Compose UI
 * directly backed by Fold Craft Launcher's untouched core & JVMActivity engine.
 */
class ZalithMainActivity : ComponentActivity() {

    private lateinit var repository: FclBridgeRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = FclBridgeRepository(this)

        lifecycleScope.launch {
            Profiles.versionsRefreshed.collect {
                repository.refreshAll()
            }
        }
        lifecycleScope.launch {
            Profiles.selectedVersion.collect {
                repository.refreshAll()
            }
        }

        setContent {
            val prefs by repository.uiPrefs.collectAsStateWithLifecycle()
            val darkTheme = if (prefs.followSystemTheme) isSystemInDarkTheme() else prefs.darkTheme

            ZalithFclTheme(
                colorTheme = prefs.colorTheme,
                darkTheme = darkTheme
            ) {
                ZalithMainScreen(repository = repository)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::repository.isInitialized) {
            repository.refreshAll()
        }
    }
}
