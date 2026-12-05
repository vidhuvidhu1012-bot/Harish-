package com.example

import com.example.core.model.PairingPayload
import com.example.core.network.WebSocketManager
import com.example.core.security.SecurityManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WiFiConnectControllerTest {

    @Test
    fun `qr payload encode and parse round trip succeeds`() {
        val creds = SecurityManager.generateSessionCredentials()
        val payload = PairingPayload(
            deviceId = "WCC-AABBCCDD",
            deviceName = "Living Room Receiver",
            host = "192.168.1.50",
            allIps = listOf("192.168.1.50", "192.168.43.1"),
            port = 8765,
            sessionId = creds.sessionId,
            authToken = creds.authToken,
            aesKey = creds.aesKeyBase64,
            networkMode = "Wi-Fi Network"
        )

        val encoded = SecurityManager.encodeQrPayload(payload)
        val parsed = SecurityManager.parseQrPayload(encoded)

        assertTrue(parsed.isSuccess)
        val decoded = parsed.getOrThrow()
        assertEquals("WCC-AABBCCDD", decoded.deviceId)
        assertEquals("192.168.1.50", decoded.host)
        assertEquals(2, decoded.allIps.size)
        assertEquals(creds.sessionId, decoded.sessionId)
        assertEquals(creds.authToken, decoded.authToken)
        assertEquals(creds.aesKeyBase64, decoded.aesKey)
    }

    @Test
    fun `invalid qr payload is rejected cleanly`() {
        val result = SecurityManager.parseQrPayload("https://example.com/not-a-controller-qr")
        assertTrue(result.isFailure)
    }

    @Test
    fun `aes gcm encryption and hmac verification detects tampering`() {
        val creds = SecurityManager.generateSessionCredentials()
        val plaintext = """{"type":"COMMAND","code":"PLAY_PAUSE","label":"Play / Pause"}"""

        val encrypted = SecurityManager.encryptEnvelope(
            plaintextJson = plaintext,
            aesKeyBase64 = creds.aesKeyBase64,
            sessionId = creds.sessionId,
            authToken = creds.authToken
        )

        val decrypted = SecurityManager.decryptEnvelope(
            envelopeJson = encrypted,
            expectedSessionId = creds.sessionId,
            expectedAuthToken = creds.authToken,
            aesKeyBase64 = creds.aesKeyBase64
        )
        assertTrue(decrypted.isSuccess)
        assertEquals(plaintext, decrypted.getOrThrow())

        val wrongToken = SecurityManager.decryptEnvelope(
            envelopeJson = encrypted,
            expectedSessionId = creds.sessionId,
            expectedAuthToken = "wrong-token",
            aesKeyBase64 = creds.aesKeyBase64
        )
        assertFalse(wrongToken.isSuccess)
    }

    @Test
    fun `zxing qr matrix generation produces valid square matrix`() {
        val matrix = QRCodeWriter().encode("test-payload", BarcodeFormat.QR_CODE, 256, 256)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
    }

    @Test
    fun `websocket server and client perform authenticated encrypted command roundtrip`() {
        val port = ServerSocket(0).use { it.localPort }
        val creds = SecurityManager.generateSessionCredentials()

        val serverStartedLatch = CountDownLatch(1)
        val authLatch = CountDownLatch(1)
        val commandReceivedLatch = CountDownLatch(1)
        val ackLatch = CountDownLatch(1)

        var receivedCode = ""

        val server = WebSocketManager.ReceiverSocketServer(
            port = port,
            receiverDeviceId = "WCC-RCV1",
            receiverDeviceName = "Test Receiver",
            sessionIdProvider = { creds.sessionId },
            authTokenProvider = { creds.authToken },
            aesKeyProvider = { creds.aesKeyBase64 },
            autoAcceptVerifiedQrProvider = { true },
            callbacks = WebSocketManager.ReceiverCallbacks(
                onListeningStarted = { serverStartedLatch.countDown() },
                onServerError = {},
                onPendingApprovalChanged = {},
                onConnectedControllersChanged = {},
                onCommandReceived = { evt ->
                    receivedCode = evt.commandCode
                    commandReceivedLatch.countDown()
                }
            )
        )
        server.start()
        assertTrue("Server failed to start", serverStartedLatch.await(5, TimeUnit.SECONDS))

        val client = WebSocketManager.ControllerSocketClient(
            callbacks = object : WebSocketManager.ClientCallbacks {
                override fun onConnecting(targetLabel: String) = Unit
                override fun onAwaitingApproval(receiverName: String) = Unit
                override fun onAuthenticated(peerName: String, sessionId: String) {
                    authLatch.countDown()
                }
                override fun onCommandAck(commandId: String, latencyMs: Long) {
                    ackLatch.countDown()
                }
                override fun onLatencyUpdated(latencyMs: Long) = Unit
                override fun onDisconnected(reason: String, wasRemoteOrError: Boolean) = Unit
            }
        )

        try {
            client.connect(
                host = "127.0.0.1",
                port = port,
                mode = "QR_TOKEN",
                localDeviceId = "WCC-CTL1",
                localDeviceName = "Test Controller",
                sessionId = creds.sessionId,
                authToken = creds.authToken,
                aesKey = creds.aesKeyBase64
            )

            assertTrue("Client failed to authenticate", authLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Failed to send encrypted command", client.sendCommand("UP", "Up"))
            assertTrue("Server did not receive command", commandReceivedLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Client did not receive ACK", ackLatch.await(5, TimeUnit.SECONDS))
            assertEquals("UP", receivedCode)
        } finally {
            client.disconnect(silent = true)
            server.stop(300)
        }
    }
}
