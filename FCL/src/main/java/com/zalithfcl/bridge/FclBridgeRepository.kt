package com.zalithfcl.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mio.JavaManager
import com.mio.data.Renderer
import com.mio.device.VulkanCheckManager
import com.mio.download.DownloadManager
import com.mio.download.DownloadTaskInfo
import com.mio.manager.RendererManager
import com.mio.plugin.DriverPlugin
import com.mio.plugin.PluginManager
import com.mio.plugin.RendererPlugin
import com.mio.ui.dialog.RendererAdvancedDialog
import com.mio.ui.dialog.RendererEnvDialog
import com.tungsten.fcl.activity.ControllerActivity
import com.tungsten.fcl.activity.ShellActivity
import com.tungsten.fcl.game.LauncherHelper
import com.tungsten.fcl.game.ModpackHelper
import com.tungsten.fcl.game.OAuthServer
import com.tungsten.fcl.setting.Accounts
import com.tungsten.fcl.setting.ConfigHolder
import com.tungsten.fcl.setting.Controller
import com.tungsten.fcl.setting.Controllers
import com.tungsten.fcl.setting.DownloadSource
import com.tungsten.fcl.setting.Profile
import com.tungsten.fcl.setting.Profiles
import com.tungsten.fcl.setting.VersionSetting
import com.tungsten.fcl.ui.TaskDialog
import com.tungsten.fcl.upgrade.UpdateChecker
import com.tungsten.fcl.util.TaskCancellationAction
import com.tungsten.fclauncher.utils.FCLPath
import com.tungsten.fclcore.auth.Account
import com.tungsten.fclcore.auth.CharacterSelector
import com.tungsten.fclcore.auth.authlibinjector.AuthlibInjectorAccount
import com.tungsten.fclcore.auth.authlibinjector.AuthlibInjectorServer
import com.tungsten.fclcore.auth.microsoft.MicrosoftAccount
import com.tungsten.fclcore.auth.offline.OfflineAccount
import com.tungsten.fclcore.download.ComponentRemoteVersion
import com.tungsten.fclcore.download.LibraryAnalyzer
import com.tungsten.fclcore.download.game.GameRemoteVersion
import com.tungsten.fclcore.game.GameComponentType
import com.tungsten.fclcore.game.JavaVersion
import com.tungsten.fclcore.game.Version
import com.tungsten.fclcore.mod.LocalModFile
import com.tungsten.fclcore.mod.RemoteModCache
import com.tungsten.fclcore.task.FileDownloadTask
import com.tungsten.fclcore.task.Schedulers
import com.tungsten.fclcore.task.Task
import com.tungsten.fclcore.task.TaskExecutor
import com.tungsten.fclcore.task.TaskListener
import com.tungsten.fclcore.util.Logging
import com.tungsten.fclcore.util.io.NetworkUtils
import com.tungsten.fclcore.util.platform.MemoryUtils
import com.tungsten.fcllibrary.component.FCLActivity
import com.tungsten.fcllibrary.component.theme.ThemeData
import com.tungsten.fcllibrary.component.theme.ThemeEngine
import com.tungsten.fcllibrary.util.LocaleUtils
import com.tungsten.fcllibrary.util.UiScale
import com.zalithfcl.ui.theme.ActionMenuSide
import com.zalithfcl.ui.theme.ColorThemeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths
import java.util.UUID
import java.util.function.Consumer

data class UiPreferences(
    val colorTheme: ColorThemeType = ColorThemeType.GLACIER,
    val darkTheme: Boolean = true,
    val followSystemTheme: Boolean = true,
    val actionMenuSide: ActionMenuSide = ActionMenuSide.RIGHT,
    val backgroundOpacity: Int = 92,
    val autoExitLauncher: Boolean = false,
    val ignoreCutout: Boolean = true,
    val padForCutout: Boolean = false,
    val disableFullscreenInput: Boolean = false,
    val allowScreenshots: Boolean = true,
    val vibrationDuration: Int = 30,
    val closeSkinModel: Boolean = false,
    val uiScale: Int = 100,
    val languageIndex: Int = 0,
    val backgroundBlur: Int = 0,
    val cardOpacity: Int = 88,
    val videoBackgroundVolume: Int = 100,
    val animationSpeed: Int = 5,
    val bgVersion: Int = 0
)

data class AccountSummary(
    val id: String,
    val username: String,
    val typeLabel: String,
    val isSelected: Boolean,
    val raw: Account,
    val skinLabel: String? = null,
    val skinRevision: Long = 0L
)

enum class OfflineSkinSource(val id: String, val label: String) {
    AUTO_BOTH("both", "Tự động (Ely.by + Mojang)"),
    ELY_BY("ely", "Ely.by"),
    MOJANG("mojang", "Mojang / NameMC")
}

data class InstalledLoaderInfo(
    val type: GameComponentType,
    val label: String,
    val version: String?
)

data class VersionSummary(
    val id: String,
    val gameVersion: String,
    val isSelected: Boolean,
    val isIsolated: Boolean,
    val usesGlobal: Boolean,
    val rendererOverride: String?,
    val runDir: String,
    val raw: Version
)

data class ProfileSummary(
    val name: String,
    val gameDir: String,
    val isSelected: Boolean,
    val raw: Profile
)

data class PluginSummary(
    val packageName: String,
    val label: String,
    val versionName: String,
    val typesLabel: String,
    val enabled: Boolean
)

data class AuthlibServerSummary(
    val url: String,
    val name: String,
    val raw: AuthlibInjectorServer
)

data class RuntimeSettingsSnapshot(
    val maxMemoryMb: Int,
    val minMemoryMb: Int,
    val totalMemoryMb: Int,
    val autoMemory: Boolean,
    val rendererId: String,
    val driverName: String,
    val graphicsBackend: String,
    val vkDriverSystem: Boolean,
    val javaName: String,
    val javaArgs: String,
    val minecraftArgs: String,
    val serverIp: String,
    val controllerId: String,
    val isolateGameDir: Boolean,
    val notCheckGame: Boolean,
    val notCheckJVM: Boolean,
    val notCheckMod: Boolean,
    val notCheckVulkan: Boolean,
    val notRestoreModpack: Boolean,
    val debugLog: Boolean
)

data class DownloadSettingsSnapshot(
    val versionListSource: DownloadSource,
    val fileDownloadSource: DownloadSource,
    val autoDownloadThreads: Boolean,
    val downloadThreads: Int
)

data class RemoteGameVersionItem(
    val id: String,
    val type: ComponentRemoteVersion.Type,
    val raw: GameRemoteVersion
)

data class LocalModSummary(
    val fileName: String,
    val name: String,
    val version: String,
    val author: String,
    val isActive: Boolean,
    val raw: LocalModFile,
    val modId: String = "",
    val loaderName: String = "",
    val iconBytes: ByteArray? = null
)

data class OAuthLoginState(
    val inProgress: Boolean = false,
    val userCode: String? = null,
    val verificationUri: String? = null,
    val browserUrl: String? = null,
    val message: String? = null,
    val error: String? = null,
    val needsClientId: Boolean = false
)

enum class UpdateChannel {
    ZALITH2,
    FCL_ORIGINAL,
    CUSTOM_MOD
}

data class UpdateCheckResult(
    val channel: UpdateChannel,
    val title: String,
    val versionTag: String,
    val isPrerelease: Boolean,
    val notes: String,
    val pageUrl: String,
    val apkDownloadUrl: String? = null
)

data class RemoteAnnouncement(
    val id: Int,
    val title: String,
    val message: String,
    val actionText: String? = null,
    val actionUrl: String? = null
)

/**
 * Pure Kotlin reactive bridge connecting the 100% Zalith Launcher 2 Jetpack Compose UI
 * directly to Fold Craft Launcher's untouched engine (FCLCore, FCLauncher, LauncherHelper,
 * JVMActivity, RendererManager, DriverPlugin, PluginManager, JavaManager, Controllers, DownloadManager).
 * No old FCL launcher UI (MainActivity / UIManager) is referenced anywhere.
 */
class FclBridgeRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("zalith_fcl_ui_prefs", Context.MODE_PRIVATE)
    private val launcherPrefs = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    @Volatile private var skinRevisionCounter = 0L

    private val _uiPrefs = MutableStateFlow(loadUiPrefs())
    val uiPrefs: StateFlow<UiPreferences> = _uiPrefs.asStateFlow()

    private val _profiles = MutableStateFlow<List<ProfileSummary>>(emptyList())
    val profiles: StateFlow<List<ProfileSummary>> = _profiles.asStateFlow()

    private val _versions = MutableStateFlow<List<VersionSummary>>(emptyList())
    val versions: StateFlow<List<VersionSummary>> = _versions.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountSummary>>(emptyList())
    val accounts: StateFlow<List<AccountSummary>> = _accounts.asStateFlow()

    private val _authlibServers = MutableStateFlow<List<AuthlibServerSummary>>(emptyList())
    val authlibServers: StateFlow<List<AuthlibServerSummary>> = _authlibServers.asStateFlow()

    private val _selectedProfileName = MutableStateFlow("")
    val selectedProfileName: StateFlow<String> = _selectedProfileName.asStateFlow()

    private val _selectedVersionName = MutableStateFlow<String?>(null)
    val selectedVersionName: StateFlow<String?> = _selectedVersionName.asStateFlow()

    private val _selectedAccount = MutableStateFlow<AccountSummary?>(null)
    val selectedAccount: StateFlow<AccountSummary?> = _selectedAccount.asStateFlow()

    private val _renderers = MutableStateFlow<List<Renderer>>(emptyList())
    val renderers: StateFlow<List<Renderer>> = _renderers.asStateFlow()

    private val _drivers = MutableStateFlow<List<DriverPlugin.Driver>>(emptyList())
    val drivers: StateFlow<List<DriverPlugin.Driver>> = _drivers.asStateFlow()

    private val _controllers = MutableStateFlow<List<Controller>>(emptyList())
    val controllers: StateFlow<List<Controller>> = _controllers.asStateFlow()

    private val _javaVersions = MutableStateFlow<List<JavaVersion>>(emptyList())
    val javaVersions: StateFlow<List<JavaVersion>> = _javaVersions.asStateFlow()

    private val _plugins = MutableStateFlow<List<PluginSummary>>(emptyList())
    val plugins: StateFlow<List<PluginSummary>> = _plugins.asStateFlow()

    private val _settings = MutableStateFlow(readSettingsSnapshot(null))
    val settings: StateFlow<RuntimeSettingsSnapshot> = _settings.asStateFlow()

    private val _downloadSettings = MutableStateFlow(readDownloadSettings())
    val downloadSettings: StateFlow<DownloadSettingsSnapshot> = _downloadSettings.asStateFlow()

    private val _oauthState = MutableStateFlow(OAuthLoginState())
    val oauthState: StateFlow<OAuthLoginState> = _oauthState.asStateFlow()

    private val _announcement = MutableStateFlow<RemoteAnnouncement?>(null)
    val announcement: StateFlow<RemoteAnnouncement?> = _announcement.asStateFlow()

    val downloadTasks: StateFlow<List<DownloadTaskInfo>> = DownloadManager.tasks
    val downloadProgress: StateFlow<Float> = DownloadManager.progress

    val dataRootPath: String
        get() = FCLPath.SHARED_COMMON_DIR ?: FCLPath.PRIVATE_COMMON_DIR ?: ""

    private var deviceCodeConsumer: Consumer<OAuthServer.GrantDeviceCodeEvent>? = null
    private var openBrowserConsumer: Consumer<OAuthServer.OpenBrowserEvent>? = null

    init {
        refreshAll()
    }

    private fun loadUiPrefs(): UiPreferences {
        val themeName = prefs.getString("color_theme", ColorThemeType.GLACIER.name)
        val theme = ColorThemeType.entries.find { it.name == themeName } ?: ColorThemeType.GLACIER
        val sideName = prefs.getString("action_menu_side", ActionMenuSide.RIGHT.name)
        val side = ActionMenuSide.entries.find { it.name == sideName } ?: ActionMenuSide.RIGHT
        val closeSkin = runCatching { ThemeEngine.getInstance().getTheme().closeSkinModel }.getOrDefault(false)
        val animSpeed = runCatching { ThemeEngine.getInstance().getTheme().animationSpeed }.getOrDefault(5)
        val scale = runCatching { UiScale.getScale(context) }.getOrDefault(100)
        val lang = runCatching { LocaleUtils.getLanguage(context) }.getOrDefault(0)
        return UiPreferences(
            colorTheme = theme,
            darkTheme = prefs.getBoolean("dark_theme", true),
            followSystemTheme = prefs.getBoolean("follow_system_theme", true),
            actionMenuSide = side,
            backgroundOpacity = prefs.getInt("background_opacity", 55),
            autoExitLauncher = launcherPrefs.getBoolean("autoExitLauncher", false),
            ignoreCutout = prefs.getBoolean("ignore_cutout", true),
            padForCutout = prefs.getBoolean("pad_for_cutout", false),
            disableFullscreenInput = launcherPrefs.getBoolean("disableFullscreenInput", false),
            allowScreenshots = launcherPrefs.getBoolean("allowScreenshots", true),
            vibrationDuration = launcherPrefs.getInt("vibrationDuration", 30),
            closeSkinModel = closeSkin,
            uiScale = scale,
            languageIndex = if (lang == 1) 1 else 0,
            backgroundBlur = prefs.getInt("background_blur", 0),
            cardOpacity = prefs.getInt("card_opacity", 82),
            videoBackgroundVolume = launcherPrefs.getInt("videoBackgroundVolume", 100),
            animationSpeed = animSpeed
        ).also { com.zalithfcl.ui.i18n.UiI18n.isEnglish = (it.languageIndex == 1) }
    }

    fun updateUiPrefs(transform: (UiPreferences) -> UiPreferences) {
        val previous = _uiPrefs.value
        val updated = transform(previous).let {
            val normalized = if (it.languageIndex == 1) 1 else 0
            if (normalized != it.languageIndex) it.copy(languageIndex = normalized) else it
        }
        _uiPrefs.value = updated
        com.zalithfcl.ui.i18n.UiI18n.isEnglish = (updated.languageIndex == 1)
        prefs.edit()
            .putString("color_theme", updated.colorTheme.name)
            .putBoolean("dark_theme", updated.darkTheme)
            .putBoolean("follow_system_theme", updated.followSystemTheme)
            .putString("action_menu_side", updated.actionMenuSide.name)
            .putInt("background_opacity", updated.backgroundOpacity)
            .putBoolean("ignore_cutout", updated.ignoreCutout)
            .putBoolean("pad_for_cutout", updated.padForCutout)
            .putInt("background_blur", updated.backgroundBlur)
            .putInt("card_opacity", updated.cardOpacity)
            .apply()
        launcherPrefs.edit()
            .putBoolean("autoExitLauncher", updated.autoExitLauncher)
            .putBoolean("disableFullscreenInput", updated.disableFullscreenInput)
            .putBoolean("allowScreenshots", updated.allowScreenshots)
            .putInt("vibrationDuration", updated.vibrationDuration)
            .putInt("videoBackgroundVolume", updated.videoBackgroundVolume)
            .apply()
        if (updated.closeSkinModel != previous.closeSkinModel) {
            runCatching {
                ThemeEngine.getInstance().setCloseSkinModel(updated.closeSkinModel)
                ThemeData.saveTheme(context, ThemeEngine.getInstance().getTheme())
            }
        }
        if (updated.animationSpeed != previous.animationSpeed) {
            runCatching {
                ThemeEngine.getInstance().setAnimationSpeed(updated.animationSpeed)
                ThemeData.saveTheme(context, ThemeEngine.getInstance().getTheme())
            }
        }
        if (updated.cardOpacity != previous.cardOpacity) {
            runCatching {
                ThemeEngine.getInstance().applyColorAlpha(Math.round(updated.cardOpacity * 2.55f))
                ThemeData.saveTheme(context, ThemeEngine.getInstance().getTheme())
            }
        }
        if (updated.uiScale != previous.uiScale) {
            runCatching { UiScale.setScale(context, updated.uiScale) }
        }
        if (updated.languageIndex != previous.languageIndex) {
            runCatching { LocaleUtils.changeLanguage(context, updated.languageIndex) }
        }
    }

    fun applyCutoutFullscreen(activity: Activity, ignoreCutout: Boolean) {
        val window = activity.window ?: return
        runCatching {
            ThemeEngine.getInstance().applyAndSave(context, window, ignoreCutout)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val attrs = window.attributes
                attrs.layoutInDisplayCutoutMode = if (ignoreCutout) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
                }
                window.attributes = attrs
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    fun currentProfile(): Profile = Profiles.getSelectedProfile()

    fun currentGlobalSetting(): VersionSetting = currentProfile().globalVersionSetting

    fun refreshAll() {
        runCatching {
            val profile = currentProfile()
            _selectedProfileName.value = profile.name
            _profiles.value = Profiles.profiles.map { p ->
                ProfileSummary(
                    name = p.name,
                    gameDir = p.gameDir.absolutePath,
                    isSelected = p === profile,
                    raw = p
                )
            }

            val selectedVer = profile.selectedVersion
            _selectedVersionName.value = selectedVer

            val repoVersions = profile.repository.versions.sortedBy { it.id.lowercase() }
            _versions.value = repoVersions.map { ver ->
                val verSetting = runCatching { profile.getVersionSetting(ver.id) }.getOrNull()
                VersionSummary(
                    id = ver.id,
                    gameVersion = profile.repository.getGameVersion(ver).orElse(ver.id),
                    isSelected = ver.id == selectedVer,
                    isIsolated = verSetting?.isIsolateGameDir ?: true,
                    usesGlobal = verSetting?.isUsesGlobal ?: true,
                    rendererOverride = profile.getRendererOverride(ver.id),
                    runDir = profile.repository.getRunDirectory(ver.id).absolutePath,
                    raw = ver
                )
            }

            val selectedAcc = Accounts.getSelectedAccount()
            val mappedAccounts = Accounts.getAccounts().map { acc ->
                val skinLbl = if (acc is OfflineAccount) {
                    val s = acc.skin
                    if (s != null && s.type() == com.tungsten.fclcore.auth.offline.Skin.Type.LOCAL_FILE) {
                        if (s.localSkinPath()?.contains("ely_") == true) "Skin Ely.by" else "Skin tùy chỉnh"
                    } else null
                } else null
                AccountSummary(
                    id = acc.identifier ?: acc.character ?: acc.username,
                    username = acc.character?.takeIf { it.isNotBlank() } ?: acc.username.orEmpty(),
                    typeLabel = when (acc) {
                        is MicrosoftAccount -> "Microsoft"
                        is OfflineAccount -> "Offline"
                        is AuthlibInjectorAccount -> "Authlib: ${acc.server?.name ?: "Custom"}"
                        else -> "Custom"
                    },
                    isSelected = acc === selectedAcc || acc.identifier == selectedAcc?.identifier,
                    raw = acc,
                    skinLabel = skinLbl,
                    skinRevision = skinRevisionCounter
                )
            }
            _accounts.value = mappedAccounts
            _selectedAccount.value = mappedAccounts.firstOrNull { it.isSelected }

            _authlibServers.value = runCatching {
                ConfigHolder.config().authlibInjectorServers.map { s ->
                    AuthlibServerSummary(url = s.url, name = s.name ?: s.url, raw = s)
                }
            }.getOrDefault(emptyList())

            _renderers.value = runCatching { RendererManager.rendererList.toList() }.getOrDefault(emptyList())
            _drivers.value = runCatching { DriverPlugin.driverList.toList() }.getOrDefault(emptyList())
            _controllers.value = runCatching {
                if (Controllers.isInitialized()) Controllers.getControllers().toList() else emptyList()
            }.getOrDefault(emptyList())
            _javaVersions.value = runCatching { JavaManager.javaList.distinctBy { it.name } }.getOrDefault(emptyList())
            _plugins.value = runCatching {
                PluginManager.allApps(context).map { app ->
                    PluginSummary(
                        packageName = app.packageName,
                        label = app.label,
                        versionName = app.versionName ?: "-",
                        typesLabel = app.types.joinToString(", ") { it.name },
                        enabled = PluginManager.isEnabled(context, app.packageName)
                    )
                }
            }.getOrDefault(emptyList())

            _settings.value = readSettingsSnapshot(null)
            _downloadSettings.value = readDownloadSettings()
        }
    }

    // ---- Profiles ----
    fun selectProfile(profile: Profile) {
        Profiles.setSelectedProfile(profile)
        refreshAll()
        toast("Đã chuyển thư mục game: ${profile.name}")
    }

    fun addProfile(name: String, dirPath: String): Boolean {
        val cleanName = name.trim()
        val cleanPath = dirPath.trim()
        if (cleanName.isEmpty() || cleanPath.isEmpty()) {
            toast("Vui lòng nhập đủ tên và đường dẫn")
            return false
        }
        val dir = File(cleanPath)
        if (!dir.exists() && !dir.mkdirs()) {
            toast("Không thể tạo thư mục: $cleanPath")
            return false
        }
        return runCatching {
            val profile = Profile(cleanName, dir)
            Profiles.addProfile(profile)
            Profiles.setSelectedProfile(profile)
            refreshAll()
            toast("Đã thêm Profile: $cleanName")
            true
        }.getOrElse {
            toast("Lỗi thêm Profile: ${it.message}")
            false
        }
    }

    fun removeProfile(profile: Profile) {
        if (Profiles.profiles.size <= 1) {
            toast("Phải giữ lại ít nhất 1 Profile")
            return
        }
        Profiles.removeProfile(profile)
        refreshAll()
        toast("Đã xóa Profile: ${profile.name}")
    }

    fun pickDirectory(activity: FCLActivity, onPicked: (String) -> Unit) {
        activity.fileLauncher.launchSingleSelection(null, null, true) { files ->
            val selected = files?.firstOrNull()?.path
            if (!selected.isNullOrBlank()) {
                onPicked(selected)
            }
        }
    }

    // ---- Versions & Mods ----
    fun refreshVersionsAsync() {
        runCatching {
            currentProfile().repository.refreshVersionsAsync().start()
            toast("Đang làm mới danh sách phiên bản...")
        }
    }

    fun selectVersion(versionId: String) {
        currentProfile().selectedVersion = versionId
        refreshAll()
        toast("Đã chọn phiên bản: $versionId")
    }

    fun renameVersion(from: String, to: String): Boolean {
        val clean = to.trim()
        if (clean.isEmpty() || clean == from) return false
        val ok = runCatching { currentProfile().repository.renameVersion(from, clean) }.getOrDefault(false)
        if (ok) {
            if (currentProfile().selectedVersion == from) {
                currentProfile().selectedVersion = clean
            }
            refreshAll()
            toast("Đã đổi tên thành: $clean")
        } else {
            toast("Không thể đổi tên phiên bản")
        }
        return ok
    }

    fun deleteVersion(versionId: String) {
        val ok = runCatching { currentProfile().repository.removeVersionFromDisk(versionId) }.getOrDefault(false)
        if (ok) {
            refreshVersionsAsync()
            refreshAll()
            toast("Đã xóa phiên bản: $versionId")
        } else {
            toast("Không thể xóa phiên bản: $versionId")
        }
    }

    fun setVersionRendererOverride(versionId: String, rendererId: String?) {
        currentProfile().setRendererOverride(versionId, rendererId)
        refreshAll()
    }

    fun readVersionSettings(versionId: String): RuntimeSettingsSnapshot {
        val vs = runCatching { currentProfile().getVersionSetting(versionId) }.getOrNull()
        return readSettingsSnapshot(vs)
    }

    fun setVersionUsesGlobal(versionId: String, usesGlobal: Boolean) {
        runCatching {
            val repo = currentProfile().repository
            if (usesGlobal) {
                repo.globalizeVersionSetting(versionId)
            } else {
                repo.specializeVersionSetting(versionId)
            }
            refreshAll()
        }.onFailure {
            toast("Lỗi lưu cài đặt phiên bản: ${it.message}")
        }
    }

    fun updateVersionSetting(versionId: String, block: VersionSetting.() -> Unit) {
        runCatching {
            currentProfile().getVersionSetting(versionId).block()
            refreshAll()
        }.onFailure {
            toast("Lỗi lưu cài đặt phiên bản: ${it.message}")
        }
    }

    suspend fun loadModsForVersion(versionId: String): List<LocalModSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = currentProfile().repository.getModManager(versionId)
            manager.refreshMods()
            manager.mods.map { mod ->
                val iconBytes = extractModIconBytes(mod)
                val loaderLabel = when (mod.modLoaderType?.name) {
                    "FABRIC" -> "Fabric"
                    "FORGE" -> "Forge"
                    "NEO_FORGED" -> "NeoForge"
                    "QUILT" -> "Quilt"
                    "LITE_LOADER" -> "LiteLoader"
                    else -> ""
                }
                LocalModSummary(
                    fileName = mod.fileName ?: "-",
                    name = mod.name ?: mod.fileName ?: "-",
                    version = mod.version ?: "",
                    author = mod.authors ?: "",
                    isActive = mod.isActive,
                    raw = mod,
                    modId = mod.id ?: "",
                    loaderName = loaderLabel,
                    iconBytes = iconBytes
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun extractModIconBytes(mod: com.tungsten.fclcore.mod.LocalModFile): ByteArray? = runCatching {
        val file = mod.file?.toFile() ?: return@runCatching null
        if (!file.exists() || !file.isFile) return@runCatching null
        java.util.zip.ZipFile(file).use { zip ->
            val candidates = buildList {
                val logo = mod.logoPath?.trim()?.trimStart('/')
                if (!logo.isNullOrBlank()) add(logo)
                val id = mod.id?.trim()
                if (!id.isNullOrBlank()) {
                    add("assets/$id/icon.png")
                    add("assets/$id/logo.png")
                }
                add("icon.png")
                add("logo.png")
            }
            for (entryPath in candidates) {
                val entry = zip.getEntry(entryPath) ?: continue
                if (!entry.isDirectory && entry.size in 1..(2 * 1024 * 1024)) {
                    return@runCatching zip.getInputStream(entry).use { it.readBytes() }
                }
            }
            null
        }
    }.getOrNull()

    suspend fun toggleMod(versionId: String, mod: LocalModSummary) = withContext(Dispatchers.IO) {
        runCatching {
            mod.raw.setActive(!mod.isActive)
        }
    }

    suspend fun deleteMod(versionId: String, mod: LocalModSummary) = withContext(Dispatchers.IO) {
        runCatching {
            currentProfile().repository.getModManager(versionId).removeMods(mod.raw)
        }
    }

    fun getRunDirForVersion(versionId: String): File =
        currentProfile().repository.getRunDirectory(versionId)

    // ---- Accounts & Microsoft OAuth ----
    fun selectAccount(account: Account) {
        Accounts.setSelectedAccount(account)
        refreshAll()
        toast("Đã chuyển tài khoản: ${account.username}")
    }

    fun addOfflineAccount(
        username: String,
        autoSyncSkin: Boolean = true,
        skinSource: OfflineSkinSource = OfflineSkinSource.AUTO_BOTH
    ): Boolean {
        val clean = username.trim()
        if (clean.isEmpty()) {
            toast("Tên người chơi không được để trống")
            return false
        }
        return runCatching {
            val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$clean".toByteArray(StandardCharsets.UTF_8))
            val account = Accounts.FACTORY_OFFLINE.create(clean, uuid)
            Accounts.addAccount(account)
            Accounts.setSelectedAccount(account)
            refreshAll()
            toast("Đã thêm tài khoản Offline: $clean")
            if (autoSyncSkin) {
                syncOfflineSkin(account, queryName = clean, source = skinSource, silent = true)
            }
            true
        }.getOrElse {
            toast("Không thể thêm tài khoản: ${it.message}")
            false
        }
    }

    fun syncOfflineElySkin(account: OfflineAccount, silent: Boolean = false) {
        syncOfflineSkin(
            account = account,
            queryName = account.username?.trim().orEmpty(),
            source = OfflineSkinSource.ELY_BY,
            silent = silent
        )
    }

    fun syncOfflineSkin(
        account: OfflineAccount,
        queryName: String = account.username?.trim().orEmpty(),
        source: OfflineSkinSource = OfflineSkinSource.AUTO_BOTH,
        silent: Boolean = false
    ) {
        val targetName = queryName.trim().ifBlank { account.username?.trim().orEmpty() }
        if (targetName.isEmpty()) return
        Schedulers.io().execute {
            runCatching {
                val encoded = java.net.URLEncoder.encode(targetName, "UTF-8")

                fun fetchElyTextures(): Triple<String, String?, Boolean>? {
                    val conn = (java.net.URL("https://skinsystem.ely.by/textures/$encoded").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6000
                        readTimeout = 6000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    val code = conn.responseCode
                    val body = try {
                        if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                    } finally {
                        conn.disconnect()
                    }
                    if (body.isBlank()) return null
                    val root = org.json.JSONObject(body)
                    val skinObj = root.optJSONObject("SKIN") ?: return null
                    val skinUrl = skinObj.optString("url").takeIf { it.isNotBlank() } ?: return null
                    val isSlim = skinObj.optJSONObject("metadata")?.optString("model")
                        ?.equals("slim", ignoreCase = true) == true
                    val capeUrl = root.optJSONObject("CAPE")?.optString("url")?.takeIf { it.isNotBlank() }
                    return Triple(skinUrl, capeUrl, isSlim)
                }

                fun fetchMojangTextures(): Triple<String, String?, Boolean>? {
                    val profileConn = (java.net.URL("https://api.mojang.com/users/profiles/minecraft/$encoded").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6000
                        readTimeout = 6000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    val profileBody = try {
                        if (profileConn.responseCode in 200..299) profileConn.inputStream.bufferedReader().use { it.readText() } else ""
                    } finally {
                        profileConn.disconnect()
                    }
                    if (profileBody.isBlank()) return null
                    val mojangUuid = org.json.JSONObject(profileBody).optString("id").takeIf { it.isNotBlank() } ?: return null

                    val sessionConn = (java.net.URL("https://sessionserver.mojang.com/session/minecraft/profile/$mojangUuid").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6000
                        readTimeout = 6000
                        setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                    }
                    val sessionBody = try {
                        if (sessionConn.responseCode in 200..299) sessionConn.inputStream.bufferedReader().use { it.readText() } else ""
                    } finally {
                        sessionConn.disconnect()
                    }
                    if (sessionBody.isBlank()) return null
                    val props = org.json.JSONObject(sessionBody).optJSONArray("properties") ?: return null
                    for (i in 0 until props.length()) {
                        val prop = props.optJSONObject(i) ?: continue
                        if (prop.optString("name") == "textures") {
                            val b64 = prop.optString("value")
                            val decoded = String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), StandardCharsets.UTF_8)
                            val textures = org.json.JSONObject(decoded).optJSONObject("textures") ?: continue
                            val skinObj = textures.optJSONObject("SKIN") ?: continue
                            val skinUrl = skinObj.optString("url").takeIf { it.isNotBlank() } ?: continue
                            val isSlim = skinObj.optJSONObject("metadata")?.optString("model")
                                ?.equals("slim", ignoreCase = true) == true
                            val capeUrl = textures.optJSONObject("CAPE")?.optString("url")?.takeIf { it.isNotBlank() }
                            return Triple(skinUrl, capeUrl, isSlim)
                        }
                    }
                    return null
                }

                val resolved: Pair<String, Triple<String, String?, Boolean>>? = when (source) {
                    OfflineSkinSource.ELY_BY -> fetchElyTextures()?.let { "Ely.by" to it }
                    OfflineSkinSource.MOJANG -> fetchMojangTextures()?.let { "Mojang" to it }
                    OfflineSkinSource.AUTO_BOTH -> fetchElyTextures()?.let { "Ely.by" to it }
                        ?: fetchMojangTextures()?.let { "Mojang" to it }
                }

                if (resolved == null) {
                    if (!silent) {
                        Schedulers.androidUIThread().execute {
                            toast("Không tìm thấy skin (${source.label}) cho \"$targetName\"")
                        }
                    }
                    return@runCatching
                }

                val (sourceName, triple) = resolved
                val (skinUrl, capeUrl, isSlim) = triple
                val model = if (isSlim) {
                    com.tungsten.fclcore.auth.yggdrasil.TextureModel.ALEX
                } else {
                    com.tungsten.fclcore.auth.yggdrasil.TextureModel.STEVE
                }

                val skinDir = File(FCLPath.SKIN_DIR).apply { mkdirs() }
                val safeName = (account.username ?: targetName).replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val skinFile = File(skinDir, "${sourceName.lowercase()}_${safeName}.png")
                val dlConn = (java.net.URL(skinUrl.replace("http://", "https://")).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                }
                try {
                    dlConn.inputStream.use { input ->
                        skinFile.outputStream().use { output -> input.copyTo(output) }
                    }
                } finally {
                    dlConn.disconnect()
                }

                var capePath: String? = null
                if (capeUrl != null) {
                    val capeFile = File(skinDir, "${sourceName.lowercase()}_${safeName}_cape.png")
                    runCatching {
                        val capeConn = (java.net.URL(capeUrl.replace("http://", "https://")).openConnection() as java.net.HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 10000
                            setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                        }
                        try {
                            capeConn.inputStream.use { input ->
                                capeFile.outputStream().use { output -> input.copyTo(output) }
                            }
                        } finally {
                            capeConn.disconnect()
                        }
                        if (capeFile.exists()) capePath = capeFile.absolutePath
                    }
                }

                val newSkin = com.tungsten.fclcore.auth.offline.Skin(
                    com.tungsten.fclcore.auth.offline.Skin.Type.LOCAL_FILE,
                    model,
                    skinFile.absolutePath,
                    capePath
                )
                Schedulers.androidUIThread().execute {
                    account.skin = newSkin
                    skinRevisionCounter++
                    refreshAll()
                    toast("Đã áp dụng skin $sourceName ($targetName) cho ${account.username}")
                }
            }.onFailure { err ->
                if (!silent) {
                    Schedulers.androidUIThread().execute {
                        toast("Lỗi tải skin: ${err.message}")
                    }
                }
            }
        }
    }

    fun applyOfflineLocalSkinUri(account: OfflineAccount, uri: android.net.Uri, isSlim: Boolean) {
        Schedulers.io().execute {
            runCatching {
                val skinDir = File(FCLPath.SKIN_DIR).apply { mkdirs() }
                val safeName = (account.username ?: "player").replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val destFile = File(skinDir, "local_${safeName}_${System.currentTimeMillis()}.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Không đọc được tệp ảnh đã chọn")
                val model = if (isSlim) {
                    com.tungsten.fclcore.auth.yggdrasil.TextureModel.ALEX
                } else {
                    com.tungsten.fclcore.auth.yggdrasil.TextureModel.STEVE
                }
                val newSkin = com.tungsten.fclcore.auth.offline.Skin(
                    com.tungsten.fclcore.auth.offline.Skin.Type.LOCAL_FILE,
                    model,
                    destFile.absolutePath,
                    null
                )
                Schedulers.androidUIThread().execute {
                    account.skin = newSkin
                    skinRevisionCounter++
                    refreshAll()
                    toast("Đã đổi skin từ ảnh cho ${account.username}")
                }
            }.onFailure { err ->
                Schedulers.androidUIThread().execute {
                    toast("Không thể đặt skin: ${err.message}")
                }
            }
        }
    }

    fun resetOfflineSkin(account: OfflineAccount) {
        account.skin = null
        skinRevisionCounter++
        refreshAll()
        toast("Đã khôi phục skin mặc định cho ${account.username}")
    }

    fun removeAccount(account: Account) {
        Accounts.getAccounts().remove(account)
        refreshAll()
        toast("Đã xóa tài khoản: ${account.username}")
    }

    fun saveCustomOAuthClientId(clientId: String) {
        val clean = clientId.trim()
        if (clean.isEmpty()) {
            toast("Vui lòng nhập Microsoft Azure Client ID")
            return
        }
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString("custom_oauth_client_id", clean)
            .apply()
        toast("Đã lưu Client ID, đang thử đăng nhập lại...")
        startMicrosoftOAuthLogin()
    }

    fun startMicrosoftOAuthLogin() {
        clearOAuthListeners()
        com.tungsten.fclcore.auth.OAuth.IS_CANCELED = false

        val clientId = Accounts.OAUTH_CALLBACK.clientId
        if (clientId.isNullOrBlank() || clientId.equals("null", ignoreCase = true)) {
            _oauthState.value = OAuthLoginState(
                inProgress = false,
                needsClientId = true,
                error = "Bản build này chưa có OAUTH_API_KEY (Microsoft Azure Client ID).\nBạn có thể dán Client ID bên dưới để lưu trên máy, hoặc thêm GitHub Secret OAUTH_API_KEY rồi build lại."
            )
            return
        }

        _oauthState.value = OAuthLoginState(inProgress = true, message = "Đang khởi tạo đăng nhập Microsoft...")

        val devConsumer = Consumer<OAuthServer.GrantDeviceCodeEvent> { event ->
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Microsoft Code", event.userCode))
            }
            _oauthState.value = _oauthState.value.copy(
                userCode = event.userCode,
                verificationUri = event.verificationUri,
                message = "Đã tự sao chép mã ${event.userCode} — hãy dán vào trang đăng nhập Microsoft"
            )
        }
        val urlConsumer = Consumer<OAuthServer.OpenBrowserEvent> { event ->
            _oauthState.value = _oauthState.value.copy(
                browserUrl = event.url,
                message = "Đang mở trang xác thực Microsoft trong ứng dụng..."
            )
        }
        deviceCodeConsumer = devConsumer
        openBrowserConsumer = urlConsumer
        Accounts.OAUTH_CALLBACK.onGrantDeviceCode.register(devConsumer)
        Accounts.OAUTH_CALLBACK.onOpenBrowser.register(urlConsumer)

        Task.supplyAsync {
            Accounts.FACTORY_MICROSOFT.create(
                CharacterSelector { _, profiles -> profiles.first() },
                null,
                null,
                null,
                null
            )
        }.whenComplete(
            Schedulers.androidUIThread(),
            Task.FinalizedCallbackWithResult<MicrosoftAccount> { account, exception ->
                clearOAuthListeners()
                Accounts.OAUTH_CALLBACK.onLoginFinished.fireEvent(OAuthServer.LoginFinishedEvent(Accounts.OAUTH_CALLBACK))
                if (exception == null && account != null) {
                    Accounts.addAccount(account)
                    Accounts.setSelectedAccount(account)
                    refreshAll()
                    _oauthState.value = OAuthLoginState(inProgress = false, message = "Đăng nhập thành công: ${account.username}")
                    toast("Đã thêm tài khoản Microsoft: ${account.username}")
                } else {
                    val errText = when (exception) {
                        is com.tungsten.fclcore.auth.yggdrasil.RemoteAuthenticationException ->
                            "${exception.remoteName}: ${exception.remoteMessage ?: exception.message}"
                        else -> exception?.message ?: "Đăng nhập bị hủy hoặc thất bại"
                    }
                    val missingClient = errText.contains("invalid_client", ignoreCase = true) ||
                        errText.contains("unauthorized_client", ignoreCase = true)
                    _oauthState.value = OAuthLoginState(
                        inProgress = false,
                        needsClientId = missingClient,
                        error = errText
                    )
                }
            }
        ).start()
    }

    fun openOAuthWebView(activityContext: Context, url: String) {
        runCatching {
            val intent = Intent(activityContext, com.tungsten.fcl.activity.WebActivity::class.java).apply {
                putExtras(android.os.Bundle().apply {
                    putString("url", url)
                })
            }
            activityContext.startActivity(intent)
        }.onFailure {
            runCatching {
                activityContext.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            }
        }
    }

    fun dismissOAuthState() {
        com.tungsten.fclcore.auth.OAuth.IS_CANCELED = true
        Accounts.OAUTH_CALLBACK.onLoginFinished.fireEvent(OAuthServer.LoginFinishedEvent(Accounts.OAUTH_CALLBACK))
        clearOAuthListeners()
        _oauthState.value = OAuthLoginState()
    }

    private fun clearOAuthListeners() {
        deviceCodeConsumer?.let { Accounts.OAUTH_CALLBACK.onGrantDeviceCode.unregister(it) }
        openBrowserConsumer?.let { Accounts.OAUTH_CALLBACK.onOpenBrowser.unregister(it) }
        deviceCodeConsumer = null
        openBrowserConsumer = null
    }

    suspend fun addAuthlibServer(url: String): Boolean = withContext(Dispatchers.IO) {
        val clean = url.trim()
        if (clean.isEmpty()) return@withContext false
        runCatching {
            val server = AuthlibInjectorServer.locateServer(clean)
            withContext(Dispatchers.Main) {
                val list = ConfigHolder.config().authlibInjectorServers
                if (list.none { it.url == server.url }) {
                    list.add(server)
                }
                refreshAll()
                toast("Đã thêm máy chủ Authlib: ${server.name ?: server.url}")
            }
            true
        }.getOrElse {
            withContext(Dispatchers.Main) {
                toast("Lỗi máy chủ Authlib: ${it.message}")
            }
            false
        }
    }

    fun removeAuthlibServer(server: AuthlibInjectorServer) {
        ConfigHolder.config().authlibInjectorServers.remove(server)
        refreshAll()
    }

    // ---- Settings ----
    private fun readSettingsSnapshot(settingOverride: VersionSetting?): RuntimeSettingsSnapshot {
        val total = runCatching { MemoryUtils.getTotalDeviceMemory(context) }.getOrDefault(4096)
        val setting = settingOverride ?: runCatching { currentGlobalSetting() }.getOrNull()
        return RuntimeSettingsSnapshot(
            maxMemoryMb = setting?.maxMemory ?: MemoryUtils.findBestRAMAllocation(context),
            minMemoryMb = setting?.minMemory ?: 0,
            totalMemoryMb = total,
            autoMemory = setting?.isAutoMemory ?: true,
            rendererId = setting?.renderer ?: Renderer.ID_NGGL4ES,
            driverName = setting?.driver ?: "Turnip",
            graphicsBackend = setting?.graphicsBackend ?: "default",
            vkDriverSystem = setting?.isVKDriverSystem ?: false,
            javaName = setting?.java ?: "Auto",
            javaArgs = setting?.javaArgs ?: "",
            minecraftArgs = setting?.minecraftArgs ?: "",
            serverIp = setting?.serverIp ?: "",
            controllerId = setting?.controller ?: "00000000",
            isolateGameDir = setting?.isIsolateGameDir ?: true,
            notCheckGame = setting?.isNotCheckGame ?: false,
            notCheckJVM = setting?.isNotCheckJVM ?: false,
            notCheckMod = setting?.isNotCheckMod ?: false,
            notCheckVulkan = setting?.isNotCheckVulkan ?: false,
            notRestoreModpack = setting?.isNotRestoreModpack ?: false,
            debugLog = setting?.isDebugLog ?: false
        )
    }

    fun updateGlobalSetting(block: VersionSetting.() -> Unit) {
        runCatching {
            currentGlobalSetting().block()
            _settings.value = readSettingsSnapshot(null)
        }.onFailure {
            toast("Lỗi lưu cài đặt: ${it.message}")
        }
    }

    private fun readDownloadSettings(): DownloadSettingsSnapshot = runCatching {
        val cfg = ConfigHolder.config()
        DownloadSettingsSnapshot(
            versionListSource = runCatching { DownloadSource.valueOf(cfg.versionListSource) }.getOrDefault(DownloadSource.DEFAULT),
            fileDownloadSource = runCatching { DownloadSource.valueOf(cfg.fileDownloadSource) }.getOrDefault(DownloadSource.DEFAULT),
            autoDownloadThreads = cfg.autoDownloadThreads,
            downloadThreads = cfg.downloadThreads
        )
    }.getOrDefault(DownloadSettingsSnapshot(DownloadSource.DEFAULT, DownloadSource.DEFAULT, true, 64))

    fun updateDownloadSettings(
        versionListSource: DownloadSource? = null,
        fileDownloadSource: DownloadSource? = null,
        autoThreads: Boolean? = null,
        threads: Int? = null
    ) {
        runCatching {
            val cfg = ConfigHolder.config()
            versionListSource?.let { cfg.versionListSource = it.name }
            fileDownloadSource?.let { cfg.fileDownloadSource = it.name }
            autoThreads?.let { cfg.autoDownloadThreads = it }
            threads?.let { cfg.downloadThreads = it }
            _downloadSettings.value = readDownloadSettings()
        }
    }

    // ---- Plugins & Java ----
    fun setPluginEnabled(packageName: String, enabled: Boolean) {
        PluginManager.setEnabled(context, packageName, enabled)
        PluginManager.refreshAll(context)
        refreshAll()
    }

    fun refreshPlugins() {
        PluginManager.refreshAll(context)
        refreshAll()
        toast("Đã làm mới danh sách Plugin & Renderer")
    }

    fun removeJava(name: String) {
        if (name == "Auto") return
        JavaManager.remove(name)
        refreshAll()
        toast("Đã xóa Java: $name")
    }

    // ---- Real FCL Game Version Downloader ----
    fun fetchRemoteGameVersions(onResult: (Result<List<RemoteGameVersionItem>>) -> Unit) {
        runCatching {
            val list = currentProfile().getDependency().getVersionList(GameComponentType.GAME)
            list.refreshAsync("").whenComplete(
                Schedulers.androidUIThread(),
                Task.FinalizedCallback { exception ->
                    if (exception != null) {
                        onResult(Result.failure(exception))
                    } else {
                        val items = list.getVersions("").mapNotNull { rv ->
                            val grv = rv as? GameRemoteVersion ?: return@mapNotNull null
                            RemoteGameVersionItem(id = grv.gameVersion, type = grv.versionType, raw = grv)
                        }.sortedWith { a, b -> a.raw.compareTo(b.raw) }
                        onResult(Result.success(items))
                    }
                }
            ).start()
        }.onFailure { err ->
            onResult(Result.failure(err))
        }
    }

    suspend fun fetchComponentVersions(
        gameVersion: String,
        componentType: GameComponentType
    ): Result<List<ComponentRemoteVersion>> = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        runCatching {
            val list = currentProfile().getDependency().getVersionList(componentType)
            val executor = list.loadAsync(gameVersion).whenComplete(
                Schedulers.defaultScheduler(),
                Task.FinalizedCallback { exception ->
                    if (!cont.isActive) return@FinalizedCallback
                    if (exception != null) {
                        cont.resumeWith(Result.success(Result.failure(exception)))
                    } else {
                        val versions = list.getVersions(gameVersion).sorted()
                        cont.resumeWith(Result.success(Result.success(versions)))
                    }
                }
            ).executor()
            cont.invokeOnCancellation { executor.cancel() }
            executor.start()
        }.onFailure { err ->
            if (cont.isActive) cont.resumeWith(Result.success(Result.failure(err)))
        }
    }

    fun installGameVersion(
        activityContext: Context,
        instanceName: String,
        gameVersion: String,
        selectedLoaders: List<ComponentRemoteVersion> = emptyList(),
        onComplete: (Boolean, String?) -> Unit
    ) {
        val cleanName = instanceName.trim().ifEmpty { gameVersion }
        val builder = currentProfile().getDependency().gameBuilder()
            .name(cleanName)
            .gameVersion(gameVersion)
        selectedLoaders.forEach { builder.version(it) }
        val task = builder.buildAsync()
        val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
        val executor = task.executor()
        val loaderSuffix = if (selectedLoaders.isEmpty()) "" else " (${selectedLoaders.joinToString(" + ") { it.componentType.patchId }})"
        dialog.setTitle("Đang cài Minecraft $gameVersion$loaderSuffix")
        dialog.setExecutor(executor, true)
        executor.addTaskListener(object : TaskListener() {
            override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                Schedulers.androidUIThread().execute {
                    if (success) {
                        currentProfile().selectedVersion = cleanName
                        refreshVersionsAsync()
                        refreshAll()
                        toast("Đã cài xong: $cleanName")
                        onComplete(true, null)
                    } else {
                        val err = taskExecutor.exception?.message ?: "Cài đặt thất bại"
                        toast(err)
                        onComplete(false, err)
                    }
                }
            }
        })
        dialog.show()
        executor.start()
    }

    fun getInstalledLoaders(versionId: String): List<InstalledLoaderInfo> {
        val repo = currentProfile().repository
        val baseVersion = runCatching { repo.getVersion(versionId) }.getOrNull() ?: return emptyList()
        val resolved = runCatching { baseVersion.resolvePreservingPatches(repo) }.getOrDefault(baseVersion)
        val gameVer = repo.getGameVersion(resolved).orElse("")
        val analyzer = LibraryAnalyzer.analyze(resolved, gameVer)

        val modFabricApiVer = runCatching {
            val mgr = repo.getModManager(versionId)
            if (mgr.mods.isEmpty()) mgr.refreshMods()
            mgr.mods.firstOrNull {
                it.isActive && (it.id.equals("fabric-api", ignoreCase = true) || it.id.equals("fabric", ignoreCase = true))
            }?.version
        }.getOrNull()

        val supported = listOf(
            GameComponentType.FABRIC to "Fabric" to LibraryAnalyzer.LibraryType.FABRIC,
            GameComponentType.FABRIC_API to "Fabric API" to LibraryAnalyzer.LibraryType.FABRIC_API,
            GameComponentType.FORGE to "Forge" to LibraryAnalyzer.LibraryType.FORGE,
            GameComponentType.NEO_FORGE to "NeoForge" to LibraryAnalyzer.LibraryType.NEO_FORGE,
            GameComponentType.QUILT to "Quilt" to LibraryAnalyzer.LibraryType.QUILT,
            GameComponentType.OPTIFINE to "OptiFine" to LibraryAnalyzer.LibraryType.OPTIFINE,
            GameComponentType.LITELOADER to "LiteLoader" to LibraryAnalyzer.LibraryType.LITELOADER,
            GameComponentType.CLEANROOM to "Cleanroom" to LibraryAnalyzer.LibraryType.CLEANROOM
        )
        return supported.map { (pair, libType) ->
            val (compType, label) = pair
            var ver = analyzer.getVersion(libType).orElse(null)
            if (ver == null && compType == GameComponentType.FABRIC_API) {
                ver = modFabricApiVer
            }
            InstalledLoaderInfo(compType, label, ver)
        }
    }

    fun installOrUpdateLoader(
        activityContext: Context,
        versionId: String,
        remoteVersion: ComponentRemoteVersion,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val profile = currentProfile()
        val repo = profile.repository
        val baseVersion = runCatching { repo.getVersion(versionId) }.getOrNull()
        if (baseVersion == null) {
            toast("Không tìm thấy phiên bản $versionId")
            onComplete(false)
            return
        }
        val task = profile.getDependency()
            .installLibraryAsync(baseVersion, remoteVersion)
            .thenComposeAsync<Version, Exception> { ver -> repo.saveAsync(ver) }
        val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
        val executor = task.executor()
        dialog.setTitle("Cài / Cập nhật ${remoteVersion.componentType.patchId} ${remoteVersion.selfVersion}")
        dialog.setExecutor(executor, true)
        executor.addTaskListener(object : TaskListener() {
            override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                Schedulers.androidUIThread().execute {
                    if (success) {
                        runCatching { repo.reloadVersionFromDisk(versionId) }
                        refreshVersionsAsync()
                        refreshAll()
                        toast("Đã cập nhật ${remoteVersion.componentType.patchId} (${remoteVersion.selfVersion})")
                        onComplete(true)
                    } else {
                        toast(taskExecutor.exception?.message ?: "Cập nhật Mod Loader thất bại")
                        onComplete(false)
                    }
                }
            }
        })
        dialog.show()
        executor.start()
    }

    fun removeLoader(
        activityContext: Context,
        versionId: String,
        componentType: GameComponentType,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val profile = currentProfile()
        val repo = profile.repository
        val baseVersion = runCatching { repo.getVersion(versionId) }.getOrNull()
        if (baseVersion == null) {
            toast("Không tìm thấy phiên bản $versionId")
            onComplete(false)
            return
        }
        val resolved = baseVersion.resolvePreservingPatches(repo)
        val task = profile.getDependency()
            .removeLibraryAsync(resolved, componentType.patchId)
            .thenComposeAsync<Version, Exception> { ver -> repo.saveAsync(ver) }
        val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
        val executor = task.executor()
        dialog.setTitle("Đang gỡ ${componentType.patchId} khỏi $versionId")
        dialog.setExecutor(executor, true)
        executor.addTaskListener(object : TaskListener() {
            override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                Schedulers.androidUIThread().execute {
                    if (success) {
                        runCatching { repo.reloadVersionFromDisk(versionId) }
                        refreshVersionsAsync()
                        refreshAll()
                        toast("Đã gỡ ${componentType.patchId} khỏi $versionId")
                        onComplete(true)
                    } else {
                        toast(taskExecutor.exception?.message ?: "Không thể gỡ ${componentType.patchId}")
                        onComplete(false)
                    }
                }
            }
        })
        dialog.show()
        executor.start()
    }

    // ---- Launch & Native Tools ----
    fun launchSelectedGame(activityContext: Context) {
        val profile = currentProfile()
        val version = profile.selectedVersion
        val account = Accounts.getSelectedAccount()

        if (account == null) {
            toast("Hãy thêm hoặc chọn một tài khoản trước khi chơi!")
            return
        }
        if (version.isNullOrBlank()) {
            toast("Chưa có phiên bản nào được chọn. Hãy vào mục Tải về để cài game.")
            return
        }

        // Launch directly through FCL's untouched LauncherHelper -> JVMActivity pipeline
        // guaranteeing 100% identical in-game FPS and renderer behavior to Fold Craft Launcher.
        LauncherHelper(activityContext, profile, account, version).launch()
    }

    fun openControllerEditor(activityContext: Context, controllerId: String? = null) {
        val targetId = controllerId
            ?: runCatching { currentGlobalSetting().controller }.getOrNull()
            ?: runCatching { Controllers.DEFAULT_CONTROLLER?.id }.getOrNull()
            ?: "00000000"
        val intent = Intent(activityContext, ControllerActivity::class.java).apply {
            putExtras(android.os.Bundle().apply {
                putString("controller", targetId)
            })
        }
        activityContext.startActivity(intent)
    }

    fun openShellActivity(activityContext: Context) {
        activityContext.startActivity(Intent(activityContext, ShellActivity::class.java))
    }

    // ---- Renderer & Plugin Env Config (reuses FCL native RendererEnvDialog / RendererAdvancedDialog) ----
    fun hasRendererConfig(renderer: Renderer): Boolean = runCatching {
        RendererPlugin.hasBuiltinEnvConfig(renderer.id) || RendererPlugin.hasConfigurableEnvs(renderer.id)
    }.getOrDefault(false)

    fun hasPluginConfig(packageName: String): Boolean = runCatching {
        RendererPlugin.hasConfigurableEnvs(packageName)
    }.getOrDefault(false)

    fun openRendererConfigDialog(activityContext: Context, renderer: Renderer) {
        runCatching {
            val isBuiltin = RendererPlugin.hasBuiltinEnvConfig(renderer.id)
            val specs = if (isBuiltin) {
                RendererPlugin.builtinEnvSpecs(activityContext, renderer.id)
            } else {
                RendererPlugin.getConfigurableEnvs(renderer.id)
            }
            if (specs.isEmpty()) {
                toast("Renderer ${renderer.name} không có tùy chọn cài đặt riêng")
                return
            }
            RendererEnvDialog(activityContext, renderer.name, specs) { values ->
                if (isBuiltin) {
                    RendererPlugin.updateBuiltinEnvConfigs(activityContext, renderer.id, values)
                } else {
                    RendererPlugin.updateEnvConfigs(activityContext, renderer.id, values)
                    refreshAll()
                }
                toast("Đã lưu cài đặt ${renderer.name}")
            }.show()
        }.onFailure { err ->
            toast("Không mở được cài đặt renderer: ${err.message}")
        }
    }

    fun openPluginConfigDialog(activityContext: Context, packageName: String, title: String) {
        runCatching {
            val specs = RendererPlugin.getConfigurableEnvs(packageName)
            if (specs.isEmpty()) {
                toast("Plugin này không có tùy chọn cài đặt riêng")
                return
            }
            RendererEnvDialog(activityContext, title, specs) { values ->
                RendererPlugin.updateEnvConfigs(activityContext, packageName, values)
                refreshAll()
                toast("Đã lưu cài đặt $title")
            }.show()
        }.onFailure { err ->
            toast("Không mở được cài đặt plugin: ${err.message}")
        }
    }

    fun openRendererAdvancedDialog(activityContext: Context) {
        runCatching {
            RendererAdvancedDialog(activityContext).show()
        }.onFailure { err ->
            toast("Không mở được cài đặt nâng cao: ${err.message}")
        }
    }

    fun refreshRenderers(activityContext: Context) {
        runCatching {
            RendererManager.refresh(activityContext)
            refreshAll()
            toast("Đã làm mới danh sách Renderer")
        }.onFailure { err ->
            toast("Lỗi làm mới Renderer: ${err.message}")
        }
    }

    fun readLatestLog(): String = runCatching {
        val file = FCLPath.getLatestGameLog()
        if (!file.exists()) "Chưa có file log ($file)"
        else file.readText().takeLast(200_000)
    }.getOrElse { "Lỗi đọc log: ${it.message}" }

    fun clearLatestLog() {
        runCatching {
            val file = FCLPath.getLatestGameLog()
            if (file.exists()) file.writeText("")
            toast("Đã xóa log")
        }
    }

    // ---- Extra FCL Launcher Options ----
    fun hasCustomCursor(): Boolean =
        File(FCLPath.FILES_DIR, "cursor.png").exists() || File(FCLPath.FILES_DIR, "cursor.gif").exists()

    fun pickCustomCursor(activity: FCLActivity, onChanged: () -> Unit) {
        activity.fileLauncher.launchSingleSelection(null, listOf(".png", ".gif"), false) { files ->
            val selected = files?.firstOrNull() ?: return@launchSingleSelection
            runCatching {
                resetCustomCursor(silent = true)
                val ext = if (selected.fileName(activity).endsWith(".gif", ignoreCase = true)) "gif" else "png"
                val dest = File(FCLPath.FILES_DIR, "cursor.$ext")
                selected.copyTo(activity, dest)
                toast("Đã đặt con trỏ tùy chỉnh: cursor.$ext")
                onChanged()
            }.onFailure {
                toast("Lỗi chọn con trỏ: ${it.message}")
            }
        }
    }

    fun resetCustomCursor(silent: Boolean = false) {
        runCatching {
            Files.deleteIfExists(Paths.get(FCLPath.FILES_DIR, "cursor.png"))
            Files.deleteIfExists(Paths.get(FCLPath.FILES_DIR, "cursor.gif"))
            if (!silent) toast("Đã khôi phục con trỏ mặc định")
        }
    }

    fun clearModCache() {
        Task.runAsync { RemoteModCache.clear() }.whenComplete(
            Schedulers.androidUIThread(),
            Task.FinalizedCallback { err ->
                if (err == null) toast("Đã xóa bộ nhớ đệm Mod/Modrinth")
                else toast("Lỗi xóa cache: ${err.message}")
            }
        ).start()
    }

    fun exportLauncherLog() {
        runCatching {
            val logFile = File(FCLPath.LOG_DIR, "launcher_export.log")
            logFile.parentFile?.mkdirs()
            Files.write(logFile.toPath(), Logging.getRawLogs())
            toast("Đã xuất log: ${logFile.absolutePath}")
        }.onFailure {
            toast("Xuất log thất bại: ${it.message}")
        }
    }

    suspend fun checkVulkan(): String = withContext(Dispatchers.IO) {
        runCatching {
            val cur = currentGlobalSetting()
            val useCustom = !cur.isVKDriverSystem
            val driver = if (useCustom) {
                DriverPlugin.driverList.firstOrNull { it.driver == cur.driver } ?: DriverPlugin.driverList.firstOrNull()
            } else null
            val caps = VulkanCheckManager.check(useCustom, driver)
            if (caps != null) {
                "Vulkan ${caps.versionString} • ${caps.extensions.size} extensions • CustomDriver=${caps.usedCustomDriver}"
            } else {
                "Thiết bị/Driver hiện tại không hỗ trợ Vulkan"
            }
        }.getOrElse { "Lỗi kiểm tra Vulkan: ${it.message}" }
    }

    private fun githubApiGet(urlStr: String): String {
        val conn = (java.net.URL(urlStr).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code: ${text.take(120)}")
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun isRemoteTagNewer(remoteTag: String, currentTag: String): Boolean {
        val cleanRemote = remoteTag.trim().lowercase().removePrefix("v")
        val cleanCurrent = currentTag.trim().lowercase().removePrefix("v")
        if (cleanRemote == cleanCurrent) return false
        val rNums = Regex("\\d+").findAll(cleanRemote).mapNotNull { it.value.toIntOrNull() }.toList()
        val cNums = Regex("\\d+").findAll(cleanCurrent).mapNotNull { it.value.toIntOrNull() }.toList()
        if (rNums.isNotEmpty() && cNums.isNotEmpty()) {
            val maxLen = maxOf(rNums.size, cNums.size)
            for (i in 0 until maxLen) {
                val r = rNums.getOrElse(i) { 0 }
                val c = cNums.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            // Same numeric parts: stable > beta/alpha
            val rPre = cleanRemote.contains("alpha") || cleanRemote.contains("beta") || cleanRemote.contains("rc")
            val cPre = cleanCurrent.contains("alpha") || cleanCurrent.contains("beta") || cleanCurrent.contains("rc")
            return !rPre && cPre
        }
        return cleanRemote != cleanCurrent
    }

    suspend fun checkUpdateChannel(
        channel: UpdateChannel,
        respectIgnored: Boolean = true
    ): Result<UpdateCheckResult?> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            when (channel) {
                UpdateChannel.ZALITH2, UpdateChannel.FCL_ORIGINAL -> return@runCatching null

                UpdateChannel.CUSTOM_MOD -> {
                    val res = githubApiGet("https://api.github.com/repos/Hieu1981/FoldCraftLauncherModUibySato/releases?per_page=10")
                    val arr = com.google.gson.JsonParser.parseString(res).asJsonArray
                    if (arr.size() == 0) return@runCatching null
                    val rel = arr
                        .map { it.asJsonObject }
                        .firstOrNull { obj ->
                            val draft = obj.get("draft")?.asBoolean == true
                            val t = obj.get("tag_name")?.asString.orEmpty()
                            !draft && t.isNotBlank() &&
                                !t.startsWith("horizon-engine", ignoreCase = true) &&
                                isRemoteTagNewer(t, com.tungsten.fcl.BuildConfig.VERSION_NAME)
                        } ?: return@runCatching null
                    val tag = rel.get("tag_name")?.asString ?: return@runCatching null
                    if (respectIgnored && prefs.getString("ignore_update_mod", null) == tag) return@runCatching null
                    val prerelease = rel.get("prerelease")?.asBoolean == true
                    val htmlUrl = rel.get("html_url")?.asString
                        ?: "https://github.com/Hieu1981/FoldCraftLauncherModUibySato/releases"
                    val assets = rel.getAsJsonArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (el in assets) {
                            val obj = el.asJsonObject
                            val name = obj.get("name")?.asString.orEmpty()
                            val dl = obj.get("browser_download_url")?.asString.orEmpty()
                            if (name.endsWith(".apk", true) && !name.startsWith("horizon-engine", true)) {
                                if (name.contains("arm64", true) || apkUrl == null) apkUrl = dl
                            }
                        }
                    }
                    UpdateCheckResult(
                        channel = channel,
                        title = rel.get("name")?.asString?.takeIf { it.isNotBlank() } ?: "Fold Craft Launcher Mod ($tag)",
                        versionTag = tag,
                        isPrerelease = prerelease,
                        notes = rel.get("body")?.asString?.take(1200) ?: "Có bản cập nhật mới do Ikawa_Sato phát hành.",
                        pageUrl = htmlUrl,
                        apkDownloadUrl = apkUrl
                    )
                }
            }
        }
    }

    fun ignoreUpdateTag(channel: UpdateChannel, tag: String) {
        val key = when (channel) {
            UpdateChannel.ZALITH2 -> "ignore_update_zl2"
            UpdateChannel.FCL_ORIGINAL -> "ignore_update_fcl"
            UpdateChannel.CUSTOM_MOD -> "ignore_update_mod"
        }
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString(key, tag)
            .apply()
        toast("Đã bỏ qua phiên bản $tag")
    }

    fun downloadAndInstallApk(activityContext: Context, apkUrl: String, title: String) {
        val destFile = File(FCLPath.CACHE_DIR, "FoldCraftLauncher-update.apk")
        val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
        dialog.setTitle("Đang tải $title")
        val task = FileDownloadTask(NetworkUtils.toURL(apkUrl), destFile)
        task.name = title
        val executor = task.executor()
        dialog.setExecutor(executor, true)
        executor.addTaskListener(object : TaskListener() {
            override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                Schedulers.androidUIThread().execute {
                    if (success && destFile.exists()) {
                        runCatching {
                            val apkUri = androidx.core.content.FileProvider.getUriForFile(
                                activityContext,
                                activityContext.getString(com.tungsten.fcl.R.string.file_browser_provider),
                                destFile
                            )
                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                setDataAndType(apkUri, "application/vnd.android.package-archive")
                            }
                            activityContext.startActivity(installIntent)
                        }.onFailure { err ->
                            toast("Lỗi mở trình cài đặt APK: ${err.message}")
                        }
                    } else if (!success) {
                        toast("Tải APK thất bại: ${taskExecutor.exception?.message ?: "Lỗi mạng"}")
                    }
                }
            }
        })
        dialog.show()
        executor.start()
    }

    fun installModpackFromUrl(
        activityContext: Context,
        instanceName: String,
        downloadUrl: String,
        fileName: String
    ) {
        val cleanName = instanceName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifEmpty { "Modpack" }
        val profile = currentProfile()
        val cacheDir = File(FCLPath.CACHE_DIR, "modpacks").apply { mkdirs() }
        val cacheFile = File(cacheDir, fileName.ifBlank { "$cleanName.mrpack" })

        val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
        dialog.setTitle("Đang cài Modpack: $cleanName")

        val downloadTask = FileDownloadTask(NetworkUtils.toURL(downloadUrl), cacheFile).apply {
            name = cleanName
        }
        @Suppress("UNCHECKED_CAST")
        val fullTask = downloadTask.thenComposeAsync(
            com.tungsten.fclcore.util.function.ExceptionalFunction<Void?, Task<Any?>, Exception> {
                val modpack = ModpackHelper.readModpackManifest(cacheFile.toPath(), StandardCharsets.UTF_8)
                ModpackHelper.getInstallTask(profile, cacheFile, cleanName, modpack) as Task<Any?>
            }
        )

        val executor = fullTask.executor()
        dialog.setExecutor(executor, true)
        executor.addTaskListener(object : TaskListener() {
            override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                runCatching { if (cacheFile.exists()) cacheFile.delete() }
                Schedulers.androidUIThread().execute {
                    if (success) {
                        profile.selectedVersion = cleanName
                        refreshVersionsAsync()
                        refreshAll()
                        toast("Đã cài xong Modpack: $cleanName")
                    } else {
                        val err = taskExecutor.exception?.message ?: "Cài Modpack thất bại"
                        toast(err)
                    }
                }
            }
        })
        dialog.show()
        executor.start()
    }

    fun pickAndInstallLocalModpack(activity: FCLActivity, onNeedName: (File, String) -> Unit) {
        activity.fileLauncher.launchSingleSelection(null, listOf(".mrpack", ".zip"), false) { files ->
            val selected = files?.firstOrNull() ?: return@launchSingleSelection
            runCatching {
                val rawName = selected.fileName(activity).substringBeforeLast('.')
                    .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    .ifBlank { "Modpack" }
                val cacheDir = File(FCLPath.CACHE_DIR, "modpacks").apply { mkdirs() }
                val cacheFile = File(cacheDir, selected.fileName(activity))
                selected.copyTo(activity, cacheFile)
                onNeedName(cacheFile, rawName)
            }.onFailure { err ->
                toast("Lỗi đọc tệp Modpack: ${err.message}")
            }
        }
    }

    fun installModpackFromLocalFile(activityContext: Context, modpackFile: File, instanceName: String) {
        val cleanName = instanceName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifEmpty { "Modpack" }
        val profile = currentProfile()
        runCatching {
            val task: Task<*> = try {
                val modpack = ModpackHelper.readModpackManifest(modpackFile.toPath(), StandardCharsets.UTF_8)
                ModpackHelper.getInstallTask(profile, modpackFile, cleanName, modpack)
            } catch (_: com.tungsten.fcl.game.ManuallyCreatedModpackException) {
                ModpackHelper.getInstallManuallyCreatedModpackTask(profile, modpackFile, cleanName, StandardCharsets.UTF_8)
            }
            val dialog = TaskDialog(activityContext, TaskCancellationAction.NORMAL)
            dialog.setTitle("Đang cài Modpack: $cleanName")
            val executor = task.executor()
            dialog.setExecutor(executor, true)
            executor.addTaskListener(object : TaskListener() {
                override fun onStop(success: Boolean, taskExecutor: TaskExecutor) {
                    runCatching { if (modpackFile.exists()) modpackFile.delete() }
                    Schedulers.androidUIThread().execute {
                        if (success) {
                            profile.selectedVersion = cleanName
                            refreshVersionsAsync()
                            refreshAll()
                            toast("Đã cài xong Modpack: $cleanName")
                        } else {
                            toast(taskExecutor.exception?.message ?: "Cài Modpack thất bại")
                        }
                    }
                }
            })
            dialog.show()
            executor.start()
        }.onFailure { err ->
            runCatching { if (modpackFile.exists()) modpackFile.delete() }
            toast("Không hỗ trợ định dạng Modpack này: ${err.message}")
        }
    }

    // ---- Search & Download Source Preferences ----
    fun getModrinthApiBaseUrl(): String {
        val saved = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .getString("custom_modrinth_api_url", "")?.trim().orEmpty()
        return saved.ifBlank { "https://api.modrinth.com/v2" }.trimEnd('/')
    }

    fun saveModrinthApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString("custom_modrinth_api_url", clean)
            .apply()
        toast(if (clean.isBlank()) "Đã khôi phục nguồn Modrinth mặc định" else "Đã lưu nguồn Modrinth: $clean")
    }

    fun getEffectiveCurseApiKey(): String {
        val saved = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .getString("custom_curse_api_key", "")?.trim().orEmpty()
        if (saved.isNotBlank()) return saved
        val builtIn = runCatching { context.getString(com.tungsten.fcl.R.string.curse_api_key) }.getOrDefault("")
        if (builtIn.isNotBlank() && !builtIn.equals("null", ignoreCase = true)) {
            return builtIn.trim()
        }
        return "\$2a\$10\$bL4bIL5pUWqfcO7KQtnMReakwtfHbNKh6v1uTpKlzhwoueEJQnPnm"
    }

    fun saveCustomCurseApiKey(key: String) {
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString("custom_curse_api_key", key.trim())
            .apply()
        toast("Đã lưu CurseForge API Key")
    }

    fun getDefaultSearchPlatform(): String =
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .getString("default_search_platform", "all") ?: "all"

    fun saveDefaultSearchPlatform(platform: String) {
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString("default_search_platform", platform)
            .apply()
    }

    fun showChangelog() {
        UpdateChecker.getInstance().showCurrentChangelog(context).whenComplete(
            Schedulers.androidUIThread(),
            Task.FinalizedCallback { err ->
                if (err != null) toast("Không tải được changelog: ${err.message}")
            }
        ).start()
    }

    // ---- Custom Background Image & Video (Live Background) ----
    fun hasLightBackground(): Boolean = File(FCLPath.LT_BACKGROUND_PATH).exists()
    fun hasDarkBackground(): Boolean = File(FCLPath.DK_BACKGROUND_PATH).exists()
    fun hasVideoBackground(): Boolean = File(FCLPath.LIVE_BACKGROUND_PATH).exists()
    fun hasAnyBackground(darkTheme: Boolean): Boolean =
        hasVideoBackground() || (if (darkTheme) hasDarkBackground() else hasLightBackground())

    fun pickBackgroundImage(activity: FCLActivity, isDark: Boolean) {
        activity.fileLauncher.launchSingleSelection(null, listOf(".png", ".jpg", ".jpeg", ".webp"), false) { files ->
            val selected = files?.firstOrNull() ?: return@launchSingleSelection
            runCatching {
                val dest = File(if (isDark) FCLPath.DK_BACKGROUND_PATH else FCLPath.LT_BACKGROUND_PATH)
                dest.parentFile?.mkdirs()
                selected.copyTo(activity, dest)
                updateUiPrefs { it.copy(bgVersion = it.bgVersion + 1) }
                toast(if (isDark) "Đã đổi ảnh nền tối" else "Đã đổi ảnh nền sáng")
            }.onFailure {
                toast("Lỗi chọn ảnh nền: ${it.message}")
            }
        }
    }

    fun clearBackgroundImage(isDark: Boolean) {
        runCatching {
            val dest = File(if (isDark) FCLPath.DK_BACKGROUND_PATH else FCLPath.LT_BACKGROUND_PATH)
            if (dest.exists()) dest.delete()
            updateUiPrefs { it.copy(bgVersion = it.bgVersion + 1) }
            toast(if (isDark) "Đã xóa ảnh nền tối" else "Đã xóa ảnh nền sáng")
        }
    }

    fun pickBackgroundVideo(activity: FCLActivity) {
        activity.fileLauncher.launchSingleSelection(null, listOf(".mp4", ".mkv", ".webm"), false) { files ->
            val selected = files?.firstOrNull() ?: return@launchSingleSelection
            runCatching {
                val dest = File(FCLPath.LIVE_BACKGROUND_PATH)
                dest.parentFile?.mkdirs()
                selected.copyTo(activity, dest)
                updateUiPrefs { it.copy(bgVersion = it.bgVersion + 1) }
                toast("Đã đặt video nền launcher!")
            }.onFailure {
                toast("Lỗi chọn video nền: ${it.message}")
            }
        }
    }

    fun clearBackgroundVideo() {
        runCatching {
            val dest = File(FCLPath.LIVE_BACKGROUND_PATH)
            if (dest.exists()) dest.delete()
            updateUiPrefs { it.copy(bgVersion = it.bgVersion + 1) }
            toast("Đã xóa video nền launcher")
        }
    }

    fun updateProfile(profile: Profile, newName: String, newDirPath: String): Boolean {
        val cleanName = newName.trim()
        val cleanPath = newDirPath.trim()
        if (cleanName.isEmpty() || cleanPath.isEmpty()) {
            toast("Vui lòng nhập đủ tên và đường dẫn thư mục game")
            return false
        }
        val dir = File(cleanPath)
        if (!dir.exists() && !dir.mkdirs()) {
            toast("Không thể tạo thư mục: $cleanPath")
            return false
        }
        return runCatching {
            profile.name = cleanName
            profile.gameDir = dir
            refreshAll()
            toast("Đã cập nhật Profile: $cleanName")
            true
        }.getOrElse {
            toast("Lỗi cập nhật Profile: ${it.message}")
            false
        }
    }

    // ---- Remote Broadcast Announcements (GitHub announcement.json) ----
    fun checkRemoteAnnouncement() {
        Schedulers.io().execute {
            runCatching {
                val url = "https://raw.githubusercontent.com/Hieu1981/FoldCraftLauncherModUibySato/zalith2-ui/announcement.json?t=${System.currentTimeMillis() / 60000}"
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "FoldCraftLauncher-ModUI/1.0")
                }
                val body = try {
                    if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                } finally {
                    conn.disconnect()
                }
                if (body.isBlank()) return@runCatching
                val obj = org.json.JSONObject(body)
                val enabled = obj.optBoolean("enabled", false)
                val id = obj.optInt("id", 0)
                val title = obj.optString("title").trim()
                val message = obj.optString("message").trim()
                if (!enabled || id <= 0 || message.isEmpty()) return@runCatching
                val dismissedId = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
                    .getInt("dismissed_announcement_id", 0)
                if (id <= dismissedId) return@runCatching
                _announcement.value = RemoteAnnouncement(
                    id = id,
                    title = title.ifBlank { "Thông báo" },
                    message = message,
                    actionText = obj.optString("actionText").trim().takeIf { it.isNotEmpty() },
                    actionUrl = obj.optString("actionUrl").trim().takeIf { it.isNotEmpty() }
                )
            }
        }
    }

    fun dismissAnnouncement(id: Int, doNotShowAgain: Boolean) {
        if (doNotShowAgain) {
            context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
                .edit()
                .putInt("dismissed_announcement_id", id)
                .apply()
        }
        _announcement.value = null
    }

    fun dumpAndReadHorizonCrashLog(): String? {
        val sb = StringBuilder()
        val lastCrash = File(context.filesDir, "launcher/last-crash.txt")
        val latestLog = File(context.filesDir, "game/logs/latest.log")
        val crashDir = File(context.filesDir, "game/crash-reports")
        var hasNewCrash = false
        if (lastCrash.exists()) {
            hasNewCrash = true
            sb.appendLine("=== last-crash.txt ===")
            sb.appendLine(runCatching { lastCrash.readText() }.getOrDefault(""))
            runCatching { lastCrash.delete() }
        }
        val newestCrash = crashDir.listFiles()?.maxByOrNull { it.lastModified() }
        if (newestCrash != null && newestCrash.isFile) {
            hasNewCrash = true
            sb.appendLine("=== ${newestCrash.name} ===")
            sb.appendLine(runCatching { newestCrash.readText().take(4000) }.getOrDefault(""))
            runCatching { crashDir.listFiles()?.forEach { it.delete() } }
        }
        if (latestLog.exists()) {
            val lines = runCatching { latestLog.readLines() }.getOrDefault(emptyList())
            val wasmLines = lines.filter {
                it.contains("wasm", ignoreCase = true) ||
                    it.contains("refused", ignoreCase = true) ||
                    it.contains("pulley", ignoreCase = true) ||
                    it.contains("horizon-mods", ignoreCase = true) ||
                    it.contains("loaded mod", ignoreCase = true)
            }
            if (wasmLines.isNotEmpty()) {
                sb.appendLine("=== game/logs/latest.log (wasm/mod) ===")
                sb.appendLine(wasmLines.take(80).joinToString("\n"))
            }
            sb.appendLine("=== game/logs/latest.log (head) ===")
            sb.appendLine(lines.take(30).joinToString("\n"))
            sb.appendLine("=== game/logs/latest.log (tail) ===")
            sb.appendLine(lines.takeLast(80).joinToString("\n"))
        }
        val logcatText = runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "300"))
            val all = proc.inputStream.bufferedReader().readLines()
            all.filter {
                it.contains("Horizon", ignoreCase = true) ||
                    it.contains("libc", ignoreCase = true) ||
                    it.contains("FATAL", ignoreCase = true) ||
                    it.contains("DEBUG", ignoreCase = true) ||
                    it.contains("panic", ignoreCase = true) ||
                    it.contains("oboe", ignoreCase = true) ||
                    it.contains("wgpu", ignoreCase = true)
            }.takeLast(80).joinToString("\n")
        }.getOrDefault("")
        if (logcatText.isNotBlank()) {
            sb.appendLine("=== logcat ===")
            sb.appendLine(logcatText)
        }
        val text = sb.toString().trim()
        if (text.isNotEmpty()) {
            runCatching {
                val outDir = getHorizonLogDir()
                outDir.mkdirs()
                File(outDir, "horizon-latest.log").writeText(text)
            }
        }
        return text.takeIf { hasNewCrash }
    }

    private fun getHorizonLogDir(): File {
        val baseDir = runCatching { currentProfile().repository.baseDirectory }.getOrNull()
        if (baseDir != null) return File(baseDir, "logs")
        val fallback = FCLPath.LOG_DIR?.takeIf { it.isNotBlank() } ?: "/storage/emulated/0/FCL/log"
        return File(fallback)
    }

    fun getHorizonGameVersion(versionId: String?): String {
        if (versionId.isNullOrBlank()) return "26.3"
        return runCatching {
            val repo = currentProfile().repository
            val v = repo.getVersion(versionId)
            val gameVer = if (v != null) repo.getGameVersion(v).orElse("") else ""
            if (gameVer.isNotBlank()) gameVer else versionId
        }.getOrDefault(versionId)
    }

    fun isHorizonSupportedVersion(versionId: String?): Boolean {
        if (versionId.isNullOrBlank()) return false
        val gameVer = getHorizonGameVersion(versionId)
        return com.zalithfcl.horizon.HorizonEngineManager.isSupported(context, gameVer) ||
            com.zalithfcl.horizon.HorizonEngineManager.isSupported(context, versionId)
    }

    fun getMissingHorizonPlugin(versionId: String?): com.zalithfcl.horizon.HorizonEngineEntry? {
        if (versionId.isNullOrBlank()) return null
        val gameVer = getHorizonGameVersion(versionId)
        val entry = com.zalithfcl.horizon.HorizonEngineManager.findEntryForVersion(context, gameVer)
            ?: com.zalithfcl.horizon.HorizonEngineManager.findEntryForVersion(context, versionId)
            ?: return null
        return if (com.zalithfcl.horizon.HorizonEngineManager.isPluginInstalled(context, entry)) null else entry
    }

    fun getHorizonGraphicsBackend(): String {
        return context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .getString("horizon_graphics_backend", "vulkan") ?: "vulkan"
    }

    fun setHorizonGraphicsBackend(backend: String) {
        val normalized = if (backend.lowercase() == "gl" || backend.lowercase() == "opengl") "gl" else "vulkan"
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putString("horizon_graphics_backend", normalized)
            .apply()
    }

    fun getHorizonSafeVulkan(): Boolean {
        return context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .getBoolean("horizon_safe_vulkan", true)
    }

    fun setHorizonSafeVulkan(enabled: Boolean) {
        context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("horizon_safe_vulkan", enabled)
            .apply()
    }

    data class HorizonRegistryItem(
        val id: String,
        val kind: String,
        val name: String,
        val summary: String,
        val version: String,
        val fileName: String,
        val url: String,
        val sizeBytes: Long,
        val sha256: String,
        val downloads: Long,
        val authors: String,
        val gameVersion: String = ""
    )

    @Volatile
    private var cachedHorizonRegistry: List<HorizonRegistryItem>? = null

    suspend fun fetchHorizonRegistry(forceRefresh: Boolean = false): Result<List<HorizonRegistryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!forceRefresh) {
                    cachedHorizonRegistry?.let { return@runCatching it }
                }
                val conn = java.net.URL("https://horizon-rust.github.io/horizon-mods/index.json").openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                conn.setRequestProperty("User-Agent", "FoldCraftLauncher/Horizon")
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val root = org.json.JSONObject(body)
                val projects = root.optJSONArray("projects") ?: org.json.JSONArray()
                val out = ArrayList<HorizonRegistryItem>(projects.length())
                for (i in 0 until projects.length()) {
                    val p = projects.optJSONObject(i) ?: continue
                    val kind = p.optString("kind")
                    if (kind !in setOf("shader", "shaderpack", "resourcepack", "mod", "modpack")) continue
                    val versions = p.optJSONArray("versions") ?: continue
                    if (versions.length() == 0) continue
                    val authorsArr = p.optJSONArray("authors")
                    val authors = buildString {
                        if (authorsArr != null) {
                            for (a in 0 until authorsArr.length()) {
                                if (a > 0) append(", ")
                                append(authorsArr.optString(a))
                            }
                        }
                    }
                    val perGame = kind == "mod" || kind == "modpack"
                    val seenGames = if (perGame) HashSet<String>() else null
                    for (vi in 0 until versions.length()) {
                        val v = versions.optJSONObject(vi) ?: continue
                        val fileObj = v.optJSONObject("file") ?: continue
                        val url = fileObj.optString("url")
                        val fileName = fileObj.optString("name")
                        if (url.isBlank() || fileName.isBlank()) continue
                        val gameVer = v.optString("game")
                        if (seenGames != null) {
                            if (!seenGames.add(gameVer)) continue
                        }
                        out.add(
                            HorizonRegistryItem(
                                id = p.optString("id"),
                                kind = kind,
                                name = p.optString("name").ifBlank { p.optString("id") },
                                summary = p.optString("summary"),
                                version = v.optString("version"),
                                fileName = fileName,
                                url = url,
                                sizeBytes = fileObj.optLong("size", 0L),
                                sha256 = fileObj.optString("sha256").lowercase(),
                                downloads = p.optLong("downloads", 0L),
                                authors = authors,
                                gameVersion = gameVer
                            )
                        )
                        if (!perGame) break
                    }
                }
                out.sortByDescending { it.downloads }
                cachedHorizonRegistry = out
                out
            }
        }

    private fun horizonVersionKey(versionId: String): String =
        versionId.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun horizonPerVersionDir(gameDir: File, baseName: String, versionId: String): File {
        val perVerDir = File(gameDir, "$baseName-${horizonVersionKey(versionId)}")
        if (!perVerDir.exists()) {
            perVerDir.mkdirs()
            val legacy = File(gameDir, baseName)
            if (legacy.isDirectory) {
                runCatching {
                    legacy.listFiles()?.forEach { src ->
                        val dst = File(perVerDir, src.name)
                        if (src.isDirectory) src.copyRecursively(dst, overwrite = true)
                        else src.copyTo(dst, overwrite = true)
                    }
                }
            }
        }
        return perVerDir
    }

    private fun syncDirContents(srcDir: File, dstDir: File) {
        dstDir.mkdirs()
        val srcFiles = srcDir.listFiles().orEmpty()
        val keepNames = srcFiles.map { it.name }.toSet()
        dstDir.listFiles()?.forEach { existing ->
            if (existing.name !in keepNames) {
                existing.deleteRecursively()
            }
        }
        for (src in srcFiles) {
            val dst = File(dstDir, src.name)
            if (src.isDirectory) {
                syncDirContents(src, dst)
            } else if (!dst.isFile || dst.length() != src.length() || dst.lastModified() < src.lastModified()) {
                src.copyTo(dst, overwrite = true)
                dst.setLastModified(src.lastModified())
            }
        }
    }

    fun horizonItemTargetDir(versionId: String, kind: String): File {
        val runDir = runCatching { getRunDirForVersion(versionId) }.getOrElse { File(context.filesDir, "game") }
        val gameDir = File(context.filesDir, "game")
        return when (kind) {
            "shader", "shaderpack" -> File(runDir, "shaderpacks")
            "resourcepack" -> File(runDir, "resourcepacks")
            "modpack" -> if (versionId.isNotBlank()) horizonPerVersionDir(gameDir, "horizon-modpacks", versionId) else File(gameDir, "horizon-modpacks")
            else -> if (versionId.isNotBlank()) horizonPerVersionDir(gameDir, "horizon-mods", versionId) else File(gameDir, "horizon-mods")
        }
    }

    suspend fun downloadHorizonItem(versionId: String, item: HorizonRegistryItem): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = horizonItemTargetDir(versionId, item.kind).apply { mkdirs() }
                val dest = File(dir, item.fileName)
                val tmp = File(dir, "${item.fileName}.part")
                val conn = java.net.URL(item.url).openConnection() as java.net.HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "FoldCraftLauncher/Horizon")
                val md = java.security.MessageDigest.getInstance("SHA-256")
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            md.update(buf, 0, n)
                            output.write(buf, 0, n)
                        }
                    }
                }
                conn.disconnect()
                val actual = md.digest().joinToString("") { "%02x".format(it) }
                if (item.sha256.isNotBlank() && actual != item.sha256) {
                    tmp.delete()
                    error("SHA-256 không khớp ($actual != ${item.sha256})")
                }
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                if (item.kind == "mod") {
                    val modId = readHorizonModId(dest) ?: item.id
                    setHorizonModEnabled(modId, true, versionId)
                }
                dest
            }
        }

    fun readHorizonModId(hmodFile: File): String? {
        runCatching {
            if (hmodFile.isFile) {
                java.util.zip.ZipFile(hmodFile).use { zip ->
                    val entry = zip.getEntry("horizon-mod.toml") ?: return@runCatching
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    val match = Regex("""^\s*id\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE).find(text)
                    if (match != null) return match.groupValues[1].trim()
                }
            } else if (hmodFile.isDirectory) {
                val toml = File(hmodFile, "horizon-mod.toml")
                if (toml.isFile) {
                    val text = toml.readText()
                    val match = Regex("""^\s*id\s*=\s*["']([^"']+)["']""", RegexOption.MULTILINE).find(text)
                    if (match != null) return match.groupValues[1].trim()
                }
            }
        }
        return hmodFile.nameWithoutExtension.substringBeforeLast("-").takeIf { it.isNotBlank() }
    }

    private fun horizonModsConfigFile(gameDir: File, versionId: String?): File {
        if (versionId.isNullOrBlank()) return File(gameDir, "horizon-mods.txt")
        val safe = versionId.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val perVer = File(gameDir, "horizon-mods-$safe.txt")
        if (!perVer.isFile) {
            val shared = File(gameDir, "horizon-mods.txt")
            if (shared.isFile) {
                runCatching { shared.copyTo(perVer, overwrite = false) }
            }
        }
        return perVer
    }

    fun readHorizonModStates(versionId: String? = null): Map<String, Boolean> {
        val gameDir = File(context.filesDir, "game")
        val cfg = horizonModsConfigFile(gameDir, versionId)
        if (!cfg.isFile) return emptyMap()
        val map = linkedMapOf<String, Boolean>()
        runCatching {
            cfg.readLines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("mod.") && trimmed.contains(':')) {
                    val key = trimmed.substringAfter("mod.").substringBefore(':').trim()
                    val value = trimmed.substringAfter(':').trim().equals("true", ignoreCase = true)
                    if (key.isNotEmpty()) map[key] = value
                }
            }
        }
        return map
    }

    fun setHorizonModEnabled(modId: String, enabled: Boolean, versionId: String? = null) {
        val id = modId.trim()
        if (id.isEmpty()) return
        runCatching {
            val gameDir = File(context.filesDir, "game").apply { mkdirs() }
            val cfg = horizonModsConfigFile(gameDir, versionId)
            val lines = if (cfg.isFile) cfg.readLines().toMutableList() else mutableListOf()
            val prefix = "mod.$id:"
            val idx = lines.indexOfFirst { it.trim().startsWith(prefix) }
            val entry = "$prefix$enabled"
            if (idx >= 0) lines[idx] = entry else lines.add(entry)
            cfg.writeText(lines.joinToString("\n") + "\n")
        }
    }

    private fun syncHorizonModsTxt(gameDir: File, versionId: String? = null) {
        runCatching {
            val activeModsDir = File(gameDir, "horizon-mods")
            val modsDir = if (!versionId.isNullOrBlank()) {
                val perVerMods = horizonPerVersionDir(gameDir, "horizon-mods", versionId)
                val perVerPacks = horizonPerVersionDir(gameDir, "horizon-modpacks", versionId)
                syncDirContents(perVerMods, activeModsDir)
                syncDirContents(perVerPacks, File(gameDir, "horizon-modpacks"))
                perVerMods
            } else {
                activeModsDir
            }
            if (!modsDir.isDirectory) return
            val states = readHorizonModStates(versionId).toMutableMap()
            var changed = false
            modsDir.listFiles()
                ?.filter { (it.isFile && it.name.endsWith(".hmod", ignoreCase = true)) || it.isDirectory }
                ?.forEach { file ->
                    val id = readHorizonModId(file) ?: return@forEach
                    if (!states.containsKey(id)) {
                        states[id] = true
                        changed = true
                    }
                }
            val perVerCfg = horizonModsConfigFile(gameDir, versionId)
            val activeCfg = File(gameDir, "horizon-mods.txt")
            if (changed || !perVerCfg.isFile) {
                val perVerLines = if (perVerCfg.isFile) perVerCfg.readLines().toMutableList() else mutableListOf()
                for ((id, en) in states) {
                    val prefix = "mod.$id:"
                    val idx = perVerLines.indexOfFirst { it.trim().startsWith(prefix) }
                    val line = "$prefix$en"
                    if (idx >= 0) perVerLines[idx] = line else perVerLines.add(line)
                }
                perVerCfg.writeText(perVerLines.joinToString("\n") + "\n")
            }
            // Write the active selected version's mod states into the file Horizon Rust reads at startup
            val activeLines = if (perVerCfg.isFile) perVerCfg.readLines().toMutableList() else mutableListOf()
            for ((id, en) in states) {
                val prefix = "mod.$id:"
                val idx = activeLines.indexOfFirst { it.trim().startsWith(prefix) }
                val line = "$prefix$en"
                if (idx >= 0) activeLines[idx] = line else activeLines.add(line)
            }
            activeCfg.writeText(activeLines.joinToString("\n") + "\n")
        }
    }

    private fun linkSharedSubdir(horizonGameDir: File, sharedGameDir: File, subName: String) {
        val target = File(sharedGameDir, subName).apply { mkdirs() }
        val link = File(horizonGameDir, subName)
        runCatching {
            val st = try { android.system.Os.lstat(link.absolutePath) } catch (_: Throwable) { null }
            if (st != null && android.system.OsConstants.S_ISLNK(st.st_mode)) {
                val curTarget = android.system.Os.readlink(link.absolutePath)
                if (curTarget == target.absolutePath) return
                link.delete()
            } else if (link.exists() && link.isDirectory) {
                link.listFiles()?.forEach { child ->
                    val dst = File(target, child.name)
                    if (!dst.exists()) {
                        runCatching { child.copyRecursively(dst, overwrite = false) }
                    }
                }
                link.deleteRecursively()
            } else if (link.exists()) {
                link.delete()
            }
            horizonGameDir.mkdirs()
            android.system.Os.symlink(target.absolutePath, link.absolutePath)
        }
    }

    fun clearHorizonPreparedResources(versionId: String) {
        val mcVer = getHorizonGameVersion(versionId)
        val filesDir = context.filesDir
        runCatching { File(filesDir, "horizon-$mcVer/.local/horizon-client/$mcVer").deleteRecursively() }
        runCatching { File(filesDir, "horizon/.local/horizon-client/$mcVer").deleteRecursively() }
        runCatching { File(filesDir, "horizon-$mcVer/.local/prepared-$mcVer").delete() }
        if (mcVer == "26.3") {
            runCatching { File(filesDir, "horizon/.local/prepared-by-app").delete() }
        }
    }

    private fun ensureHorizonJre25(ctx: Context) {
        val jreDir = File(ctx.filesDir, "runtimes/jre-25")
        val libJli = File(jreDir, "lib/libjli.so")
        if (libJli.isFile) return
        runCatching {
            val tmpDir = File(ctx.filesDir, "runtimes/.jre-25-tmp")
            if (tmpDir.exists()) tmpDir.deleteRecursively()
            tmpDir.mkdirs()
            val tmpCanon = tmpDir.canonicalPath + File.separator
            ctx.assets.open("jre-25.zip").use { raw ->
                java.util.zip.ZipInputStream(java.io.BufferedInputStream(raw)).use { zis ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        var name = entry.name.replace('\\', '/').trimStart('/')
                        if (name.startsWith("jre-25/")) name = name.removePrefix("jre-25/")
                        if (name.isEmpty()) {
                            zis.closeEntry()
                            continue
                        }
                        val outFile = File(tmpDir, name)
                        if (!outFile.canonicalPath.startsWith(tmpCanon)) {
                            zis.closeEntry()
                            continue
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().use { fos ->
                                while (true) {
                                    val n = zis.read(buf)
                                    if (n <= 0) break
                                    fos.write(buf, 0, n)
                                }
                            }
                            if (name.startsWith("bin/") || name.endsWith(".so")) {
                                outFile.setExecutable(true, false)
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }
            // Handle archives with a single unknown top-level wrapper folder
            val extractRoot = if (File(tmpDir, "lib/libjli.so").isFile) {
                tmpDir
            } else {
                tmpDir.listFiles()?.firstOrNull { it.isDirectory && File(it, "lib/libjli.so").isFile } ?: tmpDir
            }
            if (File(extractRoot, "lib/libjli.so").isFile) {
                if (jreDir.exists()) jreDir.deleteRecursively()
                jreDir.parentFile?.mkdirs()
                if (!extractRoot.renameTo(jreDir)) {
                    extractRoot.copyRecursively(jreDir, overwrite = true)
                }
            }
            if (tmpDir.exists()) tmpDir.deleteRecursively()
        }.onFailure { err ->
            android.util.Log.e("HorizonJre25", "Failed to extract jre-25.zip", err)
        }
    }

    fun launchHorizon(activityContext: Context, backendOverride: String? = null, versionIdOverride: String? = null) {
        dumpAndReadHorizonCrashLog()
        if (android.os.Build.VERSION.SDK_INT < 29) {
            toast("Horizon (Rust) yêu cầu Android 10 trở lên.")
            return
        }
        val backend = (backendOverride ?: getHorizonGraphicsBackend()).lowercase()
        if (backend == "vulkan") {
            val hasVulkan = activityContext.packageManager.hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
            )
            if (!hasVulkan) {
                toast("Thiết bị không hỗ trợ Vulkan. Hãy chuyển sang OpenGL trong tùy chọn.")
                return
            }
        }
        val activeMcVer = getHorizonGameVersion(versionIdOverride ?: _selectedVersionName.value)
        val pluginSoFile = com.zalithfcl.horizon.HorizonEngineManager.getInstalledPluginSoFile(activityContext, activeMcVer)
        val nativeDir = activityContext.applicationInfo.nativeLibraryDir
        val horizonLib = File(nativeDir, "libhorizon.so")
        if (pluginSoFile == null && !horizonLib.exists()) {
            toast("Chưa cài plugin Horizon Engine cho MC $activeMcVer.")
            return
        }
        runCatching {
            val launcherDir = File(activityContext.filesDir, "launcher")
            launcherDir.mkdirs()
            File(launcherDir, "fcl_horizon_backend.txt").writeText(if (backend == "gl") "gl" else "vulkan")
            val logDirPath = getHorizonLogDir().apply { mkdirs() }.absolutePath
            File(launcherDir, "fcl_log_dir.txt").writeText(logDirPath)
        }
        // Apply HDR10 & hardware ray queries preference to horizon-graphics.txt.
        val safeVulkan = getHorizonSafeVulkan()
        runCatching {
            val horizonHome = File(activityContext.filesDir, "horizon")
            horizonHome.mkdirs()
            val gfxFile = File(horizonHome, "horizon-graphics.txt")
            val lines = if (gfxFile.isFile) {
                gfxFile.readLines().toMutableList()
            } else {
                mutableListOf()
            }
            fun setGfxOption(key: String, value: String) {
                val prefix = "$key:"
                val idx = lines.indexOfFirst { it.startsWith(prefix) }
                if (idx >= 0) lines[idx] = "$prefix$value" else lines.add("$prefix$value")
            }
            setGfxOption("hdr", if (safeVulkan) "false" else "auto")
            setGfxOption("rayTracing", if (safeVulkan) "off" else "auto")
            gfxFile.writeText(lines.joinToString("\n") + "\n")
        }

        // Sync FCL's account & 26.3 installation into Horizon before launching
        val extDir = activityContext.getExternalFilesDir(null)
        val horizonMcDir = extDir?.let { File(it, "minecraft") }
        val preparedMarker = File(activityContext.filesDir, "horizon/.local/prepared-by-app")
        val repo = currentProfile().repository
        val fcl263 = (versionIdOverride?.let { runCatching { repo.getVersion(it) }.getOrNull() })
            ?: repo.versions.firstOrNull {
                repo.getGameVersion(it).orElse("") == "26.3" || it.id == "26.3"
            }
        // Share saves, resourcepacks, shaderpacks, and screenshots directly with FCL's run directory
        val targetVerId = fcl263?.id ?: (_selectedVersionName.value ?: "")
        if (targetVerId.isNotBlank()) {
            runCatching {
                val sharedDir = getRunDirForVersion(targetVerId)
                val horizonGameDir = File(activityContext.filesDir, "game")
                for (sub in listOf("saves", "resourcepacks", "shaderpacks", "screenshots")) {
                    linkSharedSubdir(horizonGameDir, sharedDir, sub)
                }
                syncHorizonModsTxt(horizonGameDir, targetVerId)
            }
        }
        val selectedAcc = Accounts.getSelectedAccount()
        val controllerId = runCatching {
            val vid = fcl263?.id ?: (_selectedVersionName.value ?: "")
            val verSetting = if (vid.isNotBlank()) runCatching { repo.getVersionSetting(vid) }.getOrNull() else null
            verSetting?.controller?.takeIf { it.isNotBlank() } ?: currentGlobalSetting().controller
        }.getOrNull()
        val targetMcVer = getHorizonGameVersion(targetVerId)
        val versionResourcesFile = File(activityContext.filesDir, "horizon-$targetMcVer/.local/horizon-client/$targetMcVer/horizon-resources.json")
        val legacyVersionResourcesFile = File(activityContext.filesDir, "horizon/.local/horizon-client/$targetMcVer/horizon-resources.json")
        val needsPrepare = horizonMcDir != null && !versionResourcesFile.isFile && !legacyVersionResourcesFile.isFile &&
            !(targetMcVer == "26.3" && preparedMarker.exists())
        val loadingDialog = runCatching {
            val ctx = activityContext
            val box = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                val pad = (18 * ctx.resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
                addView(android.widget.ProgressBar(ctx).apply { isIndeterminate = true })
                addView(android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    setPadding((14 * ctx.resources.displayMetrics.density).toInt(), 0, 0, 0)
                    addView(android.widget.TextView(ctx).apply {
                        text = if (needsPrepare) {
                            com.zalithfcl.ui.i18n.UiI18n.tr(
                                "Đang chuẩn bị Minecraft $targetMcVer (Horizon)...",
                                "Preparing Minecraft $targetMcVer (Horizon)..."
                            )
                        } else {
                            com.zalithfcl.ui.i18n.UiI18n.tr(
                                "Đang khởi chạy Minecraft $targetMcVer...",
                                "Launching Minecraft $targetMcVer..."
                            )
                        }
                        textSize = 14f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                    })
                    if (needsPrepare) {
                        addView(android.widget.TextView(ctx).apply {
                            text = com.zalithfcl.ui.i18n.UiI18n.tr(
                                "Lần đầu khởi động có thể mất một lúc để chuẩn bị và biên dịch tài nguyên, vui lòng không thoát ứng dụng.",
                                "First launch may take a moment to prepare and compile assets. Please do not close the app."
                            )
                            textSize = 12f
                            alpha = 0.78f
                            setPadding(0, (4 * ctx.resources.displayMetrics.density).toInt(), 0, 0)
                        })
                    }
                })
            }
            android.app.AlertDialog.Builder(ctx)
                .setView(box)
                .setCancelable(false)
                .show()
        }.getOrNull()
        Thread {
            ensureHorizonJre25(activityContext)
            runCatching {
                val launcherDir = File(activityContext.filesDir, "launcher")
                launcherDir.mkdirs()
                val sessionFile = File(launcherDir, "fcl_session.json")
                val nameFile = File(launcherDir, "fcl_player_name.txt")
                nameFile.writeText(selectedAcc?.username ?: "Player")
                if (selectedAcc is MicrosoftAccount) {
                    val auth = runCatching { selectedAcc.logIn() }.getOrNull()
                    if (auth != null && !auth.accessToken.isNullOrBlank()) {
                        val obj = org.json.JSONObject()
                        obj.put("name", auth.username ?: selectedAcc.username)
                        obj.put("uuid", auth.uuid?.toString() ?: selectedAcc.uuid.toString())
                        obj.put("access_token", auth.accessToken)
                        obj.put("user_type", "msa")
                        sessionFile.writeText(obj.toString())
                        sessionFile.setReadable(false, false)
                        sessionFile.setReadable(true, true)
                        sessionFile.setWritable(false, false)
                        sessionFile.setWritable(true, true)
                    } else {
                        sessionFile.delete()
                    }
                } else {
                    sessionFile.delete()
                }
                val skinOut = File(launcherDir, "fcl_offline_skin.png")
                val capeOut = File(launcherDir, "fcl_offline_cape.png")
                val modelOut = File(launcherDir, "fcl_offline_skin_model.txt")
                if (selectedAcc != null) {
                    val loaded = runCatching { com.tungsten.fcl.game.TexturesLoader.loadSkinAndCape(selectedAcc) }.getOrNull()
                    if (loaded != null && loaded.skin() != null) {
                        skinOut.outputStream().use { loaded.skin().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                        val resolvedModel = loaded.model() ?: com.tungsten.fclcore.auth.yggdrasil.TextureModel.detectUUID(selectedAcc.uuid)
                        modelOut.writeText(if (resolvedModel == com.tungsten.fclcore.auth.yggdrasil.TextureModel.ALEX) "slim" else "classic")
                    } else {
                        skinOut.delete()
                        modelOut.delete()
                    }
                    if (loaded != null && loaded.cape() != null) {
                        capeOut.outputStream().use { loaded.cape().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    } else {
                        capeOut.delete()
                    }
                } else {
                    skinOut.delete()
                    capeOut.delete()
                    modelOut.delete()
                }
            }
            if (needsPrepare && horizonMcDir != null) {
                runCatching {
                    val dstVer = File(horizonMcDir, "versions/$targetMcVer")
                    dstVer.mkdirs()
                    if (fcl263 != null) {
                        val fclBase = repo.baseDirectory
                        val srcVer = repo.getVersionRoot(fcl263.id)
                        runCatching {
                            File(srcVer, "${fcl263.id}.jar").takeIf { it.exists() }
                                ?.copyTo(File(dstVer, "$targetMcVer.jar"), overwrite = true)
                        }
                        val localJson = File(srcVer, "${fcl263.id}.json").takeIf { it.exists() }
                        if (localJson != null) {
                            runCatching {
                                val jsonBytes = localJson.readBytes()
                                File(dstVer, "$targetMcVer.json").writeBytes(jsonBytes)
                                val manifestDstLocal = File(activityContext.filesDir, "horizon/.local/minecraft/$targetMcVer/manifest.json")
                                manifestDstLocal.parentFile?.mkdirs()
                                manifestDstLocal.writeBytes(jsonBytes)
                            }
                        }
                        runCatching {
                            val srcLibs = File(fclBase, "libraries")
                            val dstLibs = File(horizonMcDir, "libraries")
                            if (srcLibs.isDirectory) {
                                srcLibs.copyRecursively(dstLibs, overwrite = false) { _, _ -> kotlin.io.OnErrorAction.SKIP }
                            }
                        }
                        runCatching {
                            val srcAssets = File(fclBase, "assets")
                            val dstAssets = File(horizonMcDir, "assets")
                            if (srcAssets.isDirectory) {
                                srcAssets.copyRecursively(dstAssets, overwrite = false) { _, _ -> kotlin.io.OnErrorAction.SKIP }
                            }
                        }
                    }
                    val manifestDst = File(activityContext.filesDir, "horizon-$targetMcVer/.local/minecraft/$targetMcVer/manifest.json")
                    val legacyManifestDst = File(activityContext.filesDir, "horizon/.local/minecraft/$targetMcVer/manifest.json")
                    val jsonFile = File(dstVer, "$targetMcVer.json")
                    val knownMojangUrl = com.zalithfcl.horizon.HorizonEngineManager
                        .findEntryForVersion(activityContext, targetMcVer)
                        ?.manifestUrl
                        ?.takeIf { it.isNotBlank() }
                        ?: com.zalithfcl.horizon.HorizonEngineManager.resolveMojangManifestUrl(targetMcVer)
                    val jsonBytes = if (knownMojangUrl != null) {
                        val b = runCatching {
                            java.net.URL(knownMojangUrl).openStream().use { it.readBytes() }
                        }.getOrNull() ?: if (jsonFile.isFile) jsonFile.readBytes() else return@runCatching
                        jsonFile.writeBytes(b)
                        manifestDst.parentFile?.mkdirs()
                        manifestDst.writeBytes(b)
                        legacyManifestDst.parentFile?.mkdirs()
                        legacyManifestDst.writeBytes(b)
                        b
                    } else if (jsonFile.isFile) {
                        jsonFile.readBytes()
                    } else {
                        return@runCatching
                    }

                    val dstLibs = File(horizonMcDir, "libraries")
                    dstLibs.mkdirs()
                    val manifestObj = org.json.JSONObject(String(jsonBytes, Charsets.UTF_8))
                    val serverUrl = manifestObj.optJSONObject("downloads")?.optJSONObject("server")?.optString("url").orEmpty()
                    if (serverUrl.isNotBlank()) {
                        val serverJarFile = File(activityContext.filesDir, "launcher/server-jars/$targetMcVer.jar")
                        if (!serverJarFile.isFile || serverJarFile.length() < 1024L) {
                            serverJarFile.parentFile?.mkdirs()
                            runCatching {
                                val tmp = File(serverJarFile.parentFile, "$targetMcVer.jar.tmp")
                                java.net.URL(serverUrl).openStream().use { input ->
                                    tmp.outputStream().use { output -> input.copyTo(output) }
                                }
                                if (tmp.length() > 1024L) {
                                    tmp.renameTo(serverJarFile)
                                } else {
                                    tmp.delete()
                                }
                            }
                        }
                    }
                    val libsArr = manifestObj.optJSONArray("libraries")
                    if (libsArr != null) {
                        for (i in 0 until libsArr.length()) {
                            val lib = libsArr.optJSONObject(i) ?: continue
                            val rules = lib.optJSONArray("rules")
                            if (rules != null) {
                                var allowed = false
                                for (r in 0 until rules.length()) {
                                    val rule = rules.optJSONObject(r) ?: continue
                                    val action = rule.optString("action")
                                    val osName = rule.optJSONObject("os")?.optString("name").orEmpty()
                                    if (osName.isEmpty() || osName == "linux") {
                                        allowed = (action == "allow")
                                    }
                                }
                                if (!allowed) continue
                            }
                            val downloads = lib.optJSONObject("downloads") ?: continue
                            val artifact = downloads.optJSONObject("artifact")
                            if (artifact != null) {
                                val path = artifact.optString("path")
                                val url = artifact.optString("url")
                                if (path.isNotBlank() && url.isNotBlank()) {
                                    val out = File(dstLibs, path)
                                    if (!out.exists()) {
                                        out.parentFile?.mkdirs()
                                        runCatching {
                                            java.net.URL(url).openStream().use { it.copyTo(out.outputStream()) }
                                        }
                                    }
                                }
                            }
                            val linuxNative = downloads.optJSONObject("classifiers")?.optJSONObject("natives-linux")
                            if (linuxNative != null) {
                                val path = linuxNative.optString("path")
                                val url = linuxNative.optString("url")
                                if (path.isNotBlank() && url.isNotBlank()) {
                                    val out = File(dstLibs, path)
                                    if (!out.exists()) {
                                        out.parentFile?.mkdirs()
                                        runCatching {
                                            java.net.URL(url).openStream().use { it.copyTo(out.outputStream()) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val pluginSoFile = com.zalithfcl.horizon.HorizonEngineManager.getInstalledPluginSoFile(activityContext, targetMcVer)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                runCatching { loadingDialog?.dismiss() }
                val intent = Intent(activityContext, com.lukagejak.horizon.HorizonActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("horizon_mc_version", targetMcVer)
                    if (pluginSoFile != null) {
                        putExtra("horizon_plugin_so", pluginSoFile.absolutePath)
                    }
                    if (!controllerId.isNullOrBlank()) {
                        putExtra("controller", controllerId)
                    }
                }
                activityContext.startActivity(intent)
            }
        }.start()
    }

    fun buildSettingsBackupJson(): String {
        val root = org.json.JSONObject()
        root.put("format", "fcl_custom_backup_v1")
        root.put("app_version", com.tungsten.fcl.BuildConfig.VERSION_NAME)
        val prefsObj = org.json.JSONObject()
        for (name in listOf("launcher", "zalith_ui")) {
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val entries = org.json.JSONObject()
            for ((k, v) in sp.all) {
                val item = org.json.JSONObject()
                when (v) {
                    is Boolean -> { item.put("t", "b"); item.put("v", v) }
                    is Int -> { item.put("t", "i"); item.put("v", v) }
                    is Long -> { item.put("t", "l"); item.put("v", v) }
                    is Float -> { item.put("t", "f"); item.put("v", v.toDouble()) }
                    is String -> { item.put("t", "s"); item.put("v", v) }
                    else -> continue
                }
                entries.put(k, item)
            }
            prefsObj.put(name, entries)
        }
        root.put("prefs", prefsObj)
        val gfxFile = File(context.filesDir, "horizon/horizon-graphics.txt")
        if (gfxFile.isFile) {
            root.put("horizon_graphics", gfxFile.readText(Charsets.UTF_8))
        }
        val fclCfg = runCatching { File(FCLPath.FILES_DIR, "config.json") }.getOrNull()
        if (fclCfg != null && fclCfg.isFile) {
            root.put("fcl_config_json", fclCfg.readText(Charsets.UTF_8))
        }
        return root.toString(2)
    }

    fun restoreSettingsBackupJson(rawJson: String): Result<Int> = runCatching {
        val root = org.json.JSONObject(rawJson)
        var count = 0
        val prefsObj = root.optJSONObject("prefs")
        if (prefsObj != null) {
            val names = prefsObj.keys()
            while (names.hasNext()) {
                val name = names.next()
                val entries = prefsObj.optJSONObject(name) ?: continue
                val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
                val keys = entries.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val item = entries.optJSONObject(k) ?: continue
                    when (item.optString("t")) {
                        "b" -> editor.putBoolean(k, item.optBoolean("v"))
                        "i" -> editor.putInt(k, item.optInt("v"))
                        "l" -> editor.putLong(k, item.optLong("v"))
                        "f" -> editor.putFloat(k, item.optDouble("v").toFloat())
                        "s" -> editor.putString(k, item.optString("v"))
                        else -> continue
                    }
                    count++
                }
                editor.apply()
            }
        }
        if (root.has("horizon_graphics")) {
            val gfxFile = File(context.filesDir, "horizon/horizon-graphics.txt")
            gfxFile.parentFile?.mkdirs()
            gfxFile.writeText(root.optString("horizon_graphics"), Charsets.UTF_8)
            count++
        }
        if (root.has("fcl_config_json")) {
            val fclCfg = File(FCLPath.FILES_DIR, "config.json")
            fclCfg.parentFile?.mkdirs()
            fclCfg.writeText(root.optString("fcl_config_json"), Charsets.UTF_8)
            runCatching { ConfigHolder.init() }
            count++
        }
        runCatching {
            _uiPrefs.value = loadUiPrefs()
            refreshAll()
        }
        count
    }

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
