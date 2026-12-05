package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.ConnectedControllerInfo
import com.example.core.model.ConnectionPhase
import com.example.core.model.NetworkStatus
import com.example.core.model.PendingApprovalRequest
import com.example.core.model.ReceivedCommandEvent
import com.example.core.model.ReceiverMediaState
import com.example.core.network.ReceiverUiState
import com.example.ui.components.AnimatedStatusPill
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.ScreenTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReceiverScreen(
    uiState: ReceiverUiState,
    networkStatus: NetworkStatus,
    onStartReceiver: () -> Unit,
    onStopReceiver: () -> Unit,
    onRotateCredentials: () -> Unit,
    onToggleRequireApproval: (Boolean) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onRejectRequest: (String) -> Unit,
    onDisconnectController: (String) -> Unit,
    onDisconnectAll: () -> Unit,
    onClearLogs: () -> Unit,
    onExpandQr: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) {
        onStartReceiver()
    }

    val statusText = when {
        uiState.pendingApprovals.isNotEmpty() -> "Approval Required (${uiState.pendingApprovals.size})"
        uiState.connectedControllers.isNotEmpty() ->
            "Connected (${uiState.connectedControllers.size} Controller)"
        uiState.isRunning -> "Waiting for Controller…"
        else -> "Receiver Offline"
    }

    val statusColor = when {
        uiState.pendingApprovals.isNotEmpty() -> SignalAmber
        uiState.connectedControllers.isNotEmpty() -> CyberEmerald
        uiState.isRunning -> NeonCyan
        else -> AlertRose
    }

    CosmicBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                ScreenTopBar(
                    title = "Receiver Mode",
                    subtitle = "ID: ${uiState.deviceId} • Port ${uiState.port}",
                    onBack = onBack,
                    trailingContent = {
                        AnimatedStatusPill(
                            label = if (uiState.connectedControllers.isNotEmpty()) "PAIRED" else "LISTENING",
                            accentColor = statusColor,
                            isPulsing = uiState.isRunning
                        )
                    }
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Status + Security Mode Card
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColors = listOf(statusColor.copy(alpha = 0.65f), GlassBorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = statusColor,
                                            modifier = Modifier.testTag("receiver_status_text")
                                        )
                                        Text(
                                            text = networkStatus.networkLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }

                                    if (uiState.connectedControllers.isNotEmpty()) {
                                        Button(
                                            onClick = onDisconnectAll,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AlertRose.copy(alpha = 0.22f),
                                                contentColor = AlertRose
                                            ),
                                            modifier = Modifier.testTag("receiver_disconnect_all_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LinkOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Disconnect")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                if (uiState.isRunning) onStopReceiver() else onStartReceiver()
                                            },
                                            modifier = Modifier.testTag("receiver_toggle_listen_button")
                                        ) {
                                            Text(
                                                text = if (uiState.isRunning) "Stop" else "Start",
                                                color = NeonCyan
                                            )
                                        }
                                    }
                                }

                                if (uiState.errorMessage != null) {
                                    Text(
                                        text = uiState.errorMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AlertRose
                                    )
                                }

                                // Permission-based connection toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x55060914))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Security,
                                            contentDescription = null,
                                            tint = NeonCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Require Approval Prompt",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = "Verify incoming controllers before granting control",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = uiState.requireApproval,
                                        onCheckedChange = onToggleRequireApproval,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBg,
                                            checkedTrackColor = NeonCyan
                                        ),
                                        modifier = Modifier.testTag("require_approval_switch")
                                    )
                                }
                            }
                        }
                    }

                    // Pending Connection Requests (Permission-based)
                    if (uiState.pendingApprovals.isNotEmpty()) {
                        items(uiState.pendingApprovals, key = { it.connectionId }) { request ->
                            PendingApprovalCard(
                                request = request,
                                onAccept = { onAcceptRequest(request.connectionId) },
                                onReject = { onRejectRequest(request.connectionId) }
                            )
                        }
                    }

                    // Connected Controllers Info
                    if (uiState.connectedControllers.isNotEmpty()) {
                        items(uiState.connectedControllers, key = { it.connectionId }) { controller ->
                            ConnectedControllerCard(
                                controller = controller,
                                onDisconnect = { onDisconnectController(controller.connectionId) }
                            )
                        }
                    }

                    // QR Pairing Generator Card (always accessible while waiting or adding)
                    item {
                        QRPairingCard(
                            qrBitmap = uiState.qrBitmap,
                            deviceId = uiState.deviceId,
                            networkStatus = networkStatus,
                            port = uiState.port,
                            credentials = uiState.credentials,
                            onRotateCredentials = onRotateCredentials,
                            onExpandFullscreen = onExpandQr
                        )
                    }

                    // Live Receiver Target HUD (reacts to directional/media commands)
                    item {
                        ReceiverInteractiveHudCard(mediaState = uiState.mediaState)
                    }

                    // Incoming Commands Log Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Incoming Commands (${uiState.incomingCommands.size})",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                            }
                            if (uiState.incomingCommands.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearLogs,
                                    modifier = Modifier.testTag("clear_logs_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear", color = TextSecondary)
                                }
                            }
                        }
                    }

                    if (uiState.incomingCommands.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No commands received yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "Pair a Controller via QR scan or Local Discovery to view real-time encrypted commands here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(uiState.incomingCommands, key = { it.id + it.timestampMillis }) { event ->
                            CommandLogRow(event = event)
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PendingApprovalCard(
    request: PendingApprovalRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColors = listOf(SignalAmber, ElectricViolet)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedStatusPill(
                    label = "INCOMING REQUEST",
                    accentColor = SignalAmber,
                    isPulsing = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = request.authMode.replace("_", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Column {
                Text(
                    text = request.deviceName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "${request.deviceId} • ${request.ipAddress}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reject_controller_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = AlertRose)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Decline", color = AlertRose)
                }

                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberEmerald,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("accept_controller_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Accept")
                }
            }
        }
    }
}

