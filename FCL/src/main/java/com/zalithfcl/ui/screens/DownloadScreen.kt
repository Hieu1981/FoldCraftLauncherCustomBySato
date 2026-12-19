package com.zalithfcl.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tungsten.fcl.setting.DownloadSource
import com.tungsten.fclcore.download.ComponentRemoteVersion
import com.tungsten.fcllibrary.component.FCLActivity
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.RemoteGameVersionItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private enum class DownloadCategory(
    val title: String,
    val icon: ImageVector,
    val modrinthType: String?,
    val curseClassId: Int?,
    val targetSubFolder: String?,
    val placeholder: String
) {
    GAME("Phiên bản", Icons.Rounded.SportsEsports, null, null, null, "Tìm phiên bản Minecraft (1.21.4, 1.20.1...)"),
    MOD("Mods", Icons.Rounded.Extension, "mod", 6, "mods", "Tìm Mod (Modrinth / CurseForge)..."),
    MODPACK("Modpacks", Icons.Rounded.Inventory2, "modpack", 4471, null, "Tìm Modpack (Modrinth / CurseForge)..."),
    RESOURCE("Tài nguyên", Icons.Rounded.Image, "resourcepack", 12, "resourcepacks", "Tìm Resource Pack..."),
    SHADERS("Shaders", Icons.Rounded.AutoAwesome, "shader", 6552, "shaderpacks", "Tìm Shader...")
}

private enum class SearchPlatform(val id: String, val label: String) {
    ALL("all", "Tất cả nguồn"),
    MODRINTH("modrinth", "Modrinth"),
    CURSEFORGE("curseforge", "CurseForge")
}

private enum class GameVerFilter(val label: String) {
    RELEASE("Chính thức"),
    SNAPSHOT("Snapshot"),
    OLD("Bản cũ")
}

private data class RemoteProjectHit(
    val projectId: String,
    val slug: String,
    val title: String,
    val author: String,
    val description: String,
    val downloads: Long,
    val projectType: String,
    val platform: SearchPlatform,
    val webUrl: String,
    val directDownloadUrl: String? = null,
    val directFileName: String? = null,
    val directVersion: String? = null
)

private data class ModrinthFileInfo(
    val url: String,
    val fileName: String,
    val versionNumber: String
)

