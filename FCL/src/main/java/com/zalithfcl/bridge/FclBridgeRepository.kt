package com.zalithfcl.bridge

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.mio.JavaManager
import com.mio.data.Renderer
import com.mio.manager.RendererManager
import com.tungsten.fcl.activity.ControllerActivity
import com.tungsten.fcl.activity.MainActivity
import com.tungsten.fcl.game.LauncherHelper
import com.tungsten.fcl.setting.Accounts
import com.tungsten.fcl.setting.Profile
import com.tungsten.fcl.setting.Profiles
import com.tungsten.fcl.setting.VersionSetting
import com.tungsten.fclauncher.utils.FCLPath
import com.tungsten.fclcore.auth.Account
import com.tungsten.fclcore.auth.microsoft.MicrosoftAccount
import com.tungsten.fclcore.auth.offline.OfflineAccount
import com.tungsten.fclcore.game.JavaVersion
import com.tungsten.fclcore.game.Version
import com.tungsten.fclcore.util.platform.MemoryUtils
import com.zalithfcl.ui.theme.ActionMenuSide
import com.zalithfcl.ui.theme.ColorThemeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.util.UUID

data class UiPreferences(
    val colorTheme: ColorThemeType = ColorThemeType.GLACIER,
    val darkTheme: Boolean = true,
    val followSystemTheme: Boolean = true,
    val actionMenuSide: ActionMenuSide = ActionMenuSide.LEFT
)

data class AccountSummary(
    val id: String,
    val username: String,
    val typeLabel: String,
    val isSelected: Boolean,
    val raw: Account
)

data class VersionSummary(
    val id: String,
    val gameVersion: String,
    val isSelected: Boolean,
    val isIsolated: Boolean,
    val raw: Version
)

data class RuntimeSettingsSnapshot(
    val maxMemoryMb: Int,
    val totalMemoryMb: Int,
    val autoMemory: Boolean,
    val rendererId: String,
    val javaName: String,
    val javaArgs: String,
    val isolateGameDir: Boolean,
    val notCheckGame: Boolean,
    val notCheckJVM: Boolean,
    val debugLog: Boolean
)

/**
 * Clean reactive bridge connecting the Zalith 2 Jetpack Compose UI layer
 * directly to Fold Craft Launcher's untouched backend (FCLCore, FCLauncher,
 * LauncherHelper, JVMActivity, RendererManager, JavaManager).
 */
class FclBridgeRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("zalith_fcl_ui_prefs", Context.MODE_PRIVATE)

    private val _uiPrefs = MutableStateFlow(loadUiPrefs())
    val uiPrefs: StateFlow<UiPreferences> = _uiPrefs.asStateFlow()

    private val _versions = MutableStateFlow<List<VersionSummary>>(emptyList())
    val versions: StateFlow<List<VersionSummary>> = _versions.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountSummary>>(emptyList())
    val accounts: StateFlow<List<AccountSummary>> = _accounts.asStateFlow()

    private val _selectedProfileName = MutableStateFlow("")
    val selectedProfileName: StateFlow<String> = _selectedProfileName.asStateFlow()

    private val _selectedVersionName = MutableStateFlow<String?>(null)
    val selectedVersionName: StateFlow<String?> = _selectedVersionName.asStateFlow()

    private val _selectedAccount = MutableStateFlow<AccountSummary?>(null)
    val selectedAccount: StateFlow<AccountSummary?> = _selectedAccount.asStateFlow()

    private val _renderers = MutableStateFlow<List<Renderer>>(emptyList())
    val renderers: StateFlow<List<Renderer>> = _renderers.asStateFlow()

    private val _javaVersions = MutableStateFlow<List<JavaVersion>>(emptyList())
    val javaVersions: StateFlow<List<JavaVersion>> = _javaVersions.asStateFlow()

    private val _settings = MutableStateFlow(readSettingsSnapshot())
    val settings: StateFlow<RuntimeSettingsSnapshot> = _settings.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val dataRootPath: String
        get() = FCLPath.SHARED_COMMON_DIR ?: FCLPath.PRIVATE_COMMON_DIR ?: ""

    init {
        refreshAll()
    }

    private fun loadUiPrefs(): UiPreferences {
        val themeName = prefs.getString("color_theme", ColorThemeType.GLACIER.name)
        val theme = ColorThemeType.entries.find { it.name == themeName } ?: ColorThemeType.GLACIER
        val sideName = prefs.getString("action_menu_side", ActionMenuSide.LEFT.name)
        val side = ActionMenuSide.entries.find { it.name == sideName } ?: ActionMenuSide.LEFT
        return UiPreferences(
            colorTheme = theme,
            darkTheme = prefs.getBoolean("dark_theme", true),
            followSystemTheme = prefs.getBoolean("follow_system_theme", true),
            actionMenuSide = side
        )
    }

    fun updateUiPrefs(transform: (UiPreferences) -> UiPreferences) {
        val updated = transform(_uiPrefs.value)
        _uiPrefs.value = updated
        prefs.edit()
            .putString("color_theme", updated.colorTheme.name)
            .putBoolean("dark_theme", updated.darkTheme)
            .putBoolean("follow_system_theme", updated.followSystemTheme)
            .putString("action_menu_side", updated.actionMenuSide.name)
            .apply()
    }

    fun currentProfile(): Profile = Profiles.getSelectedProfile()

    fun currentGlobalSetting(): VersionSetting = currentProfile().globalVersionSetting

    fun refreshAll() {
        runCatching {
            val profile = currentProfile()
            _selectedProfileName.value = profile.name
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
                    raw = ver
                )
            }

            val selectedAcc = Accounts.getSelectedAccount()
            val mappedAccounts = Accounts.getAccounts().map { acc ->
                AccountSummary(
                    id = acc.identifier ?: acc.username,
                    username = acc.username,
                    typeLabel = when (acc) {
                        is MicrosoftAccount -> "Microsoft"
                        is OfflineAccount -> "Offline"
                        else -> "Authlib / Custom"
                    },
                    isSelected = acc === selectedAcc || acc.identifier == selectedAcc?.identifier,
                    raw = acc
                )
            }
            _accounts.value = mappedAccounts
            _selectedAccount.value = mappedAccounts.firstOrNull { it.isSelected }

            _renderers.value = RendererManager.rendererList.toList()
            _javaVersions.value = JavaManager.javaList.toList()
            _settings.value = readSettingsSnapshot()
        }.onFailure { err ->
            _statusMessage.value = "Lỗi tải dữ liệu FCL: ${err.message}"
        }
    }

    fun refreshVersionsAsync() {
        runCatching {
            currentProfile().repository.refreshVersionsAsync().start()
            _statusMessage.value = "Đang làm mới danh sách phiên bản..."
        }
    }

    fun selectVersion(versionId: String) {
        val profile = currentProfile()
        profile.selectedVersion = versionId
        refreshAll()
        toast("Đã chọn phiên bản: $versionId")
    }

    fun selectAccount(account: Account) {
        Accounts.setSelectedAccount(account)
        refreshAll()
        toast("Đã chuyển tài khoản: ${account.username}")
    }

    fun addOfflineAccount(username: String): Boolean {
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
            true
        }.getOrElse { err ->
            toast("Không thể thêm tài khoản: ${err.message}")
            false
        }
    }

    fun removeAccount(account: Account) {
        Accounts.getAccounts().remove(account)
        refreshAll()
        toast("Đã xóa tài khoản: ${account.username}")
    }

    private fun readSettingsSnapshot(): RuntimeSettingsSnapshot {
        val total = runCatching { MemoryUtils.getTotalDeviceMemory(context) }.getOrDefault(4096)
        val setting = runCatching { currentGlobalSetting() }.getOrNull()
        return RuntimeSettingsSnapshot(
            maxMemoryMb = setting?.maxMemory ?: MemoryUtils.findBestRAMAllocation(context),
            totalMemoryMb = total,
            autoMemory = setting?.isAutoMemory ?: true,
            rendererId = setting?.renderer ?: Renderer.ID_NGGL4ES,
            javaName = setting?.java ?: "Auto",
            javaArgs = setting?.javaArgs ?: "",
            isolateGameDir = setting?.isIsolateGameDir ?: true,
            notCheckGame = setting?.isNotCheckGame ?: false,
            notCheckJVM = setting?.isNotCheckJVM ?: false,
            debugLog = setting?.isDebugLog ?: false
        )
    }

    fun updateGlobalSetting(block: VersionSetting.() -> Unit) {
        runCatching {
            currentGlobalSetting().block()
            _settings.value = readSettingsSnapshot()
        }.onFailure { err ->
            toast("Lỗi lưu cài đặt: ${err.message}")
        }
    }

    fun launchSelectedGame(activityContext: Context) {
        val profile = currentProfile()
        val version = profile.selectedVersion
        val account = Accounts.getSelectedAccount()

        if (account == null) {
            toast("Hãy thêm hoặc chọn một tài khoản trước khi chơi!")
            return
        }
        if (version.isNullOrBlank()) {
            toast("Chưa có phiên bản nào được chọn. Hãy mở Tải về để cài game.")
            return
        }

        // Launch directly through FCL's native LauncherHelper -> JVMActivity pipeline
        // ensuring 100% identical in-game FPS and renderer behavior to Fold Craft Launcher.
        LauncherHelper(activityContext, profile, account, version).launch()
    }

    fun openClassicFclMain(activityContext: Context) {
        activityContext.startActivity(Intent(activityContext, MainActivity::class.java))
    }

    fun openFclControllerEditor(activityContext: Context) {
        activityContext.startActivity(Intent(activityContext, ControllerActivity::class.java))
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
