package com.example.core.network

import com.example.core.model.ConnectedControllerInfo
import com.example.core.model.PendingApprovalRequest
import com.example.core.model.ReceivedCommandEvent
import com.example.core.security.SecurityManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.java_websocket.server.WebSocketServer
import org.json.JSONObject
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import org.java_websocket.WebSocket as ServerWebSocket
import org.java_websocket.handshake.ClientHandshake

/**
 * Manages real-time WebSocket server (Receiver) and WebSocket client (Controller)
 * communication with encrypted AES-256-GCM command frames and permission-based pairing.
 */
object WebSocketManager {

    data class ReceiverCallbacks(
        val onListeningStarted: (port: Int) -> Unit,
        val onServerError: (String) -> Unit,
        val onPendingApprovalChanged: (List<PendingApprovalRequest>) -> Unit,
        val onConnectedControllersChanged: (List<ConnectedControllerInfo>) -> Unit,
        val onCommandReceived: (ReceivedCommandEvent) -> Unit
    )

    interface ClientCallbacks {
        fun onConnecting(targetLabel: String)
        fun onAwaitingApproval(receiverName: String)
        fun onAuthenticated(peerName: String, sessionId: String)
        fun onCommandAck(commandId: String, latencyMs: Long)
        fun onLatencyUpdated(latencyMs: Long)
        fun onDisconnected(reason: String, wasRemoteOrError: Boolean)
    }

