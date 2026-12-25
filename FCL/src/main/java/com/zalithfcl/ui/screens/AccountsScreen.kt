package com.zalithfcl.ui.screens

import com.zalithfcl.ui.i18n.UiI18n
import com.zalithfcl.ui.i18n.tr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tungsten.fclcore.auth.Account
import com.tungsten.fclcore.auth.authlibinjector.AuthlibInjectorServer
import com.tungsten.fclcore.auth.offline.OfflineAccount
import com.zalithfcl.bridge.AccountSummary
import com.zalithfcl.bridge.AuthlibServerSummary
import com.zalithfcl.bridge.OAuthLoginState
import com.zalithfcl.bridge.OfflineSkinSource
import kotlinx.coroutines.launch

/**
 * Full Zalith Launcher 2 AccountManageScreen replacing FCL's old AccountUI:
 * - Offline account creation
 * - Native Compose Microsoft OAuth device-code/browser flow
 * - Authlib-Injector server list & management
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    accounts: List<AccountSummary>,
    authlibServers: List<AuthlibServerSummary>,
    oauthState: OAuthLoginState,
    onSelectAccount: (Account) -> Unit,
    onAddOfflineAccount: (String, Boolean, OfflineSkinSource) -> Boolean,
    onSyncOfflineSkin: (OfflineAccount, String, OfflineSkinSource) -> Unit = { _, _, _ -> },
    onApplyLocalSkinUri: (OfflineAccount, Uri, Boolean) -> Unit = { _, _, _ -> },
    onResetOfflineSkin: (OfflineAccount) -> Unit = {},
    onRemoveAccount: (Account) -> Unit,
    onStartMicrosoftLogin: () -> Unit,
    onDismissOAuth: () -> Unit,
    onSaveOAuthClientId: (String) -> Unit = {},
    onOpenOAuthWebView: (String) -> Unit = {},
    onAddAuthlibServer: suspend (String) -> Boolean,
    onRemoveAuthlibServer: (AuthlibInjectorServer) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddOffline by remember { mutableStateOf(false) }
    var showAddAuthlib by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var autoSyncSkin by remember { mutableStateOf(true) }
    var addOfflineSkinSource by remember { mutableStateOf(OfflineSkinSource.AUTO_BOTH) }
    var skinDialogAccount by remember { mutableStateOf<OfflineAccount?>(null) }
    var skinQueryName by remember { mutableStateOf("") }
    var skinFetchSource by remember { mutableStateOf(OfflineSkinSource.AUTO_BOTH) }
    var skinLocalSlim by remember { mutableStateOf(false) }
    var authlibUrl by remember { mutableStateOf("") }
    var addingAuthlib by remember { mutableStateOf(false) }

    val skinPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val acc = skinDialogAccount
        if (uri != null && acc != null) {
            onApplyLocalSkinUri(acc, uri, skinLocalSlim)
            skinDialogAccount = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Tài khoản (${accounts.size})", "Accounts (${accounts.size})"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = { showAddAuthlib = true }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Authlib")
            }
            FilledTonalButton(onClick = onStartMicrosoftLogin, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Microsoft")
            }
            Button(onClick = { showAddOffline = true }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Offline")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(accounts, key = { "${it.typeLabel}_${it.id}_${it.username}" }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAccount(item.raw) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            val sub = if (item.skinLabel != null) "${item.typeLabel} • ${item.skinLabel}" else item.typeLabel
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.raw is OfflineAccount) {
                            IconButton(onClick = {
                                skinQueryName = item.username
                                skinDialogAccount = item.raw
                            }) {
                                Icon(Icons.Rounded.Face, contentDescription = tr("Đổi skin", "Change skin"), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { onRemoveAccount(item.raw) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa", "Delete"), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (authlibServers.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = tr("Máy chủ xác thực Authlib-Injector (${authlibServers.size})", "Authlib-Injector Servers (${authlibServers.size})"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(authlibServers, key = { it.url }) { server ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(server.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(server.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onRemoveAuthlibServer(server.raw) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa máy chủ", "Remove server"), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddOffline) {
        AlertDialog(
            onDismissRequest = { showAddOffline = false },
            title = { Text(tr("Thêm tài khoản Offline", "Add Offline Account")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(tr("Tên người chơi", "Username")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(tr("Tự động lấy skin theo tên", "Auto-fetch skin by name"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(tr("Tự tìm skin trùng tên trên Ely.by / Mojang (NameMC)", "Lookup matching skin on Ely.by / Mojang (NameMC)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoSyncSkin, onCheckedChange = { autoSyncSkin = it })
                    }
                    if (autoSyncSkin) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OfflineSkinSource.entries.forEach { src ->
                                FilterChip(
                                    selected = addOfflineSkinSource == src,
                                    onClick = { addOfflineSkinSource = src },
                                    label = { Text(src.label) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onAddOfflineAccount(username, autoSyncSkin, addOfflineSkinSource)) {
                        username = ""
                        showAddOffline = false
                    }
                }) { Text(tr("Thêm", "Add")) }
            },
            dismissButton = {
                TextButton(onClick = { showAddOffline = false }) { Text(tr("Hủy", "Cancel")) }
            }
        )
    }

    skinDialogAccount?.let { acc ->
        AlertDialog(
            onDismissRequest = { skinDialogAccount = null },
            title = { Text(tr("Đổi skin: ${acc.username}", "Change skin: ${acc.username}")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tr("1. Lấy skin theo tên người chơi", "1. Fetch skin by username"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = skinQueryName,
                        onValueChange = { skinQueryName = it },
                        label = { Text(tr("Tên người chơi (NameMC / Ely.by)", "Username (NameMC / Ely.by)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OfflineSkinSource.entries.forEach { src ->
                            FilterChip(
                                selected = skinFetchSource == src,
                                onClick = { skinFetchSource = src },
                                label = { Text(src.label) }
                            )
                        }
                    }
                    Button(
                        enabled = skinQueryName.isNotBlank(),
                        onClick = {
                            onSyncOfflineSkin(acc, skinQueryName.trim(), skinFetchSource)
                            skinDialogAccount = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr(" Tải & Áp dụng skin theo tên", " Fetch & Apply Skin"))
                    }

                    HorizontalDivider()

                    Text(tr("2. Chọn ảnh skin từ máy (.png)", "2. Pick skin image (.png)"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !skinLocalSlim,
                            onClick = { skinLocalSlim = false },
                            label = { Text("Classic (Steve)") }
                        )
                        FilterChip(
                            selected = skinLocalSlim,
                            onClick = { skinLocalSlim = true },
                            label = { Text("Slim (Alex)") }
                        )
                    }
                    FilledTonalButton(
                        onClick = { skinPickerLauncher.launch("image/png") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr(" Chọn tệp ảnh (.png)", " Pick image (.png)"))
                    }

                    HorizontalDivider()

                    OutlinedButton(
                        onClick = {
                            onResetOfflineSkin(acc)
                            skinDialogAccount = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Khôi phục skin mặc định", "Reset to default skin"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { skinDialogAccount = null }) { Text(tr("Đóng", "Close")) }
            }
        )
    }

    if (showAddAuthlib) {
        AlertDialog(
            onDismissRequest = { if (!addingAuthlib) showAddAuthlib = false },
            title = { Text(tr("Thêm máy chủ Authlib-Injector", "Add Authlib-Injector Server")) },
            text = {
                OutlinedTextField(
                    value = authlibUrl,
                    onValueChange = { authlibUrl = it },
                    label = { Text(tr("URL máy chủ (ví dụ https://littleskin.cn/api/yggdrasil)", "Server URL (e.g. https://littleskin.cn/api/yggdrasil)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = !addingAuthlib,
                    onClick = {
                        scope.launch {
                            addingAuthlib = true
                            val ok = onAddAuthlibServer(authlibUrl)
                            addingAuthlib = false
                            if (ok) {
                                authlibUrl = ""
                                showAddAuthlib = false
                            }
                        }
                    }
                ) {
                    if (addingAuthlib) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text(tr("Thêm", "Add"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAuthlib = false }) { Text(tr("Hủy", "Cancel")) }
            }
        )
    }

    if (oauthState.inProgress || oauthState.error != null || oauthState.needsClientId) {
        var clientIdDraft by remember(oauthState.needsClientId) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!oauthState.inProgress) onDismissOAuth() },
            title = { Text(tr("Đăng nhập Microsoft OAuth", "Microsoft OAuth Sign-In")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (oauthState.inProgress) CircularProgressIndicator()
                    Text(oauthState.error ?: oauthState.message.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    if (oauthState.needsClientId) {
                        OutlinedTextField(
                            value = clientIdDraft,
                            onValueChange = { clientIdDraft = it },
                            label = { Text("Microsoft Azure Client ID") },
                            placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    oauthState.userCode?.let { code ->
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(code, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Microsoft Code", code))
                                    Toast.makeText(context, UiI18n.tr("Đã sao chép mã: $code", "Code copied: $code"), Toast.LENGTH_SHORT).show()
                                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Sao chép", "Copy")) }
                            }
                        }
                    }
                    val targetUrl = oauthState.browserUrl ?: oauthState.verificationUri
                    androidx.compose.runtime.LaunchedEffect(oauthState.browserUrl) {
                        val autoUrl = oauthState.browserUrl
                        if (!autoUrl.isNullOrBlank()) {
                            onOpenOAuthWebView(autoUrl)
                        }
                    }
                    targetUrl?.let { url ->
                        FilledTonalButton(onClick = { onOpenOAuthWebView(url) }) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(tr(" Mở trang đăng nhập", " Open sign-in page"))
                        }
                    }
                }
            },
            dismissButton = if (oauthState.needsClientId) {
                {
                    TextButton(onClick = onDismissOAuth) { Text(tr("Đóng", "Close")) }
                }
            } else null,
            confirmButton = {
                if (oauthState.needsClientId) {
                    Button(
                        enabled = clientIdDraft.isNotBlank(),
                        onClick = { onSaveOAuthClientId(clientIdDraft) }
                    ) { Text(tr("Lưu & Đăng nhập", "Save & Sign In")) }
                } else {
                    TextButton(onClick = onDismissOAuth) { Text(if (oauthState.inProgress) tr("Hủy", "Cancel") else tr("Đóng", "Close")) }
                }
            }
        )
    }
}
