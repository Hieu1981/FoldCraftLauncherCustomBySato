package com.zalithfcl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mio.data.Renderer
import com.mio.plugin.DriverPlugin
import com.tungsten.fcl.setting.Controller
import com.tungsten.fcl.setting.DownloadSource
import com.tungsten.fcl.setting.VersionSetting
import com.tungsten.fclauncher.utils.FCLPath
import com.tungsten.fclcore.game.JavaVersion
import com.zalithfcl.bridge.DownloadSettingsSnapshot
import com.zalithfcl.bridge.PluginSummary
import com.zalithfcl.bridge.ProfileSummary
import com.zalithfcl.bridge.RuntimeSettingsSnapshot
import com.zalithfcl.bridge.UiPreferences
import com.zalithfcl.ui.theme.ActionMenuSide
import com.zalithfcl.ui.theme.ColorThemeType
import com.zalithfcl.ui.theme.primaryDark
import kotlin.math.roundToInt

private enum class SettingsTab(
    val title: String,
    val icon: ImageVector,
    val divisionBefore: Boolean = false
) {
    RENDERER("Renderer", Icons.Rounded.VideogameAsset),
    GAME("Trò chơi", Icons.Rounded.RocketLaunch),
    CONTROL("Điều khiển", Icons.Rounded.Gamepad),
    LAUNCHER("Giao diện", Icons.Rounded.Palette),
    FCL_DOWNLOAD("FCL: Tải về", Icons.Rounded.CloudDownload, divisionBefore = true),
    FCL_CHECKS("FCL: Kiểm tra", Icons.Rounded.BugReport),
    FCL_PLUGINS("FCL: Java/Plugin", Icons.Rounded.Extension),
    ABOUT("Thông tin", Icons.Rounded.Info, divisionBefore = true)
}

