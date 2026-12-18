package com.konjed.ray.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Finds this phone's address on the networks other devices can reach it through:
 * its own hotspot (and USB / Bluetooth tethering), or the Wi-Fi it is connected to.
 */
object LanShare {
    enum class Kind { Hotspot, Usb, Bluetooth, WiFi, Ethernet }
    data class Addr(val ip: String, val kind: Kind, val iface: String)

    /** Never offered: mobile data, the VPN itself, loopback and other internal links. */
    private val skip = listOf("lo", "tun", "rmnet", "ccmni", "v4-", "clat", "dummy", "ifb", "ip6", "sit", "gre", "erspan", "r_rmnet", "seth", "pdp")

    /** Set by screenshot tests, which have no real network. */
    internal var preview: List<Addr>? = null

    fun addresses(ctx: Context): List<Addr> = preview ?: runCatching {
        // interfaces that are this phone's own Wi-Fi connection (as a client), so every other Wi-Fi interface is the hotspot
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val wifiClient = cm?.allNetworks.orEmpty().mapNotNull { n ->
            val caps = cm?.getNetworkCapabilities(n) ?: return@mapNotNull null
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) cm.getLinkProperties(n)?.interfaceName else null
        }.toSet()
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { ni -> runCatching { ni.isUp && !ni.isLoopback }.getOrDefault(false) && skip.none { ni.name.startsWith(it) } }
            .flatMap { ni ->
                val kind = kindOf(ni.name, ni.name in wifiClient) ?: return@flatMap emptyList()
                ni.inetAddresses.toList().filterIsInstance<Inet4Address>()
                    .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    .map { Addr(it.hostAddress.orEmpty(), kind, ni.name) }
            }
            .distinctBy { it.ip }
            .sortedBy { it.kind.ordinal }
    }.getOrDefault(emptyList())

    internal fun kindOf(name: String, isWifiClient: Boolean): Kind? = when {
        name.startsWith("rndis") || name.startsWith("usb") || name.startsWith("ncm") -> Kind.Usb
        name.startsWith("bt-pan") || name.startsWith("bnep") -> Kind.Bluetooth
        name.startsWith("eth") -> Kind.Ethernet
        name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") || name.startsWith("wigig") ->
            if (isWifiClient) Kind.WiFi else Kind.Hotspot
        else -> null
    }
}
