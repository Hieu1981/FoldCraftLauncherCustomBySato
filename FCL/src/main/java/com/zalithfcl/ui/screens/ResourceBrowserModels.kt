package com.zalithfcl.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class SearchPlatform(val id: String, val label: String) {
    ALL("all", "All sources"),
    MODRINTH("modrinth", "Modrinth"),
    CURSEFORGE("curseforge", "CurseForge")
}

enum class ReleaseChannel(val label: String, val color: Color) {
    RELEASE("Release", Color(0xFF2E7D32)),
    BETA("Beta", Color(0xFFEF6C00)),
    ALPHA("Alpha", Color(0xFFC62828))
}

data class RemoteProjectHit(
    val projectId: String,
    val slug: String,
    val title: String,
    val author: String,
    val description: String,
    val downloads: Long,
    val projectType: String,
    val platform: SearchPlatform,
    val webUrl: String,
    val iconUrl: String? = null,
    val categories: List<String> = emptyList(),
    val galleryUrls: List<String> = emptyList()
)

data class RemoteProjectVersion(
    val id: String,
    val versionNumber: String,
    val name: String,
    val releaseChannel: ReleaseChannel,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val datePublished: String,
    val downloadUrl: String,
    val fileName: String,
    val fileSizeBytes: Long
)

data class RemoteProjectDetail(
    val fullBody: String,
    val galleryUrls: List<String>,
    val license: String?,
    val categories: List<String>,
    val versions: List<RemoteProjectVersion>
)

@Composable
fun RemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = url) {
        value = if (url.isNullOrBlank()) null
        else withContext(Dispatchers.IO) {
            runCatching {
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(url)
                    .submit()
                    .get()
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            placeholder()
        }
    }
}

suspend fun searchModrinthProjects(
    query: String,
    projectType: String,
    baseUrl: String,
    mcVersion: String? = null,
    loaderOrCategory: String? = null,
    sortIndex: String = "downloads"
): List<RemoteProjectHit> = withContext(Dispatchers.IO) {
    val facetGroups = mutableListOf("[\"project_type:$projectType\"]")
    if (!mcVersion.isNullOrBlank()) facetGroups += "[\"versions:$mcVersion\"]"
    if (!loaderOrCategory.isNullOrBlank()) facetGroups += "[\"categories:$loaderOrCategory\"]"
    val facets = URLEncoder.encode("[${facetGroups.joinToString(",")}]", "UTF-8")
    val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
    val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://api.modrinth.com/v2" }
    val validSort = sortIndex.takeIf { it in listOf("downloads", "updated", "relevance", "newest") } ?: "downloads"
    val urlStr = "$cleanBase/search?limit=25&index=$validSort&query=$encodedQuery&facets=$facets"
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
                val catsArr = obj.optJSONArray("categories")
                val cats = buildList {
                    if (catsArr != null) {
                        for (c in 0 until minOf(catsArr.length(), 4)) {
                            add(catsArr.optString(c))
                        }
                    }
                }
                val galArr = obj.optJSONArray("gallery")
                val gal = buildList {
                    if (galArr != null) {
                        for (g in 0 until galArr.length()) {
                            val u = galArr.optString(g)
                            if (u.startsWith("http")) add(u)
                        }
                    }
                }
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
                        webUrl = "https://modrinth.com/$pType/$slug",
                        iconUrl = obj.optString("icon_url").takeIf { it.startsWith("http") },
                        categories = cats,
                        galleryUrls = gal
                    )
                )
            }
        }
    } finally {
        conn.disconnect()
    }
}

suspend fun searchCurseForgeProjects(
    query: String,
    classId: Int,
    apiKey: String,
    mcVersion: String? = null,
    loaderOrCategory: String? = null,
    sortIndex: String = "downloads"
): List<RemoteProjectHit> = withContext(Dispatchers.IO) {
    val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
    val sortField = when (sortIndex) {
        "updated" -> 3
        "relevance" -> 1
        else -> 2
    }
    val modLoaderParam = when (loaderOrCategory?.lowercase()) {
        "forge" -> "&modLoaderType=1"
        "fabric" -> "&modLoaderType=4"
        "quilt" -> "&modLoaderType=5"
        "neoforge" -> "&modLoaderType=6"
        else -> ""
    }
    val verParam = if (!mcVersion.isNullOrBlank()) "&gameVersion=${URLEncoder.encode(mcVersion, "UTF-8")}" else ""
    val urlStr = "https://api.curseforge.com/v1/mods/search?gameId=432&classId=$classId&pageSize=25&sortField=$sortField&sortOrder=desc&searchFilter=$encodedQuery$verParam$modLoaderParam"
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
                val iconUrl = obj.optJSONObject("logo")?.optString("thumbnailUrl")
                    ?.takeIf { it.startsWith("http") }
                    ?: obj.optJSONObject("logo")?.optString("url")?.takeIf { it.startsWith("http") }
                val catsArr = obj.optJSONArray("categories")
                val cats = buildList {
                    if (catsArr != null) {
                        for (c in 0 until minOf(catsArr.length(), 4)) {
                            val name = catsArr.optJSONObject(c)?.optString("name")
                            if (!name.isNullOrBlank()) add(name)
                        }
                    }
                }
                val shotsArr = obj.optJSONArray("screenshots")
                val shots = buildList {
                    if (shotsArr != null) {
                        for (s in 0 until shotsArr.length()) {
                            val u = shotsArr.optJSONObject(s)?.optString("url")
                            if (!u.isNullOrBlank() && u.startsWith("http")) add(u)
                        }
                    }
                }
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
                        iconUrl = iconUrl,
                        categories = cats,
                        galleryUrls = shots
                    )
                )
            }
        }
    } finally {
        conn.disconnect()
    }
}

