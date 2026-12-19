package com.zalithfcl

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mio.JavaManager
import com.mio.manager.RendererManager
import com.tungsten.fcl.game.LauncherHelper
import com.tungsten.fcl.setting.ConfigHolder
import com.tungsten.fcl.setting.Controllers
import com.tungsten.fcl.setting.Profiles
import com.tungsten.fcllibrary.component.FCLActivity
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.ui.ZalithMainScreen
import com.zalithfcl.ui.ZalithRoute
import com.zalithfcl.ui.theme.ZalithFclTheme
import kotlinx.coroutines.launch

/**
 * Sole launcher entry Activity after SplashActivity.
 * Extends FCLActivity solely for non-UI infrastructure (FileBrowserLauncher,
 * Terracotta.initialize, fullscreen/locale), while rendering 100% Zalith Launcher 2
 * Jetpack Compose UI and launching games through FCL's untouched JVMActivity engine.
 */
class ZalithMainActivity : FCLActivity() {

    private lateinit var repository: FclBridgeRepository
    private val requestedRoute = mutableStateOf<ZalithRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching {
            if (!ConfigHolder.isInit()) {
                ConfigHolder.init()
            }
            RendererManager.init(this)
            JavaManager.init()
            if (!Controllers.isInitialized()) {
                Controllers.init()
            }
        }
        repository = FclBridgeRepository(this)
        repository.applyCutoutFullscreen(this, repository.uiPrefs.value.ignoreCutout)

        LauncherHelper.onOpenModLoaderInstaller = {
            requestedRoute.value = ZalithRoute.DOWNLOAD
        }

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
            val hasCustomBg = androidx.compose.runtime.remember(darkTheme, prefs.bgVersion) {
                repository.hasAnyBackground(darkTheme)
            }

            LaunchedEffect(prefs.ignoreCutout) {
                repository.applyCutoutFullscreen(this@ZalithMainActivity, prefs.ignoreCutout)
            }

            ZalithFclTheme(
                colorTheme = prefs.colorTheme,
                darkTheme = darkTheme,
                hasCustomBackground = hasCustomBg,
                cardOpacity = prefs.cardOpacity / 100f
            ) {
                ZalithMainScreen(
                    repository = repository,
                    darkTheme = darkTheme,
                    requestedRoute = requestedRoute.value,
                    onClearRequestedRoute = { requestedRoute.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::repository.isInitialized) {
            repository.applyCutoutFullscreen(this, repository.uiPrefs.value.ignoreCutout)
            repository.refreshAll()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::repository.isInitialized) {
            repository.applyCutoutFullscreen(this, repository.uiPrefs.value.ignoreCutout)
        }
    }

    override fun onDestroy() {
        com.tungsten.fcl.ui.BackgroundTaskDialogs.clearForContext(this)
        LauncherHelper.onOpenModLoaderInstaller = null
        super.onDestroy()
    }
}
