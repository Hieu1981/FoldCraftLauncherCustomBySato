package com.zalithfcl.ui.screens

import com.zalithfcl.ui.i18n.UiI18n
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
                        Text(tr("Bấm \"Cài game mới\" để tải Minecraft qua nhân FCL", "Tap \"Install game\" to download Minecraft"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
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
                                    Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa", "Delete"), tint = MaterialTheme.colorScheme.error)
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
                }) { Text(tr("Lưu", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(tr("Hủy", "Cancel")) }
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
                }) { Text(tr("Xóa", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(tr("Hủy", "Cancel")) }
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
                TextButton(onClick = { showAddProfile = false }) { Text(tr("Hủy", "Cancel")) }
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
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = tr("Quay lại", "Back")) }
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
                                    OutlinedButton(onClick = { activeTab = "worlds" }, shape = RoundedCornerShape(50)) { Text(tr("Thế giới", "Worlds")) }
                                    OutlinedButton(onClick = { activeTab = "resourcepacks" }, shape = RoundedCornerShape(50)) { Text("Resource pack") }
                                    OutlinedButton(onClick = { activeTab = "shaderpacks" }, shape = RoundedCornerShape(50)) { Text(tr("Shader", "Shaders")) }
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
                            else -> tr("Chưa có gói shader", "No shaderpacks")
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
                                        placeholder = { Text(tr("Tìm kiếm", "Search")) },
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
                                        Text(tr(" Nhập", " Import"), style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (activeTab != "worlds") {
                                        FilledTonalButton(
                                            onClick = onOpenDownload,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(tr(" Tải xuống", " Download"), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    IconButton(onClick = { resTick++ }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = tr("Làm mới", "Refresh"))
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
                                            Text(tr("Phiên bản này không có mod loader, không dùng mod được", "This version has no mod loader and cannot load mods"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                if (horizonSupported && activeTab != "mods") {
                                    Text(
                                        tr("Dùng chung giữa Minecraft gốc và Horizon Rust.", "Shared between vanilla Minecraft and Horizon Rust."),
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
                                        val isJavaMod = activeTab == "mods" && file.isFile && (
                                            file.name.endsWith(".jar", ignoreCase = true) ||
                                                file.name.endsWith(".jar.disabled", ignoreCase = true)
                                            )
                                        val isEnabled = !file.name.endsWith(".disabled", ignoreCase = true)
                                        var modMeta by remember(file.absolutePath, file.lastModified(), isJavaMod) {
                                            mutableStateOf<JavaModRowMeta?>(null)
                                        }
                                        LaunchedEffect(file.absolutePath, file.lastModified(), isJavaMod) {
                                            if (isJavaMod) {
                                                modMeta = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    readJavaModRowMeta(file)
                                                }
                                            }
                                        }
                                        val openModPage: () -> Unit = {
                                            val rawUrl = modMeta?.pageUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                                            val fallbackQuery = (modMeta?.displayName ?: file.name
                                                .removeSuffix(".disabled")
                                                .removeSuffix(".jar")
                                                .substringBefore("-")
                                                .substringBefore("+"))
                                            val targetUrl = rawUrl ?: "https://modrinth.com/mods?q=${android.net.Uri.encode(fallbackQuery)}"
                                            runCatching {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(targetUrl)
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                loaderCtx.startActivity(intent)
                                            }
                                        }
                                        val openModDesc = tr("Mở trang mod", "Open mod page")
                                        val deleteDesc = tr("Xóa", "Delete")
                                        val disabledLabel = tr("Đã tắt", "Disabled")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                                        alpha = if (isJavaMod && !isEnabled) 0.35f else 0.6f
                                                    )
                                                )
                                                .then(
                                                    if (isJavaMod) Modifier.clickable(onClick = openModPage)
                                                    else Modifier
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (isJavaMod) {
                                                val bmp = modMeta?.icon
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = null,
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Extension,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(20.dp),
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            } else {
                                                Icon(
                                                    if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Layers,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    modMeta?.displayName?.takeIf { isJavaMod && it.isNotBlank() } ?: file.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isJavaMod) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isJavaMod && !isEnabled) 0.6f else 1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isJavaMod) {
                                                    val sub = buildString {
                                                        if (!isEnabled) append("$disabledLabel • ")
                                                        modMeta?.version?.takeIf { it.isNotBlank() }?.let { append("v$it • ") }
                                                        append(file.name)
                                                    }
                                                    Text(
                                                        sub,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (isJavaMod) {
                                                IconButton(onClick = openModPage) {
                                                    Icon(
                                                        Icons.Rounded.OpenInNew,
                                                        contentDescription = openModDesc,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                androidx.compose.material3.Switch(
                                                    checked = isEnabled,
                                                    onCheckedChange = { enable ->
                                                        val targetName = if (enable) {
                                                            file.name.removeSuffix(".disabled")
                                                        } else {
                                                            if (file.name.endsWith(".disabled", ignoreCase = true)) file.name else "${file.name}.disabled"
                                                        }
                                                        val target = java.io.File(file.parentFile, targetName)
                                                        if (file.renameTo(target)) {
                                                            resTick++
                                                        }
                                                    }
                                                )
                                            }
                                            IconButton(onClick = {
                                                val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                                                if (ok) {
                                                    resTick++
                                                    android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã xóa ${file.name}", "Deleted ${file.name}"), android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = deleteDesc, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
                                Text("Horizon Rust (MC ${repository.getHorizonGameVersion(versionId)} Native)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    tr("Đồng bộ trực tiếp saves, resourcepacks, shaderpacks và screenshots với thư mục phiên bản gốc: ${runDir?.absolutePath.orEmpty()}", "Syncs saves, resourcepacks, shaderpacks and screenshots directly with: ${runDir?.absolutePath.orEmpty()}"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tr("Backend đồ họa", "Graphics Backend"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(tr("Vulkan (nhanh) hoặc OpenGL (tương thích)", "Vulkan (fast) or OpenGL (compatible)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        Text(tr("Tắt HDR10 & Ray Queries", "Disable HDR10 & Ray Queries"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(tr("Khuyên bật trên Adreno 830 / Android 17 để tránh crash Vulkan", "Recommended on Adreno 830 / Android 17 to prevent Vulkan crashes"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    Text(tr("Khởi chạy Horizon Rust (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})", "Launch Horizon Rust (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})"))
                                }
                                OutlinedButton(
                                    onClick = {
                                        repository.clearHorizonPreparedResources(versionId)
                                        repository.launchHorizon(loaderCtx, horizonBackend, versionId)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Biên dịch lại tài nguyên (Prepare)", "Re-prepare resources"))
                                }
                                Text(
                                    tr("Nguồn tải riêng của Horizon: horizon-rust.github.io/horizon-mods/index.json (đã tự động lọc gói tương thích Android: .hshader, .zip shaderpack/resourcepack, .hmod WASM/content).", "Horizon registry: horizon-rust.github.io/horizon-mods/index.json (auto-filtered for Android: .hshader, .zip packs, .hmod WASM/content)."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        } else { // only for hz_mods, hz_shaders, hz_res tabs

                        // Official Horizon Rust Registry Browser (paginated, 5 items/page) + Installed Manager
                        val hzScope = rememberCoroutineScope()
                        var hzKind by remember(versionId) { mutableStateOf("shader") }
                        val hzActiveMcVer = remember(versionId) { repository.getHorizonGameVersion(versionId) }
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
                                } ?: error(UiI18n.tr("Không đọc được tệp đã chọn", "Cannot read selected file"))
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
                                        android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã cài $saved vào shaderpacks", "Installed $saved to shaderpacks"), android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Không thể cài tệp đã chọn", "Failed to install selected file"), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                lower.endsWith(".hmod") -> {
                                    val dir = repository.horizonItemTargetDir(versionId, "mod")
                                    val saved = copyUriToDir(uri, dir)
                                    if (saved != null) {
                                        val modId = repository.readHorizonModId(java.io.File(dir, saved))
                                        if (modId != null) repository.setHorizonModEnabled(modId, true, versionId)
                                        hzInstalledTick++
                                        android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã cài & bật $saved vào horizon-mods", "Installed & enabled $saved in horizon-mods"), android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Không thể cài tệp đã chọn", "Failed to install selected file"), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                lower.endsWith(".zip") -> {
                                    hzPendingZipUri = uri
                                }
                                else -> {
                                    android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Chỉ hỗ trợ tệp .hshader, .hmod hoặc .zip", "Only .hshader, .hmod, or .zip files are supported"), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }

                        if (hzPendingZipUri != null) {
                            val zipUri = hzPendingZipUri!!
                            AlertDialog(
                                onDismissRequest = { hzPendingZipUri = null },
                                title = { Text(tr("Chọn loại gói .zip", "Select .zip pack type")) },
                                text = { Text(tr("Bạn muốn cài tệp .zip này làm Shaderpack hay Resource Pack?", "Install this .zip as a Shaderpack or Resource Pack?")) },
                                confirmButton = {
                                    TextButton(onClick = {
                                        val saved = copyUriToDir(zipUri, repository.horizonItemTargetDir(versionId, "shaderpack"))
                                        hzPendingZipUri = null
                                        if (saved != null) {
                                            hzInstalledTick++
                                            android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã cài $saved vào shaderpacks", "Installed $saved to shaderpacks"), android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("Shaderpack") }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        val saved = copyUriToDir(zipUri, repository.horizonItemTargetDir(versionId, "resourcepack"))
                                        hzPendingZipUri = null
                                        if (saved != null) {
                                            hzInstalledTick++
                                            android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã cài $saved vào resourcepacks", "Installed $saved to resourcepacks"), android.widget.Toast.LENGTH_SHORT).show()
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
                                .onFailure { hzError = it.message ?: UiI18n.tr("Không tải được kho Horizon", "Failed to load Horizon registry") }
                        }

                        val filteredHz = remember(hzItems, hzKind, hzActiveMcVer, hzQuery) {
                            val q = hzQuery.trim().lowercase()
                            val filterByMc = hzKind == "mod" || hzKind == "modpack"
                            hzItems.filter { item ->
                                item.kind == hzKind &&
                                    (!filterByMc || item.gameVersion.isBlank() || item.gameVersion == hzActiveMcVer) &&
                                    (q.isBlank() ||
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
                                item.kind in allowedKinds &&
                                    (folder != "horizon-mods" || item.gameVersion.isBlank() || item.gameVersion == hzActiveMcVer) && (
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
                                        tr("Quản lý đã cài (Horizon)", "Installed Manager (Horizon)"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            hzUpdateChecked = true
                                            hzRefreshTick++
                                            android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đang kiểm tra cập nhật từ kho Horizon...", "Checking Horizon registry for updates..."), android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Cập nhật", "Update"), style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(
                                        onClick = { hzFilePicker.launch(arrayOf("*/*")) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Cài bằng tệp", "Import file"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "shaderpacks" to "Shaderpacks",
                                        "horizon-mods" to "Mod (.hmod)",
                                        "resourcepacks" to tr("Tài nguyên", "Resources")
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
                                        tr("Chưa có tệp nào trong mục này.", "No files installed here."),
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
                                            if (isModFolder) repository.readHorizonModStates(versionId) else emptyMap()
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
                                                        (if (isModFolder && modId != null) (if (modEnabled) tr(" • Đã bật", " • Enabled") else tr(" • Đang tắt", " • Disabled")) else "") +
                                                        when {
                                                            hasNewer -> tr(" • Có bản mới v${match!!.version}", " • Update v${match!!.version}")
                                                            hzUpdateChecked && match != null -> tr(" • Đã mới nhất (v${match.version})", " • Up to date (v${match.version})")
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
                                                        repository.setHorizonModEnabled(modId, checked, versionId)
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
                                                                android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã cập nhật ${match.name} v${match.version}", "Updated ${match.name} v${match.version}"), android.widget.Toast.LENGTH_SHORT).show()
                                                            }.onFailure { err ->
                                                                android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Lỗi cập nhật: ${err.message}", "Update failed: ${err.message}"), android.widget.Toast.LENGTH_LONG).show()
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    if (hzDownloadingId == "upd_${match.id}") {
                                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Text(tr("Cập nhật", "Update"), style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                            IconButton(onClick = {
                                                if (file.delete()) {
                                                    hzInstalledTick++
                                                    android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Đã xóa ${file.name}", "Deleted ${file.name}"), android.widget.Toast.LENGTH_SHORT).show()
                                                } else {
                                                    android.widget.Toast.makeText(loaderCtx, UiI18n.tr("Không thể xóa ${file.name}", "Could not delete ${file.name}"), android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa", "Delete"), tint = MaterialTheme.colorScheme.error)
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
                                    if (hzKind == "mod" || hzKind == "modpack") {
                                        Text(
                                            "MC $hzActiveMcVer",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { hzRefreshTick++ }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = tr("Làm mới", "Refresh"))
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
                                        "resourcepack" to tr("Tài nguyên (.zip)", "Resources (.zip)")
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
                                    label = { Text(tr("Tìm shader / mod Horizon...", "Search Horizon shaders / mods...")) },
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
                                        Text(tr("Đang tải kho Horizon...", "Loading Horizon registry..."), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    hzError != null -> Text(
                                        tr("Lỗi: $hzError", "Error: $hzError"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    filteredHz.isEmpty() -> Text(
                                        tr("Không tìm thấy mục nào phù hợp.", "No matching items found."),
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
                                                                    UiI18n.tr("Đã tải ${item.name}", "Downloaded ${item.name}"),
                                                                    android.widget.Toast.LENGTH_SHORT
                                                                ).show()
                                                            }.onFailure { err ->
                                                                android.widget.Toast.makeText(
                                                                    loaderCtx,
                                                                    UiI18n.tr("Lỗi tải: ${err.message}", "Download failed: ${err.message}"),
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
                                                        Text(if (installed) tr("Cài lại", "Reinstall") else tr("Tải về", "Download"), style = MaterialTheme.typography.labelMedium)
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
                                                Text(tr("← Trước", "← Prev"))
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
                                                Text(tr("Sau →", "Next →"))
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
                        Text(tr("Tắt để cấu hình riêng RAM, Java, Renderer, Vulkan cho bản này", "Disable to customize RAM, Java, Renderer & Vulkan for this version"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            if (activeLoaders.isEmpty()) tr("Vanilla (Chưa cài Mod Loader) • MC ${versionSummary?.gameVersion.orEmpty()}", "Vanilla (No Mod Loader) • MC ${versionSummary?.gameVersion.orEmpty()}")
                            else activeLoaders.joinToString(" • ") { "${it.label} ${it.version}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { installedLoaders = repository.getInstalledLoaders(versionId) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = tr("Làm mới", "Refresh"))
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
                    errText = err.message ?: UiI18n.tr("Không tải được danh sách phiên bản", "Failed to load version list")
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
                                    tr("Mod Loader & Thành phần (MC $mcVer)", "Mod Loader & Components (MC $mcVer)"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (activeLoaders.isEmpty()) tr("Hiện tại: Vanilla (Chưa cài Mod Loader)", "Current: Vanilla (No Mod Loader)")
                                    else tr("Đang cài: ", "Installed: ") + activeLoaders.joinToString(" • ") { "${it.label} ${it.version}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { showLoaderManagerDialog = false }) { Text(tr("Đóng", "Close")) }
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
                                    placeholder = { Text(tr("Tìm phiên bản ${selectedInfo.label}...", "Search ${selectedInfo.label} version...")) },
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
                                                Text(tr("Đang tải danh sách ${selectedInfo.label}...", "Loading ${selectedInfo.label} versions..."))
                                            }
                                        }
                                        errText != null -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text(errText.orEmpty(), color = MaterialTheme.colorScheme.error)
                                        }
                                        loaderVers.isEmpty() -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text(tr("Không có bản dựng ${selectedInfo.label} nào hỗ trợ Minecraft $mcVer.", "No ${selectedInfo.label} builds support Minecraft $mcVer."))
                                        }
                                        filteredLoaderVers.isEmpty() -> Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                            Text(tr("Không tìm thấy phiên bản khớp với \"$loaderSearchDraft\".", "No versions matching \"$loaderSearchDraft\"."), style = MaterialTheme.typography.bodySmall)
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
                                                    if (cv.selfVersion == latestVersion) add(UiI18n.tr("Mới nhất", "Latest"))
                                                    if (cv.selfVersion == selectedInfo.version) add(UiI18n.tr("Đang dùng", "Installed"))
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
                                    tr("Chọn Mod Loader", "Select Mod Loader"),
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
                                                        if (info.version != null) tr("Đang cài: ${info.version}", "Installed: ${info.version}") else tr("Chưa cài đặt", "Not installed"),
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
                                        ) { Text(tr("Gỡ", "Remove"), color = MaterialTheme.colorScheme.error) }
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
                                    ) { Text(if (selectedInfo.version != null) tr("Cập nhật", "Update") else tr("Cài đặt", "Install")) }
                                }
                            }
                        }
                    }
                }
            }
        }

        val isMc26Plus = versionSummary?.gameVersion?.startsWith("26.") == true
        var horizonBackend by remember(versionId) { mutableStateOf(repository.getHorizonGraphicsBackend()) }
        val effectiveBackend = if (!usesGlobal) snapshot.graphicsBackend else if (horizonBackend == "gl") "opengl" else "vulkan"

        if (isMc26Plus || !usesGlobal) {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Backend đồ họa (Game gốc & Horizon Rust)", "Graphics Backend (Vanilla & Horizon Rust)"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                                selected = effectiveBackend == backend,
                                onClick = {
                                    if (!usesGlobal) {
                                        update { graphicsBackend = backend }
                                    }
                                    if (backend == "opengl") {
                                        repository.setHorizonGraphicsBackend("gl")
                                        horizonBackend = "gl"
                                    } else if (backend == "vulkan") {
                                        repository.setHorizonGraphicsBackend("vulkan")
                                        horizonBackend = "vulkan"
                                    }
                                },
                                label = { Text(backend.uppercase()) }
                            )
                        }
                    }
                    if (isMc26Plus) {
                        Button(
                            onClick = { repository.launchHorizon(loaderCtx, horizonBackend, versionId) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(tr("Khởi chạy thẳng bằng Horizon (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})", "Launch Horizon (${if (horizonBackend == "gl") "OpenGL" else "Vulkan"})"))
                        }
                    }
                }
            }
        }

        if (!usesGlobal) {
            if (effectiveBackend == "opengl") {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Renderer đồ họa", "Graphics Renderer"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            tr(
                                "Không khả dụng với Horizon Rust (Horizon dùng bộ dựng wgpu riêng).",
                                "Not available with Horizon Rust (Horizon uses its own wgpu renderer)."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                            val selectedLabel = if (r.source.isNotBlank()) "${r.name} (${r.source})" else tr("${r.name} (Tích hợp)", "${r.name} (Built-in)")
                            FilledTonalButton(
                                onClick = { repository.openRendererConfigDialog(verCtx, r) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Cài đặt $selectedLabel", "Configure $selectedLabel"))
                            }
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
                            Text(tr("Dùng Vulkan Driver của hệ thống", "Use system Vulkan driver"), style = MaterialTheme.typography.titleSmall)
                            Text(tr("Bật nếu GPU hỗ trợ driver gốc tốt hơn Turnip", "Enable if stock driver works better than Turnip"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(tr("Tự động RAM (${snapshot.maxMemoryMb} MB)", "Auto RAM (${snapshot.maxMemoryMb} MB)"), style = MaterialTheme.typography.titleSmall)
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
                        Text(tr("Cách ly thư mục phiên bản", "Isolate version directory"), style = MaterialTheme.typography.titleSmall)
                        Switch(checked = snapshot.isolateGameDir, onCheckedChange = { update { isIsolateGameDir = it } })
                    }
                    OutlinedTextField(
                        value = serverIpDraft,
                        onValueChange = { serverIpDraft = it; update { serverIp = it } },
                        label = { Text(tr("Tự vào Server (IP:Port)", "Auto-join server (IP:Port)")) },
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
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = tr("Quay lại", "Back")) }
            Text("Mods: $versionId (${mods.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { reload() }) { Icon(Icons.Rounded.Refresh, contentDescription = tr("Làm mới", "Refresh")) }
            Button(onClick = onOpenDownloadMods, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(tr(" Tải Mod", " Download Mods"))
            }
        }

        if (!loading && mods.isNotEmpty()) {
            OutlinedTextField(
                value = modSearchQuery,
                onValueChange = { modSearchQuery = it },
                placeholder = { Text(tr("Tìm kiếm mod trong phiên bản...", "Search installed mods...")) },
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
                    Text(tr("Chưa có Mod nào trong phiên bản này", "No mods installed"))
                }
            }
        } else if (filteredMods.isEmpty()) {
            Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(tr("Không tìm thấy Mod nào khớp với \"$modSearchQuery\"", "No mods matching \"$modSearchQuery\""))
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
                                    contentDescription = tr("Đi tới trang tải mod", "Go to download page"),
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
                                Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa", "Delete"), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class JavaModRowMeta(
    val displayName: String? = null,
    val version: String? = null,
    val pageUrl: String? = null,
    val icon: androidx.compose.ui.graphics.ImageBitmap? = null
)

private fun readJavaModRowMeta(file: java.io.File): JavaModRowMeta {
    var displayName: String? = null
    var version: String? = null
    var pageUrl: String? = null
    var iconPath: String? = null
    var iconBitmap: androidx.compose.ui.graphics.ImageBitmap? = null
    runCatching {
        java.util.zip.ZipFile(file).use { zip ->
            val fabricEntry = zip.getEntry("fabric.mod.json")
            if (fabricEntry != null) {
                val json = org.json.JSONObject(zip.getInputStream(fabricEntry).bufferedReader(Charsets.UTF_8).use { it.readText() })
                displayName = json.optString("name").takeIf { it.isNotBlank() }
                version = json.optString("version").takeIf { it.isNotBlank() }
                val contact = json.optJSONObject("contact")
                pageUrl = contact?.optString("homepage")?.takeIf { it.isNotBlank() }
                    ?: contact?.optString("sources")?.takeIf { it.isNotBlank() }
                val iconField = json.opt("icon")
                iconPath = when (iconField) {
                    is String -> iconField.takeIf { it.isNotBlank() }
                    is org.json.JSONObject -> {
                        val keys = iconField.keys().asSequence().toList()
                        val best = keys.maxByOrNull { it.toIntOrNull() ?: 0 }
                        best?.let { iconField.optString(it).takeIf { p -> p.isNotBlank() } }
                    }
                    else -> null
                }
            } else {
                val quiltEntry = zip.getEntry("quilt.mod.json")
                if (quiltEntry != null) {
                    val root = org.json.JSONObject(zip.getInputStream(quiltEntry).bufferedReader(Charsets.UTF_8).use { it.readText() })
                    val loader = root.optJSONObject("quilt_loader")
                    val meta = loader?.optJSONObject("metadata")
                    displayName = meta?.optString("name")?.takeIf { it.isNotBlank() }
                    version = loader?.optString("version")?.takeIf { it.isNotBlank() }
                    val contact = meta?.optJSONObject("contact")
                    pageUrl = contact?.optString("homepage")?.takeIf { it.isNotBlank() }
                        ?: contact?.optString("sources")?.takeIf { it.isNotBlank() }
                    iconPath = meta?.optString("icon")?.takeIf { it.isNotBlank() }
                } else {
                    val tomlEntry = zip.getEntry("META-INF/neoforge.mods.toml") ?: zip.getEntry("META-INF/mods.toml")
                    if (tomlEntry != null) {
                        val text = zip.getInputStream(tomlEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                        displayName = Regex("""^\s*displayName\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE)
                            .find(text)?.groupValues?.get(1)?.trim()
                        version = Regex("""^\s*version\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE)
                            .find(text)?.groupValues?.get(1)?.trim()
                            ?.takeIf { !it.startsWith("${") }
                        pageUrl = Regex("""^\s*displayURL\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE)
                            .find(text)?.groupValues?.get(1)?.trim()
                        iconPath = Regex("""^\s*logoFile\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE)
                            .find(text)?.groupValues?.get(1)?.trim()
                    }
                }
            }

            val candidates = buildList {
                iconPath?.trimStart('/')?.let { add(it) }
                add("icon.png")
                add("logo.png")
                add("pack.png")
            }
            for (cand in candidates) {
                val entry = zip.getEntry(cand) ?: continue
                if (entry.isDirectory || entry.size > 2 * 1024 * 1024L) continue
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    iconBitmap = bmp.asImageBitmap()
                    break
                }
            }
        }
    }
    return JavaModRowMeta(displayName = displayName, version = version, pageUrl = pageUrl, icon = iconBitmap)
}

