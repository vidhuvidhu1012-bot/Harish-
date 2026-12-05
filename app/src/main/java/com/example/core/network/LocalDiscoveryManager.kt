package com.example.core.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.core.model.DiscoveredReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.charset.StandardCharsets

/**
 * Provides zero-config local network discovery via Android NsdManager (mDNS / DNS-SD)
 * over the same Wi-Fi or Personal Hotspot without internet connectivity.
 */
class LocalDiscoveryManager(context: Context) {

    companion object {
        private const val SERVICE_TYPE = "_wificonn._tcp."
        private const val SERVICE_PREFIX = "WiFiConn-"
    }

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private var multicastLock: WifiManager.MulticastLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredReceivers = MutableStateFlow<List<DiscoveredReceiver>>(emptyList())
    val discoveredReceivers: StateFlow<List<DiscoveredReceiver>> = _discoveredReceivers.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveryError = MutableStateFlow<String?>(null)
    val discoveryError: StateFlow<String?> = _discoveryError.asStateFlow()

    fun registerReceiverService(deviceId: String, deviceName: String, port: Int) {
        unregisterReceiverService()
        acquireMulticastLock()

        val info = NsdServiceInfo().apply {
            serviceName = "$SERVICE_PREFIX${deviceId.takeLast(6)}"
            serviceType = SERVICE_TYPE
            setPort(port)
            setAttribute("deviceId", deviceId)
            setAttribute("deviceName", deviceName.take(32))
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                _discoveryError.value = "Local discovery registration failed (code $errorCode)."
            }
            override fun onServiceUnregistered(arg0: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            _discoveryError.value = "Could not advertise mDNS service: ${it.localizedMessage}"
        }
    }

    fun unregisterReceiverService() {
        registrationListener?.let { listener ->
            runCatching { nsdManager.unregisterService(listener) }
        }
        registrationListener = null
        releaseMulticastLockIfIdle()
    }

    fun startDiscovery(localDeviceId: String) {
        stopDiscovery()
        _discoveredReceivers.value = emptyList()
        _discoveryError.value = null
        acquireMulticastLock()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_wificonn")) return
                resolveFoundService(service, localDeviceId)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredReceivers.update { current ->
                    current.filterNot { it.serviceName == service.serviceName }
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
                _discoveryError.value = "Local discovery failed to start (code $errorCode)."
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }
        }
        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            _isDiscovering.value = false
            _discoveryError.value = "mDNS discovery unavailable: ${it.localizedMessage}"
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        _isDiscovering.value = false
        releaseMulticastLockIfIdle()
    }

    @Suppress("DEPRECATION")
    private fun resolveFoundService(service: NsdServiceInfo, localDeviceId: String) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit

            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val hostAddress = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    resolved.hostAddresses.firstOrNull { it is java.net.Inet4Address }?.hostAddress
                        ?: resolved.hostAddresses.firstOrNull()?.hostAddress
                } else {
                    resolved.host?.hostAddress
                } ?: return

                val attrs = resolved.attributes
                val foundId = attrs["deviceId"]?.toString(StandardCharsets.UTF_8) ?: resolved.serviceName
                if (foundId == localDeviceId) return

                val foundName = attrs["deviceName"]?.toString(StandardCharsets.UTF_8)
                    ?.ifBlank { resolved.serviceName }
                    ?: resolved.serviceName

                val entry = DiscoveredReceiver(
                    serviceName = resolved.serviceName,
                    deviceName = foundName,
                    deviceId = foundId,
                    host = hostAddress,
                    port = resolved.port
                )
                _discoveredReceivers.update { list ->
                    (list.filterNot { it.serviceName == entry.serviceName } + entry)
                        .sortedBy { it.deviceName }
                }
            }
        }
        runCatching {
            nsdManager.resolveService(service, resolveListener)
        }
    }

    private fun acquireMulticastLock() {
        if (multicastLock == null) {
            multicastLock = wifiManager?.createMulticastLock("WiFiConnectControllerLock")?.apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            if (multicastLock?.isHeld == false) multicastLock?.acquire()
        }
    }

    private fun releaseMulticastLockIfIdle() {
        if (registrationListener == null && discoveryListener == null) {
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock?.release()
            }
        }
    }
}
