package com.zalithfcl.ui.screens

import com.zalithfcl.ui.i18n.tr

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mio.data.Renderer
import com.mio.plugin.DriverPlugin
import com.tungsten.fclcore.download.ComponentRemoteVersion
import com.tungsten.fclcore.game.GameComponentType
import com.tungsten.fclcore.game.JavaVersion
import com.tungsten.fcllibrary.component.FCLActivity
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.InstalledLoaderInfo
import com.zalithfcl.bridge.LocalModSummary
import com.zalithfcl.bridge.ProfileSummary
import com.zalithfcl.bridge.VersionSummary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Complete Zalith Launcher 2 VersionsManageScreen replacing FCL's VersionUI & ManageUI:
 * - Profile switcher (Shared / Private / Custom directory via FileBrowser)
 * - Version list with search, select, play, rename, delete
 * - Embedded Per-Version Settings view (usesGlobal, renderer override, driver, Java, RAM, args, isolation)
 * - Embedded Local Mods Manager (scan, toggle enable/disable, delete)
 */
@Composable
fun VersionsScreen(
    repository: FclBridgeRepository,
    profiles: List<ProfileSummary>,
    versions: List<VersionSummary>,
    renderers: List<Renderer>,
    drivers: List<DriverPlugin.Driver>,
    javaVersions: List<JavaVersion>,
    initialVersionSettingsId: String?,
    onClearInitialVersionSettings: () -> Unit,
    onSelectVersion: (String) -> Unit,
    onLaunchVersion: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenDownload: () -> Unit,
    onOpenDownloadMod: (LocalModSummary) -> Unit = { onOpenDownload() }
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var editingVersionId by remember { mutableStateOf<String?>(initialVersionSettingsId) }
    var managingModsVersionId by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<VersionSummary?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<VersionSummary?>(null) }
    var showAddProfile by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }
    var newProfileDir by remember { mutableStateOf("") }

    var modsCameFromSettings by remember { mutableStateOf(false) }

    fun handleSubBack() {
        when {
            managingModsVersionId != null -> {
                val id = managingModsVersionId
                managingModsVersionId = null
                if (modsCameFromSettings && id != null) {
                    editingVersionId = id
                }
                modsCameFromSettings = false
            }
            editingVersionId != null -> editingVersionId = null
        }
    }

    BackHandler(enabled = managingModsVersionId != null || editingVersionId != null) {
        handleSubBack()
    }

    LaunchedEffect(initialVersionSettingsId) {
        if (!initialVersionSettingsId.isNullOrBlank()) {
            editingVersionId = initialVersionSettingsId
            onClearInitialVersionSettings()
        }
    }

    val subScreenKey = when {
        managingModsVersionId != null -> "mods:${managingModsVersionId}"
        editingVersionId != null -> "settings:${editingVersionId}"
        else -> "list"
    }

    AnimatedContent(
        targetState = subScreenKey,
        transitionSpec = {
            val forward = targetState != "list" && (initialState == "list" || targetState.startsWith("mods:"))
            val dir = if (forward) 1 else -1
            (fadeIn(tween(200)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { dir * it / 14 })
                .togetherWith(fadeOut(tween(140)))
        },
        label = "versions_subscreen"
    ) { key ->
        when {
            key.startsWith("settings:") -> {
                val targetId = key.removePrefix("settings:")
                VersionSettingsView(
                    repository = repository,
                    versionId = targetId,
                    renderers = renderers,
                    drivers = drivers,
                    javaVersions = javaVersions,
                    onBack = { handleSubBack() },
                    onOpenMods = {
                        modsCameFromSettings = true
                        editingVersionId = null
                        managingModsVersionId = targetId
                    },
                    onOpenDownload = onOpenDownload,
                    onOpenDownloadMod = onOpenDownloadMod
                )
            }
            key.startsWith("mods:") -> {
                val targetId = key.removePrefix("mods:")
                LocalModsView(
                    repository = repository,
                    versionId = targetId,
                    onBack = { handleSubBack() },
                    onOpenDownloadMods = onOpenDownload,
                    onOpenDownloadMod = onOpenDownloadMod
                )
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize()) {

    var listFilter by remember { mutableStateOf("all") }
    var loaderMap by remember { mutableStateOf<Map<String, List<InstalledLoaderInfo>>>(emptyMap()) }
    LaunchedEffect(versions) {
        val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            versions.associate { item ->
                item.id to runCatching {
                    repository.getInstalledLoaders(item.id).filter { it.version != null }
                }.getOrDefault(emptyList())
            }
        }
        loaderMap = loaded
    }
    val vanillaCount = remember(versions, loaderMap) { versions.count { loaderMap[it.id].isNullOrEmpty() } }
    val moddedCount = remember(versions, loaderMap) { versions.count { !loaderMap[it.id].isNullOrEmpty() } }

    val filtered = remember(versions, query, listFilter, loaderMap) {
        versions.filter { item ->
            val matchQuery = query.isBlank() ||
                item.id.contains(query, ignoreCase = true) ||
                item.gameVersion.contains(query, ignoreCase = true)
            val isModded = !loaderMap[item.id].isNullOrEmpty()
            val matchFilter = when (listFilter) {
                "vanilla" -> !isModded
                "modded" -> isModded
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Panel: Game Directories (Profiles) + Bottom Add Button (Zalith2 style)
        Column(
            modifier = Modifier
                .width(210.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                profiles.forEach { p ->
                    val pathStr = remember(p) { runCatching { p.raw.gameDir.absolutePath }.getOrDefault("") }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { repository.selectProfile(p.raw) },
                        shape = RoundedCornerShape(50),
                        color = if (p.isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                p.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (p.isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (p.isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (pathStr.isNotBlank()) {
                                Text(
                                    pathStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { showAddProfile = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                Text(tr("Thêm thư mục trò chơi", "Add game directory"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Right Panel: Action Pill Bar + Filter Pills + Clean Version Cards
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Làm mới", "Refresh"), style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onOpenDownload,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Cài game mới", "Install game"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = listFilter == "all",
                            onClick = { listFilter = "all" },
                            label = { Text(tr("Tất cả (${versions.size})", "All (${versions.size})")) },
                            shape = RoundedCornerShape(50)
                        )
                        FilterChip(
                            selected = listFilter == "vanilla",
                            onClick = { listFilter = "vanilla" },
                            label = { Text(tr("Bản gốc ($vanillaCount)", "Vanilla ($vanillaCount)")) },
                            shape = RoundedCornerShape(50)
                        )
                        FilterChip(
                            selected = listFilter == "modded",
                            onClick = { listFilter = "modded" },
                            label = { Text(tr("Có thể cài mod ($moddedCount)", "Moddable ($moddedCount)")) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                        Text("Chưa có phiên bản Minecraft nào", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                        Text("Bấm \"Cài game mới\" để tải Minecraft qua nhân FCL", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val loaders = loaderMap[item.id].orEmpty()
                        val loaderSummary = if (loaders.isEmpty()) "" else "  •  " + loaders.joinToString(" ") { "${it.label} ${it.version}" }
                        val hzTag = if (repository.isHorizonSupportedVersion(item.id)) "  •  Horizon" else ""
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectVersion(item.id) },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                androidx.compose.material3.RadioButton(
                                    selected = item.isSelected,
                                    onClick = { onSelectVersion(item.id) }
                                )
                                Surface(
                                    modifier = Modifier.size(38.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (loaders.isEmpty()) Icons.Rounded.Layers else Icons.Rounded.Extension,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.id,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${item.gameVersion}$loaderSummary$hzTag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { editingVersionId = item.id }) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Cài đặt phiên bản")
                                }
                                IconButton(onClick = {
                                    renameTarget = item
                                    renameText = item.id
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Đổi tên")
                                }
                                IconButton(onClick = { deleteTarget = item }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                                }
                                FilledTonalButton(
                                    onClick = { onLaunchVersion(item.id) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Chơi", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Đổi tên phiên bản") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Tên mới") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (repository.renameVersion(target.id, renameText)) renameTarget = null
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Hủy") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Xóa phiên bản?") },
            text = { Text("Sẽ xóa vĩnh viễn \"${target.id}\" khỏi ổ đĩa.") },
            confirmButton = {
                Button(onClick = {
                    repository.deleteVersion(target.id)
                    deleteTarget = null
                }) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Hủy") }
            }
        )
    }

    if (showAddProfile) {
        AlertDialog(
            onDismissRequest = { showAddProfile = false },
            title = { Text("Thêm thư mục game (Profile)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newProfileName,
                        onValueChange = { newProfileName = it },
                        label = { Text("Tên Profile") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newProfileDir,
                            onValueChange = { newProfileDir = it },
                            label = { Text("Đường dẫn thư mục") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        val act = context as? FCLActivity
                        if (act != null) {
                            IconButton(onClick = {
                                repository.pickDirectory(act) { picked ->
                                    newProfileDir = if (picked.startsWith("file://")) {
                                        android.net.Uri.parse(picked).path ?: picked
                                    } else picked
                                }
                            }) {
                                Icon(Icons.Rounded.Folder, contentDescription = "Chọn thư mục")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (repository.addProfile(newProfileName, newProfileDir)) {
                        newProfileName = ""
                        newProfileDir = ""
                        showAddProfile = false
                    }
                }) { Text("Thêm") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProfile = false }) { Text("Hủy") }
            }
        )
    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VersionSettingsView(
    repository: FclBridgeRepository,
    versionId: String,
    renderers: List<Renderer>,
    drivers: List<DriverPlugin.Driver>,
    javaVersions: List<JavaVersion>,
    onBack: () -> Unit,
    onOpenMods: () -> Unit,
    onOpenDownload: () -> Unit = {},
    onOpenDownloadMod: (LocalModSummary) -> Unit = {}
) {
    var snapshot by remember(versionId) { mutableStateOf(repository.readVersionSettings(versionId)) }
    val versionSummary = remember(versionId) {
        repository.versions.value.firstOrNull { it.id == versionId }
    }
    var usesGlobal by remember(versionId) { mutableStateOf(versionSummary?.usesGlobal ?: true) }
    var rendererOverride by remember(versionId) { mutableStateOf(versionSummary?.rendererOverride) }
    var javaArgsDraft by remember(versionId) { mutableStateOf(snapshot.javaArgs) }
    var mcArgsDraft by remember(versionId) { mutableStateOf(snapshot.minecraftArgs) }
    var serverIpDraft by remember(versionId) { mutableStateOf(snapshot.serverIp) }

    val loaderCtx = LocalContext.current
    var installedLoaders by remember(versionId) { mutableStateOf(repository.getInstalledLoaders(versionId)) }
    var showLoaderManagerDialog by remember { mutableStateOf(false) }

    var activeTab by remember(versionId) { mutableStateOf("config") }
    val horizonSupported = remember(versionId) { repository.isHorizonSupportedVersion(versionId) }
    var horizonBackend by remember(versionId) { mutableStateOf(repository.getHorizonGraphicsBackend()) }
    var horizonSafeVulkan by remember(versionId) { mutableStateOf(repository.getHorizonSafeVulkan()) }
    val runDir = remember(versionId) { runCatching { repository.getRunDirForVersion(versionId) }.getOrNull() }
    val hasModLoader = remember(installedLoaders) { installedLoaders.any { it.version != null } }

    fun update(block: com.tungsten.fcl.setting.VersionSetting.() -> Unit) {
        repository.updateVersionSetting(versionId, block)
        snapshot = repository.readVersionSettings(versionId)
    }

    val tabTitle = when (activeTab) {
        "overview" -> tr("Tổng quan", "Overview")
        "config" -> tr("Cấu hình", "Config")
        "mods" -> "Mod"
        "worlds" -> tr("Thế giới", "Worlds")
        "resourcepacks" -> "Gói tài nguyên"
        "shaderpacks" -> "Gói shader"
        "horizon" -> "Horizon Rust"
        "hz_mods" -> "Horizon • Mod"
        "hz_shaders" -> "Horizon • Shader"
        "hz_res" -> "Horizon • Tài nguyên"
        else -> tr("Cấu hình", "Config")
    }

    var resQuery by remember(versionId, activeTab) { mutableStateOf("") }
    var resTick by remember(versionId) { mutableStateOf(0) }
    val resFilePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || runDir == null) return@rememberLauncherForActivityResult
        val folderName = when (activeTab) {
            "mods" -> "mods"
            "worlds" -> "saves"
            "resourcepacks" -> "resourcepacks"
            "shaderpacks" -> "shaderpacks"
            else -> return@rememberLauncherForActivityResult
        }
        runCatching {
            val cr = loaderCtx.contentResolver
            var displayName: String? = null
            cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) displayName = c.getString(0)
            }
            val name = (displayName ?: uri.lastPathSegment ?: "imported").substringAfterLast('/')
            val targetDir = java.io.File(runDir, folderName).apply { mkdirs() }
            val out = java.io.File(targetDir, name)
            cr.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Không đọc được tệp")
            resTick++
            android.widget.Toast.makeText(loaderCtx, "Đã nhập $name", android.widget.Toast.LENGTH_SHORT).show()
        }.onFailure { err ->
            android.widget.Toast.makeText(loaderCtx, "Lỗi nhập: ${err.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Zalith2 Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại") }
            Text(
                "Quản lý phiên bản - $tabTitle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                versionId,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Zalith2 Left Navigation Rail
            Column(
                modifier = Modifier
                    .width(86.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 6.dp, end = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                @Composable
                fun RailItem(id: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit = { activeTab = id }) {
                    val selected = activeTab == id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable(onClick = onClick)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            modifier = Modifier.size(20.dp),
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RailItem("overview", tr("Tổng quan", "Overview"), Icons.Rounded.Dashboard)
                RailItem("config", tr("Cấu hình", "Config"), Icons.Rounded.Build)
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                RailItem("mods", "Mod", Icons.Rounded.Extension)
                RailItem("worlds", tr("Thế giới", "Worlds"), Icons.Rounded.Public)
                RailItem("resourcepacks", tr("Tài nguyên", "Resources"), Icons.Rounded.Palette)
                RailItem("shaderpacks", tr("Shader", "Shaders"), Icons.Rounded.Lightbulb)
                if (horizonSupported) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                    RailItem("horizon", "Horizon", Icons.Rounded.Bolt)
                    RailItem("hz_mods", "Mod HZ", Icons.Rounded.Extension)
                    RailItem("hz_shaders", "Shader HZ", Icons.Rounded.Lightbulb)
                    RailItem("hz_res", "TN HZ", Icons.Rounded.Palette)
                }
            }

            // Right Content Panel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    "overview" -> {
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(versionId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "MC ${versionSummary?.gameVersion.orEmpty()}" + if (horizonSupported) " • Hỗ trợ Horizon Rust" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (horizonSupported) {
                                    FilledTonalButton(
                                        onClick = { repository.launchHorizon(loaderCtx, horizonBackend, versionId) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Horizon")
                                    }
                                }
                            }
                        }
                        if (!hasModLoader) {
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text("Phiên bản này chưa có mod loader, không dùng mod Java được.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Thao tác nhanh", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Thư mục game: ${runDir?.absolutePath ?: "Không xác định"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { activeTab = "worlds" }, shape = RoundedCornerShape(50)) { Text("Thế giới") }
                                    OutlinedButton(onClick = { activeTab = "resourcepacks" }, shape = RoundedCornerShape(50)) { Text("Resource pack") }
                                    OutlinedButton(onClick = { activeTab = "shaderpacks" }, shape = RoundedCornerShape(50)) { Text("Shader") }
                                    OutlinedButton(onClick = { activeTab = "mods" }, shape = RoundedCornerShape(50)) { Text("Mod") }
                                }
                            }
                        }
                    }
                    "mods", "worlds", "resourcepacks", "shaderpacks" -> {
                        val folderName = when (activeTab) {
                            "mods" -> "mods"
                            "worlds" -> "saves"
                            else -> activeTab
                        }
                        val emptyLabel = when (activeTab) {
                            "mods" -> "Chưa có mod nào"
                            "worlds" -> "Chưa có thế giới nào"
                            "resourcepacks" -> "Chưa có gói tài nguyên"
                            else -> "Chưa có gói shader"
                        }
                        val subDir = remember(runDir, folderName) { runDir?.let { java.io.File(it, folderName) } }
                        val q = resQuery.trim().lowercase()
                        val entries = remember(subDir, activeTab, resTick, q) {
                            subDir?.listFiles()
                                ?.filter { it.name.lowercase().contains(q) }
                                ?.sortedBy { it.name.lowercase() }
                                ?.toList().orEmpty()
                        }
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Unified Zalith2 Toolbar: Search + Nhập + Tải xuống + Refresh
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = resQuery,
                                        onValueChange = { resQuery = it },
                                        placeholder = { Text("Tìm kiếm") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = { resFilePicker.launch(arrayOf("*/*")) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Nhập", style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (activeTab != "worlds") {
                                        FilledTonalButton(
                                            onClick = onOpenDownload,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(" Tải xuống", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    IconButton(onClick = { resTick++ }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                                    }
                                }
                                if (activeTab == "mods" && !hasModLoader) {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                            Text("Phiên bản này không có mod loader, không dùng mod được", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                if (horizonSupported && activeTab != "mods") {
                                    Text(
                                        "Dùng chung giữa Minecraft gốc và Horizon Rust.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (entries.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                            Text(
                                                emptyLabel,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    entries.forEach { file ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Layers,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            IconButton(onClick = {
                                                val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                                                if (ok) {
                                                    resTick++
                                                    android.widget.Toast.makeText(loaderCtx, "Đã xóa ${file.name}", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "horizon", "hz_mods", "hz_shaders", "hz_res" -> if (horizonSupported) {
                        if (activeTab == "horizon") {
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Horizon Rust (MC 26.3 Native)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Đồng bộ trực tiếp saves, resourcepacks, shaderpacks và screenshots với thư mục phiên bản gốc: ${runDir?.absolutePath.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Backend đồ họa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Vulkan (nhanh) hoặc OpenGL (tương thích)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = horizonBackend != "gl",
                                            onClick = {
                                                repository.setHorizonGraphicsBackend("vulkan")
                                                horizonBackend = "vulkan"
                                            },
                                            label = { Text("Vulkan") }
                                        )
                                        FilterChip(
                                            selected = horizonBackend == "gl",
                                            onClick = {
                                                repository.setHorizonGraphicsBackend("gl")
                                                horizonBackend = "gl"
                                            },
                                            label = { Text("OpenGL") }
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Tắt HDR10 & Ray Queries", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Khuyên bật trên Adreno 830 / Android 17 để tránh crash Vulkan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = horizonSafeVulkan,
                                        onCheckedChange = {
                                            horizonSafeVulkan = it
                                            repository.setHorizonSafeVulkan(it)
                                        }
                                    )
                                }
                                Button(
                                    onClick = { repository.launchHorizon(loaderCtx, horizonBackend, versionId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Khởi chạy Horizon Rust (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})")
                                }
                                Text(
                                    "Nguồn tải riêng của Horizon: horizon-rust.github.io/horizon-mods/index.json (đã tự động lọc gói tương thích Android: .hshader, .zip shaderpack/resourcepack, .hmod WASM/content).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        } else { // only for hz_mods, hz_shaders, hz_res tabs

                        // Official Horizon Rust Registry Browser (paginated, 5 items/page) + Installed Manager
                        val hzScope = rememberCoroutineScope()
                        var hzKind by remember(versionId) { mutableStateOf("shader") }
                        var hzQuery by remember(versionId) { mutableStateOf("") }
                        var hzPage by remember(versionId) { mutableStateOf(0) }
                        var hzItems by remember(versionId) { mutableStateOf<List<FclBridgeRepository.HorizonRegistryItem>>(emptyList()) }
                        var hzLoading by remember(versionId) { mutableStateOf(true) }
                        var hzError by remember(versionId) { mutableStateOf<String?>(null) }
                        var hzDownloadingId by remember(versionId) { mutableStateOf<String?>(null) }
                        var hzRefreshTick by remember(versionId) { mutableStateOf(0) }
                        var hzInstalledTick by remember(versionId) { mutableStateOf(0) }
                        var hzManageFolder by remember(versionId) { mutableStateOf("shaderpacks") }
                        var hzUpdateChecked by remember(versionId) { mutableStateOf(false) }
                        var hzPendingZipUri by remember(versionId) { mutableStateOf<android.net.Uri?>(null) }

                        LaunchedEffect(activeTab) {
                            when (activeTab) {
                                "hz_mods" -> { hzKind = "mod"; hzManageFolder = "horizon-mods"; hzPage = 0 }
                                "hz_shaders" -> { hzKind = "shader"; hzManageFolder = "shaderpacks"; hzPage = 0 }
                                "hz_res" -> { hzKind = "resourcepack"; hzManageFolder = "resourcepacks"; hzPage = 0 }
                            }
                        }

                        fun copyUriToDir(uri: android.net.Uri, targetDir: java.io.File): String? {
                            return runCatching {
                                val cr = loaderCtx.contentResolver
                                var displayName: String? = null
                                cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                    if (c.moveToFirst()) displayName = c.getString(0)
                                }
                                val name = (displayName ?: uri.lastPathSegment ?: "horizon-item").substringAfterLast('/')
                                targetDir.mkdirs()
                                val out = java.io.File(targetDir, name)
                                cr.openInputStream(uri)?.use { input ->
                                    out.outputStream().use { output -> input.copyTo(output) }
                                } ?: error("Không đọc được tệp đã chọn")
                                name
                            }.getOrNull()
                        }

                        val hzFilePicker = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri == null) return@rememberLauncherForActivityResult
                            var displayName: String? = null
                            runCatching {
                                loaderCtx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                    if (c.moveToFirst()) displayName = c.getString(0)
                                }
                            }
                            val lower = (displayName ?: uri.lastPathSegment.orEmpty()).lowercase()
                            when {
                                lower.endsWith(".hshader") -> {
                                    val dir = repository.horizonItemTargetDir(versionId, "shader")
                                    val saved = copyUriToDir(uri, dir)
                                    if (saved != null) {
                                        hzInstalledTick++
                                        android.widget.Toast.makeText(loaderCtx, "Đã cài $saved vào shaderpacks", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(loaderCtx, "Không thể cài tệp đã chọn", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                lower.endsWith(".hmod") -> {
                                    val dir = repository.horizonItemTargetDir(versionId, "mod")
                                    val saved = copyUriToDir(uri, dir)
                                    if (saved != null) {
                                        val modId = repository.readHorizonModId(java.io.File(dir, saved))
                                        if (modId != null) repository.setHorizonModEnabled(modId, true)
                                        hzInstalledTick++
                                        android.widget.Toast.makeText(loaderCtx, "Đã cài & bật $saved vào horizon-mods", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(loaderCtx, "Không thể cài tệp đã chọn", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                lower.endsWith(".zip") -> {
                                    hzPendingZipUri = uri
                                }
                                else -> {
                                    android.widget.Toast.makeText(loaderCtx, "Chỉ hỗ trợ tệp .hshader, .hmod hoặc .zip", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }

                        if (hzPendingZipUri != null) {
                            val zipUri = hzPendingZipUri!!
                            AlertDialog(
                                onDismissRequest = { hzPendingZipUri = null },
                                title = { Text("Chọn loại gói .zip") },
                                text = { Text("Bạn muốn cài tệp .zip này làm Shaderpack hay Resource Pack?") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        val saved = copyUriToDir(zipUri, repository.horizonItemTargetDir(versionId, "shaderpack"))
                                        hzPendingZipUri = null
                                        if (saved != null) {
                                            hzInstalledTick++
                                            android.widget.Toast.makeText(loaderCtx, "Đã cài $saved vào shaderpacks", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("Shaderpack") }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        val saved = copyUriToDir(zipUri, repository.horizonItemTargetDir(versionId, "resourcepack"))
                                        hzPendingZipUri = null
                                        if (saved != null) {
                                            hzInstalledTick++
                                            android.widget.Toast.makeText(loaderCtx, "Đã cài $saved vào resourcepacks", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("Resource Pack") }
                                }
                            )
                        }

                        LaunchedEffect(versionId, hzRefreshTick) {
                            hzLoading = true
                            hzError = null
                            val res = repository.fetchHorizonRegistry(forceRefresh = hzRefreshTick > 0)
                            hzLoading = false
                            res.onSuccess { hzItems = it }
                                .onFailure { hzError = it.message ?: "Không tải được kho Horizon" }
                        }

                        val filteredHz = remember(hzItems, hzKind, hzQuery) {
                            val q = hzQuery.trim().lowercase()
                            hzItems.filter { item ->
                                item.kind == hzKind && (q.isBlank() ||
                                    item.name.lowercase().contains(q) ||
                                    item.summary.lowercase().contains(q) ||
                                    item.id.lowercase().contains(q))
                            }
                        }
                        val hzPageSize = 5
                        val hzTotalPages = ((filteredHz.size + hzPageSize - 1) / hzPageSize).coerceAtLeast(1)
                        val hzSafePage = hzPage.coerceIn(0, hzTotalPages - 1)
                        val hzPageItems = remember(filteredHz, hzSafePage) {
                            val from = hzSafePage * hzPageSize
                            val to = (from + hzPageSize).coerceAtMost(filteredHz.size)
                            if (from < to) filteredHz.subList(from, to) else emptyList()
                        }

                        // Installed Horizon Mod / Shader / ResourcePack Manager
                        val manageDir = remember(versionId, hzManageFolder) {
                            val kind = when (hzManageFolder) {
                                "shaderpacks" -> "shader"
                                "resourcepacks" -> "resourcepack"
                                else -> "mod"
                            }
                            repository.horizonItemTargetDir(versionId, kind)
                        }
                        val installedFiles = remember(manageDir, hzInstalledTick) {
                            manageDir.listFiles()
                                ?.filter { it.isFile && !it.name.endsWith(".part") }
                                ?.sortedBy { it.name.lowercase() }
                                .orEmpty()
                        }

                        fun findRegistryUpdate(fileName: String, folder: String): FclBridgeRepository.HorizonRegistryItem? {
                            val allowedKinds = when (folder) {
                                "shaderpacks" -> setOf("shader", "shaderpack")
                                "resourcepacks" -> setOf("resourcepack")
                                else -> setOf("mod")
                            }
                            val lower = fileName.lowercase()
                            return hzItems.firstOrNull { item ->
                                item.kind in allowedKinds && (
                                    item.fileName.lowercase() == lower ||
                                    lower.startsWith("${item.id.lowercase()}-") ||
                                    lower.startsWith("${item.id.lowercase()}.")
                                )
                            }
                        }

                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "Quản lý đã cài (Horizon)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            hzUpdateChecked = true
                                            hzRefreshTick++
                                            android.widget.Toast.makeText(loaderCtx, "Đang kiểm tra cập nhật từ kho Horizon...", android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cập nhật", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(
                                        onClick = { hzFilePicker.launch(arrayOf("*/*")) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cài bằng tệp", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "shaderpacks" to "Shaderpacks",
                                        "horizon-mods" to "Mod (.hmod)",
                                        "resourcepacks" to "Tài nguyên"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = hzManageFolder == key,
                                            onClick = { hzManageFolder = key },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                if (installedFiles.isEmpty()) {
                                    Text(
                                        "Chưa có tệp nào trong mục này.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    installedFiles.forEach { file ->
                                        val isModFolder = hzManageFolder == "horizon-mods"
                                        val modId = remember(file.name, isModFolder) {
                                            if (isModFolder) repository.readHorizonModId(file) else null
                                        }
                                        val modStates = remember(hzInstalledTick, isModFolder) {
                                            if (isModFolder) repository.readHorizonModStates() else emptyMap()
                                        }
                                        val modEnabled = modId != null && (modStates[modId] ?: false)
                                        val match = remember(file.name, hzManageFolder, hzItems) {
                                            findRegistryUpdate(file.name, hzManageFolder)
                                        }
                                        val hasNewer = match != null && !match.fileName.equals(file.name, ignoreCase = true)
                                        val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    file.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    (if (sizeKb >= 1024) "${sizeKb / 1024} MB" else "$sizeKb KB") +
                                                        (if (isModFolder && modId != null) (if (modEnabled) " • Đã bật" else " • Đang tắt") else "") +
                                                        when {
                                                            hasNewer -> " • Có bản mới v${match!!.version}"
                                                            hzUpdateChecked && match != null -> " • Đã mới nhất (v${match.version})"
                                                            else -> ""
                                                        },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasNewer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isModFolder && modId != null) {
                                                Switch(
                                                    checked = modEnabled,
                                                    onCheckedChange = { checked ->
                                                        repository.setHorizonModEnabled(modId, checked)
                                                        hzInstalledTick++
                                                    }
                                                )
                                            }
                                            if (hasNewer && match != null) {
                                                FilledTonalButton(
                                                    enabled = hzDownloadingId == null,
                                                    onClick = {
                                                        hzDownloadingId = "upd_${match.id}"
                                                        hzScope.launch {
                                                            val res = repository.downloadHorizonItem(versionId, match)
                                                            hzDownloadingId = null
                                                            res.onSuccess {
                                                                if (!file.name.equals(match.fileName, ignoreCase = true)) {
                                                                    file.delete()
                                                                }
                                                                hzInstalledTick++
                                                                android.widget.Toast.makeText(loaderCtx, "Đã cập nhật ${match.name} v${match.version}", android.widget.Toast.LENGTH_SHORT).show()
                                                            }.onFailure { err ->
                                                                android.widget.Toast.makeText(loaderCtx, "Lỗi cập nhật: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    if (hzDownloadingId == "upd_${match.id}") {
                                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Text("Cập nhật", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                            IconButton(onClick = {
                                                if (file.delete()) {
                                                    hzInstalledTick++
                                                    android.widget.Toast.makeText(loaderCtx, "Đã xóa ${file.name}", android.widget.Toast.LENGTH_SHORT).show()
                                                } else {
                                                    android.widget.Toast.makeText(loaderCtx, "Không thể xóa ${file.name}", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Paginated Official Horizon Rust Registry Browser (5 items/page)
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Kho Mod & Shader Horizon",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { hzRefreshTick++ }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "shader" to "Shader (.hshader)",
                                        "shaderpack" to "Shaderpack (.zip)",
                                        "mod" to "Mod (.hmod)",
                                        "modpack" to "Modpack (.hpack)",
                                        "resourcepack" to "Tài nguyên (.zip)"
                                    ).forEach { (kindKey, label) ->
                                        FilterChip(
                                            selected = hzKind == kindKey,
                                            onClick = {
                                                hzKind = kindKey
                                                hzPage = 0
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = hzQuery,
                                    onValueChange = {
                                        hzQuery = it
                                        hzPage = 0
                                    },
                                    label = { Text("Tìm shader / mod Horizon...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                when {
                                    hzLoading -> Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text("Đang tải kho Horizon...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    hzError != null -> Text(
                                        "Lỗi: $hzError",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    filteredHz.isEmpty() -> Text(
                                        "Không tìm thấy mục nào phù hợp.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    else -> {
                                        val _tick = hzInstalledTick
                                        hzPageItems.forEach { item ->
                                            val installed = remember(item.fileName, item.kind, _tick) {
                                                java.io.File(repository.horizonItemTargetDir(versionId, item.kind), item.fileName).exists()
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        item.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (item.summary.isNotBlank()) {
                                                        Text(
                                                            item.summary,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    val sizeKb = (item.sizeBytes / 1024L).coerceAtLeast(1L)
                                                    Text(
                                                        "v${item.version} • ${if (sizeKb >= 1024) "${sizeKb / 1024} MB" else "$sizeKb KB"}" +
                                                            if (item.authors.isNotBlank()) " • ${item.authors}" else "",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                FilledTonalButton(
                                                    enabled = hzDownloadingId == null,
                                                    onClick = {
                                                        hzDownloadingId = item.id
                                                        hzScope.launch {
                                                            val res = repository.downloadHorizonItem(versionId, item)
                                                            hzDownloadingId = null
                                                            res.onSuccess {
                                                                hzInstalledTick++
                                                                android.widget.Toast.makeText(
                                                                    loaderCtx,
                                                                    "Đã tải ${item.name}",
                                                                    android.widget.Toast.LENGTH_SHORT
                                                                ).show()
                                                            }.onFailure { err ->
                                                                android.widget.Toast.makeText(
                                                                    loaderCtx,
                                                                    "Lỗi tải: ${err.message}",
                                                                    android.widget.Toast.LENGTH_LONG
                                                                ).show()
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                ) {
                                                    if (hzDownloadingId == item.id) {
                                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Text(if (installed) "Cài lại" else "Tải về", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                            }
                                        }
                                        // Pagination controls (5 items / page)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                enabled = hzSafePage > 0,
                                                onClick = { hzPage = (hzSafePage - 1).coerceAtLeast(0) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Text("← Trước")
                                            }
                                            Text(
                                                "Trang ${hzSafePage + 1} / $hzTotalPages (${filteredHz.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedButton(
                                                enabled = hzSafePage < hzTotalPages - 1,
                                                onClick = { hzPage = (hzSafePage + 1).coerceAtMost(hzTotalPages - 1) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Text("Sau →")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        } // end else (hz_mods, hz_shaders, hz_res)
                    }
                    else -> {
                        // Existing "Cấu hình" cards below!

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Dùng cài đặt toàn cục (Global)", "Use global settings"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Tắt để cấu hình riêng RAM, Java, Renderer, Vulkan cho bản này", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = usesGlobal, onCheckedChange = {
                        usesGlobal = it
                        repository.setVersionUsesGlobal(versionId, it)
                        snapshot = repository.readVersionSettings(versionId)
                    })
                }
            }
        }

        // Mod Loader / Component Updater & Changer
        val activeLoaders = remember(installedLoaders) { installedLoaders.filter { it.version != null } }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Mod Loader & Thành phần", "Mod Loader & Components"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            if (activeLoaders.isEmpty()) "Vanilla (Chưa cài Mod Loader) • MC ${versionSummary?.gameVersion.orEmpty()}"
                            else activeLoaders.joinToString(" • ") { "${it.label} ${it.version}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { installedLoaders = repository.getInstalledLoaders(versionId) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                    }
                }
                Button(
                    onClick = { showLoaderManagerDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("Cài đặt / Cập nhật Mod Loader", "Install / Update Mod Loader"))
                }
            }
        }

        if (showLoaderManagerDialog) {
            val mcVer = versionSummary?.gameVersion.orEmpty()
            var selectedInfo by remember(installedLoaders) {
                mutableStateOf(activeLoaders.firstOrNull() ?: installedLoaders.first())
            }
            var loaderVers by remember(selectedInfo.type, mcVer) { mutableStateOf<List<ComponentRemoteVersion>>(emptyList()) }
            var loading by remember(selectedInfo.type, mcVer) { mutableStateOf(true) }
            var errText by remember(selectedInfo.type, mcVer) { mutableStateOf<String?>(null) }
            var pickedVer by remember(selectedInfo.type, mcVer) { mutableStateOf<ComponentRemoteVersion?>(null) }
            var loaderSearchDraft by remember(selectedInfo.type, mcVer) { mutableStateOf("") }

            LaunchedEffect(selectedInfo.type, mcVer) {
                loading = true
                errText = null
                val res = repository.fetchComponentVersions(mcVer, selectedInfo.type)
                loading = false
                res.onSuccess { list ->
                    loaderVers = list
                    pickedVer = list.firstOrNull { it.selfVersion == selectedInfo.version } ?: list.firstOrNull()
                }.onFailure { err ->
                    errText = err.message ?: "Không tải được danh sách phiên bản"
                }
            }

            val filteredLoaderVers = remember(loaderVers, loaderSearchDraft) {
                val q = loaderSearchDraft.trim().lowercase()
                if (q.isBlank()) loaderVers else loaderVers.filter { it.selfVersion.lowercase().contains(q) }
            }

            val isFabricInstalled = installedLoaders.any { it.type == GameComponentType.FABRIC && it.version != null }
            val showFabricApi = isFabricInstalled || selectedInfo.type == GameComponentType.FABRIC || selectedInfo.type == GameComponentType.FABRIC_API
            val visibleLoaders = installedLoaders.filter { it.type != GameComponentType.FABRIC_API || showFabricApi }

            Dialog(
                onDismissRequest = { showLoaderManagerDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .fillMaxHeight(0.88f),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Mod Loader & Thành phần (MC $mcVer)",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (activeLoaders.isEmpty()) "Hiện tại: Vanilla (Chưa cài Mod Loader)"
                                    else "Đang cài: " + activeLoaders.joinToString(" • ") { "${it.label} ${it.version}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { showLoaderManagerDialog = false }) { Text("Đóng") }
                        }

                        // 2-column body: Left = Versions list + search, Right = Mod Loader options + actions
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // LEFT COLUMN: Search + Version list
                            Column(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = loaderSearchDraft,
                                    onValueChange = { loaderSearchDraft = it },
                                    placeholder = { Text("Tìm phiên bản ${selectedInfo.label}...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    when {
                                        loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                                Text("Đang tải danh sách ${selectedInfo.label}...")
                                            }
                                        }
                                        errText != null -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text(errText.orEmpty(), color = MaterialTheme.colorScheme.error)
                                        }
                                        loaderVers.isEmpty() -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text("Không có bản dựng ${selectedInfo.label} nào hỗ trợ Minecraft $mcVer.")
                                        }
                                        filteredLoaderVers.isEmpty() -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text("Không tìm thấy phiên bản khớp với \"$loaderSearchDraft\".", style = MaterialTheme.typography.bodySmall)
                                        }
                                        else -> LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            val latestVersion = loaderVers.firstOrNull()?.selfVersion
                                            items(filteredLoaderVers, key = { it.selfVersion }) { cv ->
                                                val selected = pickedVer == cv
                                                val tags = buildList {
                                                    if (cv.selfVersion == latestVersion) add("Mới nhất")
                                                    if (cv.selfVersion == selectedInfo.version) add("Đang dùng")
                                                }.joinToString(" • ")
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { pickedVer = cv },
                                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                                    else MaterialTheme.colorScheme.surfaceContainer
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        RadioButton(selected = selected, onClick = { pickedVer = cv })
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                cv.selfVersion,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                            if (tags.isNotBlank()) {
                                                                Text(tags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // RIGHT COLUMN: Mod Loader selector + installed status + action buttons
                            Column(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Chọn Mod Loader",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    visibleLoaders.forEach { info ->
                                        val isSelected = selectedInfo.type == info.type
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { selectedInfo = info },
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        info.label,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                    Text(
                                                        if (info.version != null) "Đang cài: ${info.version}" else "Chưa cài đặt",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (info.version != null) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (info.version != null) {
                                                    Icon(
                                                        Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (selectedInfo.version != null) {
                                        OutlinedButton(
                                            onClick = {
                                                val typeToRemove = selectedInfo.type
                                                showLoaderManagerDialog = false
                                                repository.removeLoader(loaderCtx, versionId, typeToRemove) {
                                                    installedLoaders = repository.getInstalledLoaders(versionId)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("Gỡ", color = MaterialTheme.colorScheme.error) }
                                    }
                                    Button(
                                        enabled = pickedVer != null,
                                        onClick = {
                                            val chosen = pickedVer ?: return@Button
                                            showLoaderManagerDialog = false
                                            repository.installOrUpdateLoader(loaderCtx, versionId, chosen) {
                                                installedLoaders = repository.getInstalledLoaders(versionId)
                                            }
                                        },
                                        modifier = Modifier.weight(1.4f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text(if (selectedInfo.version != null) "Cập nhật" else "Cài đặt") }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (versionSummary?.gameVersion?.startsWith("26.") == true) {
            var horizonBackend by remember(versionId) { mutableStateOf(repository.getHorizonGraphicsBackend()) }
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backend đồ họa (MC 26+ / Horizon Rust)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Chọn API đồ họa khi khởi chạy nhân Horizon Rust (hỗ trợ từ Minecraft 26 trở lên)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = horizonBackend == "vulkan",
                            onClick = {
                                repository.setHorizonGraphicsBackend("vulkan")
                                horizonBackend = "vulkan"
                            },
                            label = { Text("Vulkan") }
                        )
                        FilterChip(
                            selected = horizonBackend == "gl",
                            onClick = {
                                repository.setHorizonGraphicsBackend("gl")
                                horizonBackend = "gl"
                            },
                            label = { Text("OpenGL (GLES)") }
                        )
                    }
                    Button(
                        onClick = { repository.launchHorizon(loaderCtx, horizonBackend) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Khởi chạy thẳng bằng Horizon (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})")
                    }
                }
            }
        }

        if (!usesGlobal) {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Renderer đồ họa", "Graphics Renderer"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        renderers.forEach { r ->
                            val chipLabel = if (r.source.isNotBlank()) "${r.name} (${r.source})" else r.name
                            FilterChip(
                                selected = snapshot.rendererId == r.id,
                                onClick = { update { renderer = r.id } },
                                label = { Text(chipLabel) }
                            )
                        }
                    }
                    val verCtx = LocalContext.current
                    renderers.firstOrNull { it.id == snapshot.rendererId && repository.hasRendererConfig(it) }?.let { r ->
                        val selectedLabel = if (r.source.isNotBlank()) "${r.name} (${r.source})" else "${r.name} (Tích hợp)"
                        FilledTonalButton(
                            onClick = { repository.openRendererConfigDialog(verCtx, r) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cài đặt $selectedLabel")
                        }
                    }
                    HorizontalDivider()
                    Text("Graphics Backend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("default", "opengl", "vulkan").forEach { backend ->
                            FilterChip(
                                selected = snapshot.graphicsBackend == backend,
                                onClick = { update { graphicsBackend = backend } },
                                label = { Text(backend.uppercase()) }
                            )
                        }
                    }
                }
            }

            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Vulkan Driver", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        drivers.forEach { d ->
                            FilterChip(
                                selected = snapshot.driverName == d.driver,
                                onClick = { update { driver = d.driver } },
                                label = { Text("${d.driver} (${d.gpu})") }
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dùng Vulkan Driver của hệ thống", style = MaterialTheme.typography.titleSmall)
                            Text("Bật nếu GPU hỗ trợ driver gốc tốt hơn Turnip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = snapshot.vkDriverSystem, onCheckedChange = { update { isVKDriverSystem = it } })
                    }
                }
            }

            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Java Runtime", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = snapshot.javaName == "Auto", onClick = { update { java = "Auto" } }, label = { Text("Auto") })
                        javaVersions.filter { !it.name.equals("Auto", ignoreCase = true) }.forEach { jv ->
                            FilterChip(selected = snapshot.javaName == jv.name, onClick = { update { java = jv.name } }, label = { Text(jv.name) })
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tự động RAM (${snapshot.maxMemoryMb} MB)", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = snapshot.autoMemory, onCheckedChange = { update { isAutoMemory = it } })
                    }
                    if (!snapshot.autoMemory) {
                        val maxMemLimit = (snapshot.totalMemoryMb * 0.85f).coerceAtLeast(1024f)
                        Slider(
                            value = snapshot.maxMemoryMb.toFloat().coerceIn(512f, maxMemLimit),
                            onValueChange = { mb -> update { maxMemory = (mb / 128f).roundToInt() * 128 } },
                            valueRange = 512f..maxMemLimit
                        )
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Cách ly thư mục phiên bản", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = snapshot.isolateGameDir, onCheckedChange = { update { isIsolateGameDir = it } })
                    }
                    OutlinedTextField(
                        value = serverIpDraft,
                        onValueChange = { serverIpDraft = it; update { serverIp = it } },
                        label = { Text("Tự vào Server (IP:Port)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = javaArgsDraft,
                        onValueChange = { javaArgsDraft = it; update { javaArgs = it } },
                        label = { Text("JVM Arguments") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mcArgsDraft,
                        onValueChange = { mcArgsDraft = it; update { minecraftArgs = it } },
                        label = { Text("Minecraft Arguments") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
                    } // else ("config")
                } // when (activeTab)
            } // right Column
        } // main Row
    } // outer Column
}

@Composable
private fun LocalModsView(
    repository: FclBridgeRepository,
    versionId: String,
    onBack: () -> Unit,
    onOpenDownloadMods: () -> Unit,
    onOpenDownloadMod: (LocalModSummary) -> Unit
) {
    val scope = rememberCoroutineScope()
    var mods by remember { mutableStateOf<List<LocalModSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var modSearchQuery by remember(versionId) { mutableStateOf("") }

    val filteredMods = remember(mods, modSearchQuery) {
        val q = modSearchQuery.trim().lowercase()
        if (q.isBlank()) mods
        else mods.filter {
            it.name.lowercase().contains(q) ||
                it.fileName.lowercase().contains(q) ||
                it.loaderName.lowercase().contains(q)
        }
    }

    fun reload() {
        scope.launch {
            loading = true
            mods = repository.loadModsForVersion(versionId)
            loading = false
        }
    }

    LaunchedEffect(versionId) { reload() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại") }
            Text("Mods: $versionId (${mods.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { reload() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới") }
            Button(onClick = onOpenDownloadMods, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Tải Mod")
            }
        }

        if (!loading && mods.isNotEmpty()) {
            OutlinedTextField(
                value = modSearchQuery,
                onValueChange = { modSearchQuery = it },
                placeholder = { Text("Tìm kiếm mod trong phiên bản...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (loading) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
        } else if (mods.isEmpty()) {
            Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Chưa có Mod nào trong phiên bản này")
                }
            }
        } else if (filteredMods.isEmpty()) {
            Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Không tìm thấy Mod nào khớp với \"$modSearchQuery\"")
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredMods, key = { it.fileName }) { mod ->
                    val iconBitmap = remember(mod.fileName, mod.iconBytes) {
                        mod.iconBytes?.let { bytes ->
                            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                        }
                    }
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconBitmap != null) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = mod.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Extension,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = mod.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (mod.loaderName.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = mod.loaderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "${mod.version.ifBlank { "?" }} • ${mod.fileName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onOpenDownloadMod(mod) }) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = "Đi tới trang tải mod",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = mod.isActive,
                                onCheckedChange = {
                                    scope.launch {
                                        repository.toggleMod(versionId, mod)
                                        reload()
                                    }
                                }
                            )
                            IconButton(onClick = {
                                scope.launch {
                                    repository.deleteMod(versionId, mod)
                                    reload()
                                }
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
