package com.zalithfcl.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tungsten.fcl.ui.BackgroundTaskDialogs
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.LocalModSummary
import com.zalithfcl.ui.screens.AccountsScreen
import androidx.compose.runtime.CompositionLocalProvider
import com.zalithfcl.ui.i18n.LocalIsEnglish
import com.zalithfcl.ui.i18n.UiI18n
import com.zalithfcl.ui.i18n.tr
import com.zalithfcl.ui.screens.DownloadScreen
import com.zalithfcl.ui.screens.HomeScreen
import com.zalithfcl.ui.screens.LogViewScreen
import com.zalithfcl.ui.screens.MultiplayerScreen
import com.zalithfcl.ui.screens.SettingsScreen
import com.zalithfcl.ui.screens.VersionsScreen

enum class ZalithRoute(val title: String, val titleEn: String) {
    HOME("Fold Craft Launcher", "Fold Craft Launcher"),
    VERSIONS("Quản lý phiên bản", "Versions"),
    DOWNLOAD("Tải về", "Download"),
    ACCOUNTS("Quản lý tài khoản", "Accounts"),
    MULTIPLAYER("Nhiều người chơi", "Multiplayer"),
    LOGS("Nhật ký game", "Logs"),
    SETTINGS("Cài đặt", "Settings")
}

/**
 * Authentic Zalith Launcher 2 MainScreen shell:
 * - Sleek 44dp TopBar (animated Back + Home on sub-screens, Title, right quick icon strip:
 *   Download, Multiplayer, Logs, Tasks Drawer with live FCL DownloadManager badge, Settings)
 * - NO clunky side rail on Home (uses Zalith2's iconic 7:3 split inside HomeScreen)
 * - Slide-in Task Drawer backed by FCL's DownloadManager.tasks StateFlow
 * - Zero old FCL launcher UI anywhere!
 */
