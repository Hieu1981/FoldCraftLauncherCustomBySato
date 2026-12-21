package com.zalithfcl.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.tungsten.fclcore.game.GameComponentType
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
    var isFetchingRemoteVersions by remember { mutableStateOf(false) }
    var lastRemoteVersionsFetchMs by remember { mutableStateOf(0L) }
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

    fun refreshRemoteGameVersions(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val isStale = now - lastRemoteVersionsFetchMs > 5 * 60 * 1000L
        if (isFetchingRemoteVersions) return
        if (!force && remoteGameVersions.isNotEmpty() && !isStale) return
        isFetchingRemoteVersions = true
        repository.fetchRemoteGameVersions { res ->
            isFetchingRemoteVersions = false
            res.onSuccess { list ->
                remoteGameVersions = list
                lastRemoteVersionsFetchMs = System.currentTimeMillis()
            }
        }
    }

    fun loadGameVersions() {
        isLoading = true
        errorMessage = null
        isFetchingRemoteVersions = true
        repository.fetchRemoteGameVersions { res ->
            isLoading = false
            isFetchingRemoteVersions = false
            res.onSuccess { list ->
                remoteGameVersions = list
                lastRemoteVersionsFetchMs = System.currentTimeMillis()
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

    var pendingResolveTarget by remember { mutableStateOf<LocalModSummary?>(null) }

    LaunchedEffect(initialModTarget) {
        val target = initialModTarget ?: return@LaunchedEffect
        pendingResolveTarget = target
        onClearInitialModTarget()
    }

    LaunchedEffect(pendingResolveTarget) {
        val target = pendingResolveTarget ?: return@LaunchedEffect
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

        val resolved = resolveRemoteProjectForLocalMod(
            modName = target.name,
            modId = target.modId,
            jarFile = target.raw.file?.toFile(),
            modrinthBaseUrl = repository.getModrinthApiBaseUrl(),
            curseApiKey = repository.getEffectiveCurseApiKey()
        )
        pendingResolveTarget = null
        if (resolved != null) {
            openProjectDetail(resolved)
        } else {
            detailLoading = false
            detailError = "Không tìm thấy trang chi tiết cho ${target.name} trên Modrinth / CurseForge."
        }
    }

    LaunchedEffect(Unit) {
        refreshRemoteGameVersions(force = true)
    }

    LaunchedEffect(category, searchPlatform, filterMcVersion, filterLoader, filterSort) {
        if (initialModTarget == null && pendingResolveTarget == null && selectedProject?.projectId != "__resolving__") {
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
                val offset = if (targetState != null) 1 else -1
                (fadeIn(tween(200)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { offset * it / 14 })
                    .togetherWith(fadeOut(tween(150)))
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
            } else if (category == DownloadCategory.GAME) {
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
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GameVerFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = verFilter == f,
                                    onClick = { verFilter = f },
                                    label = { Text(f.label) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Tìm kiếm") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { loadGameVersions() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Làm mới")
                        }
                        IconButton(onClick = { showSourceConfigDialog = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Nguồn tải")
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
                                FilledTonalButton(onClick = { loadGameVersions() }) { Text("Thử lại") }
                            }
                        }
                        else -> {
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
                    }
                }
            } else {
                // Zalith Launcher 2 signature 2-column resource browser (Left ~68% Results, Right ~32% Filter Sidebar)
                var expandVersionPicker by remember { mutableStateOf(false) }
                var versionSearchDraft by remember { mutableStateOf("") }
                var expandPlatform by remember { mutableStateOf(false) }
                var expandSort by remember { mutableStateOf(false) }
                var expandLoader by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left: Results List
                    Box(
                        modifier = Modifier
                            .weight(0.68f)
                            .fillMaxHeight()
                    ) {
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
                                    FilledTonalButton(onClick = { performSearch() }) { Text("Thử lại") }
                                }
                            }
                            results.isEmpty() -> Surface(
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Không tìm thấy kết quả phù hợp", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            else -> LazyColumn(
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
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            RemoteImage(
                                                url = hit.iconUrl,
                                                contentDescription = hit.title,
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                                                placeholder = {
                                                    Icon(category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                                }
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = hit.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    val badgeColor = if (hit.platform == SearchPlatform.CURSEFORGE) {
                                                        androidx.compose.ui.graphics.Color(0xFFF16436)
                                                    } else {
                                                        androidx.compose.ui.graphics.Color(0xFF1BD96A)
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = badgeColor
                                                    ) {
                                                        Text(
                                                            text = hit.platform.label,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = androidx.compose.ui.graphics.Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(hit.author, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(formatDownloadsCount(hit.downloads), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text(
                                                    text = hit.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (hit.categories.isNotEmpty()) {
                                                    Text(
                                                        text = hit.categories.joinToString("  "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .clickable { openProjectDetail(hit) },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Rounded.Download, contentDescription = "Tải", modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right: Zalith2-style Filter Sidebar
                    Column(
                        modifier = Modifier
                            .weight(0.32f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Search by name pill
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Tìm kiếm tên") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { performSearch() }) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Tìm")
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 2. Expandable "Phiên bản trò chơi" selector (đóng/mở chọn phiên bản)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandVersionPicker = !expandVersionPicker
                                            if (expandVersionPicker) {
                                                refreshRemoteGameVersions(force = false)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = filterMcVersion ?: "Phiên bản trò chơi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (filterMcVersion != null) FontWeight.Bold else FontWeight.Medium,
                                            color = if (filterMcVersion != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expandVersionPicker) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (filterMcVersion != null) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Bỏ lọc phiên bản",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { filterMcVersion = null },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = expandVersionPicker) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = versionSearchDraft,
                                            onValueChange = { versionSearchDraft = it },
                                            placeholder = { Text("Tìm phiên bản (vd: 1.21.1)") },
                                            singleLine = true,
                                            trailingIcon = {
                                                if (isFetchingRemoteVersions) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    IconButton(
                                                        onClick = { refreshRemoteGameVersions(force = true) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Refresh,
                                                            contentDescription = "Cập nhật danh sách phiên bản",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        val activeGameVer = installedVersions.firstOrNull { it.id == selectedVersionName }?.gameVersion
                                        val allMcVers = remember(remoteGameVersions) {
                                            val releases = remoteGameVersions
                                                .filter { it.type == ComponentRemoteVersion.Type.RELEASE }
                                                .map { it.id }
                                                .distinct()
                                            if (releases.isNotEmpty()) releases
                                            else listOf("1.21.11", "1.21.4", "1.21.3", "1.21.1", "1.21", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.19.2", "1.18.2", "1.16.5", "1.12.2", "1.8.9", "1.7.10")
                                        }
                                        val matchedVers = remember(allMcVers, versionSearchDraft) {
                                            val q = versionSearchDraft.trim()
                                            if (q.isEmpty()) allMcVers
                                            else allMcVers.filter { it.contains(q, ignoreCase = true) }
                                        }
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            if (versionSearchDraft.isBlank()) {
                                                item(key = "__all__") {
                                                    val isSelected = filterMcVersion == null
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                filterMcVersion = null
                                                                expandVersionPicker = false
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = "Tất cả",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            if (isSelected) {
                                                                Text(
                                                                    text = "✓",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            items(matchedVers, key = { it }) { ver ->
                                                val isSelected = filterMcVersion == ver
                                                val isActive = ver == activeGameVer
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            filterMcVersion = ver
                                                            expandVersionPicker = false
                                                        }
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = if (isActive) "$ver ★" else ver,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = if (isSelected || isActive) FontWeight.SemiBold else FontWeight.Normal,
                                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (isActive) {
                                                            Text(
                                                                text = "Đang dùng",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Expandable "Nền tảng tìm kiếm" card
                        FilterAccordionCard(
                            title = "Nền tảng tìm kiếm",
                            selectedBadge = searchPlatform.label,
                            expanded = expandPlatform,
                            onToggle = { expandPlatform = !expandPlatform }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SearchPlatform.entries.forEach { platform ->
                                    FilterChip(
                                        selected = searchPlatform == platform,
                                        onClick = { searchPlatform = platform },
                                        label = { Text(platform.label) }
                                    )
                                }
                            }
                        }

                        // 4. Expandable "Sắp xếp theo" card
                        val sortLabel = when (filterSort) {
                            "updated" -> "Mới cập nhật"
                            "relevance" -> "Liên quan"
                            else -> "Phổ biến"
                        }
                        FilterAccordionCard(
                            title = "Sắp xếp theo",
                            selectedBadge = sortLabel,
                            expanded = expandSort,
                            onToggle = { expandSort = !expandSort }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("downloads" to "Phổ biến", "updated" to "Mới cập nhật", "relevance" to "Liên quan").forEach { (key, label) ->
                                    FilterChip(
                                        selected = filterSort == key,
                                        onClick = { filterSort = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        // 5. Expandable "Trình khởi chạy mod" / "Hỗ trợ Shader" card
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
                            val loaderTitle = if (category == DownloadCategory.SHADERS) "Hỗ trợ Shader" else "Trình khởi chạy mod"
                            val loaderBadge = loaderOptions.firstOrNull { it.first == filterLoader }?.second ?: "Chưa chọn gì"
                            FilterAccordionCard(
                                title = loaderTitle,
                                selectedBadge = loaderBadge,
                                expanded = expandLoader,
                                onToggle = { expandLoader = !expandLoader }
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

                        if (category == DownloadCategory.MODPACK) {
                            val act = context as? FCLActivity
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        if (act != null) {
                                            repository.pickAndInstallLocalModpack(act) { file, defaultName ->
                                                modpackNameDraft = defaultName
                                                localModpackTarget = file to defaultName
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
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
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Từ URL")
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

    // Install Minecraft Version Dialog (Vanilla or Mod Loader)
    installTarget?.let { target ->
        var selectedLoaderType by remember(target.id) { mutableStateOf<GameComponentType?>(null) }
        var loaderVersions by remember(target.id) { mutableStateOf<List<ComponentRemoteVersion>>(emptyList()) }
        var loadingLoaders by remember(target.id) { mutableStateOf(false) }
        var loaderError by remember(target.id) { mutableStateOf<String?>(null) }
        var selectedLoaderVersion by remember(target.id) { mutableStateOf<ComponentRemoteVersion?>(null) }
        var userEditedName by remember(target.id) { mutableStateOf(false) }

        LaunchedEffect(target.id, selectedLoaderType) {
            val lType = selectedLoaderType
            if (lType == null) {
                loaderVersions = emptyList()
                selectedLoaderVersion = null
                loaderError = null
                loadingLoaders = false
                if (!userEditedName) customInstanceName = target.id
            } else {
                loadingLoaders = true
                loaderError = null
                selectedLoaderVersion = null
                val res = repository.fetchComponentVersions(target.id, lType)
                loadingLoaders = false
                res.onSuccess { list ->
                    loaderVersions = list
                    selectedLoaderVersion = list.firstOrNull()
                    if (!userEditedName) {
                        val suffix = when (lType) {
                            GameComponentType.FABRIC -> "Fabric"
                            GameComponentType.FORGE -> "Forge"
                            GameComponentType.NEO_FORGE -> "NeoForge"
                            GameComponentType.QUILT -> "Quilt"
                            GameComponentType.OPTIFINE -> "OptiFine"
                            else -> lType.patchId
                        }
                        customInstanceName = "${target.id}-$suffix"
                    }
                }.onFailure { err ->
                    loaderVersions = emptyList()
                    loaderError = err.message ?: "Không tải được danh sách phiên bản"
                }
            }
        }

        val loaderChoices = listOf(
            null to "Vanilla (Gốc)",
            GameComponentType.FABRIC to "Fabric",
            GameComponentType.FORGE to "Forge",
            GameComponentType.NEO_FORGE to "NeoForge",
            GameComponentType.QUILT to "Quilt",
            GameComponentType.OPTIFINE to "OptiFine"
        )

        AlertDialog(
            onDismissRequest = { installTarget = null },
            title = { Text("Cài đặt Minecraft ${target.id}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customInstanceName,
                        onValueChange = {
                            userEditedName = true
                            customInstanceName = it
                        },
                        label = { Text("Tên phiên bản") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Chọn Mod Loader / Phiên bản:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        loaderChoices.forEach { (type, label) ->
                            FilterChip(
                                selected = selectedLoaderType == type,
                                onClick = { selectedLoaderType = type },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (selectedLoaderType != null) {
                        when {
                            loadingLoaders -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Đang tải danh sách phiên bản...", style = MaterialTheme.typography.bodySmall)
                            }
                            loaderError != null -> Text(
                                loaderError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            loaderVersions.isEmpty() -> Text(
                                "Chưa có bản dựng hỗ trợ cho Minecraft ${target.id}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> {
                                var loaderSearchDraft by remember(target.id, selectedLoaderType) { mutableStateOf("") }
                                val matchedLoaderVersions = remember(loaderVersions, loaderSearchDraft) {
                                    if (loaderSearchDraft.isBlank()) loaderVersions.take(40)
                                    else loaderVersions.filter { it.selfVersion.contains(loaderSearchDraft.trim(), ignoreCase = true) }.take(40)
                                }
                                Text(
                                    "Phiên bản ${loaderChoices.firstOrNull { it.first == selectedLoaderType }?.second.orEmpty()} (${loaderVersions.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedTextField(
                                    value = loaderSearchDraft,
                                    onValueChange = { loaderSearchDraft = it },
                                    placeholder = { Text("Tìm phiên bản loader...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    matchedLoaderVersions.forEachIndexed { idx, lv ->
                                        val isPicked = selectedLoaderVersion == lv
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedLoaderVersion = lv },
                                            color = if (isPicked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                RadioButton(
                                                    selected = isPicked,
                                                    onClick = { selectedLoaderVersion = lv }
                                                )
                                                Text(
                                                    text = if (idx == 0) "${lv.selfVersion} (Mới nhất)" else lv.selfVersion,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val canInstall = selectedLoaderType == null || selectedLoaderVersion != null
                Button(
                    enabled = canInstall,
                    onClick = {
                        val name = customInstanceName
                        val loaders = listOfNotNull(selectedLoaderVersion)
                        installTarget = null
                        repository.installGameVersion(context, name, target.id, loaders) { _, _ -> }
                    }
                ) { Text("Cài đặt") }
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
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSourceConfigDialog = false
                    if (category != DownloadCategory.GAME) performSearch()
                }) { Text("Đóng") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    val listState = rememberLazyListState()
    var channelFilter by remember(hit.projectId) { mutableStateOf<ReleaseChannel?>(null) }
    var matchTargetMc by remember(hit.projectId) { mutableStateOf(false) }
    var expandDescription by remember(hit.projectId) { mutableStateOf(false) }
    var currentPage by remember(hit.projectId, channelFilter, matchTargetMc) { mutableIntStateOf(1) }

    val targetMcVersion = remember(targetVersionId, installedVersions) {
        installedVersions.firstOrNull { it.id == targetVersionId }?.gameVersion
    }

    LazyColumn(
        state = listState,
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

        val filteredVersions = detail?.versions?.filter { v ->
            val chOk = channelFilter == null || v.releaseChannel == channelFilter
            val mcOk = !matchTargetMc || targetMcVersion.isNullOrBlank() ||
                v.gameVersions.any { it.equals(targetMcVersion, ignoreCase = true) }
            chOk && mcOk
        }.orEmpty()
        val pageSize = 10
        val totalPages = ((filteredVersions.size + pageSize - 1) / pageSize).coerceAtLeast(1)
        val safePage = currentPage.coerceIn(1, totalPages)
        val pageItems = filteredVersions.drop((safePage - 1) * pageSize).take(pageSize)

        // Sticky Version Filters & Pagination Bar (remains visible when scrolling)
        stickyHeader {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Danh sách phiên bản (${filteredVersions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (filteredVersions.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    enabled = safePage > 1,
                                    onClick = { currentPage = (safePage - 1).coerceAtLeast(1) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trang trước")
                                }
                                Text(
                                    "$safePage / $totalPages",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(
                                    enabled = safePage < totalPages,
                                    onClick = { currentPage = (safePage + 1).coerceAtMost(totalPages) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Trang sau")
                                }
                            }
                        }
                    }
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
                if (filteredVersions.isEmpty()) {
                    item {
                        Text("Không có phiên bản nào khớp bộ lọc hiện tại.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(pageItems, key = { it.id }) { ver ->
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

                    if (totalPages > 1) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    enabled = safePage > 1,
                                    onClick = { currentPage = (safePage - 1).coerceAtLeast(1) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(" Trang trước")
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "Trang $safePage / $totalPages",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(12.dp))
                                OutlinedButton(
                                    enabled = safePage < totalPages,
                                    onClick = { currentPage = (safePage + 1).coerceAtMost(totalPages) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Trang sau ")
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterAccordionCard(
    title: String,
    selectedBadge: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = selectedBadge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                    content()
                }
            }
        }
    }
}
