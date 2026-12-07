package com.sysknife.app.domain

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

data class LocalNetworkSnapshot(
  val transportLabel: String,
  val primaryIpv4: String,
  val primaryPrefix: Int,
  val hostname: String,
  val dnsServers: List<String>,
  val interfaces: List<InterfaceSummary>,
)

data class InterfaceSummary(
  val name: String,
  val ipv4: String,
  val prefix: Int,
  val mtu: Int,
)

object NetworkInfoProvider {
  fun readSnapshot(context: Context): LocalNetworkSnapshot {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNetwork = cm?.activeNetwork
    val capabilities = activeNetwork?.let { cm.getNetworkCapabilities(it) }
    val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

    val transportLabel =
      when {
        capabilities == null -> "Offline"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN Tunnel"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
        else -> "Connected"
      }

    val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()

    val interfaces = mutableListOf<InterfaceSummary>()
    var primaryAddr: Inet4Address? = null
    try {
      val netIfs = NetworkInterface.getNetworkInterfaces()
      if (netIfs != null) {
        for (nif in netIfs) {
          if (!nif.isUp || nif.isLoopback) continue
          for (ifAddr in nif.interfaceAddresses) {
            val addr = ifAddr.address
            if (addr is Inet4Address && !addr.isLoopbackAddress) {
              if (primaryAddr == null) primaryAddr = addr
              interfaces +=
                InterfaceSummary(
                  name = nif.name,
                  ipv4 = addr.hostAddress ?: continue,
                  prefix = ifAddr.networkPrefixLength.toInt().coerceIn(0, 32),
                  mtu = nif.mtu,
                )
            }
          }
        }
      }
    } catch (_: Exception) {
    }

    val primary = interfaces.firstOrNull()
    val hostname = resolveDeviceHostname(context, primaryAddr)

    return LocalNetworkSnapshot(
      transportLabel = transportLabel,
      primaryIpv4 = primary?.ipv4 ?: "127.0.0.1",
      primaryPrefix = primary?.prefix ?: 24,
      hostname = hostname,
      dnsServers = dnsServers,
      interfaces = interfaces,
    )
  }

  private fun resolveDeviceHostname(context: Context, primaryAddr: Inet4Address?): String {
    val deviceName =
      try {
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.trim()
      } catch (_: Exception) {
        null
      }
    if (!deviceName.isNullOrBlank()) return deviceName

    val canonical =
      try {
        primaryAddr?.hostName?.takeIf { it != primaryAddr.hostAddress && it != "localhost" }
      } catch (_: Exception) {
        null
      }
    if (!canonical.isNullOrBlank()) return canonical

    val local =
      try {
        InetAddress.getLocalHost().hostName?.takeIf { it.isNotBlank() && it != "localhost" }
      } catch (_: Exception) {
        null
      }
    if (!local.isNullOrBlank()) return local

    return Build.MODEL.ifBlank { "android-host" }
  }
}
