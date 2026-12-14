package com.xusu.sshlinkterminal.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xusu.sshlinkterminal.crypto.VaultCrypto
import com.xusu.sshlinkterminal.data.AuthType
import com.xusu.sshlinkterminal.data.ChartWindowRule
import com.xusu.sshlinkterminal.data.ColorBag
import com.xusu.sshlinkterminal.data.GuardStatus
import com.xusu.sshlinkterminal.data.HostProfile
import com.xusu.sshlinkterminal.ssh.LocalPortForward
import com.xusu.sshlinkterminal.data.RttSample
import com.xusu.sshlinkterminal.data.SessionState
import com.xusu.sshlinkterminal.data.SshKeyRecord
import com.xusu.sshlinkterminal.data.UiPreferences
import com.xusu.sshlinkterminal.ssh.SessionUiSnapshot
import com.xusu.sshlinkterminal.ssh.KnownHostKey
import com.xusu.sshlinkterminal.ssh.KnownHostKeyStore
import com.xusu.sshlinkterminal.ui.chart.SshLatencyChart
import com.xusu.sshlinkterminal.ui.components.CurveColorButton
import com.xusu.sshlinkterminal.ui.components.CurveColorDialog
import com.xusu.sshlinkterminal.ui.glass.GuardianControlButton
import com.xusu.sshlinkterminal.ui.glass.NarrowGlassRail
import com.xusu.sshlinkterminal.ui.glass.NarrowRailWidth
import com.xusu.sshlinkterminal.ui.glass.ThreeStateWindowSwitch
import com.xusu.sshlinkterminal.ui.glass.glassHaze
import com.xusu.sshlinkterminal.ui.theme.contrastOnColor
import com.xusu.sshlinkterminal.ui.theme.getDeviceCornerRadius
import com.xusu.sshlinkterminal.ui.theme.getDisplayCutoutTopPadding
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Locale

