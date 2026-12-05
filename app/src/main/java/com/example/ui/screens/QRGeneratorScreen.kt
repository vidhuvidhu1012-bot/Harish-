package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.NetworkStatus
import com.example.core.model.SessionCredentials
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.ScreenTopBar
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Reusable QR pairing card embedded in ReceiverScreen + full-screen QRGeneratorScreen route.
 */
@Composable
fun QRPairingCard(
    qrBitmap: Bitmap?,
    deviceId: String,
    networkStatus: NetworkStatus,
    port: Int,
    credentials: SessionCredentials,
    onRotateCredentials: () -> Unit,
    onExpandFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showToken by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColors = listOf(NeonCyan.copy(alpha = 0.65f), ElectricViolet.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Secure Pairing QR",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "AES-256-GCM • Session ${credentials.sessionId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }

                Row {
                    if (onExpandFullscreen != null) {
                        IconButton(
                            onClick = onExpandFullscreen,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("expand_qr_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Expand QR code",
                                tint = NeonCyan
                            )
                        }
                    }
                    IconButton(
                        onClick = onRotateCredentials,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("rotate_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Generate new session token and QR",
                            tint = ElectricViolet
                        )
                    }
                }
            }

            // High-contrast crisp QR container
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(3.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Receiver pairing QR code for $deviceId",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("receiver_qr_image")
                    )
                } else {
                    CircularProgressIndicator(color = ElectricViolet)
                }
            }

            // Metadata grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x66060914))
                    .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QrMetadataRow(label = "DEVICE ID", value = deviceId, accent = NeonCyan)
                QrMetadataRow(
                    label = "LOCAL ENDPOINT",
                    value = if (networkStatus.primaryIp.isNotEmpty()) {
                        "${networkStatus.primaryIp}:$port"
                    } else {
                        "No Wi-Fi/Hotspot IP ($port)"
                    },
                    accent = if (networkStatus.canHostLocal) CyberEmerald else TextMuted
                )
                QrMetadataRow(label = "SESSION ID", value = credentials.sessionId, accent = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = ElectricViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showToken) credentials.authToken else "TOKEN ••••••••••••••••",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = { showToken = !showToken },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showToken) "Hide token" else "Reveal token",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QRGeneratorScreen(
    qrBitmap: Bitmap?,
    deviceId: String,
    deviceName: String,
    networkStatus: NetworkStatus,
    port: Int,
    credentials: SessionCredentials,
    onRotateCredentials: () -> Unit,
    onBack: () -> Unit
) {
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
                    title = "Pairing QR Code",
                    subtitle = "$deviceName • $deviceId",
                    onBack = onBack
                )

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColors = listOf(NeonCyan, ElectricViolet)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(280.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color.White)
                                    .border(4.dp, NeonCyan, RoundedCornerShape(26.dp))
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Fullscreen receiver QR code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    CircularProgressIndicator(color = ElectricViolet)
                                }
                            }

                            Text(
                                text = "Point the Controller camera at this QR code",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (networkStatus.primaryIp.isNotEmpty()) {
                                    "Endpoint: ws://${networkStatus.primaryIp}:$port"
                                } else {
                                    "Connect to Wi-Fi or enable Hotspot to share IP"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRotateCredentials,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("fullscreen_rotate_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = NeonCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rotate Session Key & QR", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun QrMetadataRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}