/**
 * Full Zalith Launcher 2 DownloadScreen completely replacing FCL's old DownloadUI:
 * - Game category fetches REAL Minecraft versions via FCL's GameVersionList and installs via GameBuilder + TaskDialog.
 * - Mods / ResourcePacks / Shaders search Modrinth API v2 and download directly into the selected version folder!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadScreen(
    repository: FclBridgeRepository,
    selectedVersionName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadSettings by repository.downloadSettings.collectAsStateWithLifecycle()

    var category by remember { mutableStateOf(DownloadCategory.GAME) }
    var searchPlatform by remember {
        val defId = repository.getDefaultSearchPlatform()
        mutableStateOf(SearchPlatform.entries.firstOrNull { it.id == defId } ?: SearchPlatform.ALL)
    }
    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Game versions state (from FCL's real GameVersionList)
    var remoteGameVersions by remember { mutableStateOf<List<RemoteGameVersionItem>>(emptyList()) }
    var verFilter by remember { mutableStateOf(GameVerFilter.RELEASE) }
    var installTarget by remember { mutableStateOf<RemoteGameVersionItem?>(null) }
    var customInstanceName by remember { mutableStateOf("") }

    // Multi-source search state
    var results by remember { mutableStateOf<List<RemoteProjectHit>>(emptyList()) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var modpackInstallTarget by remember { mutableStateOf<Pair<RemoteProjectHit, ModrinthFileInfo>?>(null) }
    var modpackNameDraft by remember { mutableStateOf("") }
    var localModpackTarget by remember { mutableStateOf<Pair<File, String>?>(null) }
    var showUrlModpackDialog by remember { mutableStateOf(false) }
    var urlModpackDraft by remember { mutableStateOf("") }
    var urlModpackNameDraft by remember { mutableStateOf("") }
    var showSourceConfigDialog by remember { mutableStateOf(false) }
    var modrinthBaseDraft by remember { mutableStateOf(repository.getModrinthApiBaseUrl()) }
    var curseKeyDraft by remember { mutableStateOf(repository.getEffectiveCurseApiKey()) }

    fun loadGameVersions() {
        isLoading = true
        errorMessage = null
        repository.fetchRemoteGameVersions { res ->
            isLoading = false
            res.onSuccess { list ->
                remoteGameVersions = list
            }.onFailure { err ->
                errorMessage = "Lỗi tải danh sách Minecraft: ${err.message}"
            }
        }
    }

    fun performSearch() {
        val mrType = category.modrinthType ?: return
        val cfClassId = category.curseClassId
        scope.launch {
            isLoading = true
            errorMessage = null
            val mrBase = repository.getModrinthApiBaseUrl()
            val cfKey = repository.getEffectiveCurseApiKey()

            if (searchPlatform == SearchPlatform.CURSEFORGE && cfKey.isBlank()) {
                isLoading = false
                results = emptyList()
                errorMessage = "Cần CurseForge API Key để tìm trên CurseForge. Nhấn biểu tượng cài đặt nguồn (bên cạnh) để nhập key hoặc chọn nguồn Modrinth."
                return@launch
            }

            runCatching {
                when (searchPlatform) {
                    SearchPlatform.MODRINTH -> searchModrinth(query, mrType, mrBase)
                    SearchPlatform.CURSEFORGE -> {
                        if (cfClassId == null) emptyList()
                        else searchCurseForge(query, cfClassId, cfKey)
                    }
                    SearchPlatform.ALL -> coroutineScope {
                        val mrJob = async { runCatching { searchModrinth(query, mrType, mrBase) }.getOrDefault(emptyList()) }
                        val cfJob = async {
                            if (cfClassId != null && cfKey.isNotBlank()) {
                                runCatching { searchCurseForge(query, cfClassId, cfKey) }.getOrDefault(emptyList())
                            } else emptyList()
                        }
                        val merged = (mrJob.await() + cfJob.await()).sortedByDescending { it.downloads }
                        if (merged.isEmpty()) {
                            // Try direct Modrinth once to surface real network error if any
                            searchModrinth(query, mrType, mrBase)
                        } else merged
                    }
                }
            }.onSuccess { list ->
                results = list
            }.onFailure { err ->
                errorMessage = "Không thể kết nối nguồn tìm kiếm: ${err.message}"
                results = emptyList()
            }
            isLoading = false
        }
    }

    LaunchedEffect(category, searchPlatform) {
        if (category == DownloadCategory.GAME) {
            if (remoteGameVersions.isEmpty()) loadGameVersions()
        } else {
            performSearch()
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Zalith2 signature Left NavigationRail (fixed width avoids Compose stretch)
        Column(
            modifier = Modifier
                .width(100.dp)
                .fillMaxHeight()
                .padding(start = 6.dp, top = 8.dp, bottom = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DownloadCategory.entries.forEach { item ->
                NavigationRailItem(
                    selected = category == item,
                    onClick = { category = item },
                    icon = { Icon(item.icon, contentDescription = item.title) },
                    label = { Text(item.title, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                )
            }
        }

        // Right Content Panel
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(category.placeholder) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                if (category == DownloadCategory.GAME) {
                    IconButton(onClick = { loadGameVersions() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                    }
                } else {
                    Button(
                        onClick = { performSearch() },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(54.dp)
                    ) { Text("Tìm") }
                }
                IconButton(onClick = {
                    modrinthBaseDraft = repository.getModrinthApiBaseUrl()
                    curseKeyDraft = repository.getEffectiveCurseApiKey()
                    showSourceConfigDialog = true
                }) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Tùy chỉnh nguồn tìm & tải")
                }
            }

            if (category == DownloadCategory.GAME) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameVerFilter.entries.forEach { f ->
                        FilterChip(
                            selected = verFilter == f,
                            onClick = { verFilter = f },
                            label = { Text(f.label) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = searchPlatform == platform,
                            onClick = { searchPlatform = platform },
                            label = { Text(platform.label) }
                        )
                    }
                    if (category == DownloadCategory.MODPACK) {
                        val act = context as? FCLActivity
                        FilledTonalButton(
                            onClick = {
                                if (act != null) {
                                    repository.pickAndInstallLocalModpack(act) { file, defaultName ->
                                        modpackNameDraft = defaultName
                                        localModpackTarget = file to defaultName
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Từ file")
                        }
                        FilledTonalButton(
                            onClick = {
                                urlModpackDraft = ""
                                urlModpackNameDraft = ""
                                showUrlModpackDialog = true
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Từ URL")
                        }
                    }
                }
            }

            when {
                isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                errorMessage != null -> Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(onClick = {
                            if (category == DownloadCategory.GAME) loadGameVersions() else performSearch()
                        }) { Text("Thử lại") }
                    }
                }
                category == DownloadCategory.GAME -> {
                    val filtered = remember(remoteGameVersions, verFilter, query) {
                        remoteGameVersions.filter { item ->
                            val typeMatch = when (verFilter) {
                                GameVerFilter.RELEASE -> item.type == ComponentRemoteVersion.Type.RELEASE
                                GameVerFilter.SNAPSHOT -> item.type == ComponentRemoteVersion.Type.SNAPSHOT || item.type == ComponentRemoteVersion.Type.PENDING
                                GameVerFilter.OLD -> item.type == ComponentRemoteVersion.Type.OLD
                            }
                            typeMatch && (query.isBlank() || item.id.contains(query, ignoreCase = true))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        installTarget = item
                                        customInstanceName = item.id
                                    },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.id, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = when (item.type) {
                                                ComponentRemoteVersion.Type.RELEASE -> "Bản phát hành chính thức"
                                                ComponentRemoteVersion.Type.SNAPSHOT -> "Bản thử nghiệm (Snapshot)"
                                                ComponentRemoteVersion.Type.OLD -> "Bản cổ điển"
                                                else -> item.type.name
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            installTarget = item
                                            customInstanceName = item.id
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Cài đặt")
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(results, key = { "${it.platform.id}_${it.projectId}" }) { hit ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hit.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(hit.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${hit.platform.label} • bởi ${hit.author} • ${formatDownloads(hit.downloads)} lượt tải",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 3.dp)
                                        )
                                    }
                                    val subFolder = category.targetSubFolder
                                    if (category == DownloadCategory.MODPACK) {
                                        FilledTonalButton(
                                            enabled = downloadingId == null,
                                            onClick = {
                                                scope.launch {
                                                    downloadingId = hit.projectId
                                                    val res = resolveProjectFileInfo(
                                                        hit = hit,
                                                        modrinthBaseUrl = repository.getModrinthApiBaseUrl(),
                                                        curseApiKey = repository.getEffectiveCurseApiKey()
                                                    )
                                                    downloadingId = null
                                                    res.onSuccess { info ->
                                                        modpackNameDraft = hit.title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                                        modpackInstallTarget = hit to info
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, "Lỗi lấy thông tin modpack: ${err.message}", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (downloadingId == hit.projectId) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text(" Cài")
                                            }
                                        }
                                    } else if (subFolder != null && !selectedVersionName.isNullOrBlank()) {
                                        FilledTonalButton(
                                            enabled = downloadingId == null,
                                            onClick = {
                                                scope.launch {
                                                    downloadingId = hit.projectId
                                                    val destDir = File(repository.getRunDirForVersion(selectedVersionName), subFolder)
                                                    val res = runCatching {
                                                        val info = resolveProjectFileInfo(
                                                            hit = hit,
                                                            modrinthBaseUrl = repository.getModrinthApiBaseUrl(),
                                                            curseApiKey = repository.getEffectiveCurseApiKey()
                                                        ).getOrThrow()
                                                        downloadFileToDir(info.url, destDir, info.fileName)
                                                    }
                                                    downloadingId = null
                                                    res.onSuccess { fileName ->
                                                        Toast.makeText(context, "Đã tải $fileName vào $selectedVersionName/$subFolder", Toast.LENGTH_LONG).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, "Lỗi tải: ${err.message}", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (downloadingId == hit.projectId) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text(" Tải")
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hit.webUrl)))
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Mở trên web")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Install Minecraft Version Dialog
    installTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { installTarget = null },
            title = { Text("Cài đặt Minecraft ${target.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tải và cài trực tiếp qua nhân FCL (nguồn tải được cấu hình trong FCL: Tải về).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customInstanceName,
                        onValueChange = { customInstanceName = it },
                        label = { Text("Tên phiên bản") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val name = customInstanceName
                    installTarget = null
                    repository.installGameVersion(context, name, target.id) { _, _ -> }
                }) { Text("Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = { installTarget = null }) { Text("Hủy") }
            }
        )
    }

    // Install Modpack Dialog
    modpackInstallTarget?.let { (hit, fileInfo) ->
        AlertDialog(
            onDismissRequest = { modpackInstallTarget = null },
            title = { Text("Cài đặt Modpack") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${hit.title} (${fileInfo.versionNumber}) • Tải và cài đặt trực tiếp bằng nhân FCL.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = modpackNameDraft,
                        onValueChange = { modpackNameDraft = it },
                        label = { Text("Tên phiên bản Modpack") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val name = modpackNameDraft
                    modpackInstallTarget = null
                    repository.installModpackFromUrl(context, name, fileInfo.url, fileInfo.fileName)
                }) { Text("Tải & Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = { modpackInstallTarget = null }) { Text("Hủy") }
            }
        )
    }

    // Install Local Modpack (.mrpack / .zip) Dialog
    localModpackTarget?.let { (file, _) ->
        AlertDialog(
            onDismissRequest = {
                runCatching { if (file.exists()) file.delete() }
                localModpackTarget = null
            },
            title = { Text("Cài Modpack từ tệp") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tệp: ${file.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = modpackNameDraft,
                        onValueChange = { modpackNameDraft = it },
                        label = { Text("Tên phiên bản Modpack") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val name = modpackNameDraft
                    localModpackTarget = null
                    repository.installModpackFromLocalFile(context, file, name)
                }) { Text("Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = {
                    runCatching { if (file.exists()) file.delete() }
                    localModpackTarget = null
                }) { Text("Hủy") }
            }
        )
    }

    // Install Modpack from Direct URL Dialog
    if (showUrlModpackDialog) {
        AlertDialog(
            onDismissRequest = { showUrlModpackDialog = false },
            title = { Text("Cài Modpack từ URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlModpackDraft,
                        onValueChange = { urlModpackDraft = it },
                        label = { Text("Link tải (.mrpack / .zip)") },
                        placeholder = { Text("https://.../modpack.mrpack") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = urlModpackNameDraft,
                        onValueChange = { urlModpackNameDraft = it },
                        label = { Text("Tên phiên bản (tuỳ chọn)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = urlModpackDraft.isNotBlank(),
                    onClick = {
                        val url = urlModpackDraft.trim()
                        val fileName = Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() } ?: "modpack.mrpack"
                        val name = urlModpackNameDraft.trim().ifBlank { fileName.substringBeforeLast('.') }
                        showUrlModpackDialog = false
                        repository.installModpackFromUrl(context, name, url, fileName)
                    }
                ) { Text("Tải & Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = { showUrlModpackDialog = false }) { Text("Hủy") }
            }
        )
    }

    // Customize Search & Download Sources Dialog
    if (showSourceConfigDialog) {
        AlertDialog(
            onDismissRequest = { showSourceConfigDialog = false },
            title = { Text("Nguồn tìm kiếm & tải xuống") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Nguồn tìm kiếm mặc định", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SearchPlatform.entries.forEach { p ->
                            FilterChip(
                                selected = searchPlatform == p,
                                onClick = {
                                    searchPlatform = p
                                    repository.saveDefaultSearchPlatform(p.id)
                                },
                                label = { Text(p.label) }
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Nguồn tải Minecraft & thư viện (FCL)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DownloadSource.entries.forEach { src ->
                            FilterChip(
                                selected = downloadSettings.fileDownloadSource == src,
                                onClick = { repository.updateDownloadSettings(src, src, null, null) },
                                label = { Text(src.name) }
                            )
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = modrinthBaseDraft,
                        onValueChange = { modrinthBaseDraft = it },
                        label = { Text("Modrinth API URL (Mirror)") },
                        placeholder = { Text("https://api.modrinth.com/v2") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = curseKeyDraft,
                        onValueChange = { curseKeyDraft = it },
                        label = { Text("CurseForge API Key (tuỳ chọn)") },
                        placeholder = { Text("Dán x-api-key từ console.curseforge.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    repository.saveModrinthApiBaseUrl(modrinthBaseDraft)
                    repository.saveCustomCurseApiKey(curseKeyDraft)
                    showSourceConfigDialog = false
                    if (category != DownloadCategory.GAME) performSearch()
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showSourceConfigDialog = false }) { Text("Đóng") }
            }
        )
    }
}

private suspend fun searchModrinth(query: String, projectType: String, baseUrl: String): List<RemoteProjectHit> =
    withContext(Dispatchers.IO) {
        val facets = URLEncoder.encode("[[\"project_type:$projectType\"]]", "UTF-8")
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://api.modrinth.com/v2" }
        val urlStr = "$cleanBase/search?limit=25&index=downloads&query=$encodedQuery&facets=$facets"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val hits = JSONObject(body).optJSONArray("hits") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until hits.length()) {
                    val obj = hits.getJSONObject(i)
                    val slug = obj.optString("slug")
                    val pType = obj.optString("project_type", projectType)
                    add(
                        RemoteProjectHit(
                            projectId = obj.optString("project_id"),
                            slug = slug,
                            title = obj.optString("title"),
                            author = obj.optString("author"),
                            description = obj.optString("description"),
                            downloads = obj.optLong("downloads", 0L),
                            projectType = pType,
                            platform = SearchPlatform.MODRINTH,
                            webUrl = "https://modrinth.com/$pType/$slug"
                        )
                    )
                }
            }
        } finally {
            conn.disconnect()
        }
    }

private suspend fun searchCurseForge(query: String, classId: Int, apiKey: String): List<RemoteProjectHit> =
    withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val urlStr = "https://api.curseforge.com/v1/mods/search?gameId=432&classId=$classId&pageSize=25&sortField=2&sortOrder=desc&searchFilter=$encodedQuery"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val data = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until data.length()) {
                    val obj = data.getJSONObject(i)
                    val authors = obj.optJSONArray("authors")
                    val authorName = if (authors != null && authors.length() > 0) {
                        authors.getJSONObject(0).optString("name", "CurseForge")
                    } else "CurseForge"
                    val links = obj.optJSONObject("links")
                    val webUrl = links?.optString("websiteUrl").orEmpty()
                        .ifBlank { "https://www.curseforge.com/minecraft/search?search=${obj.optString("slug")}" }
                    val latestFiles = obj.optJSONArray("latestFiles")
                    val latestObj = if (latestFiles != null && latestFiles.length() > 0) latestFiles.getJSONObject(0) else null
                    add(
                        RemoteProjectHit(
                            projectId = obj.optLong("id").toString(),
                            slug = obj.optString("slug"),
                            title = obj.optString("name"),
                            author = authorName,
                            description = obj.optString("summary"),
                            downloads = obj.optLong("downloadCount", 0L),
                            projectType = "curseforge",
                            platform = SearchPlatform.CURSEFORGE,
                            webUrl = webUrl,
                            directDownloadUrl = latestObj?.optString("downloadUrl")?.takeIf { it.isNotBlank() && it != "null" },
                            directFileName = latestObj?.optString("fileName")?.takeIf { it.isNotBlank() },
                            directVersion = latestObj?.optString("displayName")?.takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } finally {
            conn.disconnect()
        }
    }

private suspend fun resolveProjectFileInfo(
    hit: RemoteProjectHit,
    modrinthBaseUrl: String,
    curseApiKey: String
): Result<ModrinthFileInfo> = withContext(Dispatchers.IO) {
    if (hit.platform == SearchPlatform.CURSEFORGE) {
        return@withContext runCatching {
            val directUrl = hit.directDownloadUrl
            val directName = hit.directFileName
            if (!directUrl.isNullOrBlank() && !directName.isNullOrBlank()) {
                return@runCatching ModrinthFileInfo(directUrl, directName, hit.directVersion ?: "latest")
            }
            require(curseApiKey.isNotBlank()) { "Thiếu CurseForge API Key" }
            val url = "https://api.curseforge.com/v1/mods/${hit.projectId}/files?pageSize=1"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("x-api-key", curseApiKey)
                setRequestProperty("Accept", "application/json")
            }
            val data = try {
                JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("data")
            } finally {
                conn.disconnect()
            }
            require(data != null && data.length() > 0) { "Không tìm thấy tệp trên CurseForge" }
            val f = data.getJSONObject(0)
            val dl = f.optString("downloadUrl")
            require(dl.isNotBlank() && dl != "null") { "Tác giả CurseForge khóa tải trực tiếp — hãy mở trang web để tải" }
            ModrinthFileInfo(dl, f.getString("fileName"), f.optString("displayName", "latest"))
        }
    }

    runCatching {
        val cleanBase = modrinthBaseUrl.trim().trimEnd('/').ifBlank { "https://api.modrinth.com/v2" }
        val apiUrl = "$cleanBase/project/${hit.projectId}/version"
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
        }
        val arr = try {
            JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
        require(arr.length() > 0) { "Không có bản phát hành nào" }
        val verObj = arr.getJSONObject(0)
        val files = verObj.getJSONArray("files")
        require(files.length() > 0) { "Không tìm thấy tệp tải về" }
        val fileObj = files.getJSONObject(0)
        ModrinthFileInfo(
            url = fileObj.getString("url"),
            fileName = fileObj.getString("filename"),
            versionNumber = verObj.optString("version_number", "latest")
        )
    }
}

private suspend fun downloadFileToDir(url: String, destDir: File, fileName: String): String =
    withContext(Dispatchers.IO) {
        destDir.mkdirs()
        val targetFile = File(destDir, fileName)
        val dlConn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 20000
            setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
        }
        try {
            dlConn.inputStream.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            dlConn.disconnect()
        }
        fileName
    }

private fun formatDownloads(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}
