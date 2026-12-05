package com.example.core.network

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.core.model.AccentTone
import com.example.core.model.ConnectedControllerInfo
import com.example.core.model.ConnectionPhase
import com.example.core.model.CustomButtonConfig
import com.example.core.model.DiscoveredReceiver
import com.example.core.model.NetworkStatus
import com.example.core.model.PairingPayload
import com.example.core.model.PendingApprovalRequest
import com.example.core.model.ReceivedCommandEvent
import com.example.core.model.ReceiverMediaState
import com.example.core.model.SessionCredentials
import com.example.core.security.SecurityManager
import com.example.data.CustomButtonRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.ServerSocket

data class ReceiverUiState(
    val isRunning: Boolean = false,
    val phase: ConnectionPhase = ConnectionPhase.Idle,
    val deviceId: String = "",
    val deviceName: String = "Receiver",
    val port: Int = 8765,
    val credentials: SessionCredentials = SecurityManager.generateSessionCredentials(),
    val qrBitmap: Bitmap? = null,
    val qrPayloadRaw: String = "",
    val requireApproval: Boolean = true,
    val pendingApprovals: List<PendingApprovalRequest> = emptyList(),
    val connectedControllers: List<ConnectedControllerInfo> = emptyList(),
    val incomingCommands: List<ReceivedCommandEvent> = emptyList(),
    val mediaState: ReceiverMediaState = ReceiverMediaState(),
    val errorMessage: String? = null
)

data class ControllerUiState(
    val phase: ConnectionPhase = ConnectionPhase.Idle,
    val localDeviceId: String = "",
    val localDeviceName: String = "Controller",
    val targetPeerName: String = "",
    val targetHost: String = "",
    val targetPort: Int = 8765,
    val sessionId: String = "",
    val autoReconnect: Boolean = true,
    val lastCommandStatus: String? = null,
    val latencyMs: Long? = null,
    val totalCommandsSent: Int = 0,
    val errorMessage: String? = null,
    val isCrossNetworkError: Boolean = false
)

/**
 * Central coordinator managingReceiver WebSocketServer, Controller WebSocketClient,
 * mDNS local discovery, network interface inspection, QR generation, and auto-reconnection.
 */
