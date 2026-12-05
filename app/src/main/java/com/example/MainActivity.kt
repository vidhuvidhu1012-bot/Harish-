package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.model.ConnectionPhase
import com.example.ui.MainViewModel
import com.example.ui.screens.ControllerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.QRGeneratorScreen
import com.example.ui.screens.QRScannerScreen
import com.example.ui.screens.ReceiverScreen
import com.example.ui.screens.RemoteControlScreen
import com.example.ui.theme.WiFiConnectTheme

object AppRoutes {
    const val HOME = "home"
    const val RECEIVER = "receiver"
    const val QR_GENERATOR = "qr_generator"
    const val CONTROLLER = "controller"
    const val QR_SCANNER = "qr_scanner"
    const val REMOTE_CONTROL = "remote_control"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            WiFiConnectTheme {
                WiFiConnectApp()
            }
        }
    }
}

@Composable
fun WiFiConnectApp(viewModel: MainViewModel = viewModel()) {
    val navController = rememberNavController()

    val deviceName by viewModel.deviceName.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val receiverState by viewModel.receiverState.collectAsStateWithLifecycle()
    val controllerState by viewModel.controllerState.collectAsStateWithLifecycle()
    val customButtons by viewModel.customButtons.collectAsStateWithLifecycle()
    val discoveredReceivers by viewModel.discoveredReceivers.collectAsStateWithLifecycle()
    val isDiscovering by viewModel.isDiscovering.collectAsStateWithLifecycle()
    val discoveryError by viewModel.discoveryError.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME,
        enterTransition = { fadeIn(tween(220)) },
        exitTransition = { fadeOut(tween(180)) }
    ) {
        composable(AppRoutes.HOME) {
            HomeScreen(
                deviceName = deviceName,
                deviceId = viewModel.deviceId,
                networkStatus = networkStatus,
                isReceiverActive = receiverState.isRunning,
                isControllerConnected = controllerState.phase is ConnectionPhase.Connected,
                onRefreshNetwork = viewModel::refreshNetwork,
                onUpdateDeviceName = viewModel::updateDeviceName,
                onOpenReceiver = { navController.navigate(AppRoutes.RECEIVER) },
                onOpenController = {
                    if (controllerState.phase is ConnectionPhase.Connected) {
                        navController.navigate(AppRoutes.REMOTE_CONTROL)
                    } else {
                        navController.navigate(AppRoutes.CONTROLLER)
                    }
                }
            )
        }

        composable(AppRoutes.RECEIVER) {
            ReceiverScreen(
                uiState = receiverState,
                networkStatus = networkStatus,
                onStartReceiver = viewModel::startReceiver,
                onStopReceiver = viewModel::stopReceiver,
                onRotateCredentials = viewModel::rotateReceiverCredentials,
                onToggleRequireApproval = viewModel::toggleRequireApproval,
                onAcceptRequest = viewModel::acceptController,
                onRejectRequest = viewModel::rejectController,
                onDisconnectController = viewModel::disconnectController,
                onDisconnectAll = viewModel::disconnectAllControllers,
                onClearLogs = viewModel::clearCommandLog,
                onExpandQr = { navController.navigate(AppRoutes.QR_GENERATOR) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.QR_GENERATOR) {
            QRGeneratorScreen(
                qrBitmap = receiverState.qrBitmap,
                deviceId = receiverState.deviceId,
                deviceName = receiverState.deviceName,
                networkStatus = networkStatus,
                port = receiverState.port,
                credentials = receiverState.credentials,
                onRotateCredentials = viewModel::rotateReceiverCredentials,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.CONTROLLER) {
            ControllerScreen(
                controllerState = controllerState,
                networkStatus = networkStatus,
                discoveredReceivers = discoveredReceivers,
                isDiscovering = isDiscovering,
                discoveryError = discoveryError,
                onStartDiscovery = viewModel::startDiscovery,
                onStopDiscovery = viewModel::stopDiscovery,
                onOpenQrScanner = { navController.navigate(AppRoutes.QR_SCANNER) },
                onConnectManualOrDiscovered = viewModel::connectManual,
                onCancelConnection = viewModel::disconnectControllerSession,
                onClearError = viewModel::clearControllerError,
                onNavigateToRemote = {
                    navController.navigate(AppRoutes.REMOTE_CONTROL) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.QR_SCANNER) {
            QRScannerScreen(
                controllerState = controllerState,
                onQrValidated = { payload ->
                    viewModel.connectWithQr(payload)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.REMOTE_CONTROL) {
            RemoteControlScreen(
                controllerState = controllerState,
                customButtons = customButtons,
                onSendCommand = { code, label -> viewModel.sendCommand(code, label) },
                onAddCustomButton = viewModel::addCustomButton,
                onRemoveCustomButton = viewModel::removeCustomButton,
                onToggleAutoReconnect = viewModel::toggleAutoReconnect,
                onDisconnect = viewModel::disconnectControllerSession,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
