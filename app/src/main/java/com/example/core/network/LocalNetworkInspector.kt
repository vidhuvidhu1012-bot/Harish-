package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.core.model.NetworkStatus
import com.example.core.model.NetworkTransportType
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Inspects local network interfaces for Wi-Fi, Personal Hotspot (tethering/AP),
 * and local IPv4 reachability without requiring internet access.
 */
class LocalNetworkInspector(private val context: Context) {

    fun inspect(): NetworkStatus {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        val candidates = collectLocalIpv4Interfaces()
        val hotspotInterface = candidates.firstOrNull { isLikelyHotspotInterface(it.first, it.second) }
        val wifiInterface = candidates.firstOrNull { isLikelyWifiInterface(it.first) }

        val hasWifiCap = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasEthernetCap = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val hasCellularCap = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val allIps = candidates.map { it.second }.distinct()

        return when {
            hotspotInterface != null && !hasWifiCap -> {
                NetworkStatus(
                    isConnected = true,
                    transportType = NetworkTransportType.HOTSPOT,
                    primaryIp = hotspotInterface.second,
                    allLocalIps = allIps,
                    networkLabel = "Personal Hotspot (${hotspotInterface.second})",
                    canHostLocal = true,
                    guidanceMessage = "Hotspot active. Connected devices can pair directly without internet."
                )
            }
            hasWifiCap || wifiInterface != null -> {
                val ip = wifiInterface?.second ?: allIps.firstOrNull().orEmpty()
                NetworkStatus(
                    isConnected = ip.isNotEmpty(),
                    transportType = NetworkTransportType.WIFI,
                    primaryIp = ip,
                    allLocalIps = allIps,
                    networkLabel = if (ip.isNotEmpty()) "Local Wi-Fi ($ip)" else "Wi-Fi (No IPv4)",
                    canHostLocal = ip.isNotEmpty(),
                    guidanceMessage = if (ip.isNotEmpty()) {
                        "Ready for local Wi-Fi pairing. No internet connection required."
                    } else {
                        "Wi-Fi connected, waiting for local IPv4 assignment."
                    }
                )
            }
            hotspotInterface != null -> {
                NetworkStatus(
                    isConnected = true,
                    transportType = NetworkTransportType.HOTSPOT,
                    primaryIp = hotspotInterface.second,
                    allLocalIps = allIps,
                    networkLabel = "Hotspot (${hotspotInterface.second})",
                    canHostLocal = true,
                    guidanceMessage = "Hotspot interface ready for local pairing."
                )
            }
            hasEthernetCap && allIps.isNotEmpty() -> {
                NetworkStatus(
                    isConnected = true,
                    transportType = NetworkTransportType.ETHERNET,
                    primaryIp = allIps.first(),
                    allLocalIps = allIps,
                    networkLabel = "Local LAN (${allIps.first()})",
                    canHostLocal = true,
                    guidanceMessage = "Local Ethernet active for direct WebSocket pairing."
                )
            }
            hasCellularCap -> {
                NetworkStatus(
                    isConnected = true,
                    transportType = NetworkTransportType.CELLULAR_ONLY,
                    primaryIp = allIps.firstOrNull().orEmpty(),
                    allLocalIps = allIps,
                    networkLabel = "Cellular Data Only",
                    canHostLocal = allIps.isNotEmpty(),
                    guidanceMessage = "Devices on different networks or cellular data require a secure relay server, or connect both devices to the same Wi-Fi or Personal Hotspot."
                )
            }
            else -> {
                NetworkStatus(
                    isConnected = false,
                    transportType = NetworkTransportType.OFFLINE,
                    primaryIp = "",
                    allLocalIps = emptyList(),
                    networkLabel = "No Local Network",
                    canHostLocal = false,
                    guidanceMessage = "Enable Wi-Fi or Personal Hotspot on both devices to pair locally without internet."
                )
            }
        }
    }

    private fun collectLocalIpv4Interfaces(): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val name = intf.name.lowercase()
                // Skip cellular rmnet/ccmni interfaces when preferring LAN/Hotspot
                val isCellularName = name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("pdp")
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (!isCellularName || isPrivateLanIp(ip)) {
                            results.add(name to ip)
                        }
                    }
                }
            }
        }
        // Sort so wlan/ap/eth appear before others
        return results.sortedBy { (name, ip) ->
            when {
                name.startsWith("wlan") -> 0
                name.startsWith("ap") || name.startsWith("swlan") -> 1
                name.startsWith("eth") -> 2
                isPrivateLanIp(ip) -> 3
                else -> 4
            }
        }
    }

    private fun isLikelyWifiInterface(name: String): Boolean {
        return name.startsWith("wlan0") || name.startsWith("wifi") || name == "eth0"
    }

    private fun isLikelyHotspotInterface(name: String, ip: String): Boolean {
        return name.startsWith("ap") ||
            name.startsWith("swlan") ||
            name.startsWith("wlan1") ||
            name.startsWith("softap") ||
            name.startsWith("rndis") ||
            ip.startsWith("192.168.43.") ||
            ip.startsWith("192.168.49.") ||
            ip.startsWith("172.20.10.")
    }

    private fun isPrivateLanIp(ip: String): Boolean {
        return ip.startsWith("192.168.") ||
            ip.startsWith("10.") ||
            (ip.startsWith("172.") && runCatching {
                val second = ip.split(".")[1].toInt()
                second in 16..31
            }.getOrDefault(false))
    }
}
