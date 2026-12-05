package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.AccentTone
import com.example.core.model.ConnectionPhase
import com.example.core.model.CustomButtonConfig
import com.example.core.model.RemoteCommandType
import com.example.core.network.ControllerUiState
import com.example.ui.components.AnimatedStatusPill
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonTactileTile
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.toColor
import com.example.ui.theme.AlertRose
import com.example.ui.theme.CyberBlue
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteControlScreen(
    controllerState: ControllerUiState,
    customButtons: List<CustomButtonConfig>,
    onSendCommand: (code: String, label: String) -> Unit,
    onAddCustomButton: (label: String, commandCode: String, iconKey: String, accentTone: AccentTone) -> Unit,
    onRemoveCustomButton: (id: String) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }
    var isEditingCustomButtons by remember { mutableStateOf(false) }

    val isConnected = controllerState.phase is ConnectionPhase.Connected
    val isReconnecting = controllerState.phase is ConnectionPhase.Reconnecting

    fun triggerCommand(code: String, label: String) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onSendCommand(code, label)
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
                    .widthIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                ScreenTopBar(
                    title = controllerState.targetPeerName.ifBlank { "Remote Deck" },
                    subtitle = "${controllerState.targetHost}:${controllerState.targetPort}",
                    onBack = onBack,
                    trailingContent = {
                        IconButton(
                            onClick = {
                                onDisconnect()
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(AlertRose.copy(alpha = 0.16f))
                                .border(1.dp, AlertRose.copy(alpha = 0.55f), CircleShape)
                                .testTag("remote_disconnect_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = "Disconnect from receiver",
                                tint = AlertRose
                            )
                        }
                    }
                )

                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Connected Successfully & Encryption Telemetry Card
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColors = listOf(
                            if (isConnected) CyberEmerald else SignalAmber,
                            NeonCyan.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isConnected) CyberEmerald else SignalAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when (val phase = controllerState.phase) {
                                            is ConnectionPhase.Connected -> "Connected Successfully"
                                            is ConnectionPhase.Reconnecting ->
                                                "Reconnecting (${phase.attempt}/${phase.maxAttempts})…"
                                            is ConnectionPhase.Error -> "Disconnected"
                                            else -> "Session Inactive"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isConnected) CyberEmerald else SignalAmber,
                                        modifier = Modifier.testTag("connected_status_banner")
                                    )
                                }

                                AnimatedStatusPill(
                                    label = controllerState.latencyMs?.let { "${it}ms" } ?: "AES-GCM",
                                    accentColor = if (isConnected) NeonCyan else SignalAmber,
                                    isPulsing = isConnected || isReconnecting
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = controllerState.lastCommandStatus
                                            ?: "Encrypted tunnel ready • ${controllerState.totalCommandsSent} sent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Auto-Retry",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = controllerState.autoReconnect,
                                        onCheckedChange = onToggleAutoReconnect,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBg,
                                            checkedTrackColor = NeonCyan
                                        ),
                                        modifier = Modifier.testTag("auto_reconnect_switch")
                                    )
                                }
                            }

                            AnimatedVisibility(visible = !controllerState.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = controllerState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlertRose
                                )
                            }
                        }
                    }

                    // Futuristic Directional Pad (UP, DOWN, LEFT, RIGHT, OK)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColors = listOf(NeonCyan.copy(alpha = 0.45f), ElectricViolet.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "NAVIGATION PAD",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )

                            // UP
                            NeonTactileTile(
                                onClick = {
                                    triggerCommand(
                                        RemoteCommandType.UP.code,
                                        RemoteCommandType.UP.defaultLabel
                                    )
                                },
                                accentColor = NeonCyan,
                                enabled = isConnected,
                                testTag = "remote_btn_up",
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(58.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Navigate Up",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            // LEFT - OK - RIGHT
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                NeonTactileTile(
                                    onClick = {
                                        triggerCommand(
                                            RemoteCommandType.LEFT.code,
                                            RemoteCommandType.LEFT.defaultLabel
                                        )
                                    },
                                    accentColor = NeonCyan,
                                    enabled = isConnected,
                                    testTag = "remote_btn_left",
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(82.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowLeft,
                                        contentDescription = "Navigate Left",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }

                                // Center OK / SELECT
                                NeonTactileTile(
                                    onClick = {
                                        triggerCommand(
                                            RemoteCommandType.OK.code,
                                            RemoteCommandType.OK.defaultLabel
                                        )
                                    },
                                    accentColor = ElectricViolet,
                                    shape = CircleShape,
                                    enabled = isConnected,
                                    testTag = "remote_btn_ok",
                                    modifier = Modifier.size(96.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "OK",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "SELECT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan
                                        )
                                    }
                                }

                                NeonTactileTile(
                                    onClick = {
                                        triggerCommand(
                                            RemoteCommandType.RIGHT.code,
                                            RemoteCommandType.RIGHT.defaultLabel
                                        )
                                    },
                                    accentColor = NeonCyan,
                                    enabled = isConnected,
                                    testTag = "remote_btn_right",
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(82.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowRight,
                                        contentDescription = "Navigate Right",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            // DOWN
                            NeonTactileTile(
                                onClick = {
                                    triggerCommand(
                                        RemoteCommandType.DOWN.code,
                                        RemoteCommandType.DOWN.defaultLabel
                                    )
                                },
                                accentColor = NeonCyan,
                                enabled = isConnected,
                                testTag = "remote_btn_down",
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(58.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Navigate Down",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    // System + Media Deck (BACK, HOME, PLAY/PAUSE, VOL+, VOL-)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NeonTactileTile(
                            onClick = {
                                triggerCommand(
                                    RemoteCommandType.BACK.code,
                                    RemoteCommandType.BACK.defaultLabel
                                )
                            },
                            accentColor = ElectricViolet,
                            enabled = isConnected,
                            testTag = "remote_btn_back",
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Back", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                        }

                        NeonTactileTile(
                            onClick = {
                                triggerCommand(
                                    RemoteCommandType.HOME.code,
                                    RemoteCommandType.HOME.defaultLabel
                                )
                            },
                            accentColor = NeonCyan,
                            enabled = isConnected,
                            testTag = "remote_btn_home",
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = "Home",
                                    tint = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Home", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                        }
                    }

                    // Volume & Play/Pause Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NeonTactileTile(
                            onClick = {
                                triggerCommand(
                                    RemoteCommandType.VOLUME_DOWN.code,
                                    RemoteCommandType.VOLUME_DOWN.defaultLabel
                                )
                            },
                            accentColor = CyberBlue,
                            enabled = isConnected,
                            testTag = "remote_btn_vol_down",
                            modifier = Modifier
                                .weight(1f)
                                .height(70.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                                    contentDescription = "Volume Down",
                                    tint = TextPrimary
                                )
                                Text("Vol -", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                        }

                        NeonTactileTile(
                            onClick = {
                                triggerCommand(
                                    RemoteCommandType.PLAY_PAUSE.code,
                                    RemoteCommandType.PLAY_PAUSE.defaultLabel
                                )
                            },
                            accentColor = CyberEmerald,
                            enabled = isConnected,
                            testTag = "remote_btn_play_pause",
                            modifier = Modifier
                                .weight(1.25f)
                                .height(70.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play or Pause",
                                    tint = CyberEmerald,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text("Play / Pause", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }

                        NeonTactileTile(
                            onClick = {
                                triggerCommand(
                                    RemoteCommandType.VOLUME_UP.code,
                                    RemoteCommandType.VOLUME_UP.defaultLabel
                                )
                            },
                            accentColor = CyberBlue,
                            enabled = isConnected,
                            testTag = "remote_btn_vol_up",
                            modifier = Modifier
                                .weight(1f)
                                .height(70.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Volume Up",
                                    tint = TextPrimary
                                )
                                Text("Vol +", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                        }
                    }

                    // Customizable Buttons Section
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = ElectricViolet,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Custom Buttons",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { isEditingCustomButtons = !isEditingCustomButtons },
                                        modifier = Modifier.testTag("edit_custom_buttons_toggle")
                                    ) {
                                        Text(
                                            text = if (isEditingCustomButtons) "Done" else "Edit",
                                            color = TextSecondary
                                        )
                                    }
                                    TextButton(
                                        onClick = { showAddDialog = true },
                                        modifier = Modifier.testTag("add_custom_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = NeonCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add", color = NeonCyan)
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                maxItemsInEachRow = 2
                            ) {
                                customButtons.forEach { btn ->
                                    val accent = btn.accentTone.toColor()
                                    Box(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .widthIn(min = 140.dp)
                                    ) {
                                        NeonTactileTile(
                                            onClick = { triggerCommand(btn.commandCode, btn.label) },
                                            accentColor = accent,
                                            enabled = isConnected,
                                            testTag = "custom_btn_${btn.id}",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(60.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = iconForKey(btn.iconKey),
                                                    contentDescription = btn.label,
                                                    tint = accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = btn.label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary
                                                )
                                            }
                                        }

                                        if (isEditingCustomButtons) {
                                            IconButton(
                                                onClick = { onRemoveCustomButton(btn.id) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(AlertRose)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove ${btn.label}",
                                                    tint = TextPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomButtonDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { label, code, iconKey, tone ->
                onAddCustomButton(label, code, iconKey, tone)
                showAddDialog = false
            }
        )
    }
}

private fun iconForKey(key: String): ImageVector = when (key) {
    "volume_off" -> Icons.AutoMirrored.Filled.VolumeOff
    "skip_next" -> Icons.Default.SkipNext
    "skip_previous" -> Icons.Default.SkipPrevious
    "info" -> Icons.Default.Info
    "power" -> Icons.Default.PowerSettingsNew
    "star" -> Icons.Default.Star
    else -> Icons.Default.Bolt
}

@Composable
private fun AddCustomButtonDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, commandCode: String, iconKey: String, tone: AccentTone) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var commandCode by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("bolt") }
    var selectedTone by remember { mutableStateOf(AccentTone.CYAN) }

    val iconChoices = listOf("bolt", "power", "volume_off", "skip_next", "skip_previous", "star")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepNavySurface,
        title = {
            Text(
                text = "Create Custom Button",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(18) },
                    label = { Text("Button Label") },
                    placeholder = { Text("e.g. HDMI 2") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_button_label_input")
                )

                OutlinedTextField(
                    value = commandCode,
                    onValueChange = { commandCode = it.take(24) },
                    label = { Text("Command Code") },
                    placeholder = { Text("e.g. INPUT_HDMI_2") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_button_code_input")
                )

                Text(text = "Icon", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    iconChoices.forEach { key ->
                        val selected = selectedIcon == key
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) NeonCyan.copy(alpha = 0.25f) else ObsidianBg)
                                .border(
                                    1.dp,
                                    if (selected) NeonCyan else GlassBorderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForKey(key),
                                contentDescription = key,
                                tint = if (selected) NeonCyan else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text(text = "Neon Accent", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentTone.entries.forEach { tone ->
                        val c = tone.toColor()
                        val selected = selectedTone == tone
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c.copy(alpha = if (selected) 0.9f else 0.35f))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else c,
                                    shape = CircleShape
                                )
                                .clickable { selectedTone = tone }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanLabel = label.trim()
                    val cleanCode = commandCode.trim().ifBlank { cleanLabel }
                    if (cleanLabel.isNotEmpty()) {
                        onAdd(cleanLabel, cleanCode, selectedIcon, selectedTone)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_add_custom_button")
            ) {
                Text("Add Button")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