class ConnectionManager private constructor(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: ConnectionManager? = null

        fun getInstance(context: Context): ConnectionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ConnectionManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val networkInspector = LocalNetworkInspector(appContext)
    private val discoveryManager = LocalDiscoveryManager(appContext)
    private val buttonRepository = CustomButtonRepository(appContext)

    val deviceId: String = SecurityManager.generateDeviceId()

    private val _networkStatus = MutableStateFlow(networkInspector.inspect())
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    val customButtons: StateFlow<List<CustomButtonConfig>> =
        buttonRepository.customButtonsFlow.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = CustomButtonRepository.defaultCustomButtons()
        )

    val deviceName: StateFlow<String> =
        buttonRepository.deviceNameFlow.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = "Android Device"
        )

    val discoveredReceivers: StateFlow<List<DiscoveredReceiver>> = discoveryManager.discoveredReceivers
    val isDiscovering: StateFlow<Boolean> = discoveryManager.isDiscovering
    val discoveryError: StateFlow<String?> = discoveryManager.discoveryError

    private val _receiverState = MutableStateFlow(
        ReceiverUiState(deviceId = deviceId)
    )
    val receiverState: StateFlow<ReceiverUiState> = _receiverState.asStateFlow()

    private val _controllerState = MutableStateFlow(
        ControllerUiState(localDeviceId = deviceId)
    )
    val controllerState: StateFlow<ControllerUiState> = _controllerState.asStateFlow()

    private var receiverServer: WebSocketManager.ReceiverSocketServer? = null
    private var controllerClient: WebSocketManager.ControllerSocketClient? = null

    private var lastConnectConfig: LastConnectConfig? = null
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null

    private data class LastConnectConfig(
        val hosts: List<String>,
        val port: Int,
        val mode: String,
        val peerName: String,
        val sessionId: String,
        val authToken: String,
        val aesKey: String
    )

    init {
        observeDeviceName()
        registerNetworkCallback()
    }

    private fun observeDeviceName() {
        scope.launch {
            deviceName.collect { name ->
                _receiverState.update { it.copy(deviceName = name) }
                _controllerState.update { it.copy(localDeviceName = name) }
            }
        }
    }

    private fun registerNetworkCallback() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = refreshNetworkStatus()
                override fun onLost(network: Network) = refreshNetworkStatus()
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    refreshNetworkStatus()
            })
        }
    }

    fun refreshNetworkStatus() {
        val updated = networkInspector.inspect()
        _networkStatus.value = updated
        if (_receiverState.value.isRunning) {
            regenerateQrForCurrentSession(updated)
        }
    }

    // ==================== RECEIVER OPERATIONS ====================

    fun startReceiverMode() {
        refreshNetworkStatus()
        if (receiverServer != null && _receiverState.value.isRunning) {
            regenerateQrForCurrentSession(_networkStatus.value)
            return
        }

        val net = _networkStatus.value
        val freshCreds = SecurityManager.generateSessionCredentials()
        val chosenPort = findAvailablePort(8765)

        _receiverState.update {
            it.copy(
                isRunning = true,
                phase = ConnectionPhase.Listening,
                deviceId = deviceId,
                deviceName = deviceName.value,
                port = chosenPort,
                credentials = freshCreds,
                errorMessage = if (!net.canHostLocal) net.guidanceMessage else null
            )
        }

        val server = WebSocketManager.ReceiverSocketServer(
            port = chosenPort,
            receiverDeviceId = deviceId,
            receiverDeviceName = deviceName.value,
            sessionIdProvider = { _receiverState.value.credentials.sessionId },
            authTokenProvider = { _receiverState.value.credentials.authToken },
            aesKeyProvider = { _receiverState.value.credentials.aesKeyBase64 },
            autoAcceptVerifiedQrProvider = { !_receiverState.value.requireApproval },
            callbacks = WebSocketManager.ReceiverCallbacks(
                onListeningStarted = { actualPort ->
                    _receiverState.update {
                        it.copy(
                            isRunning = true,
                            port = actualPort,
                            phase = if (it.connectedControllers.isNotEmpty()) {
                                ConnectionPhase.Connected(it.connectedControllers.first().deviceName)
                            } else {
                                ConnectionPhase.Listening
                            },
                            errorMessage = null
                        )
                    }
                    discoveryManager.registerReceiverService(deviceId, deviceName.value, actualPort)
                    regenerateQrForCurrentSession(_networkStatus.value)
                },
                onServerError = { err ->
                    _receiverState.update {
                        it.copy(
                            phase = ConnectionPhase.Error(err),
                            errorMessage = err
                        )
                    }
                },
                onPendingApprovalChanged = { pending ->
                    _receiverState.update { it.copy(pendingApprovals = pending) }
                },
                onConnectedControllersChanged = { controllers ->
                    _receiverState.update { state ->
                        val nextPhase = when {
                            controllers.isNotEmpty() ->
                                ConnectionPhase.Connected(controllers.first().deviceName)
                            state.isRunning -> ConnectionPhase.Listening
                            else -> ConnectionPhase.Idle
                        }
                        state.copy(
                            connectedControllers = controllers,
                            phase = nextPhase
                        )
                    }
                },
                onCommandReceived = { event ->
                    _receiverState.update { state ->
                        val updatedLog = (listOf(event) + state.incomingCommands).take(60)
                        val nextMedia = applyCommandToReceiverState(state.mediaState, event.commandCode, event.label)
                        state.copy(
                            incomingCommands = updatedLog,
                            mediaState = nextMedia
                        )
                    }
                }
            )
        )

        receiverServer = server
        server.start()
        regenerateQrForCurrentSession(net)
    }

    fun rotateReceiverCredentials() {
        val freshCreds = SecurityManager.generateSessionCredentials()
        _receiverState.update { it.copy(credentials = freshCreds) }
        regenerateQrForCurrentSession(_networkStatus.value)
    }

    fun toggleRequireApproval(requireApproval: Boolean) {
        _receiverState.update { it.copy(requireApproval = requireApproval) }
    }

    fun acceptControllerRequest(connectionId: String) {
        scope.launch {
            receiverServer?.acceptConnection(connectionId)
        }
    }

    fun rejectControllerRequest(connectionId: String) {
        scope.launch {
            receiverServer?.rejectConnection(connectionId)
        }
    }

    fun disconnectController(connectionId: String) {
        scope.launch {
            receiverServer?.disconnectController(connectionId)
        }
    }

    fun disconnectAllControllers() {
        scope.launch {
            receiverServer?.disconnectAllControllers()
        }
    }

    fun clearCommandLog() {
        _receiverState.update { it.copy(incomingCommands = emptyList()) }
    }

    fun stopReceiverMode() {
        discoveryManager.unregisterReceiverService()
        val server = receiverServer
        receiverServer = null
        scope.launch {
            runCatching { server?.disconnectAllControllers() }
            runCatching { server?.stop(500) }
        }
        _receiverState.update {
            it.copy(
                isRunning = false,
                phase = ConnectionPhase.Idle,
                pendingApprovals = emptyList(),
                connectedControllers = emptyList(),
                errorMessage = null
            )
        }
    }

    private fun regenerateQrForCurrentSession(net: NetworkStatus) {
        val state = _receiverState.value
        val host = net.primaryIp.ifBlank { "127.0.0.1" }
        val allIps = if (net.allLocalIps.isNotEmpty()) net.allLocalIps else listOf(host)
        val payload = PairingPayload(
            deviceId = deviceId,
            deviceName = state.deviceName,
            host = host,
            allIps = allIps,
            port = state.port,
            sessionId = state.credentials.sessionId,
            authToken = state.credentials.authToken,
            aesKey = state.credentials.aesKeyBase64,
            networkMode = net.transportType.displayName
        )
        val raw = SecurityManager.encodeQrPayload(payload)
        scope.launch(Dispatchers.Default) {
            val bmp = SecurityManager.generateQrBitmap(raw, 720)
            _receiverState.update {
                it.copy(qrBitmap = bmp, qrPayloadRaw = raw)
            }
        }
    }

    private fun applyCommandToReceiverState(
        current: ReceiverMediaState,
        code: String,
        label: String
    ): ReceiverMediaState {
        return when (code.uppercase()) {
            "UP" -> current.copy(
                cursorY = (current.cursorY - 1).coerceAtLeast(0),
                lastAction = "Navigated UP"
            )
            "DOWN" -> current.copy(
                cursorY = (current.cursorY + 1).coerceAtMost(2),
                lastAction = "Navigated DOWN"
            )
            "LEFT" -> current.copy(
                cursorX = (current.cursorX - 1).coerceAtLeast(0),
                lastAction = "Navigated LEFT"
            )
            "RIGHT" -> current.copy(
                cursorX = (current.cursorX + 1).coerceAtMost(2),
                lastAction = "Navigated RIGHT"
            )
            "OK" -> current.copy(
                activeScreen = "Tile (${current.cursorX + 1}, ${current.cursorY + 1}) Selected",
                lastAction = "Selected OK at (${current.cursorX + 1}, ${current.cursorY + 1})"
            )
            "BACK" -> current.copy(
                activeScreen = "Previous View",
                lastAction = "Navigated BACK"
            )
            "HOME" -> current.copy(
                cursorX = 1,
                cursorY = 1,
                activeScreen = "Media Hub",
                lastAction = "Returned HOME"
            )
            "VOLUME_UP" -> current.copy(
                volumePercent = (current.volumePercent + 5).coerceAtMost(100),
                isMuted = false,
                lastAction = "Volume increased to ${(current.volumePercent + 5).coerceAtMost(100)}%"
            )
            "VOLUME_DOWN" -> current.copy(
                volumePercent = (current.volumePercent - 5).coerceAtLeast(0),
                lastAction = "Volume decreased to ${(current.volumePercent - 5).coerceAtLeast(0)}%"
            )
            "PLAY_PAUSE" -> {
                val next = !current.isPlaying
                current.copy(
                    isPlaying = next,
                    lastAction = if (next) "Playback Resumed" else "Playback Paused"
                )
            }
            "MUTE_TOGGLE" -> {
                val muted = !current.isMuted
                current.copy(
                    isMuted = muted,
                    lastAction = if (muted) "Audio Muted" else "Audio Unmuted"
                )
            }
            else -> current.copy(
                lastAction = "Executed $label ($code)"
            )
        }
    }

    // ==================== CONTROLLER OPERATIONS ====================

    fun startLocalDiscovery() {
        refreshNetworkStatus()
        discoveryManager.startDiscovery(deviceId)
    }

    fun stopLocalDiscovery() {
        discoveryManager.stopDiscovery()
    }

    fun connectWithQrPayload(payload: PairingPayload) {
        refreshNetworkStatus()
        val hosts = (listOf(payload.host) + payload.allIps).distinct().filter { it.isNotBlank() }
        if (hosts.isEmpty()) {
            _controllerState.update {
                it.copy(
                    phase = ConnectionPhase.Error("No valid IP address found in Receiver QR code."),
                    errorMessage = "No valid IP address found in Receiver QR code."
                )
            }
            return
        }
        val config = LastConnectConfig(
            hosts = hosts,
            port = payload.port,
            mode = "QR_TOKEN",
            peerName = payload.deviceName,
            sessionId = payload.sessionId,
            authToken = payload.authToken,
            aesKey = payload.aesKey
        )
        initiateControllerConnection(config, hostIndex = 0)
    }

    fun connectToDiscoveredOrManual(host: String, port: Int, peerName: String) {
        refreshNetworkStatus()
        val cleanHost = host.trim()
        if (cleanHost.isEmpty() || port !in 1024..65535) {
            _controllerState.update {
                it.copy(
                    phase = ConnectionPhase.Error("Enter a valid local IPv4 address and port (1024–65535)."),
                    errorMessage = "Enter a valid local IPv4 address and port (1024–65535)."
                )
            }
            return
        }
        val config = LastConnectConfig(
            hosts = listOf(cleanHost),
            port = port,
            mode = "LOCAL_DISCOVERY",
            peerName = peerName.ifBlank { cleanHost },
            sessionId = "",
            authToken = "",
            aesKey = ""
        )
        initiateControllerConnection(config, hostIndex = 0)
    }

    private fun initiateControllerConnection(config: LastConnectConfig, hostIndex: Int) {
        reconnectJob?.cancel()
        pingJob?.cancel()
        lastConnectConfig = config

        val targetHost = config.hosts[hostIndex]
        _controllerState.update {
            it.copy(
                phase = ConnectionPhase.Connecting("$targetHost:${config.port}"),
                targetPeerName = config.peerName,
                targetHost = targetHost,
                targetPort = config.port,
                errorMessage = null,
                isCrossNetworkError = false,
                lastCommandStatus = null
            )
        }

        val client = WebSocketManager.ControllerSocketClient(
            callbacks = object : WebSocketManager.ClientCallbacks {
                override fun onConnecting(targetLabel: String) {
                    _controllerState.update {
                        it.copy(phase = ConnectionPhase.Connecting(targetLabel), errorMessage = null)
                    }
                }

                override fun onAwaitingApproval(receiverName: String) {
                    _controllerState.update {
                        it.copy(
                            phase = ConnectionPhase.AwaitingApproval(receiverName),
                            targetPeerName = receiverName,
                            errorMessage = null
                        )
                    }
                }

                override fun onAuthenticated(peerName: String, sessionId: String) {
                    _controllerState.update {
                        it.copy(
                            phase = ConnectionPhase.Connected(peerName, it.latencyMs),
                            targetPeerName = peerName,
                            sessionId = sessionId,
                            errorMessage = null,
                            isCrossNetworkError = false
                        )
                    }
                    startLatencyHeartbeat()
                }

                override fun onCommandAck(commandId: String, latencyMs: Long) {
                    _controllerState.update {
                        it.copy(
                            lastCommandStatus = "Delivered • ${latencyMs}ms",
                            latencyMs = latencyMs
                        )
                    }
                }

                override fun onLatencyUpdated(latencyMs: Long) {
                    _controllerState.update { state ->
                        val updatedPhase = if (state.phase is ConnectionPhase.Connected) {
                            ConnectionPhase.Connected(state.targetPeerName, latencyMs)
                        } else {
                            state.phase
                        }
                        state.copy(latencyMs = latencyMs, phase = updatedPhase)
                    }
                }

                override fun onDisconnected(reason: String, wasRemoteOrError: Boolean) {
                    pingJob?.cancel()
                    val currentState = _controllerState.value

                    // Try next fallback IP interface from QR if initial handshake failed
                    if (wasRemoteOrError &&
                        currentState.phase is ConnectionPhase.Connecting &&
                        hostIndex + 1 < config.hosts.size
                    ) {
                        initiateControllerConnection(config, hostIndex + 1)
                        return
                    }

                    // If we were already connected and auto-reconnect is enabled, attempt backoff reconnect
                    if (wasRemoteOrError &&
                        currentState.autoReconnect &&
                        currentState.phase is ConnectionPhase.Connected
                    ) {
                        scheduleAutoReconnect(config)
                        return
                    }

                    val crossNet = wasRemoteOrError && isLikelyCrossNetworkFailure(reason)
                    val displayErr = if (crossNet) {
                        "$reason. Devices appear to be on different networks—connect both to the same Wi-Fi or Personal Hotspot, or use a secure relay server."
                    } else if (wasRemoteOrError) {
                        reason
                    } else {
                        null
                    }

                    _controllerState.update {
                        it.copy(
                            phase = if (wasRemoteOrError || reason.contains("rejected", true) || reason.contains("declined", true)) {
                                ConnectionPhase.Error(displayErr ?: reason, crossNet)
                            } else {
                                ConnectionPhase.Idle
                            },
                            errorMessage = displayErr ?: if (!wasRemoteOrError && reason != "Disconnected") reason else null,
                            isCrossNetworkError = crossNet
                        )
                    }
                }
            }
        )

        controllerClient?.disconnect(silent = true)
        controllerClient = client
        client.connect(
            host = targetHost,
            port = config.port,
            mode = config.mode,
            localDeviceId = deviceId,
            localDeviceName = deviceName.value,
            sessionId = config.sessionId,
            authToken = config.authToken,
            aesKey = config.aesKey
        )
    }

    private fun scheduleAutoReconnect(config: LastConnectConfig) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val delays = listOf(1500L, 2500L, 4000L, 6000L)
            for ((idx, waitMs) in delays.withIndex()) {
                val attempt = idx + 1
                _controllerState.update {
                    it.copy(
                        phase = ConnectionPhase.Reconnecting(
                            attempt = attempt,
                            maxAttempts = delays.size,
                            targetLabel = "${config.hosts.first()}:${config.port}"
                        ),
                        errorMessage = "Connection interrupted. Reconnecting ($attempt/${delays.size})…"
                    )
                }
                delay(waitMs)
                if (_controllerState.value.phase is ConnectionPhase.Connected) return@launch

                var reconnected = false
                val retryClient = WebSocketManager.ControllerSocketClient(
                    callbacks = object : WebSocketManager.ClientCallbacks {
                        override fun onConnecting(targetLabel: String) = Unit
                        override fun onAwaitingApproval(receiverName: String) {
                            _controllerState.update { it.copy(phase = ConnectionPhase.AwaitingApproval(receiverName)) }
                        }
                        override fun onAuthenticated(peerName: String, sessionId: String) {
                            reconnected = true
                            _controllerState.update {
                                it.copy(
                                    phase = ConnectionPhase.Connected(peerName, it.latencyMs),
                                    sessionId = sessionId,
                                    errorMessage = null,
                                    isCrossNetworkError = false
                                )
                            }
                            startLatencyHeartbeat()
                        }
                        override fun onCommandAck(commandId: String, latencyMs: Long) {
                            _controllerState.update {
                                it.copy(lastCommandStatus = "Delivered • ${latencyMs}ms", latencyMs = latencyMs)
                            }
                        }
                        override fun onLatencyUpdated(latencyMs: Long) {
                            _controllerState.update { it.copy(latencyMs = latencyMs) }
                        }
                        override fun onDisconnected(reason: String, wasRemoteOrError: Boolean) {
                            if (reconnected && wasRemoteOrError && _controllerState.value.autoReconnect) {
                                scheduleAutoReconnect(config)
                            }
                        }
                    }
                )
                controllerClient?.disconnect(silent = true)
                controllerClient = retryClient
                retryClient.connect(
                    host = config.hosts.first(),
                    port = config.port,
                    mode = config.mode,
                    localDeviceId = deviceId,
                    localDeviceName = deviceName.value,
                    sessionId = config.sessionId,
                    authToken = config.authToken,
                    aesKey = config.aesKey
                )
                delay(2200L)
                if (_controllerState.value.phase is ConnectionPhase.Connected) return@launch
            }

            _controllerState.update {
                it.copy(
                    phase = ConnectionPhase.Error(
                        "Automatic reconnection failed. Verify both devices are on the same Wi-Fi or Hotspot.",
                        isCrossNetworkHint = true
                    ),
                    errorMessage = "Automatic reconnection failed. Verify both devices are on the same Wi-Fi or Hotspot.",
                    isCrossNetworkError = true
                )
            }
        }
    }

    private fun startLatencyHeartbeat() {
        pingJob?.cancel()
        pingJob = scope.launch {
            delay(500)
            while (true) {
                controllerClient?.sendPing()
                delay(5000)
            }
        }
    }

    fun sendRemoteCommand(code: String, label: String): Boolean {
        val sent = controllerClient?.sendCommand(code, label) ?: false
        if (sent) {
            _controllerState.update {
                it.copy(
                    totalCommandsSent = it.totalCommandsSent + 1,
                    lastCommandStatus = "Encrypting & sending $label…"
                )
            }
        } else {
            _controllerState.update {
                it.copy(lastCommandStatus = "Not connected — command not sent")
            }
        }
        return sent
    }

    fun toggleAutoReconnect(enabled: Boolean) {
        _controllerState.update { it.copy(autoReconnect = enabled) }
    }

    fun disconnectControllerSession() {
        reconnectJob?.cancel()
        pingJob?.cancel()
        controllerClient?.disconnect(silent = true)
        controllerClient = null
        _controllerState.update {
            it.copy(
                phase = ConnectionPhase.Idle,
                errorMessage = null,
                isCrossNetworkError = false,
                lastCommandStatus = null,
                latencyMs = null
            )
        }
    }

    fun clearControllerError() {
        _controllerState.update { it.copy(errorMessage = null, isCrossNetworkError = false) }
    }

    // ==================== CUSTOM BUTTONS & PREFS ====================

    fun addCustomButton(
        label: String,
        commandCode: String,
        iconKey: String,
        accentTone: AccentTone
    ) {
        scope.launch {
            buttonRepository.addCustomButton(label, commandCode, iconKey, accentTone)
        }
    }

    fun removeCustomButton(id: String) {
        scope.launch {
            buttonRepository.removeCustomButton(id)
        }
    }

    fun updateDeviceName(name: String) {
        scope.launch {
            buttonRepository.setDeviceName(name)
        }
    }

    private fun findAvailablePort(preferredPort: Int): Int {
        for (port in preferredPort..(preferredPort + 10)) {
            val free = runCatching {
                ServerSocket(port).use { true }
            }.getOrDefault(false)
            if (free) return port
        }
        return runCatching {
            ServerSocket(0).use { it.localPort }
        }.getOrDefault(preferredPort)
    }

    private fun isLikelyCrossNetworkFailure(reason: String): Boolean {
        val lower = reason.lowercase()
        return lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.contains("unreachable") ||
            lower.contains("no route to host") ||
            lower.contains("failed to connect")
    }
}
