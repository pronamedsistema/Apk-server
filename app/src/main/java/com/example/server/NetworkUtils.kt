package com.example.server

import com.example.data.NetworkAddressInfo
import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    fun getLocalIpv4Addresses(): List<NetworkAddressInfo> {
        val results = mutableListOf<NetworkAddressInfo>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (nif in interfaces) {
                if (!nif.isUp) continue
                val addrs = nif.inetAddresses
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        results += NetworkAddressInfo(
                            interfaceName = nif.name ?: "net",
                            ip = ip,
                            isLoopback = addr.isLoopbackAddress
                        )
                    }
                }
            }
        }
        return results.sortedWith(
            compareBy<NetworkAddressInfo> { it.isLoopback }
                .thenByDescending { it.interfaceName.startsWith("wlan") || it.interfaceName.startsWith("eth") }
                .thenBy { it.interfaceName }
        )
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatUptime(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