suspend fun fetchRemoteProjectDetail(
    hit: RemoteProjectHit,
    modrinthBaseUrl: String,
    curseApiKey: String
): Result<RemoteProjectDetail> = withContext(Dispatchers.IO) {
    runCatching {
        if (hit.platform == SearchPlatform.MODRINTH) {
            val cleanBase = modrinthBaseUrl.trim().trimEnd('/').ifBlank { "https://api.modrinth.com/v2" }
            coroutineScope {
                val projDeferred = async {
                    val conn = (URL("$cleanBase/project/${hit.projectId}").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 10000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    try {
                        JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    } finally {
                        conn.disconnect()
                    }
                }
                val versDeferred = async {
                    val conn = (URL("$cleanBase/project/${hit.projectId}/version").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 12000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    try {
                        JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                    } finally {
                        conn.disconnect()
                    }
                }

                val proj = projDeferred.await()
                val versArr = versDeferred.await()

                val rawBody = proj.optString("body", hit.description)
                val cleanBody = cleanMarkdownText(rawBody).ifBlank { hit.description }
                val license = proj.optJSONObject("license")?.optString("id")?.takeIf { it.isNotBlank() }

                val galArr = proj.optJSONArray("gallery")
                val gallery = buildList {
                    if (galArr != null) {
                        for (i in 0 until galArr.length()) {
                            val u = galArr.optJSONObject(i)?.optString("url")
                            if (!u.isNullOrBlank() && u.startsWith("http")) add(u)
                        }
                    }
                    if (isEmpty()) addAll(hit.galleryUrls)
                }

                val catsArr = proj.optJSONArray("categories")
                val cats = buildList {
                    if (catsArr != null) {
                        for (i in 0 until catsArr.length()) add(catsArr.optString(i))
                    }
                    if (isEmpty()) addAll(hit.categories)
                }

                val versions = buildList {
                    for (i in 0 until minOf(versArr.length(), 45)) {
                        val v = versArr.getJSONObject(i)
                        val files = v.optJSONArray("files") ?: continue
                        if (files.length() == 0) continue
                        val primaryFile = (0 until files.length())
                            .map { files.getJSONObject(it) }
                            .firstOrNull { it.optBoolean("primary", false) }
                            ?: files.getJSONObject(0)
                        val dlUrl = primaryFile.optString("url")
                        val fileName = primaryFile.optString("filename")
                        if (dlUrl.isBlank() || fileName.isBlank()) continue

                        val relType = when (v.optString("version_type", "release").lowercase()) {
                            "beta" -> ReleaseChannel.BETA
                            "alpha" -> ReleaseChannel.ALPHA
                            else -> ReleaseChannel.RELEASE
                        }
                        val gvArr = v.optJSONArray("game_versions")
                        val gameVers = buildList {
                            if (gvArr != null) for (g in 0 until gvArr.length()) add(gvArr.optString(g))
                        }
                        val ldArr = v.optJSONArray("loaders")
                        val loaders = buildList {
                            if (ldArr != null) for (l in 0 until ldArr.length()) add(ldArr.optString(l))
                        }
                        add(
                            RemoteProjectVersion(
                                id = v.optString("id"),
                                versionNumber = v.optString("version_number", "1.0"),
                                name = v.optString("name", v.optString("version_number")),
                                releaseChannel = relType,
                                gameVersions = gameVers,
                                loaders = loaders,
                                datePublished = v.optString("date_published").take(10),
                                downloadUrl = dlUrl,
                                fileName = fileName,
                                fileSizeBytes = primaryFile.optLong("size", 0L)
                            )
                        )
                    }
                }
                RemoteProjectDetail(cleanBody, gallery, license, cats, versions)
            }
        } else {
            require(curseApiKey.isNotBlank()) { "Missing CurseForge API Key" }
            coroutineScope {
                val modDeferred = async {
                    val conn = (URL("https://api.curseforge.com/v1/mods/${hit.projectId}").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 10000
                        setRequestProperty("x-api-key", curseApiKey)
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONObject("data")
                    } finally {
                        conn.disconnect()
                    }
                }
                val descDeferred = async {
                    runCatching {
                        val conn = (URL("https://api.curseforge.com/v1/mods/${hit.projectId}/description").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 8000
                            readTimeout = 10000
                            setRequestProperty("x-api-key", curseApiKey)
                            setRequestProperty("Accept", "application/json")
                        }
                        try {
                            JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optString("data")
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrDefault("")
                }
                val filesDeferred = async {
                    val conn = (URL("https://api.curseforge.com/v1/mods/${hit.projectId}/files?pageSize=40").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 12000
                        setRequestProperty("x-api-key", curseApiKey)
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("data") ?: JSONArray()
                    } finally {
                        conn.disconnect()
                    }
                }

                val modObj = modDeferred.await()
                val rawDesc = descDeferred.await()
                val filesArr = filesDeferred.await()

                val cleanBody = cleanMarkdownText(rawDesc).ifBlank { hit.description }
                val shotsArr = modObj.optJSONArray("screenshots")
                val gallery = buildList {
                    if (shotsArr != null) {
                        for (i in 0 until shotsArr.length()) {
                            val u = shotsArr.optJSONObject(i)?.optString("url")
                            if (!u.isNullOrBlank() && u.startsWith("http")) add(u)
                        }
                    }
                    if (isEmpty()) addAll(hit.galleryUrls)
                }

                val knownLoaders = setOf("fabric", "forge", "neoforge", "quilt", "liteloader", "rift")
                val versions = buildList {
                    for (i in 0 until filesArr.length()) {
                        val f = filesArr.getJSONObject(i)
                        val dl = f.optString("downloadUrl")
                        val fileName = f.optString("fileName")
                        if (dl.isBlank() || dl == "null" || fileName.isBlank()) continue
                        val relType = when (f.optInt("releaseType", 1)) {
                            2 -> ReleaseChannel.BETA
                            3 -> ReleaseChannel.ALPHA
                            else -> ReleaseChannel.RELEASE
                        }
                        val gvArr = f.optJSONArray("gameVersions")
                        val allTags = buildList {
                            if (gvArr != null) for (g in 0 until gvArr.length()) add(gvArr.optString(g))
                        }
                        val loaders = allTags.filter { it.lowercase() in knownLoaders }
                        val mcVers = allTags.filter { it.lowercase() !in knownLoaders && it.any(Char::isDigit) }
                        add(
                            RemoteProjectVersion(
                                id = f.optLong("id").toString(),
                                versionNumber = f.optString("displayName", fileName),
                                name = f.optString("displayName", fileName),
                                releaseChannel = relType,
                                gameVersions = mcVers,
                                loaders = loaders,
                                datePublished = f.optString("fileDate").take(10),
                                downloadUrl = dl,
                                fileName = fileName,
                                fileSizeBytes = f.optLong("fileLength", 0L)
                            )
                        )
                    }
                }
                RemoteProjectDetail(cleanBody, gallery, null, hit.categories, versions)
            }
        }
    }
}

suspend fun downloadRemoteFileToDir(url: String, destDir: File, fileName: String): String =
    withContext(Dispatchers.IO) {
        destDir.mkdirs()
        val targetFile = File(destDir, fileName)
        val dlConn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 25000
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

fun cleanMarkdownText(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</p>|</div>|</li>|</h[1-6]>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
        .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("(?m)^#{1,6}\\s*"), "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
        .take(4000)
}

fun formatDownloadsCount(count: Long): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}

fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

suspend fun resolveRemoteProjectForLocalMod(
    modName: String,
    modId: String,
    jarFile: File?,
    modrinthBaseUrl: String,
    curseApiKey: String
): RemoteProjectHit? = withContext(Dispatchers.IO) {
    val cleanBase = modrinthBaseUrl.trim().trimEnd('/').ifBlank { "https://api.modrinth.com/v2" }

    // 1. Exact SHA-1 lookup on Modrinth
    if (jarFile != null && jarFile.exists() && jarFile.isFile) {
        val sha1 = runCatching {
            val md = java.security.MessageDigest.getInstance("SHA-1")
            jarFile.inputStream().use { input ->
                val buf = ByteArray(8192)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()

        if (!sha1.isNullOrBlank()) {
            val projectId = runCatching {
                val conn = (URL("$cleanBase/version_file/$sha1?algorithm=sha1").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                            .optString("project_id")
                            .takeIf { it.isNotBlank() }
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()

            if (!projectId.isNullOrBlank()) {
                val hit = runCatching {
                    val conn = (URL("$cleanBase/project/$projectId").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    try {
                        val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        val slug = obj.optString("slug")
                        val pType = obj.optString("project_type", "mod")
                        val catsArr = obj.optJSONArray("categories")
                        val cats = buildList {
                            if (catsArr != null) {
                                for (c in 0 until minOf(catsArr.length(), 4)) add(catsArr.optString(c))
                            }
                        }
                        val galArr = obj.optJSONArray("gallery")
                        val gal = buildList {
                            if (galArr != null) {
                                for (g in 0 until galArr.length()) {
                                    val u = galArr.optJSONObject(g)?.optString("url")
                                    if (!u.isNullOrBlank() && u.startsWith("http")) add(u)
                                }
                            }
                        }
                        RemoteProjectHit(
                            projectId = obj.optString("id", projectId),
                            slug = slug,
                            title = obj.optString("title", modName),
                            author = "Modrinth",
                            description = obj.optString("description"),
                            downloads = obj.optLong("downloads", 0L),
                            projectType = pType,
                            platform = SearchPlatform.MODRINTH,
                            webUrl = "https://modrinth.com/$pType/$slug",
                            iconUrl = obj.optString("icon_url").takeIf { it.startsWith("http") },
                            categories = cats,
                            galleryUrls = gal
                        )
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
                if (hit != null) return@withContext hit
            }
        }

        // 2. Exact Murmur2 Fingerprint lookup on CurseForge (same algorithm as FCLCore)
        if (curseApiKey.isNotBlank()) {
            val cfModId = runCatching {
                val fingerprint = com.tungsten.fclcore.mod.curse.CurseForgeRemoteModRepository
                    .calculateFingerprint(jarFile.toPath())
                val conn = (URL("https://api.curseforge.com/v1/fingerprints/432").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("x-api-key", curseApiKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    conn.outputStream.use { os ->
                        os.write("{\"fingerprints\":[$fingerprint]}".toByteArray(Charsets.UTF_8))
                    }
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val exactMatches = JSONObject(body)
                            .optJSONObject("data")
                            ?.optJSONArray("exactMatches")
                        if (exactMatches != null && exactMatches.length() > 0) {
                            exactMatches.optJSONObject(0)?.optLong("id", 0L)?.takeIf { it > 0L }
                        } else null
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()

            if (cfModId != null) {
                val cfHit = runCatching {
                    val conn = (URL("https://api.curseforge.com/v1/mods/$cfModId").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("x-api-key", curseApiKey)
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONObject("data")
                        val authors = obj.optJSONArray("authors")
                        val authorName = if (authors != null && authors.length() > 0) {
                            authors.getJSONObject(0).optString("name", "CurseForge")
                        } else "CurseForge"
                        val webUrl = obj.optJSONObject("links")?.optString("websiteUrl").orEmpty()
                            .ifBlank { "https://www.curseforge.com/minecraft/mc-mods/${obj.optString("slug")}" }
                        val iconUrl = obj.optJSONObject("logo")?.optString("thumbnailUrl")
                            ?.takeIf { it.startsWith("http") }
                            ?: obj.optJSONObject("logo")?.optString("url")?.takeIf { it.startsWith("http") }
                        RemoteProjectHit(
                            projectId = obj.optLong("id").toString(),
                            slug = obj.optString("slug"),
                            title = obj.optString("name", modName),
                            author = authorName,
                            description = obj.optString("summary"),
                            downloads = obj.optLong("downloadCount", 0L),
                            projectType = "curseforge",
                            platform = SearchPlatform.CURSEFORGE,
                            webUrl = webUrl,
                            iconUrl = iconUrl
                        )
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
                if (cfHit != null) return@withContext cfHit
            }
        }
    }

    // 3. Fallback: search Modrinth & CurseForge by name/id, preferring exact title/slug match
    val queryText = modName.ifBlank { modId }.trim()
    if (queryText.isBlank()) return@withContext null

    val mrHits = runCatching {
        searchModrinthProjects(queryText, "mod", cleanBase, sortIndex = "downloads")
    }.getOrDefault(emptyList())
    val cfHits = if (curseApiKey.isNotBlank()) {
        runCatching {
            searchCurseForgeProjects(queryText, 6, curseApiKey, sortIndex = "downloads")
        }.getOrDefault(emptyList())
    } else emptyList()

    val combined = (mrHits + cfHits).sortedByDescending { it.downloads }
    combined.firstOrNull {
        it.slug.equals(modId, ignoreCase = true) ||
            it.title.equals(modName, ignoreCase = true)
    } ?: combined.firstOrNull {
        it.title.contains(modName, ignoreCase = true) ||
            (modId.isNotBlank() && it.slug.contains(modId, ignoreCase = true))
    } ?: combined.firstOrNull()
}