    class ReceiverSocketServer(
        port: Int,
        private val receiverDeviceId: String,
        private val receiverDeviceName: String,
        private val sessionIdProvider: () -> String,
        private val authTokenProvider: () -> String,
        private val aesKeyProvider: () -> String,
        private val autoAcceptVerifiedQrProvider: () -> Boolean,
        private val callbacks: ReceiverCallbacks
    ) : WebSocketServer(InetSocketAddress(port)) {

        private data class ClientSession(
            val connectionId: String,
            val socket: ServerWebSocket,
            val ipAddress: String,
            var deviceId: String = "Unknown",
            var deviceName: String = "Controller",
            var authMode: String = "QR_TOKEN",
            var isAuthenticated: Boolean = false,
            var activeSessionId: String = "",
            var activeAuthToken: String = "",
            var activeAesKey: String = "",
            val connectedAtMillis: Long = System.currentTimeMillis(),
            var lastCommandAtMillis: Long? = null,
            var commandCount: Int = 0
        )

        private val sessions = ConcurrentHashMap<ServerWebSocket, ClientSession>()
        private val pendingRequests = ConcurrentHashMap<String, ClientSession>()

        init {
            isReuseAddr = true
            connectionLostTimeout = 20
        }

        override fun onStart() {
            callbacks.onListeningStarted(this.port)
        }

        override fun onOpen(conn: ServerWebSocket, handshake: ClientHandshake) {
            val ip = conn.remoteSocketAddress?.address?.hostAddress ?: "Local Peer"
            val cid = UUID.randomUUID().toString().take(8)
            sessions[conn] = ClientSession(connectionId = cid, socket = conn, ipAddress = ip)
        }

        override fun onMessage(conn: ServerWebSocket, message: String) {
            val session = sessions[conn] ?: return
            runCatching {
                val json = JSONObject(message)
                if (!session.isAuthenticated) {
                    handleHandshakeMessage(conn, session, json)
                } else {
                    handleEncryptedMessage(conn, session, message)
                }
            }.onFailure { err ->
                sendErrorAndClose(conn, "Invalid protocol frame: ${err.localizedMessage}")
            }
        }

        private fun handleHandshakeMessage(conn: ServerWebSocket, session: ClientSession, json: JSONObject) {
            val type = json.optString("type", "")
            if (type != "HELLO") {
                sendErrorAndClose(conn, "Authentication required before sending commands.")
                return
            }

            val mode = json.optString("mode", "QR_TOKEN")
            val deviceId = json.optString("deviceId", "Unknown").ifBlank { "CTRL-${session.connectionId}" }
            val deviceName = json.optString("deviceName", "Controller").ifBlank { "Mobile Controller" }
            val clientSessionId = json.optString("sessionId", "")
            val clientToken = json.optString("authToken", "")

            session.deviceId = deviceId
            session.deviceName = deviceName
            session.authMode = mode

            if (mode == "QR_TOKEN") {
                val expectedSid = sessionIdProvider()
                val expectedToken = authTokenProvider()
                val validSid = SecurityManager.constantTimeEquals(clientSessionId, expectedSid)
                val validToken = SecurityManager.constantTimeEquals(clientToken, expectedToken)

                if (!validSid || !validToken) {
                    conn.send(JSONObject().apply {
                        put("type", "AUTH_REJECTED")
                        put("reason", "Session ID or authentication token expired/invalid. Rescan Receiver QR.")
                    }.toString())
                    conn.close(4001, "Unauthorized")
                    return
                }

                session.activeSessionId = expectedSid
                session.activeAuthToken = expectedToken
                session.activeAesKey = aesKeyProvider()

                if (autoAcceptVerifiedQrProvider()) {
                    approveSession(session)
                } else {
                    queueForApproval(session)
                }
            } else if (mode == "LOCAL_DISCOVERY") {
                // Always require explicit Receiver user permission for mDNS/manual local requests
                val fresh = SecurityManager.generateSessionCredentials()
                session.activeSessionId = fresh.sessionId
                session.activeAuthToken = fresh.authToken
                session.activeAesKey = fresh.aesKeyBase64
                queueForApproval(session)
            } else {
                sendErrorAndClose(conn, "Unsupported pairing mode.")
            }
        }

        private fun queueForApproval(session: ClientSession) {
            pendingRequests[session.connectionId] = session
            notifyPendingChanged()
            runCatching {
                session.socket.send(JSONObject().apply {
                    put("type", "PENDING_APPROVAL")
                    put("connectionId", session.connectionId)
                    put("receiverName", receiverDeviceName)
                    put("message", "Waiting for receiver to accept connection request…")
                }.toString())
            }
        }

        fun acceptConnection(connectionId: String) {
            val session = pendingRequests.remove(connectionId) ?: return
            notifyPendingChanged()
            if (session.socket.isOpen) {
                approveSession(session)
            }
        }

        fun rejectConnection(connectionId: String) {
            val session = pendingRequests.remove(connectionId) ?: return
            notifyPendingChanged()
            runCatching {
                if (session.socket.isOpen) {
                    session.socket.send(JSONObject().apply {
                        put("type", "AUTH_REJECTED")
                        put("reason", "Connection request declined by Receiver.")
                    }.toString())
                    session.socket.close(4003, "Rejected")
                }
            }
            sessions.remove(session.socket)
        }

        fun disconnectController(connectionId: String) {
            val entry = sessions.values.firstOrNull { it.connectionId == connectionId } ?: return
            pendingRequests.remove(connectionId)
            notifyPendingChanged()
            runCatching {
                if (entry.socket.isOpen) {
                    entry.socket.send(JSONObject().apply {
                        put("type", "DISCONNECTED_BY_RECEIVER")
                        put("reason", "Receiver terminated the remote session.")
                    }.toString())
                    entry.socket.close(1000, "Disconnected by Receiver")
                }
            }
            sessions.remove(entry.socket)
            notifyConnectedChanged()
        }

        fun disconnectAllControllers() {
            pendingRequests.clear()
            notifyPendingChanged()
            sessions.values.toList().forEach { entry ->
                runCatching {
                    if (entry.socket.isOpen) {
                        entry.socket.send(JSONObject().apply {
                            put("type", "DISCONNECTED_BY_RECEIVER")
                            put("reason", "Receiver ended all active sessions.")
                        }.toString())
                        entry.socket.close(1000, "Session ended")
                    }
                }
            }
            sessions.clear()
            notifyConnectedChanged()
        }

        private fun approveSession(session: ClientSession) {
            session.isAuthenticated = true
            runCatching {
                session.socket.send(JSONObject().apply {
                    put("type", "AUTH_OK")
                    put("connectionId", session.connectionId)
                    put("deviceId", receiverDeviceId)
                    put("deviceName", receiverDeviceName)
                    put("sessionId", session.activeSessionId)
                    put("authToken", session.activeAuthToken)
                    put("aesKey", session.activeAesKey)
                }.toString())
            }
            notifyConnectedChanged()
        }

        private fun handleEncryptedMessage(conn: ServerWebSocket, session: ClientSession, rawEnvelope: String) {
            val plainResult = SecurityManager.decryptEnvelope(
                envelopeJson = rawEnvelope,
                expectedSessionId = session.activeSessionId,
                expectedAuthToken = session.activeAuthToken,
                aesKeyBase64 = session.activeAesKey
            )

            val plainJsonStr = plainResult.getOrElse { err ->
                sendErrorAndClose(conn, "Security check failed: ${err.localizedMessage}")
                return
            }

            val payload = JSONObject(plainJsonStr)
            when (payload.optString("type", "")) {
                "COMMAND" -> {
                    val commandId = payload.optString("commandId", SecurityManager.generateCommandId())
                    val code = payload.optString("code", "UNKNOWN")
                    val label = payload.optString("label", code)
                    val now = System.currentTimeMillis()

                    session.lastCommandAtMillis = now
                    session.commandCount += 1
                    notifyConnectedChanged()

                    callbacks.onCommandReceived(
                        ReceivedCommandEvent(
                            id = commandId,
                            commandCode = code,
                            label = label,
                            senderName = session.deviceName,
                            senderIp = session.ipAddress,
                            timestampMillis = now,
                            encrypted = true
                        )
                    )

                    val ackPlain = JSONObject().apply {
                        put("type", "ACK")
                        put("commandId", commandId)
                        put("serverTs", now)
                    }.toString()

                    val ackEncrypted = SecurityManager.encryptEnvelope(
                        plaintextJson = ackPlain,
                        aesKeyBase64 = session.activeAesKey,
                        sessionId = session.activeSessionId,
                        authToken = session.activeAuthToken
                    )
                    conn.send(ackEncrypted)
                }

                "PING" -> {
                    val ts = payload.optLong("ts", System.currentTimeMillis())
                    val pongPlain = JSONObject().apply {
                        put("type", "PONG")
                        put("ts", ts)
                    }.toString()
                    val pongEncrypted = SecurityManager.encryptEnvelope(
                        plaintextJson = pongPlain,
                        aesKeyBase64 = session.activeAesKey,
                        sessionId = session.activeSessionId,
                        authToken = session.activeAuthToken
                    )
                    conn.send(pongEncrypted)
                }
            }
        }

        private fun sendErrorAndClose(conn: ServerWebSocket, reason: String) {
            runCatching {
                conn.send(JSONObject().apply {
                    put("type", "AUTH_REJECTED")
                    put("reason", reason)
                }.toString())
                conn.close(4000, reason)
            }
        }

        override fun onClose(conn: ServerWebSocket, code: Int, reason: String, remote: Boolean) {
            val removed = sessions.remove(conn)
            if (removed != null) {
                pendingRequests.remove(removed.connectionId)
                notifyPendingChanged()
                notifyConnectedChanged()
            }
        }

        override fun onError(conn: ServerWebSocket?, ex: Exception) {
            if (conn == null) {
                callbacks.onServerError(ex.localizedMessage ?: "WebSocket server error")
            }
        }

        private fun notifyPendingChanged() {
            val list = pendingRequests.values.map {
                PendingApprovalRequest(
                    connectionId = it.connectionId,
                    deviceId = it.deviceId,
                    deviceName = it.deviceName,
                    ipAddress = it.ipAddress,
                    authMode = it.authMode,
                    requestedAtMillis = it.connectedAtMillis
                )
            }.sortedBy { it.requestedAtMillis }
            callbacks.onPendingApprovalChanged(list)
        }

        private fun notifyConnectedChanged() {
            val list = sessions.values.filter { it.isAuthenticated }.map {
                ConnectedControllerInfo(
                    connectionId = it.connectionId,
                    deviceId = it.deviceId,
                    deviceName = it.deviceName,
                    ipAddress = it.ipAddress,
                    connectedAtMillis = it.connectedAtMillis,
                    lastCommandAtMillis = it.lastCommandAtMillis,
                    commandCount = it.commandCount
                )
            }.sortedBy { it.connectedAtMillis }
            callbacks.onConnectedControllersChanged(list)
        }
    }