@Composable
fun ZalithMainScreen(
    repository: FclBridgeRepository,
    darkTheme: Boolean = true,
    requestedRoute: ZalithRoute? = null,
    onClearRequestedRoute: () -> Unit = {}
) {
    val context = LocalContext.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val backStack = remember { mutableStateListOf(ZalithRoute.HOME) }
    val currentRoute = backStack.lastOrNull() ?: ZalithRoute.HOME
    var isNavigatingBack by remember { mutableStateOf(false) }
    var isTaskDrawerOpen by remember { mutableStateOf(false) }
    var pendingVersionSettingsId by remember { mutableStateOf<String?>(null) }
    var pendingDownloadModTarget by remember { mutableStateOf<LocalModSummary?>(null) }

    fun navigateTo(route: ZalithRoute) {
        if (route == ZalithRoute.HOME) {
            if (currentRoute != ZalithRoute.HOME) isNavigatingBack = true
            backStack.clear()
            backStack.add(ZalithRoute.HOME)
        } else if (currentRoute != route) {
            isNavigatingBack = false
            backStack.remove(route)
            backStack.add(route)
        }
    }

    fun goBack() {
        if (backStack.size > 1) {
            isNavigatingBack = true
            backStack.removeAt(backStack.lastIndex)
        }
    }

    if (requestedRoute != null) {
        navigateTo(requestedRoute)
        onClearRequestedRoute()
    }

    BackHandler(enabled = isTaskDrawerOpen || backStack.size > 1) {
        if (isTaskDrawerOpen) isTaskDrawerOpen = false else goBack()
    }

    val uiPrefs by repository.uiPrefs.collectAsStateWithLifecycle()
    val horizonEngines by com.zalithfcl.horizon.HorizonEngineManager.entries.collectAsStateWithLifecycle()
    var missingHorizonPlugin by remember { mutableStateOf<com.zalithfcl.horizon.HorizonEngineEntry?>(null) }
    var horizonPluginDownloading by remember { mutableStateOf(false) }
    var horizonPluginProgress by remember { mutableStateOf(0f) }
    var horizonPluginError by remember { mutableStateOf<String?>(null) }
    val horizonPluginScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        com.zalithfcl.horizon.HorizonEngineManager.refreshRegistry(context)
    }
    val profiles by repository.profiles.collectAsStateWithLifecycle()
    val versions by repository.versions.collectAsStateWithLifecycle()
    val accounts by repository.accounts.collectAsStateWithLifecycle()
    val authlibServers by repository.authlibServers.collectAsStateWithLifecycle()
    val oauthState by repository.oauthState.collectAsStateWithLifecycle()
    val selectedProfileName by repository.selectedProfileName.collectAsStateWithLifecycle()
    val selectedVersion by repository.selectedVersionName.collectAsStateWithLifecycle()
    val selectedAccount by repository.selectedAccount.collectAsStateWithLifecycle()
    val renderers by repository.renderers.collectAsStateWithLifecycle()
    val drivers by repository.drivers.collectAsStateWithLifecycle()
    val controllers by repository.controllers.collectAsStateWithLifecycle()
    val javaVersions by repository.javaVersions.collectAsStateWithLifecycle()
    val plugins by repository.plugins.collectAsStateWithLifecycle()
    val settings by repository.settings.collectAsStateWithLifecycle()
    val downloadSettings by repository.downloadSettings.collectAsStateWithLifecycle()
    val downloadTasks by repository.downloadTasks.collectAsStateWithLifecycle()
    val downloadProgress by repository.downloadProgress.collectAsStateWithLifecycle()
    val hiddenTaskDialogs by BackgroundTaskDialogs.hidden.collectAsStateWithLifecycle()
    val announcement by repository.announcement.collectAsStateWithLifecycle()
    var startupUpdatePrompt by remember { mutableStateOf<com.zalithfcl.bridge.UpdateCheckResult?>(null) }
    var horizonCrashText by remember { mutableStateOf<String?>(null) }
    val totalTaskCount = downloadTasks.size + hiddenTaskDialogs.size
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                repository.dumpAndReadHorizonCrashLog()?.let { horizonCrashText = it }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        horizonCrashText = repository.dumpAndReadHorizonCrashLog()
        repository.checkRemoteAnnouncement()
        repository.checkUpdateChannel(com.zalithfcl.bridge.UpdateChannel.CUSTOM_MOD)
            .onSuccess { res ->
                if (res != null) startupUpdatePrompt = res
            }
    }

    horizonCrashText?.let { crash ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { horizonCrashText = null },
            title = { androidx.compose.material3.Text("Horizon Crash Log") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    androidx.compose.material3.Text(
                        text = crash.take(3500),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { horizonCrashText = null }) {
                    androidx.compose.material3.Text("Đóng")
                }
            }
        )
    }

    val rendererLabel = remember(renderers, settings.rendererId) {
        renderers.firstOrNull { it.id == settings.rendererId }?.name ?: settings.rendererId
    }

    val isEnglish = uiPrefs.languageIndex == 1
    UiI18n.isEnglish = isEnglish
    CompositionLocalProvider(LocalIsEnglish provides isEnglish) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = androidx.compose.ui.graphics.Color.Transparent
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LauncherBackgroundLayer(
                darkTheme = darkTheme,
                bgVersion = uiPrefs.bgVersion,
                blurDp = uiPrefs.backgroundBlur,
                overlayOpacity = uiPrefs.backgroundOpacity,
                videoVolume = uiPrefs.videoBackgroundVolume
            )

            val rootModifier = if (uiPrefs.padForCutout) {
                Modifier.fillMaxSize().displayCutoutPadding()
            } else {
                Modifier.fillMaxSize()
            }
            Column(modifier = rootModifier) {
            // Signature Zalith Launcher 2 TopBar (44dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(visible = currentRoute != ZalithRoute.HOME) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { backDispatcher?.onBackPressed() ?: goBack() }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = tr("Quay lại", "Back"), modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = { navigateTo(ZalithRoute.HOME) }) {
                            Icon(Icons.Rounded.Home, contentDescription = tr("Trang chủ", "Home"), modifier = Modifier.size(22.dp))
                        }
                    }
                }

                Crossfade(targetState = if (isEnglish) currentRoute.titleEn else currentRoute.title, modifier = Modifier.weight(1f).padding(start = 10.dp), label = "topbar_title") { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact live pill when a TaskDialog download is hidden in the background
                hiddenTaskDialogs.firstOrNull()?.let { active ->
                    Surface(
                        onClick = { BackgroundTaskDialogs.restore(active.dialog) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .widthIn(max = 160.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = active.speedText.ifBlank { active.title.ifBlank { tr("Đang tải...", "Loading...") } },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right quick action buttons (mirrors Zalith2 TopBar)
                IconButton(onClick = { navigateTo(ZalithRoute.DOWNLOAD) }) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = tr("Tải về", "Download"),
                        tint = if (currentRoute == ZalithRoute.DOWNLOAD) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { navigateTo(ZalithRoute.MULTIPLAYER) }) {
                    Icon(
                        Icons.Rounded.Groups,
                        contentDescription = tr("Nhiều người chơi", "Multiplayer"),
                        tint = if (currentRoute == ZalithRoute.MULTIPLAYER) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { navigateTo(ZalithRoute.LOGS) }) {
                    Icon(
                        Icons.Rounded.Article,
                        contentDescription = tr("Nhật ký", "Logs"),
                        tint = if (currentRoute == ZalithRoute.LOGS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { isTaskDrawerOpen = !isTaskDrawerOpen }) {
                    BadgedBox(
                        badge = {
                            if (totalTaskCount > 0) {
                                Badge { Text("$totalTaskCount") }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Checklist,
                            contentDescription = tr("Tác vụ", "Tasks"),
                            tint = if (isTaskDrawerOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(onClick = { navigateTo(ZalithRoute.SETTINGS) }) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = tr("Cài đặt", "Settings"),
                        tint = if (currentRoute == ZalithRoute.SETTINGS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val animDurationMs = if (uiPrefs.animationSpeed <= 0) 0 else ((11 - uiPrefs.animationSpeed.coerceIn(1, 10)) * 28).coerceIn(100, 280)
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        if (animDurationMs == 0) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (isNavigatingBack) -1 else 1
                            (fadeIn(tween(animDurationMs, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(animDurationMs, easing = FastOutSlowInEasing)) { dir * it / 16 })
                                .togetherWith(fadeOut(tween((animDurationMs * 0.65f).toInt())))
                        }
                    },
                    label = "main_screen_transition"
                ) { route ->
                    when (route) {
                        ZalithRoute.HOME -> {
                            val currentVer = selectedVersion
                            val selectedVersionGameDir = remember(selectedProfileName, currentVer, versions, settings.isolateGameDir) {
                                if (!currentVer.isNullOrBlank()) {
                                    runCatching { repository.getRunDirForVersion(currentVer).absolutePath }
                                        .getOrDefault(repository.dataRootPath)
                                } else {
                                    "Chưa chọn phiên bản"
                                }
                            }
                            var horizonBackend by remember { mutableStateOf(repository.getHorizonGraphicsBackend()) }
                            HomeScreen(
                                dockedSide = uiPrefs.actionMenuSide,
                                selectedProfileName = selectedProfileName,
                                selectedVersion = selectedVersion,
                                selectedAccount = selectedAccount,
                                versions = versions,
                                renderers = renderers,
                                settings = settings,
                                rendererLabel = rendererLabel,
                                dataRootPath = selectedVersionGameDir,
                            onSelectVersion = { repository.selectVersion(it) },
                            onSelectRenderer = { id -> repository.updateGlobalSetting { renderer = id } },
                            onLaunch = { repository.launchSelectedGame(context) },
                            onLaunchVersion = { id ->
                                repository.selectVersion(id)
                                repository.launchSelectedGame(context)
                            },
                            onOpenVersionSettings = { id ->
                                pendingVersionSettingsId = id
                                navigateTo(ZalithRoute.VERSIONS)
                            },
                            onOpenVersions = { navigateTo(ZalithRoute.VERSIONS) },
                            onOpenDownload = { navigateTo(ZalithRoute.DOWNLOAD) },
                            onOpenAccounts = { navigateTo(ZalithRoute.ACCOUNTS) },
                            onOpenMultiplayer = { navigateTo(ZalithRoute.MULTIPLAYER) },
                            onOpenSettings = { navigateTo(ZalithRoute.SETTINGS) },
                            onOpenControllerEditor = { repository.openControllerEditor(context) },
                            isRendererConfigurable = { repository.hasRendererConfig(it) },
                            onConfigureRenderer = { repository.openRendererConfigDialog(context, it) },
                            onOpenRendererAdvanced = { repository.openRendererAdvancedDialog(context) },
                            isHorizonSupported = remember(selectedVersion, versions, horizonEngines) {
                                repository.isHorizonSupportedVersion(selectedVersion)
                            },
                            horizonGameVersion = remember(selectedVersion, versions) {
                                repository.getHorizonGameVersion(selectedVersion)
                            },
                            horizonBackend = horizonBackend,
                            onSetHorizonBackend = { b ->
                                repository.setHorizonGraphicsBackend(b)
                                horizonBackend = repository.getHorizonGraphicsBackend()
                            },
                            onLaunchHorizon = {
                                val missing = repository.getMissingHorizonPlugin(selectedVersion)
                                if (missing != null) {
                                    horizonPluginError = null
                                    horizonPluginProgress = 0f
                                    missingHorizonPlugin = missing
                                } else {
                                    val gameVer = repository.getHorizonGameVersion(selectedVersion)
                                    val entry = if (!gameVer.isNullOrBlank()) {
                                        com.zalithfcl.horizon.HorizonEngineManager.findEntryForVersion(context, gameVer)
                                    } else null
                                    if (entry != null && com.zalithfcl.horizon.HorizonEngineManager.hasPluginUpdate(context, entry)) {
                                        horizonPluginError = null
                                        horizonPluginProgress = 0f
                                        missingHorizonPlugin = entry
                                    } else {
                                        repository.launchHorizon(context, horizonBackend, selectedVersion)
                                    }
                                }
                            }
                            )
                        }

                        ZalithRoute.VERSIONS -> VersionsScreen(
                            repository = repository,
                            profiles = profiles,
                            versions = versions,
                            renderers = renderers,
                            drivers = drivers,
                            javaVersions = javaVersions,
                            initialVersionSettingsId = pendingVersionSettingsId,
                            onClearInitialVersionSettings = { pendingVersionSettingsId = null },
                            onSelectVersion = { repository.selectVersion(it) },
                            onLaunchVersion = { id ->
                                repository.selectVersion(id)
                                repository.launchSelectedGame(context)
                            },
                            onRefresh = { repository.refreshVersionsAsync() },
                            onOpenDownload = { navigateTo(ZalithRoute.DOWNLOAD) },
                            onOpenDownloadMod = { mod ->
                                pendingDownloadModTarget = mod
                                navigateTo(ZalithRoute.DOWNLOAD)
                            }
                        )

                        ZalithRoute.DOWNLOAD -> DownloadScreen(
                            repository = repository,
                            selectedVersionName = selectedVersion,
                            installedVersions = versions,
                            initialModTarget = pendingDownloadModTarget,
                            onClearInitialModTarget = { pendingDownloadModTarget = null }
                        )

                        ZalithRoute.ACCOUNTS -> AccountsScreen(
                            accounts = accounts,
                            authlibServers = authlibServers,
                            oauthState = oauthState,
                            onSelectAccount = { repository.selectAccount(it) },
                            onAddOfflineAccount = { name, autoSync, source ->
                                repository.addOfflineAccount(name, autoSync, source)
                            },
                            onSyncOfflineSkin = { acc, queryName, source ->
                                repository.syncOfflineSkin(acc, queryName, source, silent = false)
                            },
                            onApplyLocalSkinUri = { acc, uri, isSlim ->
                                repository.applyOfflineLocalSkinUri(acc, uri, isSlim)
                            },
                            onResetOfflineSkin = { acc ->
                                repository.resetOfflineSkin(acc)
                            },
                            onRemoveAccount = { repository.removeAccount(it) },
                            onStartMicrosoftLogin = { repository.startMicrosoftOAuthLogin() },
                            onDismissOAuth = { repository.dismissOAuthState() },
                            onSaveOAuthClientId = { repository.saveCustomOAuthClientId(it) },
                            onOpenOAuthWebView = { repository.openOAuthWebView(context, it) },
                            onAddAuthlibServer = { repository.addAuthlibServer(it) },
                            onRemoveAuthlibServer = { repository.removeAuthlibServer(it) }
                        )

                        ZalithRoute.MULTIPLAYER -> MultiplayerScreen(
                            playerName = selectedAccount?.username
                        )

                        ZalithRoute.LOGS -> LogViewScreen(repository = repository)

                        ZalithRoute.SETTINGS -> SettingsScreen(
                            repository = repository,
                            settings = settings,
                            downloadSettings = downloadSettings,
                            profiles = profiles,
                            renderers = renderers,
                            drivers = drivers,
                            controllers = controllers,
                            javaVersions = javaVersions,
                            plugins = plugins,
                            uiPrefs = uiPrefs,
                            onUpdateGlobalSetting = { repository.updateGlobalSetting(it) },
                            onUpdateDownloadSettings = { vSrc, fSrc, auto, threads ->
                                repository.updateDownloadSettings(vSrc, fSrc, auto, threads)
                            },
                            onSelectProfile = { repository.selectProfile(it.raw) },
                            onSetPluginEnabled = { pkg, enabled -> repository.setPluginEnabled(pkg, enabled) },
                            onRefreshPlugins = { repository.refreshPlugins() },
                            onRemoveJava = { repository.removeJava(it) },
                            onUpdateUiPrefs = { repository.updateUiPrefs(it) },
                            onOpenControllerEditor = { repository.openControllerEditor(context) },
                            onOpenShell = { repository.openShellActivity(context) },
                            onOpenLogs = { navigateTo(ZalithRoute.LOGS) }
                        )
                    }
                }

                // Slide-in Task Drawer (mirrors Zalith2 TaskMenu backed by FCL DownloadManager)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isTaskDrawerOpen,
                    enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.34f)
                        .align(Alignment.CenterStart)
                        .padding(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tác vụ nền ($totalTaskCount)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { isTaskDrawerOpen = false }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                                }
                            }
                            if (downloadProgress in 0f..1f) {
                                LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                            } else if (hiddenTaskDialogs.isNotEmpty()) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            if (downloadTasks.isEmpty() && hiddenTaskDialogs.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(tr("Không có tác vụ đang chạy", "No active tasks"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(hiddenTaskDialogs, key = { "dlg_${it.id}" }) { entry ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    isTaskDrawerOpen = false
                                                    BackgroundTaskDialogs.restore(entry.dialog)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        entry.title.ifBlank { tr("Tiến trình đang chạy", "Running task") },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val subtitle = buildString {
                                                        append(tr("Đang chạy nền", "Running in background"))
                                                        if (entry.speedText.isNotBlank()) {
                                                            append(" • ")
                                                            append(entry.speedText)
                                                        }
                                                        append(tr(" • nhấn để mở", " • tap to open"))
                                                    }
                                                    Text(
                                                        subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(onClick = { entry.dialog.cancelTask() }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = tr("Hủy", "Cancel"), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                    items(downloadTasks, key = { "dl_${it.id}" }) { info ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { if (info.ready) info.installAction?.run() },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(info.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(if (info.ready) tr("Sẵn sàng - nhấn để cài", "Ready - tap to install") else tr("Đang tải...", "Downloading..."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                                IconButton(onClick = { info.executor.cancel() }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = tr("Hủy", "Cancel"), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        announcement?.let { msg ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { repository.dismissAnnouncement(msg.id, doNotShowAgain = false) },
                title = { Text(msg.title, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(msg.message, style = MaterialTheme.typography.bodyMedium)
                        val actUrl = msg.actionUrl
                        if (!actUrl.isNullOrBlank()) {
                            androidx.compose.material3.FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(actUrl)
                                            )
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(msg.actionText ?: tr("Xem chi tiết", "View details"))
                            }
                        }
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { repository.dismissAnnouncement(msg.id, doNotShowAgain = false) }
                    ) { Text(tr("Đóng", "Close")) }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = { repository.dismissAnnouncement(msg.id, doNotShowAgain = true) }
                    ) { Text(tr("Không hiện lại", "Don't show again")) }
                }
            )
        }

        startupUpdatePrompt?.let { info ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { startupUpdatePrompt = null },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(info.title, fontWeight = FontWeight.Bold)
                        Text(
                            text = tr("Phiên bản mới • ${info.versionTag}", "New version • ${info.versionTag}") + if (info.isPrerelease) tr(" • Bản xem trước", " • Pre-release") else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(info.notes, style = MaterialTheme.typography.bodySmall)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            repository.ignoreUpdateTag(info.channel, info.versionTag)
                            startupUpdatePrompt = null
                        }
                    ) { Text(tr("Bỏ qua", "Skip")) }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            startupUpdatePrompt = null
                            if (!info.apkDownloadUrl.isNullOrBlank()) {
                                repository.downloadAndInstallApk(context, info.apkDownloadUrl, info.title)
                            } else {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(info.pageUrl)
                                        )
                                    )
                                }
                            }
                        }
                    ) { Text(tr("Cập nhật", "Update")) }
                }
            )
        }
        val pluginPrompt = missingHorizonPlugin
        if (pluginPrompt != null) {
            val isPluginUpdate = com.zalithfcl.horizon.HorizonEngineManager.isPluginInstalled(context, pluginPrompt) &&
                com.zalithfcl.horizon.HorizonEngineManager.hasPluginUpdate(context, pluginPrompt)
            val installedVer = if (isPluginUpdate) {
                com.zalithfcl.horizon.HorizonEngineManager.getInstalledPluginVersion(context, pluginPrompt)
            } else null
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {
                    if (!horizonPluginDownloading) {
                        missingHorizonPlugin = null
                        horizonPluginError = null
                    }
                },
                title = {
                    Text(
                        if (isPluginUpdate) {
                            tr("Có bản cập nhật Plugin Horizon Rust", "Horizon Rust Plugin Update Available")
                        } else {
                            tr("Cần cài đặt Plugin Horizon Rust", "Horizon Rust Plugin Required")
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val sizeText = if (pluginPrompt.sizeMb > 0) " (~${pluginPrompt.sizeMb} MB)" else ""
                        Text(
                            if (isPluginUpdate) {
                                tr(
                                    "Plugin Horizon Engine cho MC ${pluginPrompt.mcVersion} có bản mới (${installedVer ?: "?"} → ${pluginPrompt.engineVersion})${sizeText}. Bạn có muốn cập nhật ngay không?",
                                    "A new Horizon Engine Plugin update for MC ${pluginPrompt.mcVersion} is available (${installedVer ?: "?"} → ${pluginPrompt.engineVersion})${sizeText}. Update now?"
                                )
                            } else {
                                tr(
                                    "Phiên bản Minecraft ${pluginPrompt.mcVersion} cần cài đặt Plugin Horizon Engine${sizeText} để khởi chạy. Bạn có muốn tải xuống và cài đặt ngay không?",
                                    "Minecraft ${pluginPrompt.mcVersion} requires the Horizon Engine Plugin${sizeText} to launch. Would you like to download and install it now?"
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (horizonPluginDownloading) {
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { horizonPluginProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                tr(
                                    "Đang tải xuống... ${(horizonPluginProgress * 100).toInt()}%",
                                    "Downloading... ${(horizonPluginProgress * 100).toInt()}%"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!horizonPluginError.isNullOrBlank()) {
                            Text(
                                tr("Lỗi: $horizonPluginError", "Error: $horizonPluginError"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        enabled = !horizonPluginDownloading,
                        onClick = {
                            missingHorizonPlugin = null
                            horizonPluginError = null
                            if (isPluginUpdate) {
                                repository.launchHorizon(context, repository.getHorizonGraphicsBackend(), selectedVersion)
                            }
                        }
                    ) { Text(if (isPluginUpdate) tr("Chạy ngay", "Launch anyway") else tr("Hủy", "Cancel")) }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        enabled = !horizonPluginDownloading,
                        onClick = {
                            horizonPluginDownloading = true
                            horizonPluginError = null
                            horizonPluginProgress = 0f
                            horizonPluginScope.launch {
                                val res = com.zalithfcl.horizon.HorizonEngineManager.downloadAndInstallPlugin(
                                    context = context,
                                    entry = pluginPrompt,
                                    onProgress = { p -> horizonPluginProgress = p }
                                )
                                horizonPluginDownloading = false
                                res.onSuccess {
                                    missingHorizonPlugin = null
                                }.onFailure { err ->
                                    horizonPluginError = err.message ?: err.javaClass.simpleName
                                }
                            }
                        }
                    ) { Text(tr("Xác nhận tải xuống", "Download & Install")) }
                }
            )
        }
    }
    }
}
