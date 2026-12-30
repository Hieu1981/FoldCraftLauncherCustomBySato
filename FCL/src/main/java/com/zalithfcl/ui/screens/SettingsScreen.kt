package com.zalithfcl.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
import com.zalithfcl.ui.i18n.UiI18n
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
                    SettingsSectionCard(tr("Backend đồ họa (Game gốc & Horizon Rust)", "Graphics Backend (Vanilla & Horizon Rust)")) {
                        Text(
                            tr(
                                "Dùng chung cho cả Minecraft gốc (26+) và Horizon Rust.",
                                "Shared for both vanilla Minecraft (26+) and Horizon Rust."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("default", "opengl", "vulkan").forEach { backend ->
                                FilterChip(
                                    selected = settings.graphicsBackend == backend,
                                    onClick = {
                                        onUpdateGlobalSetting { graphicsBackend = backend }
                                        if (backend == "opengl") {
                                            repository.setHorizonGraphicsBackend("gl")
                                        } else if (backend == "vulkan") {
                                            repository.setHorizonGraphicsBackend("vulkan")
                                        }
                                    },
                                    label = { Text(backend.uppercase()) }
                                )
                            }
                        }
                    }

                    if (settings.graphicsBackend == "opengl") {
                        SettingsSectionCard(tr("Renderer đồ họa (FCL)", "Graphics Renderer (FCL)")) {
                            Text(
                                tr(
                                    "Không khả dụng với Horizon Rust (Horizon dùng bộ dựng wgpu riêng).",
                                    "Not available with Horizon Rust (Horizon uses its own wgpu renderer)."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                                    contentDescription = tr("Hỗ trợ tùy chỉnh", "Configurable"),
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
                                    tr("${selectedRendererObj.name} (Tích hợp)", "${selectedRendererObj.name} (Built-in)")
                                }
                                HorizontalDivider()
                                FilledTonalButton(
                                    onClick = { repository.openRendererConfigDialog(context, selectedRendererObj) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Cài đặt $selectedLabel", "Configure $selectedLabel"))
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
                                    Text(tr("Nâng cao (SFPEW)", "Advanced (SFPEW)"))
                                }
                                OutlinedButton(
                                    onClick = { repository.refreshRenderers(context) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("Làm mới", "Refresh"))
                                }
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
                            title = tr("Dùng Vulkan Driver của hệ thống", "Use system Vulkan driver"),
                            subtitle = tr("Bật nếu GPU hỗ trợ driver gốc tốt hơn Turnip", "Enable if stock driver works better than Turnip"),
                            checked = settings.vkDriverSystem,
                            onCheckedChange = { onUpdateGlobalSetting { isVKDriverSystem = it } }
                        )
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = tr("Bỏ qua kiểm tra tương thích Vulkan", "Skip Vulkan compatibility check"),
                            subtitle = tr("Khởi chạy trực tiếp không kiểm tra trước", "Launch directly without pre-check"),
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
                                else Text(tr("Kiểm tra Vulkan", "Check Vulkan"))
                            }
                            vulkanCheckResult?.let { res ->
                                Text(res, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                SettingsTab.GAME -> {
                    SettingsSectionCard(tr("Bộ nhớ RAM JVM", "JVM Memory (RAM)")) {
                        SettingSwitchRow(
                            title = tr("Tự động phân bổ RAM", "Auto memory allocation"),
                            subtitle = tr("Để FCL tự chọn mức RAM an toàn cho máy", "Let FCL pick a safe RAM size"),
                            checked = settings.autoMemory,
                            onCheckedChange = { onUpdateGlobalSetting { isAutoMemory = it } }
                        )
                        val ramRatio = if (settings.totalMemoryMb > 0) {
                            (settings.maxMemoryMb.toFloat() / settings.totalMemoryMb.toFloat()).coerceIn(0f, 1f)
                        } else 0.5f
                        Text(
                            tr("RAM tối đa: ${settings.maxMemoryMb} MB / Tổng ${settings.totalMemoryMb} MB", "Max RAM: ${settings.maxMemoryMb} MB / Total ${settings.totalMemoryMb} MB"),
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
                                title = tr("Đặt RAM tối thiểu (Xms)", "Set minimum RAM (Xms)"),
                                subtitle = if (minEnabled) "${settings.minMemoryMb} MB" else tr("Không đặt cố định", "Not fixed"),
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

                    SettingsSectionCard(tr("Phiên bản Java mặc định", "Default Java Runtime")) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.javaName == "Auto",
                                onClick = { onUpdateGlobalSetting { java = "Auto" } },
                                label = { Text(tr("Auto (Khuyên dùng)", "Auto (Recommended)")) }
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

                    SettingsSectionCard(tr("Tham số & Kết nối nhanh", "Arguments & Quick Connect")) {
                        SettingSwitchRow(
                            title = tr("Cách ly thư mục phiên bản", "Isolate version directory"),
                            subtitle = tr("Mỗi bản MC có mods/saves/config riêng biệt", "Separate mods/saves/config per version"),
                            checked = settings.isolateGameDir,
                            onCheckedChange = { onUpdateGlobalSetting { isIsolateGameDir = it } }
                        )
                        OutlinedTextField(
                            value = serverIpDraft,
                            onValueChange = { serverIpDraft = it; onUpdateGlobalSetting { serverIp = it } },
                            label = { Text(tr("Tự động vào Server (IP:Port)", "Auto-join server (IP:Port)")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = javaArgsDraft,
                            onValueChange = { javaArgsDraft = it; onUpdateGlobalSetting { javaArgs = it } },
                            label = { Text(tr("JVM Arguments tùy chỉnh", "Custom JVM Arguments")) },
                            placeholder = { Text("-XX:+UseG1GC ...") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = mcArgsDraft,
                            onValueChange = { mcArgsDraft = it; onUpdateGlobalSetting { minecraftArgs = it } },
                            label = { Text(tr("Minecraft Arguments tùy chỉnh", "Custom Minecraft Arguments")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                SettingsTab.CONTROL -> {
                    SettingsSectionCard(tr("Bố cục điều khiển (FCL Native)", "Control Layouts (FCL Native)")) {
                        Text(
                            tr("Giữ 100% FPS trong game nhờ chạy trực tiếp trên lớp View/Canvas nguyên bản của Fold Craft Launcher.", "Keeps full in-game FPS by running on Fold Craft Launcher's native View/Canvas overlay."),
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
                            Text(tr("  Mở trình chỉnh sửa nút bấm ảo", "  Open Control Layout Editor"))
                        }
                    }

                    SettingsSectionCard(tr("Tùy chọn nhập liệu & Con trỏ FCL", "Input & Cursor Options")) {
                        Text(
                            tr("Độ rung khi nhấn nút ảo: ${uiPrefs.vibrationDuration} ms", "Button vibration: ${uiPrefs.vibrationDuration} ms"),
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
                            title = tr("Tắt nhập liệu toàn màn hình (IME)", "Disable fullscreen IME"),
                            subtitle = tr("Dành cho mod TouchController hoặc một số máy lỗi bàn phím ảo", "For TouchController mod or devices with IME issues"),
                            checked = uiPrefs.disableFullscreenInput,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(disableFullscreenInput = it) } }
                        )
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = tr("Cho phép chụp ảnh màn hình trong game", "Allow in-game screenshots"),
                            subtitle = tr("Tắt cờ bảo vệ cửa sổ khi đang chơi", "Disables FLAG_SECURE while playing"),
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
                                if (hasCursor) tr("Đang dùng con trỏ tùy chỉnh", "Using custom cursor") else tr("Đang dùng con trỏ mặc định", "Using default cursor"),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            val act = context as? FCLActivity
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickCustomCursor(act) { hasCursor = repository.hasCustomCursor() } },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Chọn PNG/GIF", "Pick PNG/GIF")) }
                            }
                            if (hasCursor) {
                                OutlinedButton(
                                    onClick = {
                                        repository.resetCustomCursor()
                                        hasCursor = repository.hasCustomCursor()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Mặc định", "Default")) }
                            }
                        }
                    }
                }

                SettingsTab.LAUNCHER -> {
                    SettingsSectionCard(tr("Hình nền, Video nền & Độ mờ", "Background, Video & Blur")) {
                        val act = context as? FCLActivity
                        Text(
                            tr("Ưu tiên phát video nền nếu có; nếu không sẽ dùng ảnh nền theo chế độ Sáng/Tối. Video tự tạm dừng khi vào game.", "Plays video background if set; otherwise uses light/dark wallpaper. Pauses automatically in-game."),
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
                                if (hasLightBg) tr("Ảnh nền sáng: Đã đặt", "Light wallpaper: Custom") else tr("Ảnh nền sáng: Mặc định", "Light wallpaper: Default"),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundImage(act, isDark = false) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Chọn", "Choose")) }
                            }
                            if (hasLightBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundImage(isDark = false) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Xóa", "Clear")) }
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
                                if (hasDarkBg) tr("Ảnh nền tối: Đã đặt", "Dark wallpaper: Custom") else tr("Ảnh nền tối: Mặc định", "Dark wallpaper: Default"),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundImage(act, isDark = true) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Chọn", "Choose")) }
                            }
                            if (hasDarkBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundImage(isDark = true) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Xóa", "Clear")) }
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
                                if (hasVideoBg) tr("Video nền (mp4/mkv/webm): Đã đặt", "Video background (mp4/mkv/webm): Set") else tr("Video nền: Chưa đặt", "Video background: None"),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (act != null) {
                                FilledTonalButton(
                                    onClick = { repository.pickBackgroundVideo(act) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Chọn", "Choose")) }
                            }
                            if (hasVideoBg) {
                                OutlinedButton(
                                    onClick = { repository.clearBackgroundVideo() },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(tr("Xóa", "Clear")) }
                            }
                        }
                        HorizontalDivider()
                        if (hasVideoBg) {
                            Text(tr("Âm lượng video nền: ${uiPrefs.videoBackgroundVolume}%", "Video volume: ${uiPrefs.videoBackgroundVolume}%"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = uiPrefs.videoBackgroundVolume.toFloat().coerceIn(0f, 100f),
                                onValueChange = { v -> onUpdateUiPrefs { it.copy(videoBackgroundVolume = v.roundToInt()) } },
                                valueRange = 0f..100f
                            )
                        }
                        Text(tr("Độ mờ lớp phủ nền (Opacity): ${uiPrefs.backgroundOpacity}%", "Background overlay opacity: ${uiPrefs.backgroundOpacity}%"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.backgroundOpacity.toFloat().coerceIn(0f, 100f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(backgroundOpacity = v.roundToInt()) } },
                            valueRange = 0f..100f
                        )
                        Text(tr("Độ mờ nhòe ảnh/video nền (Blur): ${uiPrefs.backgroundBlur} dp", "Background blur: ${uiPrefs.backgroundBlur} dp"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.backgroundBlur.toFloat().coerceIn(0f, 25f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(backgroundBlur = v.roundToInt()) } },
                            valueRange = 0f..25f
                        )
                        Text(tr("Độ đậm thẻ giao diện (Card Alpha): ${uiPrefs.cardOpacity}%", "Card opacity: ${uiPrefs.cardOpacity}%"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.cardOpacity.toFloat().coerceIn(20f, 100f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(cardOpacity = v.roundToInt()) } },
                            valueRange = 20f..100f
                        )
                        Text(tr("Tốc độ hiệu ứng FCL: ${uiPrefs.animationSpeed}", "Animation speed: ${uiPrefs.animationSpeed}"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = uiPrefs.animationSpeed.toFloat().coerceIn(0f, 10f),
                            onValueChange = { v -> onUpdateUiPrefs { it.copy(animationSpeed = v.roundToInt()) } },
                            valueRange = 0f..10f,
                            steps = 9
                        )
                    }

                    SettingsSectionCard(tr("Bảng màu Fold Craft Launcher", "Color Theme")) {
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

                    SettingsSectionCard(tr("Màn hình, Phần khuyết (Notch) & Hành vi", "Display, Cutout & Behavior")) {
                        SettingSwitchRow(
                            title = tr("Bỏ qua phần khuyết màn hình (Tràn viền)", "Ignore display cutout (Fullscreen)"),
                            subtitle = tr("Xóa viền đen cạnh camera nốt ruồi / tai thỏ (áp dụng cả khi vào game)", "Removes black bars around camera cutout"),
                            checked = uiPrefs.ignoreCutout,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(ignoreCutout = it) } }
                        )
                        if (uiPrefs.ignoreCutout) {
                            HorizontalDivider()
                            SettingSwitchRow(
                                title = tr("Chừa lề an toàn tránh camera", "Safe padding for cutout"),
                                subtitle = tr("Đẩy nội dung vào trong nếu nút bị nốt ruồi che mất", "Shifts content inward away from camera cutout"),
                                checked = uiPrefs.padForCutout,
                                onCheckedChange = { onUpdateUiPrefs { p -> p.copy(padForCutout = it) } }
                            )
                        }
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = tr("Theo giao diện hệ thống", "Follow system theme"),
                            subtitle = tr("Tự chuyển Sáng / Tối theo Android", "Switches Light / Dark automatically with Android"),
                            checked = uiPrefs.followSystemTheme,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(followSystemTheme = it) } }
                        )
                        if (!uiPrefs.followSystemTheme) {
                            HorizontalDivider()
                            SettingSwitchRow(
                                title = tr("Chế độ tối (Dark Mode)", "Dark Mode"),
                                subtitle = tr("Tông tối kiểu Zalith 2", "Zalith 2 dark style"),
                                checked = uiPrefs.darkTheme,
                                onCheckedChange = { onUpdateUiPrefs { p -> p.copy(darkTheme = it) } }
                            )
                        }
                        HorizontalDivider()
                        Text(tr("Vị trí thanh ActionMenu (Trang chủ)", "Action menu side (Home)"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                            title = tr("Tự đóng launcher sau khi vào game", "Auto-exit launcher after launch"),
                            subtitle = tr("Giải phóng RAM nền khi chơi Minecraft", "Frees background RAM while playing"),
                            checked = uiPrefs.autoExitLauncher,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(autoExitLauncher = it) } }
                        )
                    }

                    SettingsSectionCard(tr("Tỉ lệ & Ngôn ngữ FCL (khởi động lại app để áp dụng)", "UI Scale & Language")) {
                        Text(tr("Tỉ lệ giao diện (UiScale)", "UI Scale"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                    SettingsSectionCard(tr("Nguồn tải FCL (HMCL Core)", "Download Sources (HMCL Core)")) {
                        Text(tr("Nguồn danh sách phiên bản", "Version list source"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                        Text(tr("Nguồn tải tệp game / thư viện", "Assets / libraries source"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                            title = tr("Tự động số luồng tải", "Auto download threads"),
                            subtitle = tr("Mặc định FCL tự tối ưu theo tốc độ mạng", "Automatically tunes threads for your network"),
                            checked = downloadSettings.autoDownloadThreads,
                            onCheckedChange = { onUpdateDownloadSettings(null, null, it, null) }
                        )
                        if (!downloadSettings.autoDownloadThreads) {
                            Text(tr("Số luồng tải: ${downloadSettings.downloadThreads}", "Download threads: ${downloadSettings.downloadThreads}"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Slider(
                                value = downloadSettings.downloadThreads.toFloat().coerceIn(4f, 128f),
                                onValueChange = { onUpdateDownloadSettings(null, null, null, it.roundToInt()) },
                                valueRange = 4f..128f
                            )
                        }
                    }

                    SettingsSectionCard(tr("Đường dẫn thư mục game tùy chỉnh (Profiles)", "Custom Game Directories (Profiles)")) {
                        Text(
                            tr("Bạn có thể thêm, sửa hoặc chọn bất kỳ thư mục .minecraft nào trên bộ nhớ máy (kể cả thư mục Zalith2 hoặc FCL cũ).", "Add, edit, or select any .minecraft folder on storage."),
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
                                        if (p.isSelected) "${p.name} ${tr("(Đang dùng)", "(Active)")}" else p.name,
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
                                    Icon(Icons.Rounded.Edit, contentDescription = tr("Sửa đường dẫn", "Edit path"), modifier = Modifier.size(18.dp))
                                }
                                if (profiles.size > 1) {
                                    IconButton(onClick = { repository.removeProfile(p.raw) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa Profile", "Delete profile"), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
                            Text(tr(" Thêm thư mục game tùy chỉnh", " Add custom game directory"))
                        }
                    }
                }

                SettingsTab.FCL_CHECKS -> {
                    SettingsSectionCard(tr("Kiểm tra trước khi khởi chạy (FCL)", "Pre-launch Checks (FCL)")) {
                        SettingSwitchRow(tr("Bỏ qua kiểm tra tệp game", "Skip game file check"), tr("Vào game nhanh hơn khi đã đủ assets/libraries", "Faster launch when assets/libs are complete"), settings.notCheckGame) { onUpdateGlobalSetting { isNotCheckGame = it } }
                        HorizontalDivider()
                        SettingSwitchRow(tr("Bỏ qua kiểm tra JVM", "Skip JVM check"), tr("Không cảnh báo phiên bản Java không khớp", "Ignore Java version mismatch warnings"), settings.notCheckJVM) { onUpdateGlobalSetting { isNotCheckJVM = it } }
                        HorizontalDivider()
                        SettingSwitchRow(tr("Bỏ qua kiểm tra Mod", "Skip mod check"), tr("Tắt cảnh báo xung đột Mod của FCL", "Disable FCL mod conflict warnings"), settings.notCheckMod) { onUpdateGlobalSetting { isNotCheckMod = it } }
                        HorizontalDivider()
                        SettingSwitchRow(tr("Bỏ qua khôi phục Modpack", "Skip modpack restore"), tr("Không tự khôi phục file modpack bị thiếu", "Do not restore missing modpack files"), settings.notRestoreModpack) { onUpdateGlobalSetting { isNotRestoreModpack = it } }
                        HorizontalDivider()
                        SettingSwitchRow(tr("Bật log debug chi tiết", "Enable debug logging"), tr("Ghi log sâu hơn để chẩn đoán lỗi", "Writes verbose logs for troubleshooting"), settings.debugLog) { onUpdateGlobalSetting { isDebugLog = it } }
                        HorizontalDivider()
                        SettingSwitchRow(
                            title = tr("Tắt mô hình Skin 3D", "Disable 3D skin preview"),
                            subtitle = tr("Giảm tải GPU/CPU trên máy yếu (closeSkinModel)", "Reduces GPU/CPU usage on low-end devices"),
                            checked = uiPrefs.closeSkinModel,
                            onCheckedChange = { onUpdateUiPrefs { p -> p.copy(closeSkinModel = it) } }
                        )
                    }

                    SettingsSectionCard(tr("Bảo trì, Log & Cập nhật FCL", "Maintenance, Logs & Updates")) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onOpenLogs, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Xem Log Game")
                            }
                            FilledTonalButton(onClick = { repository.exportLauncherLog() }, shape = RoundedCornerShape(14.dp)) {
                                Text(tr("Xuất Log Launcher", "Export Launcher Log"))
                            }
                            FilledTonalButton(onClick = { repository.clearModCache() }, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(tr(" Xóa cache Mod", " Clear Mod Cache"))
                            }
                            FilledTonalButton(onClick = onOpenShell, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(tr(" Mở Shell FCL", " Open FCL Shell"))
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
                                Text(tr(" Kiểm tra cập nhật thủ công", " Check for updates"))
                            }
                            OutlinedButton(onClick = { repository.showChangelog() }, shape = RoundedCornerShape(14.dp)) {
                                Text("Xem Changelog FCL")
                            }
                        }
                        HorizontalDivider()
                        Text(tr("Sao lưu & Khôi phục cài đặt FCL", "Backup & Restore FCL Settings"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("Xuất/nhập toàn bộ cài đặt giao diện, ngôn ngữ, Horizon và config.json dưới dạng tệp .json.", "Export/import UI, language, Horizon, and config.json settings as .json."),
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
                                } ?: error(UiI18n.tr("Không thể ghi tệp", "Cannot write file"))
                                android.widget.Toast.makeText(context, UiI18n.tr("Đã xuất bản sao lưu cài đặt", "Settings backup exported"), android.widget.Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                android.widget.Toast.makeText(context, UiI18n.tr("Lỗi xuất cài đặt: ${err.message}", "Export failed: ${err.message}"), android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                        val importSettingsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri == null) return@rememberLauncherForActivityResult
                            runCatching {
                                val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                                    ?: error(UiI18n.tr("Không thể đọc tệp", "Cannot read file"))
                                val res = repository.restoreSettingsBackupJson(json)
                                res.onSuccess { count ->
                                    android.widget.Toast.makeText(context, UiI18n.tr("Đã khôi phục $count mục cài đặt", "Restored $count setting items"), android.widget.Toast.LENGTH_SHORT).show()
                                    (context as? android.app.Activity)?.recreate()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(context, UiI18n.tr("Lỗi nhập cài đặt: ${err.message}", "Import failed: ${err.message}"), android.widget.Toast.LENGTH_LONG).show()
                                }
                            }.onFailure { err ->
                                android.widget.Toast.makeText(context, UiI18n.tr("Lỗi đọc tệp: ${err.message}", "File read error: ${err.message}"), android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { exportSettingsLauncher.launch("fcl-settings-backup.json") },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(tr("Xuất cài đặt (.json)", "Export settings (.json)"))
                            }
                            OutlinedButton(
                                onClick = { importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(tr("Nhập cài đặt (.json)", "Import settings (.json)"))
                            }
                        }
                    }
                }

                SettingsTab.FCL_PLUGINS -> {
                    SettingsSectionCard(tr("Java Runtimes đã cài (${javaVersions.size})", "Installed Java Runtimes (${javaVersions.size})")) {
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
                                        Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa Java", "Delete Java"), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    SettingsSectionCard("Renderer / Driver Plugins (${plugins.size})") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            FilledTonalButton(onClick = onRefreshPlugins, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(tr(" Quét lại", " Rescan"))
                            }
                        }
                        if (plugins.isEmpty()) {
                            Text(tr("Chưa cài plugin Renderer/Driver ngoài nào.", "No external Renderer/Driver plugins installed."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                            Icon(Icons.Rounded.Settings, contentDescription = tr("Cài đặt ${p.label}", "Configure ${p.label}"), tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Switch(checked = p.enabled, onCheckedChange = { onSetPluginEnabled(p.packageName, it) })
                                }
                            }
                        }
                    }

                    val hzEngines by com.zalithfcl.horizon.HorizonEngineManager.entries.collectAsStateWithLifecycle()
                    var updatingHzPkg by remember { mutableStateOf<String?>(null) }
                    var updatingHzProgress by remember { mutableStateOf(0f) }
                    var checkingHzUpdates by remember { mutableStateOf(false) }
                    var hzCheckMessage by remember { mutableStateOf<String?>(null) }
                    var hzUiTick by remember { mutableStateOf(0) }
                    val msgChecking = tr("Đang kiểm tra...", "Checking...")
                    val msgConnErr = tr("Không thể kết nối GitHub", "Failed to reach GitHub")
                    val msgUpToDate = tr("Đã ở phiên bản mới nhất", "All plugins up to date")
                    val msgUpdatesFmt = tr("Có %d bản cập nhật mới", "%d update(s) available")
                    SettingsSectionCard(tr("Horizon Engine Plugins (${hzEngines.size})", "Horizon Engine Plugins (${hzEngines.size})")) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                hzCheckMessage ?: tr(
                                    "Kiểm tra phiên bản plugin mới nhất từ GitHub",
                                    "Check latest plugin versions from GitHub"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            androidx.compose.material3.TextButton(
                                enabled = !checkingHzUpdates && updatingHzPkg == null,
                                onClick = {
                                    checkingHzUpdates = true
                                    hzCheckMessage = msgChecking
                                    scope.launch {
                                        val ok = com.zalithfcl.horizon.HorizonEngineManager.refreshRegistry(context).isSuccess
                                        hzUiTick++
                                        checkingHzUpdates = false
                                        val updates = com.zalithfcl.horizon.HorizonEngineManager.entries.value.count {
                                            !it.isBuiltin && com.zalithfcl.horizon.HorizonEngineManager.isPluginInstalled(context, it) &&
                                                com.zalithfcl.horizon.HorizonEngineManager.hasPluginUpdate(context, it)
                                        }
                                        hzCheckMessage = when {
                                            !ok -> msgConnErr
                                            updates > 0 -> String.format(msgUpdatesFmt, updates)
                                            else -> msgUpToDate
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (checkingHzUpdates) tr("Đang kiểm tra...", "Checking...")
                                    else tr("Kiểm tra cập nhật", "Check updates")
                                )
                            }
                        }
                        hzUiTick.let { _ ->
                            hzEngines.forEach { entry ->
                                val installed = com.zalithfcl.horizon.HorizonEngineManager.isPluginInstalled(context, entry)
                                val installedVer = com.zalithfcl.horizon.HorizonEngineManager.getInstalledPluginVersion(context, entry)
                                val hasUpdate = com.zalithfcl.horizon.HorizonEngineManager.hasPluginUpdate(context, entry)
                                val isUpdatingThis = updatingHzPkg == entry.packageName
                                val needsAction = !entry.isBuiltin && (!installed || hasUpdate)
                                val statusText = when {
                                    entry.isBuiltin -> tr("Tích hợp sẵn", "Built-in")
                                    isUpdatingThis -> tr("Đang tải ${(updatingHzProgress * 100).toInt()}%...", "Downloading ${(updatingHzProgress * 100).toInt()}%...")
                                    hasUpdate -> tr("Có bản mới: ${installedVer ?: "?"} → ${entry.engineVersion}", "Update: ${installedVer ?: "?"} → ${entry.engineVersion}")
                                    installed -> tr("Đã cài đặt (${installedVer ?: entry.engineVersion})", "Installed (${installedVer ?: entry.engineVersion})")
                                    else -> tr("Chưa cài đặt (${entry.sizeMb} MB)", "Not installed (${entry.sizeMb} MB)")
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Horizon Rust MC ${entry.mcVersion} (${entry.engineVersion})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "$statusText • ${entry.packageName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                hasUpdate -> MaterialTheme.colorScheme.tertiary
                                                installed -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (needsAction && !isUpdatingThis) {
                                        androidx.compose.material3.TextButton(
                                            enabled = updatingHzPkg == null,
                                            onClick = {
                                                updatingHzPkg = entry.packageName
                                                updatingHzProgress = 0f
                                                scope.launch {
                                                    com.zalithfcl.horizon.HorizonEngineManager.downloadAndInstallPlugin(
                                                        context = context,
                                                        entry = entry,
                                                        onProgress = { p -> updatingHzProgress = p }
                                                    )
                                                    updatingHzPkg = null
                                                    hzUiTick++
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (installed) tr("Cập nhật", "Update")
                                                else tr("Cài đặt", "Install")
                                            )
                                        }
                                    }
                                    if (!entry.isBuiltin && installed) {
                                        IconButton(onClick = {
                                            runCatching {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_DELETE,
                                                    android.net.Uri.parse("package:${entry.packageName}")
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                        }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = tr("Gỡ cài đặt", "Uninstall"),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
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
            title = { Text(if (editing != null) tr("Sửa thư mục game", "Edit game directory") else tr("Thêm thư mục game tùy chỉnh", "Add custom game directory")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileNameDraft,
                        onValueChange = { profileNameDraft = it },
                        label = { Text(tr("Tên Profile", "Profile name")) },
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
                            label = { Text(tr("Đường dẫn .minecraft", ".minecraft path")) },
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
                                Icon(Icons.Rounded.Folder, contentDescription = tr("Chọn thư mục", "Pick folder"))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { profilePathDraft = "/storage/emulated/0/FCL/.minecraft" }) {
                            Text(tr("FCL cũ", "Legacy FCL"))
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
                }) { Text(if (editing != null) tr("Lưu", "Save") else tr("Thêm", "Add")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddProfileDialog = false
                    editProfileTarget = null
                }) { Text(tr("Hủy", "Cancel")) }
            }
        )
    }

    updateDialogResult?.let { info ->
        val isCustomMod = info.channel == UpdateChannel.CUSTOM_MOD
        val actionLabel = if (isCustomMod) UiI18n.tr("Cập nhật", "Update") else UiI18n.tr("Tải xuống", "Download")
        val channelLabel = when (info.channel) {
            UpdateChannel.ZALITH2 -> "Zalith Launcher 2"
            UpdateChannel.FCL_ORIGINAL -> UiI18n.tr("Fold Craft Launcher gốc", "Original Fold Craft Launcher")
            UpdateChannel.CUSTOM_MOD -> UiI18n.tr("Bản mod (Ikawa_Sato)", "Custom Mod (Ikawa_Sato)")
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
                            if (info.isPrerelease) append(UiI18n.tr(" • Bản xem trước", " • Pre-release"))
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
                }) { Text(tr("Bỏ qua", "Skip")) }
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
