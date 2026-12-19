package com.zalithfcl.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.ui.screens.AccountsScreen
import com.zalithfcl.ui.screens.DownloadScreen
import com.zalithfcl.ui.screens.HomeScreen
import com.zalithfcl.ui.screens.SettingsScreen
import com.zalithfcl.ui.screens.VersionsScreen
import com.zalithfcl.ui.theme.ActionMenuSide

private enum class ZalithTab(val label: String, val icon: ImageVector) {
    HOME("Trang chủ", Icons.Rounded.Home),
    VERSIONS("Phiên bản", Icons.Rounded.Layers),
    DOWNLOAD("Tải về", Icons.Rounded.Download),
    ACCOUNTS("Tài khoản", Icons.Rounded.AccountCircle),
    SETTINGS("Cài đặt", Icons.Rounded.Settings)
}

@Composable
fun ZalithMainScreen(
    repository: FclBridgeRepository
) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(ZalithTab.HOME) }

    val uiPrefs by repository.uiPrefs.collectAsStateWithLifecycle()
    val versions by repository.versions.collectAsStateWithLifecycle()
    val accounts by repository.accounts.collectAsStateWithLifecycle()
    val selectedVersion by repository.selectedVersionName.collectAsStateWithLifecycle()
    val selectedAccount by repository.selectedAccount.collectAsStateWithLifecycle()
    val renderers by repository.renderers.collectAsStateWithLifecycle()
    val javaVersions by repository.javaVersions.collectAsStateWithLifecycle()
    val settings by repository.settings.collectAsStateWithLifecycle()

    val rendererLabel = remember(renderers, settings.rendererId) {
        renderers.firstOrNull { it.id == settings.rendererId }?.name ?: settings.rendererId
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            val rail: @Composable () -> Unit = {
                ZalithSideRail(
                    currentTab = currentTab,
                    onSelectTab = { currentTab = it },
                    onOpenClassicFcl = { repository.openClassicFclMain(context) }
                )
            }

            if (uiPrefs.actionMenuSide == ActionMenuSide.LEFT) {
                rail()
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currentTab.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Zalith2 × FCL",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(targetState = currentTab, label = "zalith_tab_crossfade") { tab ->
                        when (tab) {
                            ZalithTab.HOME -> HomeScreen(
                                selectedVersion = selectedVersion,
                                selectedAccount = selectedAccount,
                                versions = versions,
                                settings = settings,
                                rendererLabel = rendererLabel,
                                dataRootPath = repository.dataRootPath,
                                onSelectVersion = { repository.selectVersion(it) },
                                onLaunch = { repository.launchSelectedGame(context) },
                                onLaunchVersion = { id ->
                                    repository.selectVersion(id)
                                    repository.launchSelectedGame(context)
                                },
                                onOpenVersions = { currentTab = ZalithTab.VERSIONS },
                                onOpenDownload = { currentTab = ZalithTab.DOWNLOAD },
                                onOpenAccounts = { currentTab = ZalithTab.ACCOUNTS },
                                onOpenSettings = { currentTab = ZalithTab.SETTINGS },
                                onOpenClassicTools = { repository.openClassicFclMain(context) },
                                onOpenControllerEditor = { repository.openFclControllerEditor(context) }
                            )

                            ZalithTab.VERSIONS -> VersionsScreen(
                                versions = versions,
                                onSelectVersion = { repository.selectVersion(it) },
                                onLaunchVersion = { id ->
                                    repository.selectVersion(id)
                                    repository.launchSelectedGame(context)
                                },
                                onRefresh = { repository.refreshVersionsAsync() },
                                onOpenClassicDownload = { currentTab = ZalithTab.DOWNLOAD }
                            )

                            ZalithTab.DOWNLOAD -> DownloadScreen(
                                onOpenClassicFclDownload = { repository.openClassicFclMain(context) }
                            )

                            ZalithTab.ACCOUNTS -> AccountsScreen(
                                accounts = accounts,
                                onSelectAccount = { repository.selectAccount(it) },
                                onAddOfflineAccount = { repository.addOfflineAccount(it) },
                                onRemoveAccount = { repository.removeAccount(it) },
                                onOpenClassicLogin = { repository.openClassicFclMain(context) }
                            )

                            ZalithTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                renderers = renderers,
                                javaVersions = javaVersions,
                                uiPrefs = uiPrefs,
                                onUpdateGlobalSetting = { repository.updateGlobalSetting(it) },
                                onUpdateUiPrefs = { repository.updateUiPrefs(it) },
                                onOpenControllerEditor = { repository.openFclControllerEditor(context) },
                                onOpenClassicFcl = { repository.openClassicFclMain(context) }
                            )
                        }
                    }
                }
            }

            if (uiPrefs.actionMenuSide == ActionMenuSide.RIGHT) {
                rail()
            }
        }
    }
}

@Composable
private fun ZalithSideRail(
    currentTab: ZalithTab,
    onSelectTab: (ZalithTab) -> Unit,
    onOpenClassicFcl: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .padding(8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ZalithTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(onClick = onOpenClassicFcl) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = "Mở FCL gốc",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
