package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.ConnectionPhase
import com.example.core.model.DiscoveredReceiver
import com.example.core.model.NetworkStatus
import com.example.core.network.ControllerUiState
import com.example.ui.components.AnimatedStatusPill
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.ScreenTopBar
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.DeepPurpleGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ControllerScreen(
    controllerState: ControllerUiState,
    networkStatus: NetworkStatus,
    discoveredReceivers: List<DiscoveredReceiver>,
    isDiscovering: Boolean,
    discoveryError: String?,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onConnectManualOrDiscovered: (host: String, port: Int, peerName: String) -> Unit,
    onCancelConnection: () -> Unit,
    onClearError: () -> Unit,
    onNavigateToRemote: () -> Unit,
    onBack: () -> Unit
) {
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("8765") }

    LaunchedEffect(Unit) {
        onStartDiscovery()
    }

    DisposableEffect(Unit) {
        onDispose { onStopDiscovery() }
    }

    // Navigate automatically to RemoteControlScreen when handshake completes
    LaunchedEffect(controllerState.phase) {
        if (controllerState.phase is ConnectionPhase.Connected) {
            onNavigateToRemote()
        }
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
                    .widthIn(max = 620.dp)
            ) {
                ScreenTopBar(
                    title = "Controller Mode",
                    subtitle = networkStatus.networkLabel,
                    onBack = onBack,
                    trailingContent = {
                        AnimatedStatusPill(
                            label = when (controllerState.phase) {
                                is ConnectionPhase.Connected -> "CONNECTED"
                                is ConnectionPhase.AwaitingApproval -> "PENDING"
                                is ConnectionPhase.Connecting -> "PAIRING"
                                is ConnectionPhase.Reconnecting -> "RETRYING"
                                else -> if (isDiscovering) "SCANNING LAN" else "READY"
                            },
                            accentColor = when (controllerState.phase) {
                                is ConnectionPhase.Connected -> CyberEmerald
                                is ConnectionPhase.AwaitingApproval -> SignalAmber
                                is ConnectionPhase.Error -> AlertRose
                                else -> ElectricViolet
                            },
                            isPulsing = isDiscovering || controllerState.phase is ConnectionPhase.Connecting
                        )
                    }
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Primary QR Scanner CTA Card
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            DeepPurpleGlow.copy(alpha = 0.45f),
                                            CyberBlue.copy(alpha = 0.25f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(listOf(ElectricViolet, NeonCyan)),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .clickable { onOpenQrScanner() }
                                .padding(20.dp)
                                .testTag("open_qr_scanner_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(NeonCyan.copy(alpha = 0.18f))
                                        .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Scan Receiver QR code",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Scan Receiver QR Code",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Opens camera for instant encrypted AES-256-GCM pairing over Wi-Fi or Hotspot.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Active Handshake / Connecting / Approval Progress Card
                    item {
                        AnimatedVisibility(
                            visible = controllerState.phase is ConnectionPhase.Connecting ||
                                controllerState.phase is ConnectionPhase.AwaitingApproval ||
                                controllerState.phase is ConnectionPhase.Reconnecting
                        ) {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColors = listOf(SignalAmber, NeonCyan)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        color = NeonCyan,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when (val phase = controllerState.phase) {
                                                is ConnectionPhase.Connecting -> "Connecting to ${phase.targetLabel}…"
                                                is ConnectionPhase.AwaitingApproval ->
                                                    "Waiting for ${phase.targetName} to accept…"
                                                is ConnectionPhase.Reconnecting ->
                                                    "Reconnecting (${phase.attempt}/${phase.maxAttempts})…"
                                                else -> ""
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = if (controllerState.phase is ConnectionPhase.AwaitingApproval) {
                                                "Tap Accept on the Receiver screen to authorize."
                                            } else {
                                                "Establishing encrypted WebSocket tunnel…"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = onCancelConnection,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("cancel_connect_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cancel connection",
                                            tint = AlertRose
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Error / Cross-Network Guidance Banner
                    if (!controllerState.errorMessage.isNullOrBlank()) {
                        item {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColors = listOf(AlertRose, SignalAmber)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = AlertRose
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Connection Issue",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = AlertRose,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = onClearError,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Dismiss error",
                                                tint = TextMuted
                                            )
                                        }
                                    }
                                    Text(
                                        text = controllerState.errorMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    if (controllerState.isCrossNetworkError) {
                                        Text(
                                            text = "Note: Local WebSockets work offline when both devices share the same Wi-Fi or Personal Hotspot. Cross-network control across separate internet routers requires a secure relay server.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SignalAmber
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Local Network Discovery (mDNS) Section
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Radar,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Nearby Receivers (Local Wi-Fi)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = onStartDiscovery,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("refresh_discovery_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Rescan local network",
                                    tint = NeonCyan
                                )
                            }
                        }
                    }

                    if (!discoveryError.isNullOrBlank()) {
                        item {
                            Text(
                                text = discoveryError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SignalAmber
                            )
                        }
                    }

                    if (discoveredReceivers.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isDiscovering) "Listening for mDNS receivers…" else "No local receivers discovered yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "Open Receiver Mode on another device on the same Wi-Fi or Personal Hotspot, or scan its QR code above.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(discoveredReceivers, key = { it.serviceName }) { receiver ->
                            DiscoveredReceiverRow(
                                receiver = receiver,
                                onConnect = {
                                    onConnectManualOrDiscovered(
                                        receiver.host,
                                        receiver.port,
                                        receiver.deviceName
                                    )
                                }
                            )
                        }
                    }

                    // Direct IP / Hotspot Manual Pairing Card
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lan,
                                        contentDescription = null,
                                        tint = ElectricViolet,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Direct Local IP Connect",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }
                                Text(
                                    text = "Use when connecting directly over Personal Hotspot or when camera QR scan isn't convenient. Receiver will prompt for approval.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = manualHost,
                                        onValueChange = { manualHost = it },
                                        label = { Text("Receiver IP") },
                                        placeholder = { Text("192.168.1.42") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = NeonCyan,
                                            unfocusedBorderColor = GlassBorderSubtle,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(2f)
                                            .testTag("manual_ip_input")
                                    )
                                    OutlinedTextField(
                                        value = manualPort,
                                        onValueChange = { manualPort = it.filter { ch -> ch.isDigit() }.take(5) },
                                        label = { Text("Port") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = NeonCyan,
                                            unfocusedBorderColor = GlassBorderSubtle,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_port_input")
                                    )
                                }

                                Button(
                                    onClick = {
                                        val parsedPort = manualPort.toIntOrNull() ?: 8765
                                        onConnectManualOrDiscovered(manualHost, parsedPort, manualHost)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricViolet,
                                        contentColor = TextPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("manual_connect_button")
                                ) {
                                    Icon(Icons.Default.Router, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Request Local Connection")
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredReceiverRow(
    receiver: DiscoveredReceiver,
    onConnect: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColors = listOf(NeonCyan.copy(alpha = 0.5f), ElectricViolet.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NeonCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CastConnected,
                        contentDescription = null,
                        tint = NeonCyan
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = receiver.deviceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${receiver.host}:${receiver.port} • ${receiver.deviceId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
            }

            OutlinedButton(
                onClick = onConnect,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("connect_discovered_${receiver.deviceId}")
            ) {
                Text("Pair", color = NeonCyan)
            }
        }
    }
}
