package com.zalithfcl.ui.screens

import com.zalithfcl.ui.i18n.tr

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mio.data.Renderer
import com.mio.skin.IdleAnimation
import com.mio.skin.SkinRenderer
import com.mio.skin.SkinTextureLoader
import com.mio.skin.SkinViewer
import com.tungsten.fcl.game.TexturesLoader
import com.tungsten.fclcore.util.platform.MemoryUtils
import com.zalithfcl.bridge.AccountSummary
import com.zalithfcl.bridge.RuntimeSettingsSnapshot
import com.zalithfcl.bridge.VersionSummary
import com.zalithfcl.ui.theme.ActionMenuSide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val ContentWeight = 7f
private const val ActionMenuWeight = 3f

/**
 * Mirrors Zalith Launcher 2's iconic 7:3 LauncherScreen split:
 * - 70%: Scrollable HomeGrid Bento cards (Hero card, pinned quick-launch versions, RAM card, shortcuts)
 * - 30%: Single full-height docked ActionMenu card (Account row, Selected Version + gear, Renderer pill, CHƠI NGAY)
 * Dock side follows ActionMenuSide (LEFT / RIGHT).
 */
@Composable
fun HomeScreen(
    dockedSide: ActionMenuSide,
    selectedProfileName: String,
    selectedVersion: String?,
    selectedAccount: AccountSummary?,
    versions: List<VersionSummary>,
    renderers: List<Renderer>,
    settings: RuntimeSettingsSnapshot,
    rendererLabel: String,
    dataRootPath: String,
    onSelectVersion: (String) -> Unit,
    onSelectRenderer: (String) -> Unit,
    onLaunch: () -> Unit,
    onLaunchVersion: (String) -> Unit,
    onOpenVersionSettings: (String) -> Unit,
    onOpenVersions: () -> Unit,
    onOpenDownload: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenControllerEditor: () -> Unit,
    isRendererConfigurable: (Renderer) -> Boolean = { false },
    onConfigureRenderer: (Renderer) -> Unit = {},
    onOpenRendererAdvanced: () -> Unit = {},
    isHorizonSupported: Boolean = false,
    horizonGameVersion: String = "26.3",
    horizonBackend: String = "vulkan",
    onSetHorizonBackend: (String) -> Unit = {},
    onLaunchHorizon: () -> Unit = {}
) {
    var showRendererDialog by remember { mutableStateOf(false) }

    val contentGrid: @Composable (Modifier) -> Unit = { mod ->
        HomeGridContent(
            modifier = mod,
            selectedProfileName = selectedProfileName,
            selectedVersion = selectedVersion,
            versions = versions,
            settings = settings,
            rendererLabel = rendererLabel,
            dataRootPath = dataRootPath,
            onSelectVersion = onSelectVersion,
            onLaunchVersion = onLaunchVersion,
            onOpenVersionSettings = onOpenVersionSettings,
            onOpenDownload = onOpenDownload,
            onOpenMultiplayer = onOpenMultiplayer,
            onOpenControllerEditor = onOpenControllerEditor,
            onOpenSettings = onOpenSettings,
            isHorizonSupported = isHorizonSupported,
            horizonGameVersion = horizonGameVersion,
            horizonBackend = horizonBackend,
            onSetHorizonBackend = onSetHorizonBackend,
            onLaunchHorizon = onLaunchHorizon
        )
    }

    val actionMenu: @Composable (Modifier) -> Unit = { mod ->
        DockedActionMenu(
            modifier = mod,
            selectedVersion = selectedVersion,
            selectedVersionSummary = versions.firstOrNull { it.id == selectedVersion },
            selectedAccount = selectedAccount,
            rendererLabel = rendererLabel,
            javaName = settings.javaName,
            onOpenAccounts = onOpenAccounts,
            onOpenVersions = onOpenVersions,
            onOpenVersionSettings = {
                if (!selectedVersion.isNullOrBlank()) onOpenVersionSettings(selectedVersion)
                else onOpenVersions()
            },
            onPickRenderer = { showRendererDialog = true },
            onLaunch = onLaunch
        )
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (dockedSide == ActionMenuSide.LEFT) {
            actionMenu(Modifier.weight(ActionMenuWeight).fillMaxHeight())
            contentGrid(Modifier.weight(ContentWeight).fillMaxHeight())
        } else {
            contentGrid(Modifier.weight(ContentWeight).fillMaxHeight())
            actionMenu(Modifier.weight(ActionMenuWeight).fillMaxHeight())
        }
    }

    if (showRendererDialog) {
        AlertDialog(
            onDismissRequest = { showRendererDialog = false },
            title = { Text(tr("Chọn Renderer (FCL)", "Select Renderer (FCL)")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    renderers.forEach { renderer ->
                        val active = renderer.id == settings.rendererId
                        val configurable = isRendererConfigurable(renderer)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectRenderer(renderer.id)
                                    showRendererDialog = false
                                },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = if (configurable) 4.dp else 14.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = renderer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (configurable) {
                                    IconButton(onClick = { onConfigureRenderer(renderer) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = tr("Cài đặt ${renderer.name}", "Configure ${renderer.name}"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onOpenRendererAdvanced) { Text(tr("Nâng cao", "Advanced")) }
            },
            confirmButton = {
                TextButton(onClick = { showRendererDialog = false }) { Text(tr("Đóng", "Close")) }
            }
        )
    }
}

@Composable
private fun DockedActionMenu(
    modifier: Modifier = Modifier,
    selectedVersion: String?,
    selectedVersionSummary: VersionSummary? = null,
    selectedAccount: AccountSummary?,
    rendererLabel: String,
    javaName: String,
    onOpenAccounts: () -> Unit,
    onOpenVersions: () -> Unit,
    onOpenVersionSettings: () -> Unit,
    onPickRenderer: () -> Unit,
    onLaunch: () -> Unit
) {
    val context = LocalContext.current
    val skinRenderer = remember(context) {
        SkinRenderer(context).apply {
            playAnimation(IdleAnimation())
        }
    }
    val textureLoader = remember(skinRenderer) { SkinTextureLoader(skinRenderer) }
    val skinViewer = remember(context, skinRenderer) {
        SkinViewer(context).apply {
            setRenderer(skinRenderer, context.resources.displayMetrics.density)
        }
    }

    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(selectedAccount?.id, selectedAccount?.raw, selectedAccount?.skinRevision) {
        textureLoader.load(selectedAccount?.raw, true)
        avatarBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val acc = selectedAccount?.raw ?: return@runCatching null
                val skin = TexturesLoader.loadSkinAndCape(acc).skin() ?: return@runCatching null
                TexturesLoader.toAvatar(skin, 96)
            }.getOrNull()
        }
    }

    DisposableEffect(skinViewer, textureLoader) {
        skinViewer.onResume()
        onDispose {
            skinViewer.onPause()
            textureLoader.release()
        }
    }

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Upper area: interactive 3D Minecraft Skin Model (Zalith2 style)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { skinViewer },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Bottom-right compact card: Account + Version + Circular Play Button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Account Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAccounts)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = avatarBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = selectedAccount?.username,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.None
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedAccount?.username ?: tr("Thêm tài khoản", "Add account"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedAccount?.typeLabel ?: tr("Tài khoản offline", "Offline account"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Selected Version + Gear + Renderer + Circular Play Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Version icon with clickable gear badge for version settings
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clickable(onClick = onOpenVersionSettings),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = tr("Cài đặt phiên bản", "Version settings"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    // Version name & MC/Renderer subtitle
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenVersions)
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = selectedVersion ?: tr("Chọn phiên bản", "Select version"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val mcVer = selectedVersionSummary?.gameVersion?.takeIf { it.isNotBlank() }
                            if (mcVer != null) {
                                Text(
                                    text = "$mcVer ·",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = rendererLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = onPickRenderer)
                            )
                        }
                    }

                    // Circular Play Button (Zalith2 signature)
                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onLaunch),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 2.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = tr("Chơi ngay", "Play now"),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGridContent(
    modifier: Modifier = Modifier,
    selectedProfileName: String,
    selectedVersion: String?,
    versions: List<VersionSummary>,
    settings: RuntimeSettingsSnapshot,
    rendererLabel: String,
    dataRootPath: String,
    onSelectVersion: (String) -> Unit,
    onLaunchVersion: (String) -> Unit,
    onOpenVersionSettings: (String) -> Unit,
    onOpenDownload: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenControllerEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    isHorizonSupported: Boolean = false,
    horizonGameVersion: String = "26.3",
    horizonBackend: String = "vulkan",
    onSetHorizonBackend: (String) -> Unit = {},
    onLaunchHorizon: () -> Unit = {}
) {
    val pinnedVersions = versions.take(4)

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Banner Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = tr("FCL • Giao diện Zalith 2", "FCL • Zalith 2 UI"),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = selectedVersion ?: tr("Chưa cài phiên bản Minecraft", "No Minecraft version installed"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isHorizonSupported) {
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.clickable {
                                onSetHorizonBackend(if (horizonBackend == "gl") "vulkan" else "gl")
                            }
                        ) {
                            Text(
                                text = if (horizonBackend == "gl") "OpenGL" else "Vulkan",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = onLaunchHorizon,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Horizon Rust", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip(Icons.Rounded.Speed, rendererLabel, Modifier.weight(1f))
                    StatusChip(
                        Icons.Rounded.Memory,
                        if (settings.autoMemory) "RAM Auto" else "${settings.maxMemoryMb} MB",
                        Modifier.weight(1f)
                    )
                    StatusChip(Icons.Rounded.Layers, tr("${versions.size} bản", "${versions.size} versions"), Modifier.weight(0.75f))
                }
            }
        }

        // HomeGrid Telemetry Card (Live device RAM used / available + selected version game dir)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            val context = LocalContext.current
            var usedMb by remember { mutableIntStateOf(runCatching { MemoryUtils.getUsedDeviceMemory(context) }.getOrDefault(0)) }
            var freeMb by remember { mutableIntStateOf(runCatching { MemoryUtils.getFreeDeviceMemory(context) }.getOrDefault(settings.totalMemoryMb)) }
            var totalMb by remember { mutableIntStateOf(runCatching { MemoryUtils.getTotalDeviceMemory(context) }.getOrDefault(settings.totalMemoryMb)) }

            LaunchedEffect(Unit) {
                while (true) {
                    usedMb = runCatching { MemoryUtils.getUsedDeviceMemory(context) }.getOrDefault(usedMb)
                    freeMb = runCatching { MemoryUtils.getFreeDeviceMemory(context) }.getOrDefault(freeMb)
                    totalMb = runCatching { MemoryUtils.getTotalDeviceMemory(context) }.getOrDefault(totalMb)
                    delay(2000L)
                }
            }

            val ramRatio = if (totalMb > 0) {
                (usedMb.toFloat() / totalMb.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("RAM đã sử dụng / khả dụng", "RAM used / available"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$usedMb / $freeMb MB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { ramRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                    )
                    Text(
                        text = dataRootPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // HomeGrid Pinned Version Cards
        if (pinnedVersions.isNotEmpty()) {
            Text(
                text = tr("Phiên bản ghim nhanh", "Pinned versions"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            pinnedVersions.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { ver ->
                        VersionHomeCard(
                            version = ver,
                            onSelect = { onSelectVersion(ver.id) },
                            onSettings = { onOpenVersionSettings(ver.id) },
                            onPlay = { onLaunchVersion(ver.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // HomeGrid Quick Tiles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickTile(tr("Tải Game / Mod", "Download"), "FCL & Modrinth", Icons.Rounded.Download, onOpenDownload, Modifier.weight(1f).fillMaxHeight())
            if (isHorizonSupported) {
                QuickTile("Horizon Rust", "MC $horizonGameVersion Native", Icons.Rounded.Bolt, onLaunchHorizon, Modifier.weight(1f).fillMaxHeight())
            }
            QuickTile(tr("Chơi chung", "Multiplayer"), "Terracotta", Icons.Rounded.Groups, onOpenMultiplayer, Modifier.weight(1f).fillMaxHeight())
            QuickTile(tr("Nút bấm ảo", "Controls"), "Layout FCL", Icons.Rounded.Gamepad, onOpenControllerEditor, Modifier.weight(1f).fillMaxHeight())
            QuickTile("FCL Settings", tr("Cài đặt sâu", "Core settings"), Icons.Rounded.Tune, onOpenSettings, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun VersionHomeCard(
    version: VersionSummary,
    onSelect: () -> Unit,
    onSettings: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onSelect),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (version.isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (version.isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Layers,
                contentDescription = null,
                tint = if (version.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = version.id,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "MC ${version.gameVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = tr("Cài đặt", "Settings"),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = tr("Chơi", "Play"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(11.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
