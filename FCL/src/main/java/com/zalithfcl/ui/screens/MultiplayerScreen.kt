package com.zalithfcl.ui.screens

import com.zalithfcl.ui.i18n.UiI18n
import com.zalithfcl.ui.i18n.tr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tungsten.fcl.terracotta.Terracotta
import com.tungsten.fcl.terracotta.TerracottaState
import com.tungsten.fcllibrary.component.FCLActivity
import kotlinx.coroutines.delay

/**
 * Native Compose Multiplayer screen backed by FCL's Terracotta module,
 * completely replacing old MultiplayerUI.java.
 */
@Composable
fun MultiplayerScreen(
    playerName: String?
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<TerracottaState.Ready?>(null) }
    var roomCodeInput by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf(UiI18n.tr("Sẵn sàng kết nối Terracotta", "Ready to connect Terracotta")) }

    LaunchedEffect(Unit) {
        (context as? FCLActivity)?.let { act ->
            runCatching { Terracotta.initialize(act) }
                .onFailure { statusText = UiI18n.tr("Không thể khởi tạo Terracotta: ${it.message}", "Failed to init Terracotta: ${it.message}") }
        }
        while (true) {
            state = runCatching { Terracotta.stateProperty().get() }.getOrNull()
            delay(800)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Column {
                        Text(tr("Chơi chung (Terracotta P2P)", "Multiplayer (Terracotta P2P)"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val modeLabel = when (val s = state) {
                            is TerracottaState.Waiting -> tr("Đang chờ", "Waiting")
                            is TerracottaState.HostScanning -> tr("Đang quét thế giới LAN...", "Scanning LAN worlds...")
                            is TerracottaState.HostStarting -> tr("Đang tạo phòng...", "Starting room...")
                            is TerracottaState.HostOK -> tr("Đang mở phòng: ${s.code}", "Hosting room: ${s.code}")
                            is TerracottaState.GuestConnecting -> tr("Đang kết nối tới phòng...", "Connecting to room...")
                            is TerracottaState.GuestStarting -> tr("Đang vào phòng...", "Joining room...")
                            is TerracottaState.GuestOK -> tr("Đã kết nối: ${s.url}", "Connected: ${s.url}")
                            is TerracottaState.Exception -> tr("Lỗi: ${Terracotta.parseException(context, s)}", "Error: ${Terracotta.parseException(context, s)}")
                            else -> statusText
                        }
                        Text(modeLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }

                when (val s = state) {
                    is TerracottaState.HostOK -> {
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(s.code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Terracotta Code", s.code))
                                    Toast.makeText(context, UiI18n.tr("Đã sao chép mã phòng", "Room code copied"), Toast.LENGTH_SHORT).show()
                                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Sao chép", "Copy")) }
                            }
                        }
                    }
                    is TerracottaState.GuestOK -> {
                        Text(tr("Địa chỉ kết nối trong game: ${s.url}", "In-game address: ${s.url}"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    else -> Unit
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(tr("Làm chủ phòng (Host)", "Host Room"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(tr("Mở thế giới LAN trong Minecraft rồi nhấn Bắt đầu để lấy mã mời bạn bè.", "Open your world to LAN in Minecraft, then tap Create Room."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            runCatching {
                                Terracotta.setScanning(null, playerName, null)
                                statusText = UiI18n.tr("Đang tạo phòng...", "Starting room...")
                            }.onFailure {
                                Toast.makeText(context, UiI18n.tr("Lỗi: ${it.message}", "Error: ${it.message}"), Toast.LENGTH_SHORT).show()
                            }
                        }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(tr(" Tạo phòng", " Create Room"))
                        }
                        FilledTonalButton(onClick = {
                            runCatching { Terracotta.setWaiting(context, true) }
                        }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(tr(" Dừng", " Stop"))
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Vào phòng (Guest)", "Join Room (Guest)"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it },
                        label = { Text(tr("Mã mời phòng", "Invite code")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = roomCodeInput.isNotBlank(),
                        onClick = {
                            runCatching {
                                val ok = Terracotta.setGuesting(roomCodeInput.trim(), playerName, null)
                                statusText = if (ok) UiI18n.tr("Đang kết nối phòng...", "Connecting to room...") else UiI18n.tr("Mã phòng không hợp lệ", "Invalid room code")
                            }.onFailure {
                                Toast.makeText(context, UiI18n.tr("Lỗi: ${it.message}", "Error: ${it.message}"), Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(tr("Tham gia phòng", "Join Room")) }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