/**
 * Mirrors Zalith Launcher 2's SettingsScreen left NavigationRail layout,
 * grouping ALL FCL-specific capabilities cleanly into dedicated "FCL:" setting tabs
 * so the old FCL launcher UI is completely eliminated.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: RuntimeSettingsSnapshot,
    downloadSettings: DownloadSettingsSnapshot,
    profiles: List<ProfileSummary>,
    renderers: List<Renderer>,
    drivers: List<DriverPlugin.Driver>,
    controllers: List<Controller>,
    javaVersions: List<JavaVersion>,
    plugins: List<PluginSummary>,
    uiPrefs: UiPreferences,
    onUpdateGlobalSetting: (VersionSetting.() -> Unit) -> Unit,
    onUpdateDownloadSettings: (DownloadSource?, DownloadSource?, Boolean?, Int?) -> Unit,
    onSelectProfile: (ProfileSummary) -> Unit,
    onSetPluginEnabled: (String, Boolean) -> Unit,
    onRefreshPlugins: () -> Unit,
    onRemoveJava: (String) -> Unit,
    onUpdateUiPrefs: ((UiPreferences) -> UiPreferences) -> Unit,
    onOpenControllerEditor: () -> Unit,
    onOpenShell: () -> Unit,
    onOpenLogs: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(SettingsTab.RENDERER) }
    var javaArgsDraft by remember(settings.javaArgs) { mutableStateOf(settings.javaArgs) }
    var mcArgsDraft by remember(settings.minecraftArgs) { mutableStateOf(settings.minecraftArgs) }
    var serverIpDraft by remember(settings.serverIp) { mutableStateOf(settings.serverIp) }

    Row(modifier = Modifier.fillMaxSize()) {
        // Authentic Zalith2 Left NavigationRail with section dividers
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                if (tab.divisionBefore) {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(vertical = 6.dp)
                            .fillMaxWidth(0.5f)
                            .alpha(0.35f)
                    )
                }
                NavigationRailItem(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    icon = { Icon(tab.icon, contentDescription = tab.title) },
                    label = {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        // Right Content Panel (Zalith2 grouped rounded cards)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                SettingsTab.RENDERER -> {
                    SettingsSectionCard("Renderer đồ họa (FCL)") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            renderers.forEach { r ->
                                FilterChip(
                                    selected = settings.rendererId == r.id,
                                    onClick = { onUpdateGlobalSetting { renderer = r.id } },
                                    label = { Text(r.name) }
                                )
                            }
                        }
                    }

                    SettingsSectionCard("Vulkan Driver (FCL)") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            drivers.forEach { d ->
                                FilterChip(
                                    selected = settings.driverName == d.driver,
                                    onClick = { onUpdateGlobalSetting { driver = d.driver } },
                                    label = { Text("${d.driver} (${d.gpu})") }
                                )
                            }
                        }
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Dùng Vulkan Driver của hệ thống",
                            subtitle = "Bật nếu GPU hỗ trợ driver gốc tốt hơn Turnip",
                            checked = settings.vkDriverSystem,
                            onCheckedChange = { onUpdateGlobalSetting { isVKDriverSystem = it } }
                        )
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Bỏ qua kiểm tra tương thích Vulkan",
                            subtitle = "Khởi chạy trực tiếp không kiểm tra trước",
                            checked = settings.notCheckVulkan,
                            onCheckedChange = { onUpdateGlobalSetting { isNotCheckVulkan = it } }
                        )
                    }

                    SettingsSectionCard("Graphics Backend") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("default", "opengl", "vulkan").forEach { backend ->
                                FilterChip(
                                    selected = settings.graphicsBackend == backend,
                                    onClick = { onUpdateGlobalSetting { graphicsBackend = backend } },
                                    label = { Text(backend.uppercase()) }
                                )
                            }
                        }
                    }
                }

                SettingsTab.GAME -> {
                    SettingsSectionCard("Bộ nhớ RAM JVM") {
                        SettingSwitchRow(
                            title = "Tự động phân bổ RAM",
                            subtitle = "Để FCL tự chọn mức RAM an toàn cho máy",
                            checked = settings.autoMemory,
                            onCheckedChange = { onUpdateGlobalSetting { isAutoMemory = it } }
                        )
                        val ramRatio = if (settings.totalMemoryMb > 0) {
                            (settings.maxMemoryMb.toFloat() / settings.totalMemoryMb.toFloat()).coerceIn(0f, 1f)
                        } else 0.5f
                        Text(
                            "Đang cấp: ${settings.maxMemoryMb} MB / Tổng ${settings.totalMemoryMb} MB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { ramRatio },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                        )
                        if (!settings.autoMemory) {
                            val maxMemLimit = (settings.totalMemoryMb * 0.85f).coerceAtLeast(1024f)
                            Slider(
                                value = settings.maxMemoryMb.toFloat().coerceIn(512f, maxMemLimit),
                                onValueChange = { mb -> onUpdateGlobalSetting { maxMemory = (mb / 128f).roundToInt() * 128 } },
                                valueRange = 512f..maxMemLimit
                            )
                        }
                    }

                    SettingsSectionCard("Phiên bản Java mặc định") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.javaName == "Auto",
                                onClick = { onUpdateGlobalSetting { java = "Auto" } },
                                label = { Text("Auto (Khuyên dùng)") }
                            )
                            javaVersions.forEach { jv ->
                                FilterChip(
                                    selected = settings.javaName == jv.name,
                                    onClick = { onUpdateGlobalSetting { java = jv.name } },
                                    label = { Text(jv.name) }
                                )
                            }
                        }
                    }

                    SettingsSectionCard("Tham số & Kết nối nhanh") {
                        SettingSwitchRow(
                            title = "Cách ly thư mục phiên bản",
                            subtitle = "Mỗi bản MC có mods/saves/config riêng biệt",
                            checked = settings.isolateGameDir,
                            onCheckedChange = { onUpdateGlobalSetting { isIsolateGameDir = it } }
                        )
                        OutlinedTextField(
                            value = serverIpDraft,
                            onValueChange = { serverIpDraft = it; onUpdateGlobalSetting { serverIp = it } },
                            label = { Text("Tự động vào Server (IP:Port)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = javaArgsDraft,
                            onValueChange = { javaArgsDraft = it; onUpdateGlobalSetting { javaArgs = it } },
                            label = { Text("JVM Arguments tùy chỉnh") },
                            placeholder = { Text("-XX:+UseG1GC ...") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = mcArgsDraft,
                            onValueChange = { mcArgsDraft = it; onUpdateGlobalSetting { minecraftArgs = it } },
                            label = { Text("Minecraft Arguments tùy chỉnh") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                SettingsTab.CONTROL -> {
                    SettingsSectionCard("Bố cục điều khiển (FCL Native)") {
                        Text(
                            "Giữ 100% FPS trong game nhờ chạy trực tiếp trên lớp View/Canvas nguyên bản của Fold Craft Launcher.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            controllers.forEach { ctrl ->
                                FilterChip(
                                    selected = settings.controllerId == ctrl.id,
                                    onClick = { onUpdateGlobalSetting { controller = ctrl.id } },
                                    label = { Text(ctrl.name ?: ctrl.id) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(onClick = onOpenControllerEditor, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Mở trình chỉnh sửa nút bấm ảo")
                        }
                    }
                }

                SettingsTab.LAUNCHER -> {
                    SettingsSectionCard("Bảng màu Zalith Launcher 2") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorThemeType.entries.forEach { theme ->
                                val swatch = primaryDark.pick(theme)
                                FilterChip(
                                    selected = uiPrefs.colorTheme == theme,
                                    onClick = { onUpdateUiPrefs { it.copy(colorTheme = theme) } },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                    },
                                    label = { Text(theme.displayName) }
                                )
                            }
                        }
                    }

                    SettingsSectionCard("Hiển thị & Hành vi") {
                        SettingSwitchRow(
                            title = "Theo giao diện hệ thống",
                            subtitle = "Tự chuyển Sáng / Tối theo Android",
                            checked = uiPrefs.followSystemTheme,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(followSystemTheme = it) } }
                        )
                        if (!uiPrefs.followSystemTheme) {
                            HorizontalDivider()
                            SettingSwitchRow(
                                title = "Chế độ tối (Dark Mode)",
                                subtitle = "Tông tối kiểu Zalith 2",
                                checked = uiPrefs.darkTheme,
                                onCheckedChange = { onUpdateUiPrefs { p -> p.copy(darkTheme = it) } }
                            )
                        }
                        HorizontalDivider()
                        Text("Vị trí thanh ActionMenu (Trang chủ)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActionMenuSide.entries.forEach { side ->
                                FilterChip(
                                    selected = uiPrefs.actionMenuSide == side,
                                    onClick = { onUpdateUiPrefs { it.copy(actionMenuSide = side) } },
                                    label = { Text(side.label) }
                                )
                            }
                        }
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Tự đóng launcher sau khi vào game",
                            subtitle = "Giải phóng RAM nền khi chơi Minecraft",
                            checked = uiPrefs.autoExitLauncher,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(autoExitLauncher = it) } }
                        )
                    }
                }

                SettingsTab.FCL_DOWNLOAD -> {
                    SettingsSectionCard("Nguồn tải FCL (HMCL Core)") {
                        Text("Nguồn danh sách phiên bản", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DownloadSource.entries.forEach { src ->
                                FilterChip(
                                    selected = downloadSettings.versionListSource == src,
                                    onClick = { onUpdateDownloadSettings(src, null, null, null) },
                                    label = { Text(src.name) }
                                )
                            }
                        }
                        HorizontalDivider()
                        Text("Nguồn tải tệp game / thư viện", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DownloadSource.entries.forEach { src ->
                                FilterChip(
                                    selected = downloadSettings.fileDownloadSource == src,
                                    onClick = { onUpdateDownloadSettings(null, src, null, null) },
                                    label = { Text(src.name) }
                                )
                            }
                        }
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Tự động số luồng tải",
                            subtitle = "Mặc định FCL tự tối ưu theo tốc độ mạng",
                            checked = downloadSettings.autoDownloadThreads,
                            onCheckedChange = { onUpdateDownloadSettings(null, null, it, null) }
                        )
                        if (!downloadSettings.autoDownloadThreads) {
                            Text("Số luồng tải: ${downloadSettings.downloadThreads}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Slider(
                                value = downloadSettings.downloadThreads.toFloat().coerceIn(4f, 128f),
                                onValueChange = { onUpdateDownloadSettings(null, null, null, it.roundToInt()) },
                                valueRange = 4f..128f
                            )
                        }
                    }

                    SettingsSectionCard("Thư mục game (Profiles)") {
                        profiles.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectProfile(p) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = if (p.isSelected) FontWeight.Bold else FontWeight.Normal)
                                    Text(p.gameDir, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (p.isSelected) Text("Đang dùng", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                SettingsTab.FCL_CHECKS -> {
                    SettingsSectionCard("Kiểm tra trước khi khởi chạy (FCL)") {
                        SettingSwitchRow("Bỏ qua kiểm tra tệp game", "Vào game nhanh hơn khi đã đủ assets/libraries", settings.notCheckGame) { onUpdateGlobalSetting { isNotCheckGame = it } }
                        HorizontalDivider()
                        SettingSwitchRow("Bỏ qua kiểm tra JVM", "Không cảnh báo phiên bản Java không khớp", settings.notCheckJVM) { onUpdateGlobalSetting { isNotCheckJVM = it } }
                        HorizontalDivider()
                        SettingSwitchRow("Bỏ qua kiểm tra Mod", "Tắt cảnh báo xung đột Mod của FCL", settings.notCheckMod) { onUpdateGlobalSetting { isNotCheckMod = it } }
                        HorizontalDivider()
                        SettingSwitchRow("Bỏ qua khôi phục Modpack", "Không tự khôi phục file modpack bị thiếu", settings.notRestoreModpack) { onUpdateGlobalSetting { isNotRestoreModpack = it } }
                        HorizontalDivider()
                        SettingSwitchRow("Bật log debug chi tiết", "Ghi log sâu hơn để chẩn đoán lỗi", settings.debugLog) { onUpdateGlobalSetting { isDebugLog = it } }
                    }

                    SettingsSectionCard("Công cụ chẩn đoán") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton(onClick = onOpenLogs, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Xem Log Game")
                            }
                            FilledTonalButton(onClick = onOpenShell, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Mở Shell FCL")
                            }
                        }
                    }
                }

                SettingsTab.FCL_PLUGINS -> {
                    SettingsSectionCard("Java Runtimes đã cài (${javaVersions.size})") {
                        javaVersions.forEach { jv ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(jv.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("Java ${jv.versionName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (jv.name != "Auto") {
                                    IconButton(onClick = { onRemoveJava(jv.name) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa Java", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    SettingsSectionCard("Renderer / Driver Plugins (${plugins.size})") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            FilledTonalButton(onClick = onRefreshPlugins, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Quét lại")
                            }
                        }
                        if (plugins.isEmpty()) {
                            Text("Chưa cài plugin Renderer/Driver ngoài nào.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            plugins.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.label} (${p.versionName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("${p.typesLabel} • ${p.packageName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Switch(checked = p.enabled, onCheckedChange = { onSetPluginEnabled(p.packageName, it) })
                                }
                            }
                        }
                    }
                }

                SettingsTab.ABOUT -> {
                    SettingsSectionCard("Zalith Launcher 2 UI × FCL Core") {
                        InfoLine("Package Name", "com.movtery.zalithlauncher")
                        InfoLine("Kiến trúc", "100% Jetpack Compose UI (Zalith 2) + 100% Nhân FCL (JVMActivity / fclcore / fclauncher / control)")
                        InfoLine("Game chung (Zalith2 path)", FCLPath.SHARED_COMMON_DIR ?: "-")
                        InfoLine("Game riêng tư", FCLPath.PRIVATE_COMMON_DIR ?: "-")
                        InfoLine("Control Layouts", FCLPath.CONTROLLER_DIR ?: "-")
                        InfoLine("Logs", FCLPath.LOG_DIR ?: "-")
                        InfoLine("Skins", FCLPath.SKIN_DIR ?: "-")
                        InfoLine("Giấy phép", "GNU General Public License v3.0 (GPL-3.0)")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
