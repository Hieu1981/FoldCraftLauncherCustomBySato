package com.zalithfcl.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import com.tungsten.fclcore.download.ComponentRemoteVersion
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.RemoteGameVersionItem
import kotlinx.coroutines.Dispatchers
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
    val targetSubFolder: String?,
    val placeholder: String
) {
    GAME("Phiên bản", Icons.Rounded.SportsEsports, null, null, "Tìm phiên bản Minecraft (1.21.4, 1.20.1...)"),
    MOD("Mods", Icons.Rounded.Extension, "mod", "mods", "Tìm Mod trên Modrinth..."),
    MODPACK("Modpacks", Icons.Rounded.Inventory2, "modpack", null, "Tìm Modpack trên Modrinth..."),
    RESOURCE("Tài nguyên", Icons.Rounded.Image, "resourcepack", "resourcepacks", "Tìm Resource Pack..."),
    SHADERS("Shaders", Icons.Rounded.AutoAwesome, "shader", "shaderpacks", "Tìm Shader...")
}

private enum class GameVerFilter(val label: String) {
    RELEASE("Chính thức"),
    SNAPSHOT("Snapshot"),
    OLD("Bản cũ")
}

private data class ModrinthHit(
    val projectId: String,
    val slug: String,
    val title: String,
    val author: String,
    val description: String,
    val downloads: Long,
    val projectType: String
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
@Composable
fun DownloadScreen(
    repository: FclBridgeRepository,
    selectedVersionName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(DownloadCategory.GAME) }
    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Game versions state (from FCL's real GameVersionList)
    var remoteGameVersions by remember { mutableStateOf<List<RemoteGameVersionItem>>(emptyList()) }
    var verFilter by remember { mutableStateOf(GameVerFilter.RELEASE) }
    var installTarget by remember { mutableStateOf<RemoteGameVersionItem?>(null) }
    var customInstanceName by remember { mutableStateOf("") }

    // Modrinth state
    var results by remember { mutableStateOf<List<ModrinthHit>>(emptyList()) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var modpackInstallTarget by remember { mutableStateOf<Pair<ModrinthHit, ModrinthFileInfo>?>(null) }
    var modpackNameDraft by remember { mutableStateOf("") }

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

    fun performModrinthSearch() {
        val type = category.modrinthType ?: return
        scope.launch {
            isLoading = true
            errorMessage = null
            runCatching {
                searchModrinth(query = query, projectType = type)
            }.onSuccess { list ->
                results = list
            }.onFailure { err ->
                errorMessage = "Không thể kết nối Modrinth: ${err.message}"
                results = emptyList()
            }
            isLoading = false
        }
    }

    LaunchedEffect(category) {
        if (category == DownloadCategory.GAME) {
            if (remoteGameVersions.isEmpty()) loadGameVersions()
        } else {
            performModrinthSearch()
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                        onClick = { performModrinthSearch() },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(54.dp)
                    ) { Text("Tìm") }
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
                            if (category == DownloadCategory.GAME) loadGameVersions() else performModrinthSearch()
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
                        items(results, key = { it.projectId }) { hit ->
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
                                        Text("bởi ${hit.author} • ${formatDownloads(hit.downloads)} lượt tải", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 3.dp))
                                    }
                                    val subFolder = category.targetSubFolder
                                    if (category == DownloadCategory.MODPACK) {
                                        FilledTonalButton(
                                            enabled = downloadingId == null,
                                            onClick = {
                                                scope.launch {
                                                    downloadingId = hit.projectId
                                                    val res = fetchLatestModrinthFileInfo(hit.projectId)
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
                                                    val res = downloadLatestModrinthFile(hit.projectId, destDir)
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
                                            val url = "https://modrinth.com/${hit.projectType}/${hit.slug}"
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Mở trên Modrinth")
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
}

private suspend fun searchModrinth(query: String, projectType: String): List<ModrinthHit> =
    withContext(Dispatchers.IO) {
        val facets = URLEncoder.encode("[[\"project_type:$projectType\"]]", "UTF-8")
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val urlStr = "https://api.modrinth.com/v2/search?limit=25&index=downloads&query=$encodedQuery&facets=$facets"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Zalith2-FCL/1.0")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val hits = JSONObject(body).optJSONArray("hits") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until hits.length()) {
                    val obj = hits.getJSONObject(i)
                    add(
                        ModrinthHit(
                            projectId = obj.optString("project_id"),
                            slug = obj.optString("slug"),
                            title = obj.optString("title"),
                            author = obj.optString("author"),
                            description = obj.optString("description"),
                            downloads = obj.optLong("downloads", 0L),
                            projectType = obj.optString("project_type", projectType)
                        )
                    )
                }
            }
        } finally {
            conn.disconnect()
        }
    }

private suspend fun fetchLatestModrinthFileInfo(projectId: String): Result<ModrinthFileInfo> =
    withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = "https://api.modrinth.com/v2/project/$projectId/version"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "Zalith2-FCL/1.0")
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

private suspend fun downloadLatestModrinthFile(projectId: String, destDir: File): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val info = fetchLatestModrinthFileInfo(projectId).getOrThrow()
            destDir.mkdirs()
            val targetFile = File(destDir, info.fileName)
            val dlConn = (URL(info.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                setRequestProperty("User-Agent", "Zalith2-FCL/1.0")
            }
            try {
                dlConn.inputStream.use { input ->
                    targetFile.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                dlConn.disconnect()
            }
            info.fileName
        }
    }

private fun formatDownloads(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}
