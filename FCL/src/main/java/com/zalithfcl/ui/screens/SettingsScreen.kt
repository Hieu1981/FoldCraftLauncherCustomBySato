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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mio.data.Renderer
import com.mio.plugin.DriverPlugin
import com.tungsten.fcl.BuildConfig
import com.tungsten.fcl.setting.Controller
import com.tungsten.fcl.setting.DownloadSource
import com.tungsten.fcl.setting.VersionSetting
import com.tungsten.fclauncher.utils.FCLPath
import com.tungsten.fclcore.game.JavaVersion
import com.tungsten.fcllibrary.component.FCLActivity
import com.tungsten.fcllibrary.util.UiScale
import com.zalithfcl.bridge.DownloadSettingsSnapshot
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.PluginSummary
import com.zalithfcl.bridge.ProfileSummary
import com.zalithfcl.bridge.RuntimeSettingsSnapshot
import com.zalithfcl.bridge.UiPreferences
import com.zalithfcl.bridge.UpdateChannel
import com.zalithfcl.bridge.UpdateCheckResult
import com.zalithfcl.ui.i18n.tr
import com.zalithfcl.ui.theme.ActionMenuSide
import com.zalithfcl.ui.theme.ColorThemeType
import com.zalithfcl.ui.theme.primaryDark
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsTab(
    val title: String,
    val titleEn: String,
    val icon: ImageVector,
    val divisionBefore: Boolean = false
) {
    RENDERER("Renderer", "Renderer", Icons.Rounded.VideogameAsset),
    GAME("Trò chơi", "Game", Icons.Rounded.RocketLaunch),
    CONTROL("Điều khiển", "Controls", Icons.Rounded.Gamepad),
    LAUNCHER("Giao diện", "Appearance", Icons.Rounded.Palette),
    FCL_DOWNLOAD("FCL: Tải về", "FCL: Download", Icons.Rounded.CloudDownload, divisionBefore = true),
    FCL_CHECKS("FCL: Kiểm tra", "FCL: Checks", Icons.Rounded.BugReport),
    FCL_PLUGINS("FCL: Java/Plugin", "FCL: Java/Plugin", Icons.Rounded.Extension),
    ABOUT("Thông tin", "About", Icons.Rounded.Info, divisionBefore = true)
}

private val fclLanguages = listOf(
    0 to "Tiếng Việt",
    1 to "English"
)

