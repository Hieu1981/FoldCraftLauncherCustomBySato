package com.zalithfcl.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import kotlinx.coroutines.launch

/**
 * Full Zalith Launcher 2 AccountManageScreen replacing FCL's old AccountUI:
 * - Offline account creation
 * - Native Compose Microsoft OAuth device-code/browser flow
 * - Authlib-Injector server list & management
 */
@Composable
fun AccountsScreen(
    accounts: List<AccountSummary>,
    authlibServers: List<AuthlibServerSummary>,
    oauthState: OAuthLoginState,
    onSelectAccount: (Account) -> Unit,
    onAddOfflineAccount: (String, Boolean) -> Boolean,
    onSyncElySkin: (OfflineAccount) -> Unit = {},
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
    var autoElySkin by remember { mutableStateOf(true) }
    var authlibUrl by remember { mutableStateOf("") }
    var addingAuthlib by remember { mutableStateOf(false) }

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
                text = "Tài khoản (${accounts.size})",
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
                            IconButton(onClick = { onSyncElySkin(item.raw) }) {
                                Icon(Icons.Rounded.Face, contentDescription = "Lấy skin Ely.by", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { onRemoveAccount(item.raw) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (authlibServers.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Máy chủ xác thực Authlib-Injector (${authlibServers.size})",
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
                                Icon(Icons.Rounded.Delete, contentDescription = "Xóa máy chủ", tint = MaterialTheme.colorScheme.error)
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
            title = { Text("Thêm tài khoản Offline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Tên người chơi") },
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
                            Text("Tự động lấy skin Ely.by", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Kiểm tra trùng tên trên ely.by và dùng skin của tên đó", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoElySkin, onCheckedChange = { autoElySkin = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onAddOfflineAccount(username, autoElySkin)) {
                        username = ""
                        showAddOffline = false
                    }
                }) { Text("Thêm") }
            },
            dismissButton = {
                TextButton(onClick = { showAddOffline = false }) { Text("Hủy") }
            }
        )
    }

    if (showAddAuthlib) {
        AlertDialog(
            onDismissRequest = { if (!addingAuthlib) showAddAuthlib = false },
            title = { Text("Thêm máy chủ Authlib-Injector") },
            text = {
                OutlinedTextField(
                    value = authlibUrl,
                    onValueChange = { authlibUrl = it },
                    label = { Text("URL máy chủ (ví dụ https://littleskin.cn/api/yggdrasil)") },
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
                    else Text("Thêm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAuthlib = false }) { Text("Hủy") }
            }
        )
    }

    if (oauthState.inProgress || oauthState.error != null || oauthState.needsClientId) {
        var clientIdDraft by remember(oauthState.needsClientId) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!oauthState.inProgress) onDismissOAuth() },
            title = { Text("Đăng nhập Microsoft OAuth") },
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
                                    Toast.makeText(context, "Đã sao chép mã: $code", Toast.LENGTH_SHORT).show()
                                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép") }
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
                            Text(" Mở trang đăng nhập")
                        }
                    }
                }
            },
            dismissButton = if (oauthState.needsClientId) {
                {
                    TextButton(onClick = onDismissOAuth) { Text("Đóng") }
                }
            } else null,
            confirmButton = {
                if (oauthState.needsClientId) {
                    Button(
                        enabled = clientIdDraft.isNotBlank(),
                        onClick = { onSaveOAuthClientId(clientIdDraft) }
                    ) { Text("Lưu & Đăng nhập") }
                } else {
                    TextButton(onClick = onDismissOAuth) { Text(if (oauthState.inProgress) "Hủy" else "Đóng") }
                }
            }
        )
    }
}