@Composable
fun DashboardScreen(
    heroBitmap: ImageBitmap?,
    colorBag: ColorBag,
    uiPreferences: UiPreferences,
    timeText: String,
    batteryProgress: Float,
    isCharging: Boolean,
    guardStatus: GuardStatus,
    hosts: List<HostProfile>,
    keys: List<SshKeyRecord>,
    sessions: Map<String, SessionUiSnapshot>,
    rttSamples: List<RttSample>,
    onToggleMenu: () -> Unit,
    onToggleGlass: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenGuardCard: () -> Unit,
    onOpenTerminalScreen: (String?) -> Unit,
    onDisconnectHost: (String) -> Unit,
    onToggleGuardianAll: () -> Unit,
    onSaveHost: (HostProfile) -> Unit,
    onDeleteHost: (String) -> Unit,
    onReadHostKey: (String, Int) -> Result<KnownHostKey?>,
    onForgetHostKey: (String, Int) -> Result<Unit>,
    modifier: Modifier = Modifier
) {
    val hazeState = rememberHazeState()
    var chartWindow by remember { mutableStateOf(ChartWindowRule.MINUTE) }
    var editingHost by remember { mutableStateOf<HostProfile?>(null) }
    var colorEditingHost by remember { mutableStateOf<HostProfile?>(null) }
    var showCreateHost by remember { mutableStateOf(false) }

    val activeSessionsCount = sessions.values.count {
        it.state == SessionState.CONNECTED || it.state == SessionState.AWAITING_OAUTH
    }
    val hasRunningConnections = sessions.values.any {
        it.state == SessionState.CONNECTED ||
            it.state == SessionState.CONNECTING ||
            it.state == SessionState.RECONNECTING ||
            it.state == SessionState.AWAITING_OAUTH ||
            it.state == SessionState.AWAITING_INPUT
    }
    val guardHealthy = guardStatus.notificationsGranted &&
        guardStatus.batteryOptimizationIgnored &&
        guardStatus.shizukuPermissionGranted
    val accentColor = if (colorBag.useM3Color) MaterialTheme.colorScheme.primary else colorBag.vibrant
    val outlineAccent = if (!colorBag.useM3Color && accentColor.luminance() < 0.14f) {
        colorBag.lightMuted
    } else {
        accentColor
    }
    val secondaryColor = if (colorBag.useM3Color) MaterialTheme.colorScheme.secondary else colorBag.muted
    val photoCurveColors = remember(colorBag) { listOf(colorBag.vibrant, colorBag.muted, colorBag.lightMuted) }
    val hostCurveColors = remember(hosts, photoCurveColors) {
        hosts.mapIndexed { index, host ->
            host.id to (host.chartColorArgb?.let { Color(it) } ?: photoCurveColors[index % photoCurveColors.size])
        }.toMap()
    }
    val guardianActive = guardStatus.foregroundServiceRunning || hasRunningConnections

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed Wallpaper Background for Glass Effect
        if (uiPreferences.showWallpaper && heroBitmap != null) {
            Image(
                bitmap = heroBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.25f),
                            0.45f to Color(0xFF090D16).copy(alpha = 0.72f),
                            1f to Color(0xFF090D16).copy(alpha = 0.94f)
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
                    .background(MaterialTheme.colorScheme.background)
            )
        }

        // Main Foreground Content (Narrow Rail + Scrollable Hero & Cards)
        Row(Modifier.fillMaxSize()) {
            NarrowGlassRail(
                timeText = timeText,
                batteryProgress = batteryProgress,
                isCharging = isCharging,
                glassEnabled = uiPreferences.showWallpaper,
                guardHealthy = guardHealthy,
                colorBag = colorBag,
                onToggleMenu = onToggleMenu,
                onToggleGlass = onToggleGlass,
                onOpenTerminal = { onOpenTerminalScreen(null) },
                onOpenGuardCard = onOpenGuardCard
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val cornerRadius = getDeviceCornerRadius()
                val cutoutTop = if (uiPreferences.topComponentPressedDown) getDisplayCutoutTopPadding() else 8.dp
                val isWideLandscape = maxWidth > maxHeight && maxHeight < 580.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(end = 12.dp, bottom = 84.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(Modifier.height(cutoutTop.coerceAtLeast(8.dp)))

                    // Hero Banner Card (Long-press to change wallpaper, inspired by shizuku-ftp)
                    if (!isWideLandscape) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(188.dp)
                                .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius, bottomStart = 24.dp, bottomEnd = 24.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(onLongPress = { onOpenWallpaperPicker() })
                                }
                        ) {
                            if (heroBitmap != null) {
                                Image(
                                    bitmap = heroBitmap,
                                    contentDescription = "长按更换壁纸",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            0.55f to Color(0xFF090D16).copy(alpha = 0.28f),
                                            1f to Color(0xFF090D16).copy(alpha = 0.88f)
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = (if (guardHealthy) Color(0xFF4ADE80) else outlineAccent).copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, (if (guardHealthy) Color(0xFF4ADE80) else outlineAccent).copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = if (guardStatus.watchdogActive) "SHIZUKU 守护已武装" else "LINK TERMINAL",
                                            color = if (guardHealthy) Color(0xFF86EFAC) else outlineAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (activeSessionsCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFF38BDF8).copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "$activeSessionsCount 会话在线",
                                                color = Color(0xFF7DD3FC),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "SSH Link Terminal",
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "长按更换壁纸 · 自动捕捉 OAuth / Tailscale 链接",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    // Guardian Master Control + RTT Monitor Card
                    FrostedGlassCard(
                        hazeState = hazeState,
                        blurRadius = uiPreferences.blurRadius,
                        useGlass = uiPreferences.showWallpaper
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "连接心跳与延迟监控",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val connectedSessions = sessions.values.filter { it.state == SessionState.CONNECTED }
                                    val currentRtts = connectedSessions.mapNotNull { it.lastRttMs }
                                    Text(
                                        text = when {
                                            connectedSessions.isEmpty() -> "已断开 · 灰线表示离线"
                                            currentRtts.isEmpty() -> "${connectedSessions.size} 条在线 · 等待心跳采样"
                                            else -> "${connectedSessions.size} 条在线 · 均值 ${String.format(Locale.US, "%.1f", currentRtts.average())}ms"
                                        },
                                        color = Color(0xFF94A3B8),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                ThreeStateWindowSwitch(
                                    state = chartWindow,
                                    onStateChange = { chartWindow = it },
                                    colorBag = colorBag
                                )
                            }

                            SshLatencyChart(
                                samples = rttSamples,
                                sessions = sessions.values,
                                hostCurveColors = hostCurveColors,
                                windowRule = chartWindow,
                                accentColor = outlineAccent,
                                animateAxisSwitch = uiPreferences.chartAxisAnimation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GuardianControlButton(
                                    isRunning = guardianActive,
                                    activeLabel = "断开所有连接",
                                    inactiveLabel = "开启所有连接",
                                    accentColor = outlineAccent,
                                    onClick = onToggleGuardianAll,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = { onOpenTerminalScreen(null) },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    modifier = Modifier.height(46.dp)
                                ) {
                                    Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("终端", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    // Host Profiles Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SSH 主机列表 (${hosts.size})",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { showCreateHost = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = outlineAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("新增主机", color = outlineAccent)
                        }
                    }

                    hosts.forEach { host ->
                        val hostSessions = sessions.values.filter { it.hostId == host.id }
                        val snap = hostSessions.firstOrNull {
                            it.state == SessionState.CONNECTED || it.state == SessionState.AWAITING_OAUTH
                        } ?: hostSessions.firstOrNull {
                            it.state == SessionState.CONNECTING ||
                                it.state == SessionState.RECONNECTING ||
                                it.state == SessionState.AWAITING_INPUT
                        } ?: hostSessions.firstOrNull()
                        HostProfileCard(
                            host = host,
                            snapshot = snap,
                            sessionCount = hostSessions.size,
                            accentColor = accentColor,
                            curveColor = hostCurveColors.getValue(host.id),
                            hazeState = hazeState,
                            blurRadius = uiPreferences.blurRadius,
                            useGlass = uiPreferences.showWallpaper,
                            onOpenTerminal = { onOpenTerminalScreen(host.id) },
                            onDisconnect = { onDisconnectHost(host.id) },
                            onEdit = { editingHost = host },
                            onPickCurveColor = { colorEditingHost = host },
                            onDelete = { onDeleteHost(host.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateHost = true },
            containerColor = accentColor,
            contentColor = contrastOnColor(accentColor),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(18.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "添加主机")
        }
    }

    if (showCreateHost || editingHost != null) {
        HostEditorDialog(
            initial = editingHost,
            keys = keys,
            defaultCurveColor = editingHost?.let { hostCurveColors.getValue(it.id) }
                ?: photoCurveColors[hosts.size % photoCurveColors.size],
            onReadHostKey = onReadHostKey,
            onForgetHostKey = onForgetHostKey,
            onDismiss = {
                showCreateHost = false
                editingHost = null
            },
            onSave = { saved ->
                onSaveHost(saved)
                showCreateHost = false
                editingHost = null
            }
        )
    }
    colorEditingHost?.let { host ->
        CurveColorDialog(
            initialColor = hostCurveColors.getValue(host.id),
            onDismiss = { colorEditingHost = null },
            onConfirm = { color ->
                onSaveHost(host.copy(chartColorArgb = color.toArgb()))
                colorEditingHost = null
            }
        )
    }
}

@Composable
private fun FrostedGlassCard(
    hazeState: HazeState,
    blurRadius: Float,
    useGlass: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (useGlass) {
                    Modifier.glassHaze(
                        hazeState = hazeState,
                        blurIntensity = blurRadius,
                        darkTint = Color(0xFF0F172A).copy(alpha = 0.56f),
                        darkFallback = Color(0xFF0F172A).copy(alpha = 0.85f)
                    )
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                }
            )
    ) {
        content()
    }
}

@Composable
private fun HostProfileCard(
    host: HostProfile,
    snapshot: SessionUiSnapshot?,
    sessionCount: Int = 0,
    accentColor: Color,
    curveColor: Color,
    hazeState: HazeState,
    blurRadius: Float,
    useGlass: Boolean,
    onOpenTerminal: () -> Unit,
    onDisconnect: () -> Unit,
    onEdit: () -> Unit,
    onPickCurveColor: () -> Unit,
    onDelete: () -> Unit
) {
    val state = snapshot?.state ?: SessionState.IDLE
    val isLive = state == SessionState.CONNECTED || state == SessionState.AWAITING_OAUTH
    val dotColor by animateColorAsState(
        targetValue = when (state) {
            SessionState.CONNECTED -> Color(0xFF4ADE80)
            SessionState.AWAITING_OAUTH, SessionState.AWAITING_INPUT -> Color(0xFF38BDF8)
            SessionState.CONNECTING, SessionState.RECONNECTING -> Color(0xFFFBBF24)
            SessionState.ERROR -> Color(0xFFF87171)
            else -> Color(0xFF64748B)
        },
        label = "hostStateDot"
    )

    FrostedGlassCard(
        hazeState = hazeState,
        blurRadius = blurRadius,
        useGlass = useGlass,
        modifier = Modifier.clickable(onClick = onOpenTerminal)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = host.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${host.username}@${host.host}:${host.port}",
                        color = Color(0xFFCBD5E1),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
                if (sessionCount > 1) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B).copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = "$sessionCount 会话",
                            color = Color(0xFF93C5FD),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = host.tag,
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = snapshot?.statusDetail ?: buildString {
                        append(
                            when (host.authType) {
                                AuthType.PASSWORD -> "已存加密密码"
                                AuthType.PUBLIC_KEY -> "Ed25519/私钥"
                                AuthType.INTERACTIVE_OR_TAILSCALE -> "Tailscale/交互"
                            }
                        )
                        append(" · 心跳 ${host.keepAliveIntervalSec}s")
                    },
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    CurveColorButton(curveColor, onClick = onPickCurveColor)
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "编辑", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                    if (isLive || state == SessionState.RECONNECTING || state == SessionState.CONNECTING) {
                        OutlinedButton(
                            onClick = onDisconnect,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFE57373).copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.size(width = 90.dp, height = 34.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, tint = Color(0xFFE57373), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("断开", color = Color(0xFFE57373), fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onOpenTerminal,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.size(width = 90.dp, height = 34.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("连接", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

private data class HostEditorFields(
    val name: String,
    val host: String,
    val portText: String,
    val username: String,
    val authType: AuthType,
    val selectedKeyId: String?,
    val autoAttach: String,
    val localForwardSpec: String,
    val keepAliveSec: String,
    val autoReconnect: Boolean,
    val pinInDaemon: Boolean,
    val tag: String,
    val chartColorArgb: Int?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostEditorDialog(
    initial: HostProfile?,
    keys: List<SshKeyRecord>,
    defaultCurveColor: Color,
    onReadHostKey: (String, Int) -> Result<KnownHostKey?>,
    onForgetHostKey: (String, Int) -> Result<Unit>,
    onDismiss: () -> Unit,
    onSave: (HostProfile) -> Unit
) {
    val context = LocalContext.current
    val originalFields = remember {
        HostEditorFields(
            name = initial?.name.orEmpty(),
            host = initial?.host.orEmpty(),
            portText = (initial?.port ?: 22).toString(),
            username = initial?.username ?: "root",
            authType = initial?.authType ?: AuthType.PASSWORD,
            selectedKeyId = initial?.keyId ?: keys.firstOrNull()?.id,
            autoAttach = initial?.autoAttachCommand.orEmpty(),
            localForwardSpec = initial?.localForwardSpec.orEmpty(),
            keepAliveSec = (initial?.keepAliveIntervalSec ?: 15).toString(),
            autoReconnect = initial?.autoReconnect ?: true,
            pinInDaemon = initial?.pinInDaemon ?: true,
            tag = initial?.tag ?: "LAN",
            chartColorArgb = initial?.chartColorArgb
        )
    }
    var fields by remember { mutableStateOf(originalFields) }
    val originalPassword = remember { VaultCrypto.decrypt(initial?.encryptedPassword) }
    var password by remember { mutableStateOf(originalPassword) }
    var keyMenuExpanded by remember { mutableStateOf(false) }
    var showCurveColorPicker by remember { mutableStateOf(false) }
    var hostKeyRevision by remember { mutableStateOf(0) }
    var forgettingHostKey by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val host = fields.host
    val portText = fields.portText
    var hostKeyActionError by remember(host, portText) { mutableStateOf<String?>(null) }
    val enteredPort = portText.toIntOrNull()
    val validEndpoint = host.isNotBlank() && enteredPort != null && enteredPort in 1..65535
    val forwardingOnly = fields.localForwardSpec.isNotBlank()
    val invalidForward = forwardingOnly && LocalPortForward.parse(fields.localForwardSpec) == null
    val savedHostKey = remember(host, portText, hostKeyRevision) {
        if (validEndpoint) onReadHostKey(host, enteredPort) else Result.success(null)
    }
    val dismissEditor = {
        if (fields != originalFields || password != originalPassword) {
            Toast.makeText(context, "修改未保存", Toast.LENGTH_SHORT).show()
        }
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = dismissEditor,
        title = { Text(if (initial == null) "新建 SSH 主机" else "编辑 SSH 主机") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fields.name,
                    onValueChange = { fields = fields.copy(name = it) },
                    label = { Text("别名（如：家用服务器）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("曲线颜色", modifier = Modifier.weight(1f))
                    CurveColorButton(
                        color = fields.chartColorArgb?.let { Color(it) } ?: defaultCurveColor,
                        onClick = { showCurveColorPicker = true }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { fields = fields.copy(host = it) },
                        label = { Text("主机 IP / Tailscale 域名") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { fields = fields.copy(portText = it.filter(Char::isDigit)) },
                        label = { Text("端口") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = fields.username,
                    onValueChange = { fields = fields.copy(username = it) },
                    label = { Text("用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("服务器身份", style = MaterialTheme.typography.labelMedium)
                val knownKey = savedHostKey.getOrNull()
                Text(
                    text = when {
                        savedHostKey.isFailure -> savedHostKey.exceptionOrNull()?.message.orEmpty()
                        knownKey != null -> "${knownKey.algorithm}\n${knownKey.fingerprintSha256}"
                        else -> "此地址尚未保存主机指纹，首次连接时需要确认"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                if ((knownKey != null || savedHostKey.isFailure) && validEndpoint) {
                    TextButton(
                        onClick = { forgettingHostKey = host.trim() to enteredPort }
                    ) { Text("清除旧指纹并重新核对") }
                }
                hostKeyActionError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Text("标签", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("LAN", "Tailscale", "Prod", "Lab").forEach { option ->
                        FilterChip(
                            selected = fields.tag == option,
                            onClick = { fields = fields.copy(tag = option) },
                            label = { Text(option) }
                        )
                    }
                }

                Text("认证方式", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = fields.authType == AuthType.PASSWORD,
                        onClick = { fields = fields.copy(authType = AuthType.PASSWORD) },
                        label = { Text("加密保存密码") }
                    )
                    FilterChip(
                        selected = fields.authType == AuthType.PUBLIC_KEY,
                        onClick = { fields = fields.copy(authType = AuthType.PUBLIC_KEY) },
                        label = { Text("SSH 私钥") }
                    )
                    FilterChip(
                        selected = fields.authType == AuthType.INTERACTIVE_OR_TAILSCALE,
                        onClick = { fields = fields.copy(authType = AuthType.INTERACTIVE_OR_TAILSCALE) },
                        label = { Text("Tailscale / 交互") }
                    )
                }

                if (fields.authType != AuthType.PUBLIC_KEY) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("登录密码（Keystore AES-GCM 加密保存）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (fields.authType == AuthType.PUBLIC_KEY) {
                    if (keys.isEmpty()) {
                        Text(
                            "尚未创建密钥，请先在侧栏「SSH 密钥库」生成 Ed25519 密钥",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = keyMenuExpanded,
                            onExpandedChange = { keyMenuExpanded = !keyMenuExpanded }
                        ) {
                            val selectedName = keys.firstOrNull { it.id == fields.selectedKeyId }?.name ?: "选择私钥"
                            OutlinedTextField(
                                value = selectedName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("选择私钥") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = keyMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = keyMenuExpanded,
                                onDismissRequest = { keyMenuExpanded = false }
                            ) {
                                keys.forEach { key ->
                                    DropdownMenuItem(
                                        text = { Text("${key.name} (${key.algorithm})") },
                                        onClick = {
                                            fields = fields.copy(selectedKeyId = key.id)
                                            keyMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = fields.localForwardSpec,
                    onValueChange = { fields = fields.copy(localForwardSpec = it) },
                    label = { Text("本地端口转发（可选）") },
                    placeholder = { Text("18765:127.0.0.1:8765") },
                    supportingText = {
                        Text(if (invalidForward) "格式为手机端口:目标地址:目标端口，手机端口须为 1024–65535"
                        else "主会话仅转发端口，New Session 打开终端；重新连接后生效")
                    },
                    isError = invalidForward,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fields.autoAttach,
                    onValueChange = { fields = fields.copy(autoAttach = it) },
                    label = { Text("登录后自动附着命令（可选）") },
                    placeholder = { Text("留空则直接进入默认 Shell；Linux 可填 tmux") },
                    enabled = !forwardingOnly,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = fields.autoAttach.trim() == "tmux new-session -A -s main",
                        onClick = { fields = fields.copy(autoAttach = "tmux new-session -A -s main") },
                        enabled = !forwardingOnly,
                        label = { Text("填入 Linux tmux") }
                    )
                    if (fields.autoAttach.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = { fields = fields.copy(autoAttach = "") },
                            enabled = !forwardingOnly,
                            label = { Text("清空") }
                        )
                    }
                }
                OutlinedTextField(
                    value = fields.keepAliveSec,
                    onValueChange = { fields = fields.copy(keepAliveSec = it.filter(Char::isDigit)) },
                    label = { Text("KeepAlive 心跳间隔 (秒)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = fields.autoReconnect, onCheckedChange = { fields = fields.copy(autoReconnect = it) })
                    Text("断线/切网自动重连", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = fields.pinInDaemon, onCheckedChange = { fields = fields.copy(pinInDaemon = it) })
                    Text("在守护进程/开机恢复时常驻保活", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            ButtonTextAction(
                text = "保存",
                enabled = host.isNotBlank() && fields.username.isNotBlank() && !invalidForward,
                onClick = {
                    val finalProfile = HostProfile(
                        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                        name = fields.name.trim().ifBlank { host.trim() },
                        host = host.trim(),
                        port = (portText.toIntOrNull() ?: 22).coerceIn(1, 65535),
                        username = fields.username.trim(),
                        authType = fields.authType,
                        encryptedPassword = password.takeIf { it.isNotEmpty() }?.let { VaultCrypto.encrypt(it) },
                        keyId = if (fields.authType == AuthType.PUBLIC_KEY) fields.selectedKeyId else initial?.keyId,
                        autoAttachCommand = fields.autoAttach.trim(),
                        keepAliveIntervalSec = (fields.keepAliveSec.toIntOrNull() ?: 15).coerceIn(5, 120),
                        autoReconnect = fields.autoReconnect,
                        pinInDaemon = fields.pinInDaemon,
                        tag = fields.tag,
                        localForwardSpec = fields.localForwardSpec.trim(),
                        chartColorArgb = fields.chartColorArgb
                    )
                    onSave(finalProfile)
                }
            )
        },
        dismissButton = {
            TextButton(onClick = dismissEditor) { Text("取消") }
        }
    )

    if (showCurveColorPicker) {
        CurveColorDialog(
            initialColor = fields.chartColorArgb?.let { Color(it) } ?: defaultCurveColor,
            onDismiss = { showCurveColorPicker = false },
            onConfirm = { color ->
                fields = fields.copy(chartColorArgb = color.toArgb())
                showCurveColorPicker = false
            }
        )
    }

    forgettingHostKey?.let { (targetHost, targetPort) ->
        AlertDialog(
            onDismissRequest = { forgettingHostKey = null },
            title = { Text("清除已保存的主机指纹？") },
            text = {
                Text(
                    "地址：${KnownHostKeyStore.endpoint(targetHost, targetPort)}\n\n" +
                        "该地址的会话会断开，下次连接需要重新确认指纹。" +
                        "请先通过可信渠道核对服务器是否确实更换了密钥。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onForgetHostKey(targetHost, targetPort).fold(
                        onSuccess = { hostKeyRevision++; hostKeyActionError = null },
                        onFailure = { hostKeyActionError = it.message }
                    )
                    forgettingHostKey = null
                }) { Text("清除并重新核对") }
            },
            dismissButton = {
                TextButton(onClick = { forgettingHostKey = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun ButtonTextAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) { Text(text) }
}
