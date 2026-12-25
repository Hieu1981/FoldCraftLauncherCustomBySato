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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.appcompat.app.AppCompatActivity
import com.tungsten.fclauncher.utils.FCLPath
import com.tungsten.fcllibrary.util.shareLogFile
import com.zalithfcl.bridge.FclBridgeRepository

@Composable
fun LogViewScreen(
    repository: FclBridgeRepository
) {
    val context = LocalContext.current
    var rawLog by remember { mutableStateOf(repository.readLatestLog()) }
    var filter by remember { mutableStateOf("") }

    val displayLog = remember(rawLog, filter) {
        if (filter.isBlank()) rawLog
        else rawLog.lineSequence().filter { it.contains(filter, ignoreCase = true) }.joinToString("\n").ifBlank { UiI18n.tr("Không có dòng nào khớp \"$filter\"", "No lines matching \"$filter\"") }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text(tr("Lọc log (ERROR, WARN, mixin...)", "Filter logs (ERROR, WARN, mixin...)")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { rawLog = repository.readLatestLog() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = tr("Tải lại", "Refresh"))
            }
            IconButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("FCL Log", displayLog))
                Toast.makeText(context, UiI18n.tr("Đã sao chép log", "Log copied"), Toast.LENGTH_SHORT).show()
            }) { Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Sao chép", "Copy")) }
            IconButton(onClick = {
                (context as? AppCompatActivity)?.let { act ->
                    runCatching { shareLogFile(act, FCLPath.getLatestGameLog()) }
                }
            }) { Icon(Icons.Rounded.Share, contentDescription = tr("Chia sẻ", "Share")) }
            IconButton(onClick = {
                repository.clearLatestLog()
                rawLog = repository.readLatestLog()
            }) { Icon(Icons.Rounded.Delete, contentDescription = tr("Xóa", "Clear"), tint = MaterialTheme.colorScheme.error) }
        }

        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            Text(
                text = displayLog,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}
