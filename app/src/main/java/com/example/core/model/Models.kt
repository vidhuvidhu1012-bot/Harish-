package com.example.core.model

import androidx.compose.runtime.Immutable

enum class NetworkTransportType(val displayName: String) {
    WIFI("Wi-Fi Network"),
    HOTSPOT("Personal Hotspot"),
    ETHERNET("Local Ethernet"),
    CELLULAR_ONLY("Cellular Data Only"),
    OFFLINE("No Active Network")
}

@Immutable
data class NetworkStatus(
    val isConnected: Boolean = false,
    val transportType: NetworkTransportType = NetworkTransportType.OFFLINE,
    val primaryIp: String = "",
    val allLocalIps: List<String> = emptyList(),
    val networkLabel: String = "Checking network…",
    val canHostLocal: Boolean = false,
    val guidanceMessage: String = ""
)

@Immutable
data class PairingPayload(
    val app: String = "WiFiConnectController",
    val version: Int = 1,
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val allIps: List<String>,
    val port: Int,
    val sessionId: String,
    val authToken: String,
    val aesKey: String,
    val networkMode: String
)

@Immutable
data class SessionCredentials(
    val sessionId: String,
    val authToken: String,
    val aesKeyBase64: String,
    val createdAtMillis: Long
)

enum class RemoteCommandType(val code: String, val defaultLabel: String) {
    UP("UP", "Up"),
    DOWN("DOWN", "Down"),
    LEFT("LEFT", "Left"),
    RIGHT("RIGHT", "Right"),
    OK("OK", "OK / Select"),
    BACK("BACK", "Back"),
    HOME("HOME", "Home"),
    VOLUME_UP("VOLUME_UP", "Volume +"),
    VOLUME_DOWN("VOLUME_DOWN", "Volume -"),
    PLAY_PAUSE("PLAY_PAUSE", "Play / Pause"),
    CUSTOM("CUSTOM", "Custom")
}

enum class AccentTone(val displayName: String) {
    CYAN("Neon Blue"),
    VIOLET("Electric Violet"),
    EMERALD("Cyber Emerald"),
    AMBER("Signal Amber")
}

@Immutable
data class CustomButtonConfig(
    val id: String,
    val label: String,
    val commandCode: String,
    val iconKey: String,
    val accentTone: AccentTone = AccentTone.CYAN
)

@Immutable
data class DiscoveredReceiver(
    val serviceName: String,
    val deviceName: String,
    val deviceId: String,
    val host: String,
    val port: Int
)

@Immutable
data class PendingApprovalRequest(
    val connectionId: String,
    val deviceId: String,
    val deviceName: String,
    val ipAddress: String,
    val authMode: String,
    val requestedAtMillis: Long
)

@Immutable
data class ConnectedControllerInfo(
    val connectionId: String,
    val deviceId: String,
    val deviceName: String,
    val ipAddress: String,
    val connectedAtMillis: Long,
    val lastCommandAtMillis: Long? = null,
    val commandCount: Int = 0
)

@Immutable
data class ReceivedCommandEvent(
    val id: String,
    val commandCode: String,
    val label: String,
    val senderName: String,
    val senderIp: String,
    val timestampMillis: Long,
    val encrypted: Boolean = true
)

@Immutable
data class ReceiverMediaState(
    val cursorX: Int = 1,
    val cursorY: Int = 1,
    val volumePercent: Int = 65,
    val isPlaying: Boolean = true,
    val isMuted: Boolean = false,
    val activeScreen: String = "Media Hub",
    val lastAction: String = "Ready for encrypted remote input"
)

sealed interface ConnectionPhase {
    data object Idle : ConnectionPhase
    data object Listening : ConnectionPhase
    data class Connecting(val targetLabel: String) : ConnectionPhase
    data class AwaitingApproval(val targetName: String) : ConnectionPhase
    data class Connected(val peerName: String, val latencyMs: Long? = null) : ConnectionPhase
    data class Reconnecting(val attempt: Int, val maxAttempts: Int, val targetLabel: String) : ConnectionPhase
    data class Error(val message: String, val isCrossNetworkHint: Boolean = false) : ConnectionPhase
}