@Composable
private fun ConnectedControllerCard(
    controller: ConnectedControllerInfo,
    onDisconnect: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColors = listOf(CyberEmerald, NeonCyan)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = CyberEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = controller.deviceName,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "${controller.deviceId} • ${controller.ipAddress}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                Text(
                    text = "${controller.commandCount} encrypted commands processed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onDisconnect,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AlertRose.copy(alpha = 0.16f))
                    .testTag("disconnect_controller_${controller.connectionId}")
            ) {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = "Disconnect ${controller.deviceName}",
                    tint = AlertRose
                )
            }
        }
    }
}

@Composable
private fun ReceiverInteractiveHudCard(mediaState: ReceiverMediaState) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColors = listOf(ElectricViolet.copy(alpha = 0.55f), NeonCyan.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Live Receiver Target HUD",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = mediaState.lastAction,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (mediaState.isPlaying) CyberEmerald.copy(alpha = 0.16f)
                            else SignalAmber.copy(alpha = 0.16f)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = null,
                            tint = if (mediaState.isPlaying) CyberEmerald else SignalAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (mediaState.isPlaying) "PLAYING" else "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mediaState.isPlaying) CyberEmerald else SignalAmber
                        )
                    }
                }
            }

            // 3x3 Focus Navigation Grid reacting to UP/DOWN/LEFT/RIGHT/OK
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0..2) {
                            val isFocused = mediaState.cursorX == col && mediaState.cursorY == row
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isFocused) NeonCyan.copy(alpha = 0.24f)
                                        else DeepNavySurface.copy(alpha = 0.8f)
                                    )
                                    .border(
                                        width = if (isFocused) 1.5.dp else 1.dp,
                                        color = if (isFocused) NeonCyan else GlassBorderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFocused) "ACTIVE" else "${col + 1},${row + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFocused) NeonCyan else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Volume Meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (mediaState.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Receiver volume",
                    tint = if (mediaState.isMuted) AlertRose else NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                LinearProgressIndicator(
                    progress = { if (mediaState.isMuted) 0f else mediaState.volumePercent / 100f },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(CircleShape),
                    color = if (mediaState.isMuted) AlertRose else NeonCyan,
                    trackColor = DeepNavySurface
                )
                Text(
                    text = if (mediaState.isMuted) "MUTED" else "${mediaState.volumePercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun CommandLogRow(event: ReceivedCommandEvent) {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val timeStr = formatter.format(Date(event.timestampMillis))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeepNavySurface.copy(alpha = 0.85f))
            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonCyan.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = event.commandCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = event.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "From ${event.senderName} (${event.senderIp})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = timeStr,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = "AES-GCM",
                style = MaterialTheme.typography.labelSmall,
                color = CyberEmerald
            )
        }
    }
}
