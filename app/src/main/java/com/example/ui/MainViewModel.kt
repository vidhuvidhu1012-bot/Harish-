package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.core.model.AccentTone
import com.example.core.model.CustomButtonConfig
import com.example.core.model.DiscoveredReceiver
import com.example.core.model.NetworkStatus
import com.example.core.model.PairingPayload
import com.example.core.network.ConnectionManager
import com.example.core.network.ControllerUiState
import com.example.core.network.ReceiverUiState
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val connectionManager = ConnectionManager.getInstance(application)

    val deviceId: String = connectionManager.deviceId
    val deviceName: StateFlow<String> = connectionManager.deviceName
    val networkStatus: StateFlow<NetworkStatus> = connectionManager.networkStatus
    val receiverState: StateFlow<ReceiverUiState> = connectionManager.receiverState
    val controllerState: StateFlow<ControllerUiState> = connectionManager.controllerState
    val customButtons: StateFlow<List<CustomButtonConfig>> = connectionManager.customButtons
    val discoveredReceivers: StateFlow<List<DiscoveredReceiver>> = connectionManager.discoveredReceivers
    val isDiscovering: StateFlow<Boolean> = connectionManager.isDiscovering
    val discoveryError: StateFlow<String?> = connectionManager.discoveryError

    fun refreshNetwork() = connectionManager.refreshNetworkStatus()
    fun updateDeviceName(name: String) = connectionManager.updateDeviceName(name)

    // Receiver
    fun startReceiver() = connectionManager.startReceiverMode()
    fun stopReceiver() = connectionManager.stopReceiverMode()
    fun rotateReceiverCredentials() = connectionManager.rotateReceiverCredentials()
    fun toggleRequireApproval(requireApproval: Boolean) =
        connectionManager.toggleRequireApproval(requireApproval)
    fun acceptController(connectionId: String) = connectionManager.acceptControllerRequest(connectionId)
    fun rejectController(connectionId: String) = connectionManager.rejectControllerRequest(connectionId)
    fun disconnectController(connectionId: String) = connectionManager.disconnectController(connectionId)
    fun disconnectAllControllers() = connectionManager.disconnectAllControllers()
    fun clearCommandLog() = connectionManager.clearCommandLog()

    // Controller
    fun startDiscovery() = connectionManager.startLocalDiscovery()
    fun stopDiscovery() = connectionManager.stopLocalDiscovery()
    fun connectWithQr(payload: PairingPayload) = connectionManager.connectWithQrPayload(payload)
    fun connectManual(host: String, port: Int, name: String) =
        connectionManager.connectToDiscoveredOrManual(host, port, name)
    fun sendCommand(code: String, label: String) = connectionManager.sendRemoteCommand(code, label)
    fun toggleAutoReconnect(enabled: Boolean) = connectionManager.toggleAutoReconnect(enabled)
    fun disconnectControllerSession() = connectionManager.disconnectControllerSession()
    fun clearControllerError() = connectionManager.clearControllerError()

    // Custom Buttons
    fun addCustomButton(label: String, commandCode: String, iconKey: String, accentTone: AccentTone) =
        connectionManager.addCustomButton(label, commandCode, iconKey, accentTone)
    fun removeCustomButton(id: String) = connectionManager.removeCustomButton(id)
}
