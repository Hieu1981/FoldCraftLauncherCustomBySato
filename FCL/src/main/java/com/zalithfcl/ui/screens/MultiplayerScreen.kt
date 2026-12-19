package com.zalithfcl.ui.screens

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
    var statusText by remember { mutableStateOf("Sẵn sàng kết nối Terracotta") }

    LaunchedEffect(Unit) {
        (context as? FCLActivity)?.let { act ->
            runCatching { Terracotta.initialize(act) }
                .onFailure { statusText = "Không thể khởi tạo Terracotta: ${it.message}" }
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
                        Text("Chơi chung (Terracotta P2P)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val modeLabel = when (val s = state) {
                            is TerracottaState.Waiting -> "Đang chờ"
                            is TerracottaState.HostScanning -> "Đang quét thế giới LAN..."
                            is TerracottaState.HostStarting -> "Đang tạo phòng..."
                            is TerracottaState.HostOK -> "Đang mở phòng: ${s.code}"
                            is TerracottaState.GuestConnecting -> "Đang kết nối tới phòng..."
                            is TerracottaState.GuestStarting -> "Đang vào phòng..."
                            is TerracottaState.GuestOK -> "Đã kết nối: ${s.url}"
                            is TerracottaState.Exception -> "Lỗi: ${Terracotta.parseException(context, s)}"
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
                                    Toast.makeText(context, "Đã sao chép mã phòng", Toast.LENGTH_SHORT).show()
                                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép") }
                            }
                        }
                    }
                    is TerracottaState.GuestOK -> {
                        Text("Địa chỉ kết nối trong game: ${s.url}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                        Text("Làm chủ phòng (Host)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Mở thế giới LAN trong Minecraft rồi nhấn Bắt đầu để lấy mã mời bạn bè.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            runCatching {
                                Terracotta.setScanning(null, playerName, null)
                                statusText = "Đang tạo phòng..."
                            }.onFailure {
                                Toast.makeText(context, "Lỗi: ${it.message}", Toast.LENGTH_SHORT).show()
                            }
                        }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Tạo phòng")
                        }
                        FilledTonalButton(onClick = {
                            runCatching { Terracotta.setWaiting(context, true) }
                        }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Dừng")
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
                    Text("Vào phòng (Guest)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it },
                        label = { Text("Mã mời phòng") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = roomCodeInput.isNotBlank(),
                        onClick = {
                            runCatching {
                                val ok = Terracotta.setGuesting(roomCodeInput.trim(), playerName, null)
                                statusText = if (ok) "Đang kết nối phòng..." else "Mã phòng không hợp lệ"
                            }.onFailure {
                                Toast.makeText(context, "Lỗi: ${it.message}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Tham gia phòng") }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
