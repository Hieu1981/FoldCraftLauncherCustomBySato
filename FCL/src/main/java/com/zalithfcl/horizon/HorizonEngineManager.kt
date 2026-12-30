package com.zalithfcl.horizon

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class HorizonEngineEntry(
    val mcVersion: String,
    val engineVersion: String,
    val packageName: String,
    val apkUrl: String,
    val sizeMb: Int,
    val sha256: String = "",
    val manifestUrl: String = ""
) {
    val isBuiltin: Boolean get() = packageName == "builtin"
}

/**
 * Dynamic registry & plugin manager for Horizon Rust Engine APKs.
 *
 * - Minecraft 26.3 is bundled inside the launcher APK ("builtin").
 * - Newer versions (e.g. 26.4.1, 26.5, ...) are declared in `horizon-engines.json`
 *   on GitHub and loaded from standalone signed Plugin APKs' read-only `nativeLibraryDir`.
 */
object HorizonEngineManager {
    private const val REGISTRY_URL =
        "https://raw.githubusercontent.com/Hieu1981/FoldCraftLauncherCustomBySato/zalith2-ui/horizon-engines.json"
    private const val MOJANG_MANIFEST_V2_URL =
        "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private const val CACHE_FILE = "horizon-engines-cache.json"
    private const val PLUGIN_PACKAGE_PREFIX = "com.tungsten.fcl.horizon."

    private val _entries = MutableStateFlow<List<HorizonEngineEntry>>(
        listOf(
            HorizonEngineEntry(
                mcVersion = "26.3",
                engineVersion = "26.3-beta.2",
                packageName = "com.tungsten.fcl.horizon.v26_3",
                apkUrl = "https://github.com/Hieu1981/FoldCraftLauncherCustomBySato/releases/download/horizon-engine-26.3/horizon-engine-26.3-arm64-v8a.apk",
                sizeMb = 125
            )
        )
    )
    val entries: StateFlow<List<HorizonEngineEntry>> = _entries.asStateFlow()

    @Volatile
    private var cacheLoaded = false

    fun loadCache(context: Context) {
        if (cacheLoaded) return
        cacheLoaded = true
        runCatching {
            val file = File(context.filesDir, CACHE_FILE)
            if (file.isFile) {
                parseRegistry(file.readText(Charsets.UTF_8))?.let { _entries.value = it }
            }
        }
    }

