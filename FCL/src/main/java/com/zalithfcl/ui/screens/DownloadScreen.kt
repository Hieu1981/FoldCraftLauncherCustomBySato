package com.zalithfcl.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FilterList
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tungsten.fcl.setting.DownloadSource
import com.tungsten.fclcore.download.ComponentRemoteVersion
import com.tungsten.fcllibrary.component.FCLActivity
import com.zalithfcl.bridge.FclBridgeRepository
import com.zalithfcl.bridge.LocalModSummary
import com.zalithfcl.bridge.RemoteGameVersionItem
import com.zalithfcl.bridge.VersionSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.io.File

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

private enum class GameVerFilter(val label: String) {
    RELEASE("Chính thức"),
    SNAPSHOT("Snapshot"),
    OLD("Bản cũ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadScreen(
    repository: FclBridgeRepository,
    selectedVersionName: String?,
    installedVersions: List<VersionSummary> = emptyList(),
    initialModTarget: LocalModSummary? = null,
    onClearInitialModTarget: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadSettings by repository.downloadSettings.collectAsStateWithLifecycle()

    var category by remember {
        mutableStateOf(if (initialModTarget != null) DownloadCategory.MOD else DownloadCategory.GAME)
    }
    var searchPlatform by remember {
        val defId = repository.getDefaultSearchPlatform()
        mutableStateOf(SearchPlatform.entries.firstOrNull { it.id == defId } ?: SearchPlatform.ALL)
    }
    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Advanced search filters
    var showSearchFilters by remember { mutableStateOf(false) }
    var filterMcVersion by remember { mutableStateOf<String?>(null) }
    var filterLoader by remember { mutableStateOf<String?>(null) }
    var filterSort by remember { mutableStateOf("downloads") }

    // Game versions state
    var remoteGameVersions by remember { mutableStateOf<List<RemoteGameVersionItem>>(emptyList()) }
    var verFilter by remember { mutableStateOf(GameVerFilter.RELEASE) }
    var installTarget by remember { mutableStateOf<RemoteGameVersionItem?>(null) }
    var customInstanceName by remember { mutableStateOf("") }

    // Multi-source search & detail state
    var results by remember { mutableStateOf<List<RemoteProjectHit>>(emptyList()) }
    var selectedProject by remember { mutableStateOf<RemoteProjectHit?>(null) }
    var projectDetail by remember { mutableStateOf<RemoteProjectDetail?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var downloadingVersionId by remember { mutableStateOf<String?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    // Target installed game version for Mods / ResourcePacks / Shaders (auto-selects active version)
    var targetInstalledVersion by remember(selectedVersionName, installedVersions) {
        mutableStateOf(selectedVersionName ?: installedVersions.firstOrNull()?.id)
    }
    var pendingResourceDownload by remember { mutableStateOf<RemoteProjectVersion?>(null) }

    // Modpack & Source dialogs
    var modpackInstallVersion by remember { mutableStateOf<Pair<RemoteProjectHit, RemoteProjectVersion>?>(null) }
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
                    SearchPlatform.MODRINTH -> searchModrinthProjects(
                        query = query,
                        projectType = mrType,
                        baseUrl = mrBase,
                        mcVersion = filterMcVersion,
                        loaderOrCategory = filterLoader,
                        sortIndex = filterSort
                    )
                    SearchPlatform.CURSEFORGE -> {
                        if (cfClassId == null) emptyList()
                        else searchCurseForgeProjects(
                            query = query,
                            classId = cfClassId,
                            apiKey = cfKey,
                            mcVersion = filterMcVersion,
                            loaderOrCategory = filterLoader,
                            sortIndex = filterSort
                        )
                    }
                    SearchPlatform.ALL -> coroutineScope {
                        val mrJob = async {
                            runCatching {
                                searchModrinthProjects(
                                    query = query,
                                    projectType = mrType,
                                    baseUrl = mrBase,
                                    mcVersion = filterMcVersion,
                                    loaderOrCategory = filterLoader,
                                    sortIndex = filterSort
                                )
                            }.getOrDefault(emptyList())
                        }
                        val cfJob = async {
                            if (cfClassId != null && cfKey.isNotBlank()) {
                                runCatching {
                                    searchCurseForgeProjects(
                                        query = query,
                                        classId = cfClassId,
                                        apiKey = cfKey,
                                        mcVersion = filterMcVersion,
                                        loaderOrCategory = filterLoader,
                                        sortIndex = filterSort
                                    )
                                }.getOrDefault(emptyList())
                            } else emptyList()
                        }
                        val merged = (mrJob.await() + cfJob.await()).sortedByDescending { it.downloads }
                        if (merged.isEmpty()) {
                            searchModrinthProjects(
                                query = query,
                                projectType = mrType,
                                baseUrl = mrBase,
                                mcVersion = filterMcVersion,
                                loaderOrCategory = filterLoader,
                                sortIndex = filterSort
                            )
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

    fun openProjectDetail(hit: RemoteProjectHit) {
        selectedProject = hit
        projectDetail = null
        detailError = null
        detailLoading = true
        scope.launch {
            val res = fetchRemoteProjectDetail(
                hit = hit,
                modrinthBaseUrl = repository.getModrinthApiBaseUrl(),
                curseApiKey = repository.getEffectiveCurseApiKey()
            )
            detailLoading = false
            res.onSuccess { detail ->
                projectDetail = detail
            }.onFailure { err ->
                detailError = "Không tải được chi tiết: ${err.message}"
            }
        }
    }

    LaunchedEffect(initialModTarget) {
        val target = initialModTarget ?: return@LaunchedEffect
        category = DownloadCategory.MOD
        filterLoader = null
        selectedProject = RemoteProjectHit(
            projectId = "__resolving__",
            slug = target.modId,
            title = target.name,
            author = target.author.ifBlank { "..." },
            description = "",
            downloads = 0L,
            projectType = "mod",
            platform = SearchPlatform.MODRINTH,
            webUrl = "https://modrinth.com"
        )
        projectDetail = null
        detailError = null
        detailLoading = true
        onClearInitialModTarget()

        val resolved = resolveRemoteProjectForLocalMod(
            modName = target.name,
            modId = target.modId,
            jarFile = target.raw.file?.toFile(),
            modrinthBaseUrl = repository.getModrinthApiBaseUrl(),
            curseApiKey = repository.getEffectiveCurseApiKey()
        )
        if (resolved != null) {
            openProjectDetail(resolved)
        } else {
            detailLoading = false
            detailError = "Không tìm thấy trang chi tiết cho ${target.name} trên Modrinth / CurseForge."
        }
    }

    LaunchedEffect(category, searchPlatform, filterMcVersion, filterLoader, filterSort) {
        if (initialModTarget == null && selectedProject?.projectId != "__resolving__") {
            selectedProject = null
        }
        if (category == DownloadCategory.GAME) {
            if (remoteGameVersions.isEmpty()) loadGameVersions()
        } else {
            performSearch()
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Left NavigationRail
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
                    onClick = {
                        selectedProject = null
                        category = item
                    },
                    icon = { Icon(item.icon, contentDescription = item.title) },
                    label = { Text(item.title, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                )
            }
        }

        // Right Content Panel
        val activeProject = selectedProject
        BackHandler(enabled = activeProject != null && category != DownloadCategory.GAME) {
            selectedProject = null
        }

        AnimatedContent(
            targetState = if (category != DownloadCategory.GAME) activeProject else null,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(160)))
                }
            },
            label = "download_detail_transition"
        ) { project ->
            if (project != null) {
                ProjectDetailView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    hit = project,
                    category = category,
                    detail = projectDetail,
                    isLoading = detailLoading,
                    error = detailError,
                    installedVersions = installedVersions,
                    targetVersionId = targetInstalledVersion,
                    onSelectTargetVersion = { targetInstalledVersion = it },
                    downloadingVersionId = downloadingVersionId,
                    onBack = { selectedProject = null },
                    onRetry = { openProjectDetail(project) },
                    onPreviewImage = { previewImageUrl = it },
                    onDownloadVersion = { ver ->
                        if (category == DownloadCategory.MODPACK) {
                            modpackNameDraft = project.title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                            modpackInstallVersion = project to ver
                        } else if (installedVersions.isEmpty()) {
                            Toast.makeText(context, "Chưa có phiên bản Minecraft nào được cài. Hãy cài 1 phiên bản ở mục Phiên bản trước.", Toast.LENGTH_LONG).show()
                        } else {
                            targetInstalledVersion = selectedVersionName ?: installedVersions.firstOrNull()?.id
                            pendingResourceDownload = ver
                        }
                    }
                )
            } else {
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
                        val hasActiveFilter = filterMcVersion != null || filterLoader != null || filterSort != "downloads"
                        FilterChip(
                            selected = showSearchFilters || hasActiveFilter,
                            onClick = { showSearchFilters = !showSearchFilters },
                            leadingIcon = {
                                Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                val badge = listOfNotNull(filterMcVersion, filterLoader).joinToString(" · ")
                                Text(if (badge.isNotBlank()) "Bộ lọc: $badge" else "Bộ lọc")
                            }
                        )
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

                    if (showSearchFilters) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Sort row
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Sắp xếp:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    listOf("downloads" to "Phổ biến", "updated" to "Mới cập nhật", "relevance" to "Liên quan").forEach { (key, label) ->
                                        FilterChip(
                                            selected = filterSort == key,
                                            onClick = { filterSort = key },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                // MC version filter row
                                val activeGameVer = installedVersions.firstOrNull { it.id == selectedVersionName }?.gameVersion
                                val mcPresets = buildList {
                                    if (!activeGameVer.isNullOrBlank()) add(activeGameVer)
                                    addAll(listOf("1.21.4", "1.21.1", "1.20.4", "1.20.1", "1.19.2", "1.18.2", "1.16.5", "1.12.2"))
                                }.distinct()
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Phiên bản:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    FilterChip(
                                        selected = filterMcVersion == null,
                                        onClick = { filterMcVersion = null },
                                        label = { Text("Tất cả") }
                                    )
                                    mcPresets.forEach { ver ->
                                        FilterChip(
                                            selected = filterMcVersion == ver,
                                            onClick = { filterMcVersion = if (filterMcVersion == ver) null else ver },
                                            label = { Text(if (ver == activeGameVer) "$ver (Đang chọn)" else ver) }
                                        )
                                    }
                                }

                                // Loader / Shader compatibility filter row
                                val loaderOptions = when (category) {
                                    DownloadCategory.MOD, DownloadCategory.MODPACK -> listOf(
                                        "fabric" to "Fabric",
                                        "forge" to "Forge",
                                        "neoforge" to "NeoForge",
                                        "quilt" to "Quilt"
                                    )
                                    DownloadCategory.SHADERS -> listOf(
                                        "iris" to "Iris",
                                        "optifine" to "OptiFine",
                                        "canvas" to "Canvas"
                                    )
                                    else -> emptyList()
                                }
                                if (loaderOptions.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (category == DownloadCategory.SHADERS) "Hỗ trợ Shader:" else "Mod Loader:",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        FilterChip(
                                            selected = filterLoader == null,
                                            onClick = { filterLoader = null },
                                            label = { Text("Tất cả") }
                                        )
                                        loaderOptions.forEach { (key, label) ->
                                            FilterChip(
                                                selected = filterLoader == key,
                                                onClick = { filterLoader = if (filterLoader == key) null else key },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { openProjectDetail(hit) },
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
                                        RemoteImage(
                                            url = hit.iconUrl,
                                            contentDescription = hit.title,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                                            placeholder = {
                                                Icon(category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(hit.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(hit.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Row(
                                                modifier = Modifier.padding(top = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        hit.platform.label,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Text(
                                                    "bởi ${hit.author} • ${formatDownloadsCount(hit.downloads)} lượt tải",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        FilledTonalButton(
                                            onClick = { openProjectDetail(hit) },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Chi tiết")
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

    // Full-screen Gallery Image Preview Dialog
    previewImageUrl?.let { imgUrl ->
        Dialog(onDismissRequest = { previewImageUrl = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    RemoteImage(
                        url = imgUrl,
                        contentDescription = "Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        placeholder = { CircularProgressIndicator() }
                    )
                    IconButton(
                        onClick = { previewImageUrl = null },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng")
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
                        "Tải và cài trực tiếp qua nhân FCL (nguồn tải được cấu hình trong phần Nguồn tải).",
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

    // Target Game Version Picker Dialog for Mods / ResourcePacks / Shaders
    pendingResourceDownload?.let { ver ->
        val chosenVersion = targetInstalledVersion ?: installedVersions.firstOrNull()?.id
        AlertDialog(
            onDismissRequest = { pendingResourceDownload = null },
            title = { Text("Chọn phiên bản để cài") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${ver.fileName} (${ver.versionNumber})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    installedVersions.forEach { inst ->
                        val isSelected = chosenVersion == inst.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { targetInstalledVersion = inst.id },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { targetInstalledVersion = inst.id }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inst.id, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    val sub = if (inst.id == selectedVersionName) "MC ${inst.gameVersion} • Đang sử dụng" else "MC ${inst.gameVersion}"
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !chosenVersion.isNullOrBlank() && category.targetSubFolder != null,
                    onClick = {
                        val verId = chosenVersion ?: return@Button
                        val subFolder = category.targetSubFolder ?: return@Button
                        pendingResourceDownload = null
                        scope.launch {
                            downloadingVersionId = ver.id
                            val destDir = File(repository.getRunDirForVersion(verId), subFolder)
                            val res = runCatching {
                                downloadRemoteFileToDir(ver.downloadUrl, destDir, ver.fileName)
                            }
                            downloadingVersionId = null
                            res.onSuccess { name ->
                                Toast.makeText(context, "Đã tải $name vào $verId/$subFolder", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi tải: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text("Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = { pendingResourceDownload = null }) { Text("Hủy") }
            }
        )
    }

    // Install Selected Modpack Version Dialog
    modpackInstallVersion?.let { (hit, ver) ->
        AlertDialog(
            onDismissRequest = { modpackInstallVersion = null },
            title = { Text("Cài đặt Modpack") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${hit.title} (${ver.versionNumber} • ${ver.releaseChannel.label})",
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
                    modpackInstallVersion = null
                    repository.installModpackFromUrl(context, name, ver.downloadUrl, ver.fileName)
                }) { Text("Tải & Cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = { modpackInstallVersion = null }) { Text("Hủy") }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectDetailView(
    modifier: Modifier = Modifier,
    hit: RemoteProjectHit,
    category: DownloadCategory,
    detail: RemoteProjectDetail?,
    isLoading: Boolean,
    error: String?,
    installedVersions: List<VersionSummary>,
    targetVersionId: String?,
    onSelectTargetVersion: (String) -> Unit,
    downloadingVersionId: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onDownloadVersion: (RemoteProjectVersion) -> Unit
) {
    val context = LocalContext.current
    var channelFilter by remember(hit.projectId) { mutableStateOf<ReleaseChannel?>(null) }
    var matchTargetMc by remember(hit.projectId) { mutableStateOf(false) }
    var expandDescription by remember(hit.projectId) { mutableStateOf(false) }

    val targetMcVersion = remember(targetVersionId, installedVersions) {
        installedVersions.firstOrNull { it.id == targetVersionId }?.gameVersion
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Top Navigation + Header Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại")
                }
                Text(hit.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hit.webUrl))) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Mở web")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RemoteImage(
                            url = hit.iconUrl,
                            contentDescription = hit.title,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                            placeholder = { Icon(category.icon, contentDescription = null, modifier = Modifier.size(30.dp)) }
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(hit.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Tác giả: ${hit.author} • ${formatDownloadsCount(hit.downloads)} lượt tải", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val cats = detail?.categories?.ifEmpty { hit.categories } ?: hit.categories
                            if (cats.isNotEmpty() || detail?.license != null) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                        Text(hit.platform.label, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    detail?.license?.let { lic ->
                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                            Text(lic, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    cats.take(4).forEach { cat ->
                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                            Text(cat, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val bodyText = detail?.fullBody?.ifBlank { hit.description } ?: hit.description
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expandDescription) 80 else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bodyText.length > 180) {
                        TextButton(onClick = { expandDescription = !expandDescription }) {
                            Text(if (expandDescription) "Thu gọn mô tả" else "Đọc thêm mô tả bài đăng")
                        }
                    }
                }
            }
        }

        // Preview Gallery Strip
        val gallery = detail?.galleryUrls?.ifEmpty { hit.galleryUrls } ?: hit.galleryUrls
        if (gallery.isNotEmpty()) {
            item {
                Text("Ảnh xem trước (nhấn để phóng to)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(gallery) { imgUrl ->
                        RemoteImage(
                            url = imgUrl,
                            contentDescription = "Preview",
                            modifier = Modifier
                                .width(190.dp)
                                .height(108.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { onPreviewImage(imgUrl) },
                            placeholder = { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
                        )
                    }
                }
            }
        }

        // Version Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Danh sách phiên bản (${detail?.versions?.size ?: 0})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = channelFilter == null, onClick = { channelFilter = null }, label = { Text("Tất cả") })
                    ReleaseChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = channelFilter == ch,
                            onClick = { channelFilter = if (channelFilter == ch) null else ch },
                            label = { Text(ch.label) }
                        )
                    }
                    if (!targetMcVersion.isNullOrBlank()) {
                        FilterChip(
                            selected = matchTargetMc,
                            onClick = { matchTargetMc = !matchTargetMc },
                            label = { Text("Khớp MC $targetMcVersion") }
                        )
                    }
                }
            }
        }

        when {
            isLoading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            error != null -> item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onRetry) { Text("Thử lại") }
                }
            }
            detail != null -> {
                val filteredVersions = detail.versions.filter { v ->
                    val chOk = channelFilter == null || v.releaseChannel == channelFilter
                    val mcOk = !matchTargetMc || targetMcVersion.isNullOrBlank() ||
                        v.gameVersions.any { it.equals(targetMcVersion, ignoreCase = true) }
                    chOk && mcOk
                }
                if (filteredVersions.isEmpty()) {
                    item {
                        Text("Không có phiên bản nào khớp bộ lọc hiện tại.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(filteredVersions, key = { it.id }) { ver ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ver.releaseChannel.color.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = ver.releaseChannel.label,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ver.releaseChannel.color,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(ver.versionNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    val mcText = ver.gameVersions.take(5).joinToString(", ").ifBlank { "-" }
                                    val loaderText = ver.loaders.joinToString(", ")
                                    val sizeText = formatFileSize(ver.fileSizeBytes)
                                    val meta = buildList {
                                        add("MC: $mcText")
                                        if (loaderText.isNotBlank()) add(loaderText)
                                        if (sizeText.isNotBlank()) add(sizeText)
                                        if (ver.datePublished.isNotBlank()) add(ver.datePublished)
                                    }.joinToString(" • ")
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    enabled = downloadingVersionId == null,
                                    onClick = { onDownloadVersion(ver) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (downloadingVersionId == ver.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(if (category == DownloadCategory.MODPACK) " Cài" else " Tải")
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