    class ControllerSocketClient(
        private val callbacks: ClientCallbacks
    ) {
        private val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(12, TimeUnit.SECONDS)
            .build()

        @Volatile
        private var webSocket: WebSocket? = null

        @Volatile
        private var manualDisconnect = false

        @Volatile
        private var activeSessionId: String = ""

        @Volatile
        private var activeAuthToken: String = ""

        @Volatile
        private var activeAesKey: String = ""

        private val pendingCommandTimestamps = ConcurrentHashMap<String, Long>()

        fun connect(
            host: String,
            port: Int,
            mode: String,
            localDeviceId: String,
            localDeviceName: String,
            sessionId: String,
            authToken: String,
            aesKey: String
        ) {
            disconnect(silent = true)
            manualDisconnect = false
            activeSessionId = sessionId
            activeAuthToken = authToken
            activeAesKey = aesKey

            val url = "ws://$host:$port"
            callbacks.onConnecting("$host:$port")

            val request = Request.Builder().url(url).build()
            webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val hello = JSONObject().apply {
                        put("type", "HELLO")
                        put("mode", mode)
                        put("deviceId", localDeviceId)
                        put("deviceName", localDeviceName)
                        put("sessionId", sessionId)
                        put("authToken", authToken)
                    }.toString()
                    webSocket.send(hello)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val json = JSONObject(text)
                        if (json.optBoolean("enc", false)) {
                            handleEncryptedFrame(text)
                        } else {
                            handleControlFrame(json)
                        }
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    val unexpected = !manualDisconnect && code != 1000
                    callbacks.onDisconnected(
                        reason.ifBlank { "Connection closed" },
                        unexpected
                    )
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!manualDisconnect) {
                        callbacks.onDisconnected(
                            t.localizedMessage ?: "Unable to reach receiver at $host:$port",
                            true
                        )
                    }
                }
            })
        }

        private fun handleControlFrame(json: JSONObject) {
            when (json.optString("type", "")) {
                "PENDING_APPROVAL" -> {
                    val receiverName = json.optString("receiverName", "Receiver")
                    callbacks.onAwaitingApproval(receiverName)
                }
                "AUTH_OK" -> {
                    activeSessionId = json.optString("sessionId", activeSessionId)
                    activeAuthToken = json.optString("authToken", activeAuthToken)
                    activeAesKey = json.optString("aesKey", activeAesKey)
                    val peerName = json.optString("deviceName", "Receiver")
                    callbacks.onAuthenticated(peerName, activeSessionId)
                }
                "AUTH_REJECTED" -> {
                    manualDisconnect = true
                    val reason = json.optString("reason", "Receiver rejected the pairing request.")
                    webSocket?.close(1000, "Rejected")
                    callbacks.onDisconnected(reason, false)
                }
                "DISCONNECTED_BY_RECEIVER" -> {
                    manualDisconnect = true
                    val reason = json.optString("reason", "Disconnected by Receiver.")
                    webSocket?.close(1000, "Remote disconnect")
                    callbacks.onDisconnected(reason, false)
                }
            }
        }

        private fun handleEncryptedFrame(rawEnvelope: String) {
            val decrypted = SecurityManager.decryptEnvelope(
                envelopeJson = rawEnvelope,
                expectedSessionId = activeSessionId,
                expectedAuthToken = activeAuthToken,
                aesKeyBase64 = activeAesKey
            ).getOrNull() ?: return

            val json = JSONObject(decrypted)
            when (json.optString("type", "")) {
                "ACK" -> {
                    val commandId = json.optString("commandId", "")
                    val sentTs = pendingCommandTimestamps.remove(commandId)
                    val rtt = if (sentTs != null) (System.currentTimeMillis() - sentTs).coerceAtLeast(1L) else 2L
                    callbacks.onCommandAck(commandId, rtt)
                    callbacks.onLatencyUpdated(rtt)
                }
                "PONG" -> {
                    val sentTs = json.optLong("ts", System.currentTimeMillis())
                    val rtt = (System.currentTimeMillis() - sentTs).coerceAtLeast(1L)
                    callbacks.onLatencyUpdated(rtt)
                }
            }
        }

        fun sendCommand(code: String, label: String): Boolean {
            val ws = webSocket ?: return false
            if (activeAesKey.isEmpty() || activeSessionId.isEmpty()) return false
            val commandId = SecurityManager.generateCommandId()
            val now = System.currentTimeMillis()
            pendingCommandTimestamps[commandId] = now

            val plain = JSONObject().apply {
                put("type", "COMMAND")
                put("commandId", commandId)
                put("code", code)
                put("label", label)
                put("ts", now)
            }.toString()

            val encrypted = SecurityManager.encryptEnvelope(
                plaintextJson = plain,
                aesKeyBase64 = activeAesKey,
                sessionId = activeSessionId,
                authToken = activeAuthToken
            )
            return ws.send(encrypted)
        }

        fun sendPing(): Boolean {
            val ws = webSocket ?: return false
            if (activeAesKey.isEmpty() || activeSessionId.isEmpty()) return false
            val plain = JSONObject().apply {
                put("type", "PING")
                put("ts", System.currentTimeMillis())
            }.toString()
            val encrypted = SecurityManager.encryptEnvelope(
                plaintextJson = plain,
                aesKeyBase64 = activeAesKey,
                sessionId = activeSessionId,
                authToken = activeAuthToken
            )
            return ws.send(encrypted)
        }

        fun disconnect(silent: Boolean = false) {
            manualDisconnect = true
            pendingCommandTimestamps.clear()
            runCatching { webSocket?.close(1000, "User disconnected") }
            webSocket = null
            if (!silent) {
                callbacks.onDisconnected("Disconnected", false)
            }
        }
    }
}