/**
 * Mirrors Zalith Launcher 2's sleek left NavigationRail (fixed 108dp width so the
 * content area fills the rest of the screen cleanly) with ALL original FCL toggles
 * and editors grouped neatly into the FCL tabs without duplicating Zalith2 theme controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repository: FclBridgeRepository,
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(SettingsTab.RENDERER) }
    var javaArgsDraft by remember(settings.javaArgs) { mutableStateOf(settings.javaArgs) }
    var mcArgsDraft by remember(settings.minecraftArgs) { mutableStateOf(settings.minecraftArgs) }
    var serverIpDraft by remember(settings.serverIp) { mutableStateOf(settings.serverIp) }
    var vulkanCheckResult by remember { mutableStateOf<String?>(null) }
    var checkingVulkan by remember { mutableStateOf(false) }
    var hasCursor by remember { mutableStateOf(repository.hasCustomCursor()) }
    val hasLightBg = remember(uiPrefs.bgVersion) { repository.hasLightBackground() }
    val hasDarkBg = remember(uiPrefs.bgVersion) { repository.hasDarkBackground() }
    val hasVideoBg = remember(uiPrefs.bgVersion) { repository.hasVideoBackground() }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var editProfileTarget by remember { mutableStateOf<ProfileSummary?>(null) }
    var profileNameDraft by remember { mutableStateOf("") }
    var profilePathDraft by remember { mutableStateOf("") }
    var checkingChannel by remember { mutableStateOf<UpdateChannel?>(null) }
    var updateDialogResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Row(modifier = Modifier.fillMaxSize()) {
        // Fixed-width Zalith2 NavigationRail (prevents HorizontalDivider from stretching rail to 50%)
        Column(
            modifier = Modifier
                .width(108.dp)
                .fillMaxHeight()
                .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                if (tab.divisionBefore) {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(vertical = 6.dp)
                            .width(52.dp)
                            .alpha(0.35f)
                    )
                }
                NavigationRailItem(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    icon = { Icon(tab.icon, contentDescription = tr(tab.title, tab.titleEn), modifier = Modifier.size(20.dp)) },
                    label = {
                        Text(
                            text = tr(tab.title, tab.titleEn),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        // Right Content Panel (fills remaining ~88% of screen width cleanly)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                SettingsTab.RENDERER -> {
                    SettingsSectionCard("Renderer đồ họa (FCL)") {
                        val selectedRendererObj = renderers.firstOrNull { it.id == settings.rendererId }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            renderers.forEach { r ->
                                val configurable = repository.hasRendererConfig(r)
                                val chipLabel = if (r.source.isNotBlank()) "${r.name} (${r.source})" else r.name
                                FilterChip(
                                    selected = settings.rendererId == r.id,
                                    onClick = { onUpdateGlobalSetting { renderer = r.id } },
                                    trailingIcon = if (configurable) {
                                        {
                                            Icon(
                                                Icons.Rounded.Settings,
                                                contentDescription = "Hỗ trợ tùy chỉnh",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(chipLabel) }
                                )
                            }
                        }
                        if (selectedRendererObj != null && repository.hasRendererConfig(selectedRendererObj)) {
                            val selectedLabel = if (selectedRendererObj.source.isNotBlank()) {
                                "${selectedRendererObj.name} (${selectedRendererObj.source})"
                            } else {
                                "${selectedRendererObj.name} (Tích hợp)"
                            }
                            HorizontalDivider()
                            FilledTonalButton(
                                onClick = { repository.openRendererConfigDialog(context, selectedRendererObj) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cài đặt $selectedLabel")
                            }
                        }
                        HorizontalDivider()
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { repository.openRendererAdvancedDialog(context) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Nâng cao (SFPEW)")
                            }
                            OutlinedButton(
                                onClick = { repository.refreshRenderers(context) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Làm mới")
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
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                enabled = !checkingVulkan,
                                onClick = {
                                    scope.launch {
                                        checkingVulkan = true
                                        vulkanCheckResult = repository.checkVulkan()
                                        checkingVulkan = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (checkingVulkan) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Text("Kiểm tra Vulkan")
                            }
                            vulkanCheckResult?.let { res ->
                                Text(res, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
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
                            "RAM tối đa: ${settings.maxMemoryMb} MB / Tổng ${settings.totalMemoryMb} MB",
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
                            HorizontalDivider()
                            val minEnabled = settings.minMemoryMb > 0
                            SettingSwitchRow(
                                title = "Đặt RAM tối thiểu (Xms)",
                                subtitle = if (minEnabled) "${settings.minMemoryMb} MB" else "Không đặt cố định",
                                checked = minEnabled,
                                onCheckedChange = { on ->
                                    onUpdateGlobalSetting { minMemory = if (on) (settings.maxMemoryMb / 2).coerceAtLeast(256) else null }
                                }
                            )
                            if (minEnabled) {
                                val minUpper = settings.maxMemoryMb.toFloat().coerceAtLeast(512f)
                                Slider(
                                    value = settings.minMemoryMb.toFloat().coerceIn(256f, minUpper),
                                    onValueChange = { mb -> onUpdateGlobalSetting { minMemory = (mb / 128f).roundToInt() * 128 } },
                                    valueRange = 256f..minUpper
                                )
                            }
                        }
                    }

                    SettingsSectionCard("Phiên bản Java mặc định") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.javaName == "Auto",
                                onClick = { onUpdateGlobalSetting { java = "Auto" } },
                                label = { Text("Auto (Khuyên dùng)") }
                            )
                            javaVersions.filter { !it.name.equals("Auto", ignoreCase = true) }.forEach { jv ->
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

                    SettingsSectionCard("Tùy chọn nhập liệu & Con trỏ FCL") {
                        Text(
                            "Độ rung khi nhấn nút ảo: ${uiPrefs.vibrationDuration} ms",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = uiPrefs.vibrationDuration.toFloat().coerceIn(0f, 200f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(vibrationDuration = v.roundToInt()) } },
                            valueRange = 0f..200f
                        )
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Tắt nhập liệu toàn màn hình (IME)",
                            subtitle = "Dành cho mod TouchController hoặc một số máy lỗi bàn phím ảo",
                            checked = uiPrefs.disableFullscreenInput,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(disableFullscreenInput = it) } }
                        )
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Cho phép chụp ảnh màn hình trong game",
                            subtitle = "Tắt cờ bảo vệ cửa sổ khi đang chơi",
                            checked = uiPrefs.allowScreenshots,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(allowScreenshots = it) } }
                        )
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                if (hasCursor) "Đang dùng con trỏ tùy chỉnh" else "Đang dùng con trỏ mặc định",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            val act = context as? FCLActivity
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickCustomCursor(act) { hasCursor = repository.hasCustomCursor() } },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Chọn PNG/GIF") }
                            }
                            if (hasCursor) {
                                OutlinedButton(
                                    onClick = {
                                        repository.resetCustomCursor()
                                        hasCursor = repository.hasCustomCursor()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Mặc định") }
                            }
                        }
                    }
                }

                SettingsTab.LAUNCHER -> {
                    SettingsSectionCard("Hình nền, Video nền & Độ mờ") {
                        val act = context as? FCLActivity
                        Text(
                            "Ưu tiên phát video nền nếu có; nếu không sẽ dùng ảnh nền theo chế độ Sáng/Tối. Video tự tạm dừng khi vào game.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Light Background
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                if (hasLightBg) "Ảnh nền sáng: Đã đặt" else "Ảnh nền sáng: Mặc định",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundImage(act, isDark = false) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Chọn") }
                            }
                            if (hasLightBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundImage(isDark = false) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Xóa") }
                            }
                        }
                        // Dark Background
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                if (hasDarkBg) "Ảnh nền tối: Đã đặt" else "Ảnh nền tối: Mặc định",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundImage(act, isDark = true) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Chọn") }
                            }
                            if (hasDarkBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundImage(isDark = true) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Xóa") }
                            }
                        }
                        // Video Live Background
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text(
                                if (hasVideoBg) "Video nền (mp4/mkv/webm): Đã đặt" else "Video nền: Chưa đặt",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundVideo(act) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Chọn") }
                            }
                            if (hasVideoBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundVideo() },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Xóa") }
                            }
                        }
                        HorizontalDivider()
                        if (hasVideoBg) {
                            Text("Âm lượng video nền: ${uiPrefs.videoBackgroundVolume}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = uiPrefs.videoBackgroundVolume.toFloat().coerceIn(0f, 100f),
                                onValueChange = { v -> onUpdateUiPrefs { it.copy(videoBackgroundVolume = v.roundToInt()) } },
                                valueRange = 0f..100f
                            )
                        }
                        Text("Độ mờ lớp phủ nền (Opacity): ${uiPrefs.backgroundOpacity}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.backgroundOpacity.toFloat().coerceIn(0f, 100f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(backgroundOpacity = v.roundToInt()) } },
                            valueRange = 0f..100f
                        )
                        Text("Độ mờ nhòe ảnh/video nền (Blur): ${uiPrefs.backgroundBlur} dp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.backgroundBlur.toFloat().coerceIn(0f, 25f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(backgroundBlur = v.roundToInt()) } },
                            valueRange = 0f..25f
                        )
                        Text("Độ đậm thẻ giao diện (Card Alpha): ${uiPrefs.cardOpacity}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.cardOpacity.toFloat().coerceIn(20f, 100f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(cardOpacity = v.roundToInt()) } },
                            valueRange = 20f..100f
                        )
                        Text("Tốc độ hiệu ứng FCL: ${uiPrefs.animationSpeed}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.animationSpeed.toFloat().coerceIn(0f, 10f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(animationSpeed = v.roundToInt()) } },
                            valueRange = 0f..10f,
                            steps = 9
                        )
                    }

                    SettingsSectionCard("Bảng màu Fold Craft Launcher") {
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

                    SettingsSectionCard("Màn hình, Phần khuyết (Notch) & Hành vi") {
                        SettingSwitchRow(
                            title = "Bỏ qua phần khuyết màn hình (Tràn viền)",
                            subtitle = "Xóa viền đen cạnh camera nốt ruồi / tai thỏ (áp dụng cả khi vào game)",
                            checked = uiPrefs.ignoreCutout,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(ignoreCutout = it) } }
                        )
                        if (uiPrefs.ignoreCutout) {
                            HorizontalDivider()
                            SettingSwitchRow(
                                title = "Chừa lề an toàn tránh camera",
                                subtitle = "Đẩy nội dung vào trong nếu nút bị nốt ruồi che mất",
                                checked = uiPrefs.padForCutout,
                                onCheckedChange = { onUpdateUiPrefs { p -> p.copy(padForCutout = it) } }
                            )
                        }
                        HorizontalDivider()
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

                    SettingsSectionCard("Tỉ lệ & Ngôn ngữ FCL (khởi động lại app để áp dụng)") {
                        Text("Tỉ lệ giao diện (UiScale)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UiScale.SCALES.forEach { sc ->
                                FilterChip(
                                    selected = uiPrefs.uiScale == sc,
                                    onClick = { onUpdateUiPrefs { it.copy(uiScale = sc) } },
                                    label = { Text("$sc%") }
                                )
                            }
                        }
                        HorizontalDivider()
                        Text(tr("Ngôn ngữ", "Language"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            tr(
                                "Áp dụng cho giao diện Zalith 2 và tài nguyên FCL (Tiếng Việt / English).",
                                "Applies to both Zalith 2 UI and FCL resources (Vietnamese / English)."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            fclLanguages.forEach { (idx, name) ->
                                FilterChip(
                                    selected = uiPrefs.languageIndex == idx,
                                    onClick = {
                                        if (uiPrefs.languageIndex != idx) {
                                            onUpdateUiPrefs { it.copy(languageIndex = idx) }
                                            (context as? android.app.Activity)?.let { act ->
                                                runCatching { com.tungsten.fcllibrary.util.LocaleUtils.changeLanguage(act, idx) }
                                                act.recreate()
                                            }
                                        }
                                    },
                                    label = { Text(name) }
                                )
                            }
                        }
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

                    SettingsSectionCard("Đường dẫn thư mục game tùy chỉnh (Profiles)") {
                        Text(
                            "Bạn có thể thêm, sửa hoặc chọn bất kỳ thư mục .minecraft nào trên bộ nhớ máy (kể cả thư mục Zalith2 hoặc FCL cũ).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        profiles.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectProfile(p) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (p.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (p.isSelected) "${p.name} (Đang dùng)" else p.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (p.isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (p.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(p.gameDir, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    editProfileTarget = p
                                    profileNameDraft = p.name
                                    profilePathDraft = p.gameDir
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Sửa đường dẫn", modifier = Modifier.size(18.dp))
                                }
                                if (profiles.size > 1) {
                                    IconButton(onClick = { repository.removeProfile(p.raw) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa Profile", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                profileNameDraft = ""
                                profilePathDraft = "/storage/emulated/0/"
                                showAddProfileDialog = true
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Thêm thư mục game tùy chỉnh")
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
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = "Tắt mô hình Skin 3D",
                            subtitle = "Giảm tải GPU/CPU trên máy yếu (closeSkinModel)",
                            checked = uiPrefs.closeSkinModel,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(closeSkinModel = it) } }
                        )
                    }

                    SettingsSectionCard("Bảo trì, Log & Cập nhật FCL") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onOpenLogs, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Xem Log Game")
                            }
                            FilledTonalButton(onClick = { repository.exportLauncherLog() }, shape = RoundedCornerShape(14.dp)) {
                                Text("Xuất Log Launcher")
                            }
                            FilledTonalButton(onClick = { repository.clearModCache() }, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Xóa cache Mod")
                            }
                            FilledTonalButton(onClick = onOpenShell, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Mở Shell FCL")
                            }
                            Button(
                                enabled = checkingChannel == null,
                                onClick = {
                                    scope.launch {
                                        checkingChannel = UpdateChannel.CUSTOM_MOD
                                        val res = repository.checkUpdateChannel(UpdateChannel.CUSTOM_MOD, respectIgnored = false)
                                        checkingChannel = null
                                        res.onSuccess { r ->
                                            if (r != null) updateDialogResult = r
                                            else android.widget.Toast.makeText(context, "Bản mod hiện đã mới nhất (${BuildConfig.VERSION_NAME}) hoặc chưa có Release mới.", android.widget.Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            android.widget.Toast.makeText(context, "Lỗi kiểm tra bản mod: ${err.message}", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (checkingChannel == UpdateChannel.CUSTOM_MOD) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                else Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Kiểm tra cập nhật thủ công")
                            }
                            OutlinedButton(onClick = { repository.showChangelog() }, shape = RoundedCornerShape(14.dp)) {
                                Text("Xem Changelog FCL")
                            }
                        }
                        HorizontalDivider()
                        Text("Sao lưu & Khôi phục cài đặt FCL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Xuất/nhập toàn bộ cài đặt giao diện, ngôn ngữ, Horizon và config.json dưới dạng tệp .json.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val exportSettingsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
                        ) { uri ->
                            if (uri == null) return@rememberLauncherForActivityResult
                            runCatching {
                                val json = repository.buildSettingsBackupJson()
                                context.contentResolver.openOutputStream(uri)?.use { out ->
                                    out.write(json.toByteArray(Charsets.UTF_8))
                                } ?: error("Không thể ghi tệp")
                                android.widget.Toast.makeText(context, "Đã xuất bản sao lưu cài đặt", android.widget.Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                android.widget.Toast.makeText(context, "Lỗi xuất cài đặt: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                        val importSettingsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri == null) return@rememberLauncherForActivityResult
                            runCatching {
                                val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                                    ?: error("Không thể đọc tệp")
                                val res = repository.restoreSettingsBackupJson(json)
                                res.onSuccess { count ->
                                    android.widget.Toast.makeText(context, "Đã khôi phục $count mục cài đặt", android.widget.Toast.LENGTH_SHORT).show()
                                    (context as? android.app.Activity)?.recreate()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(context, "Lỗi nhập cài đặt: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }.onFailure { err ->
                                android.widget.Toast.makeText(context, "Lỗi đọc tệp: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { exportSettingsLauncher.launch("fcl-settings-backup.json") },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Xuất cài đặt (.json)")
                            }
                            OutlinedButton(
                                onClick = { importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Nhập cài đặt (.json)")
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
                                val configurable = p.enabled && repository.hasPluginConfig(p.packageName)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.label} (${p.versionName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("${p.typesLabel} • ${p.packageName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (configurable) {
                                        IconButton(onClick = { repository.openPluginConfigDialog(context, p.packageName, p.label) }) {
                                            Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt ${p.label}", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Switch(checked = p.enabled, onCheckedChange = { onSetPluginEnabled(p.packageName, it) })
                                }
                            }
                        }
                    }
                }

                SettingsTab.ABOUT -> {
                    SettingsSectionCard("Fold Craft Launcher") {
                        InfoLine(tr("Người thực hiện chỉnh sửa UI", "UI Mod Author"), "Ikawa_Sato")
                        InfoLine(tr("Phiên bản chỉnh sửa", "Mod Version"), BuildConfig.VERSION_NAME)
                        InfoLine(tr("Phiên bản UI Zalith 2", "Zalith 2 UI Version"), "2.9.3")
                        InfoLine(tr("Phiên bản nhân FCL", "FCL Core Version"), "1.3.5.4")
                        InfoLine(tr("Package Name (đang cài)", "Package Name"), context.packageName)
                        InfoLine(tr("Kiến trúc", "Architecture"), tr("Giao diện Zalith 2 (Jetpack Compose) + Nhân FCL", "Zalith 2 UI (Jetpack Compose) + FCL Core"))
                        InfoLine(tr("Thư mục game chung", "Shared Game Dir"), FCLPath.SHARED_COMMON_DIR ?: "-")
                        InfoLine(tr("Game riêng tư", "Private Game Dir"), FCLPath.PRIVATE_COMMON_DIR ?: "-")
                        InfoLine("Control Layouts", FCLPath.CONTROLLER_DIR ?: "-")
                        InfoLine("Logs", FCLPath.LOG_DIR ?: "-")
                        InfoLine("Skins", FCLPath.SKIN_DIR ?: "-")
                        InfoLine(tr("Giấy phép", "License"), "GNU General Public License v3.0 (GPL-3.0)")
                    }
                }
            }
        }
    }

    if (showAddProfileDialog || editProfileTarget != null) {
        val editing = editProfileTarget
        val act = context as? FCLActivity
        AlertDialog(
            onDismissRequest = {
                showAddProfileDialog = false
                editProfileTarget = null
            },
            title = { Text(if (editing != null) "Sửa thư mục game" else "Thêm thư mục game tùy chỉnh") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileNameDraft,
                        onValueChange = { profileNameDraft = it },
                        label = { Text("Tên Profile") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = profilePathDraft,
                            onValueChange = { profilePathDraft = it },
                            label = { Text("Đường dẫn .minecraft") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        if (act != null) {
                            IconButton(onClick = {
                                repository.pickDirectory(act) { picked ->
                                    profilePathDraft = if (picked.startsWith("file://")) {
                                        android.net.Uri.parse(picked).path ?: picked
                                    } else picked
                                }
                            }) {
                                Icon(Icons.Rounded.Folder, contentDescription = "Chọn thư mục")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { profilePathDraft = "/storage/emulated/0/FCL/.minecraft" }) {
                            Text("FCL cũ")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ok = if (editing != null) {
                        repository.updateProfile(editing.raw, profileNameDraft, profilePathDraft)
                    } else {
                        repository.addProfile(profileNameDraft, profilePathDraft)
                    }
                    if (ok) {
                        showAddProfileDialog = false
                        editProfileTarget = null
                    }
                }) { Text(if (editing != null) "Lưu" else "Thêm") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddProfileDialog = false
                    editProfileTarget = null
                }) { Text("Hủy") }
            }
        )
    }

    updateDialogResult?.let { info ->
        val isCustomMod = info.channel == UpdateChannel.CUSTOM_MOD
        val actionLabel = if (isCustomMod) "Cập nhật" else "Tải xuống"
        val channelLabel = when (info.channel) {
            UpdateChannel.ZALITH2 -> "Zalith Launcher 2"
            UpdateChannel.FCL_ORIGINAL -> "Fold Craft Launcher gốc"
            UpdateChannel.CUSTOM_MOD -> "Bản mod (Ikawa_Sato)"
        }
        AlertDialog(
            onDismissRequest = { updateDialogResult = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(info.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = buildString {
                            append(channelLabel)
                            append(" • ")
                            append(info.versionTag)
                            if (info.isPrerelease) append(" • Bản xem trước")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(info.notes, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    updateDialogResult = null
                    if (isCustomMod && !info.apkDownloadUrl.isNullOrBlank()) {
                        repository.downloadAndInstallApk(context, info.apkDownloadUrl, info.title)
                    } else {
                        val url = info.apkDownloadUrl ?: info.pageUrl
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                            )
                        }
                    }
                }) { Text(actionLabel) }
            },
            dismissButton = {
                TextButton(onClick = {
                    repository.ignoreUpdateTag(info.channel, info.versionTag)
                    updateDialogResult = null
                }) { Text("Bỏ qua") }
            }
        )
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
