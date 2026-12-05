package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.NetworkStatus
import com.example.core.model.NetworkTransportType
import com.example.ui.components.AnimatedStatusPill
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassCard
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
fun HomeScreen(
    deviceName: String,
    deviceId: String,
    networkStatus: NetworkStatus,
    isReceiverActive: Boolean,
    isControllerConnected: Boolean,
    onRefreshNetwork: () -> Unit,
    onUpdateDeviceName: (String) -> Unit,
    onOpenReceiver: () -> Unit,
    onOpenController: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header & Device Identity
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WIFI CONNECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Controller",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(DeepNavySurface)
                            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp))
                            .clickable { showRenameDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("rename_device_button")
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = deviceName,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = deviceId,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit device name",
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Live Local Network Status Card
                NetworkBannerCard(
                    networkStatus = networkStatus,
                    onRefresh = onRefreshNetwork
                )

                // Role Selector Cards (RECEIVER & CONTROLLER)
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 6 }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        RoleHeroCard(
                            title = "RECEIVER",
                            subtitle = "Host this device as a wireless target",
                            description = "Generates an encrypted QR code & advertises via mDNS so a paired Controller can send real-time commands.",
                            badgeText = if (isReceiverActive) "LISTENING LIVE" else "HOST MODE",
                            icon = Icons.Default.CastConnected,
                            secondaryIcon = Icons.Default.Router,
                            gradientColors = listOf(CyberBlue, NeonCyan),
                            isHighlighted = isReceiverActive,
                            testTag = "receiver_mode_card",
                            onClick = onOpenReceiver
                        )

                        RoleHeroCard(
                            title = "CONTROLLER",
                            subtitle = "Control another device remotely",
                            description = "Scan the Receiver QR code with your camera or auto-discover nearby receivers on the same Wi-Fi or Hotspot.",
                            badgeText = if (isControllerConnected) "CONNECTED" else "REMOTE MODE",
                            icon = Icons.Default.SettingsRemote,
                            secondaryIcon = Icons.Default.QrCodeScanner,
                            gradientColors = listOf(DeepPurpleGlow, ElectricViolet),
                            isHighlighted = isControllerConnected,
                            testTag = "controller_mode_card",
                            onClick = onOpenController
                        )
                    }
                }

                // Zero-Internet & Encryption Assurance Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColors = listOf(CyberEmerald.copy(alpha = 0.40f), NeonCyan.copy(alpha = 0.30f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CyberEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Encrypted local connection",
                                tint = CyberEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Zero-Internet Local WebSockets + AES-256-GCM",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Works offline over the same Wi-Fi router or Personal Hotspot. If two devices are on separate networks (e.g. cellular vs. home Wi-Fi), a secure relay server or shared hotspot is required.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        RenameDeviceDialog(
            currentName = deviceName,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onUpdateDeviceName(newName)
                showRenameDialog = false
            }
        )
    }
}

@Composable
private fun NetworkBannerCard(
    networkStatus: NetworkStatus,
    onRefresh: () -> Unit
) {
    val (accent, icon) = when (networkStatus.transportType) {
        NetworkTransportType.WIFI -> CyberEmerald to Icons.Default.Wifi
        NetworkTransportType.HOTSPOT -> NeonCyan to Icons.Default.WifiTethering
        NetworkTransportType.ETHERNET -> CyberEmerald to Icons.Default.Router
        NetworkTransportType.CELLULAR_ONLY -> SignalAmber to Icons.Default.WifiOff
        NetworkTransportType.OFFLINE -> AlertRose to Icons.Default.WifiOff
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColors = listOf(accent.copy(alpha = 0.55f), GlassBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = networkStatus.transportType.displayName,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = networkStatus.networkLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = networkStatus.guidanceMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("refresh_network_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh network status",
                    tint = NeonCyan
                )
            }
        }
    }
}

@Composable
private fun RoleHeroCard(
    title: String,
    subtitle: String,
    description: String,
    badgeText: String,
    icon: ImageVector,
    secondaryIcon: ImageVector,
    gradientColors: List<Color>,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.7f),
        label = "card_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "glow_border")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val borderBrush = Brush.linearGradient(
        colors = gradientColors.map { it.copy(alpha = if (isHighlighted) glowAlpha else 0.65f) }
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(26.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        gradientColors.first().copy(alpha = 0.24f),
                        DeepNavySurface.copy(alpha = 0.94f),
                        gradientColors.last().copy(alpha = 0.14f)
                    )
                )
            )
            .border(width = 1.5.dp, brush = borderBrush, shape = RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = gradientColors.last()),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = gradientColors.map { it.copy(alpha = 0.28f) }
                            )
                        )
                        .border(
                            1.dp,
                            gradientColors.last().copy(alpha = 0.6f),
                            RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = gradientColors.last(),
                        modifier = Modifier.size(30.dp)
                    )
                }

                AnimatedStatusPill(
                    label = badgeText,
                    accentColor = gradientColors.last(),
                    isPulsing = isHighlighted
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = gradientColors.last()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = secondaryIcon,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (title == "RECEIVER") "QR Generator + Live Console" else "QR Scanner + Remote Deck",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(gradientColors.last().copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Enter",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Enter $title mode",
                        tint = gradientColors.last(),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameDeviceDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draft by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepNavySurface,
        title = {
            Text(
                text = "Device Name",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Shown to nearby devices during QR pairing and local mDNS discovery.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(28) },
                    singleLine = true,
                    label = { Text("Device Label") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (draft.isNotBlank()) onConfirm(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBg),
                modifier = Modifier.testTag("save_device_name_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