    suspend fun refreshRegistry(context: Context) = withContext(Dispatchers.IO) {
        loadCache(context)
        runCatching {
            val conn = (URL(REGISTRY_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseRegistry(text)?.let { list ->
                    _entries.value = list
                    File(context.filesDir, CACHE_FILE).writeText(text, Charsets.UTF_8)
                }
            }
            conn.disconnect()
        }
    }

    fun resolveMojangManifestUrl(gameVersion: String): String? = runCatching {
        val conn = (URL(MOJANG_MANIFEST_V2_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return@runCatching null
        }
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        val versions = JSONObject(text).optJSONArray("versions") ?: return@runCatching null
        for (i in 0 until versions.length()) {
            val v = versions.optJSONObject(i) ?: continue
            if (v.optString("id") == gameVersion) {
                return@runCatching v.optString("url").takeIf { it.isNotBlank() }
            }
        }
        null
    }.getOrNull()

    private fun parseRegistry(jsonText: String): List<HorizonEngineEntry>? = runCatching {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("engines") ?: return null
        val out = mutableListOf<HorizonEngineEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val mcVer = obj.optString("mcVersion").trim()
            if (mcVer.isEmpty()) continue
            out.add(
                HorizonEngineEntry(
                    mcVersion = mcVer,
                    engineVersion = obj.optString("engineVersion", mcVer),
                    packageName = obj.optString("packageName", ""),
                    apkUrl = obj.optString("apkUrl", ""),
                    sizeMb = obj.optInt("sizeMb", 0),
                    sha256 = obj.optString("sha256", ""),
                    manifestUrl = obj.optString("manifestUrl", "")
                )
            )
        }
        if (out.none { it.mcVersion == "26.3" }) {
            out.add(
                0,
                HorizonEngineEntry(
                    "26.3",
                    "26.3-beta.1",
                    "com.tungsten.fcl.horizon.v26_3",
                    "https://github.com/Hieu1981/FoldCraftLauncherCustomBySato/releases/download/horizon-engine-26.3/horizon-engine-26.3-arm64-v8a.apk",
                    120
                )
            )
        }
        out
    }.getOrNull()

    fun findEntryForVersion(context: Context, gameVersion: String?): HorizonEngineEntry? {
        if (gameVersion.isNullOrBlank()) return null
        loadCache(context)
        val normalized = gameVersion.trim()
        return _entries.value.firstOrNull { entry ->
            normalized == entry.mcVersion || normalized.startsWith("${entry.mcVersion}.")
        }
    }

    fun isSupported(context: Context, gameVersion: String?): Boolean {
        if (gameVersion.isNullOrBlank()) return false
        val normalized = gameVersion.trim()
        if (normalized == "26.3" || normalized.startsWith("26.3.")) return true
        if (findEntryForVersion(context, normalized) != null) return true
        return getInstalledPluginNativeDir(context, normalized) != null
    }

    fun isPluginInstalled(context: Context, entry: HorizonEngineEntry): Boolean {
        if (entry.isBuiltin) return true
        return getInstalledNativeDirByPackage(context, entry.packageName) != null
    }

    fun getInstalledPluginVersion(context: Context, entry: HorizonEngineEntry): String? {
        if (entry.isBuiltin || entry.packageName.isBlank()) return null
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    entry.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(entry.packageName, 0)
            }
            info.versionName?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun hasPluginUpdate(context: Context, entry: HorizonEngineEntry): Boolean {
        if (entry.isBuiltin || entry.apkUrl.isBlank() || entry.engineVersion.isBlank()) return false
        val installedVer = getInstalledPluginVersion(context, entry) ?: return false
        return installedVer != entry.engineVersion.trim()
    }

    fun getInstalledPluginNativeDir(context: Context, gameVersion: String): String? {
        val entry = findEntryForVersion(context, gameVersion)
        if (entry != null) {
            if (entry.isBuiltin) return null // Use bundled library
            return getInstalledNativeDirByPackage(context, entry.packageName)
        }
        // Fallback: scan installed plugins by package name convention
        val expectedSuffix = "v" + gameVersion.replace('.', '_')
        val pkgName = PLUGIN_PACKAGE_PREFIX + expectedSuffix
        return getInstalledNativeDirByPackage(context, pkgName)
    }

    fun getInstalledPluginSoFile(context: Context, gameVersion: String): File? {
        val dir = getInstalledPluginNativeDir(context, gameVersion) ?: return null
        val soAndroid = File(dir, "libhorizon_android.so")
        if (soAndroid.isFile) return soAndroid
        val soHorizon = File(dir, "libhorizon.so")
        return if (soHorizon.isFile) soHorizon else null
    }

    private fun getInstalledNativeDirByPackage(context: Context, packageName: String): String? {
        if (packageName.isBlank() || packageName == "builtin") return null
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            val dir = info.nativeLibraryDir
            if (!dir.isNullOrBlank() &&
                (File(dir, "libhorizon_android.so").exists() || File(dir, "libhorizon.so").exists())
            ) dir else null
        }.getOrNull()
    }

    suspend fun downloadAndInstallPlugin(
        context: Context,
        entry: HorizonEngineEntry,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.apkUrl.isBlank()) {
                error("No download URL configured for Horizon ${entry.mcVersion}")
            }
            val outDir = File(context.cacheDir, "horizon-plugins").apply { mkdirs() }
            val outFile = File(outDir, "horizon-engine-${entry.mcVersion}.apk")
            val conn = (URL(entry.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) {
                error("HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            withContext(Dispatchers.Main) {
                launchApkInstaller(context, outFile)
            }
        }
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }
        val authority = "${context.packageName}.file_browser_provider"
        val uri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
