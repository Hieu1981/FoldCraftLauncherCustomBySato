package com.zalithfcl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mio.data.Renderer
import com.tungsten.fcl.setting.VersionSetting
import com.tungsten.fclcore.game.JavaVersion
import com.zalithfcl.bridge.RuntimeSettingsSnapshot
import com.zalithfcl.bridge.UiPreferences
import com.zalithfcl.ui.theme.ActionMenuSide
import com.zalithfcl.ui.theme.ColorThemeType
import com.zalithfcl.ui.theme.primaryDark
import kotlin.math.roundToInt

private enum class SettingsTab(val title: String, val icon: ImageVector) {
    ENGINE("Engine FCL", Icons.Rounded.Memory),
    THEME("Giao diện Zalith2", Icons.Rounded.Palette),
    ADVANCED("Nâng cao", Icons.Rounded.Tune)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: RuntimeSettingsSnapshot,
    renderers: List<Renderer>,
    javaVersions: List<JavaVersion>,
    uiPrefs: UiPreferences,
    onUpdateGlobalSetting: (VersionSetting.() -> Unit) -> Unit,
    onUpdateUiPrefs: ((UiPreferences) -> UiPreferences) -> Unit
) {
    var selectedTab by remember { mutableStateOf(SettingsTab.ENGINE) }
    var javaArgsDraft by remember(settings.javaArgs) { mutableStateOf(settings.javaArgs) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left Category Rail
        Card(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Right Content Panel
        Card(
            modifier = Modifier
                .weight(0.68f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    SettingsTab.ENGINE -> {
                        Text(
                            text = "Renderer (Engine FCL)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            renderers.forEach { renderer ->
                                FilterChip(
                                    selected = settings.rendererId == renderer.id,
                                    onClick = { onUpdateGlobalSetting { this.renderer = renderer.id } },
                                    label = { Text(renderer.name) }
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "Tự động phân bổ RAM",
                            subtitle = "Để FCL tự chọn mức RAM tối ưu cho thiết bị",
                            checked = settings.autoMemory,
                            onCheckedChange = { onUpdateGlobalSetting { isAutoMemory = it } }
                        )

                        if (!settings.autoMemory) {
                            val maxMemLimit = (settings.totalMemoryMb * 0.85f).coerceAtLeast(1024f)
                            Text(
                                text = "RAM tối đa: ${settings.maxMemoryMb} MB",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = settings.maxMemoryMb.toFloat().coerceIn(512f, maxMemLimit),
                                onValueChange = { mb ->
                                    onUpdateGlobalSetting { maxMemory = (mb / 128f).roundToInt() * 128 }
                                },
                                valueRange = 512f..maxMemLimit
                            )
                        }

                        Text(
                            text = "Phiên bản Java",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = settings.javaName == "Auto",
                                onClick = { onUpdateGlobalSetting { java = "Auto" } },
                                label = { Text("Auto") }
                            )
                            javaVersions.forEach { jv ->
                                FilterChip(
                                    selected = settings.javaName == jv.name,
                                    onClick = { onUpdateGlobalSetting { java = jv.name } },
                                    label = { Text(jv.name) }
                                )
                            }
                        }
                    }

                    SettingsTab.THEME -> {
                        Text(
                            text = "Bảng màu Zalith Launcher 2",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ColorThemeType.entries.forEach { theme ->
                                val selected = uiPrefs.colorTheme == theme
                                val swatch = primaryDark.pick(theme)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateUiPrefs { it.copy(colorTheme = theme) } },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                    },
                                    label = { Text(theme.displayName) }
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "Theo giao diện hệ thống",
                            subtitle = "Tự chuyển Sáng / Tối theo Android",
                            checked = uiPrefs.followSystemTheme,
                            onCheckedChange = { follow ->
                                onUpdateUiPrefs { it.copy(followSystemTheme = follow) }
                            }
                        )

                        if (!uiPrefs.followSystemTheme) {
                            SettingSwitchRow(
                                title = "Chế độ tối (Dark Mode)",
                                subtitle = "Sử dụng tông màu tối dịu mắt kiểu Zalith2",
                                checked = uiPrefs.darkTheme,
                                onCheckedChange = { dark ->
                                    onUpdateUiPrefs { it.copy(darkTheme = dark) }
                                }
                            )
                        }

                        Text(
                            text = "Vị trí thanh điều hướng",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActionMenuSide.entries.forEach { side ->
                                FilterChip(
                                    selected = uiPrefs.actionMenuSide == side,
                                    onClick = { onUpdateUiPrefs { it.copy(actionMenuSide = side) } },
                                    label = { Text(side.label) }
                                )
                            }
                        }
                    }

                    SettingsTab.ADVANCED -> {
                        SettingSwitchRow(
                            title = "Cách ly thư mục phiên bản",
                            subtitle = "Mỗi phiên bản có mods/saves/config riêng",
                            checked = settings.isolateGameDir,
                            onCheckedChange = { onUpdateGlobalSetting { isIsolateGameDir = it } }
                        )
                        SettingSwitchRow(
                            title = "Bỏ qua kiểm tra tệp game",
                            subtitle = "Khởi động nhanh hơn khi đã đầy đủ file",
                            checked = settings.notCheckGame,
                            onCheckedChange = { onUpdateGlobalSetting { isNotCheckGame = it } }
                        )
                        SettingSwitchRow(
                            title = "Bỏ qua kiểm tra JVM",
                            subtitle = "Bỏ kiểm tra phiên bản Java trước khi chạy",
                            checked = settings.notCheckJVM,
                            onCheckedChange = { onUpdateGlobalSetting { isNotCheckJVM = it } }
                        )
                        SettingSwitchRow(
                            title = "Bật log debug",
                            subtitle = "Ghi log chi tiết khi chạy game",
                            checked = settings.debugLog,
                            onCheckedChange = { onUpdateGlobalSetting { isDebugLog = it } }
                        )

                        OutlinedTextField(
                            value = javaArgsDraft,
                            onValueChange = {
                                javaArgsDraft = it
                                onUpdateGlobalSetting { javaArgs = it }
                            },
                            label = { Text("JVM Arguments tùy chỉnh") },
                            placeholder = { Text("-XX:+UseG1GC ...") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
