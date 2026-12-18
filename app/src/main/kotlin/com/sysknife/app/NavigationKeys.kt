package com.sysknife.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute : NavKey

@Serializable data object SettingsRoute : NavKey

@Serializable
data class CloudToolsRoute(
  val providerName: String = "GCP",
) : NavKey

@Serializable
data class LocalDomainRoute(
  val modeName: String = "AD_DISCOVERY",
) : NavKey

@Serializable
data class RemoteRoute(
  val prefillAddress: String = "",
  val prefillProtocolName: String = "",
) : NavKey

@Serializable
data class RemoteConsoleRoute(
  val hostId: String = "",
  val protocolName: String,
  val host: String,
  val port: Int,
  val username: String = "",
  val securityModeName: String = "STANDARD",
) : NavKey

@Serializable data object NetworkScannerRoute : NavKey

@Serializable data object WifiScannerRoute : NavKey

@Serializable data class HackingRoute(val initialMode: String = "WEB_RECON") : NavKey

@Serializable data object ChmodRoute : NavKey

@Serializable data class SubnetRoute(val initialIp: String = "192.168.1.10", val initialPrefix: Int = 24) : NavKey

@Serializable data class PingRoute(val initialHost: String = "1.1.1.1") : NavKey

@Serializable data class DnsRoute(val initialDomain: String = "example.com") : NavKey

@Serializable data class PortScanRoute(val initialHost: String = "192.168.1.1") : NavKey

@Serializable data object EncodersRoute : NavKey

@Serializable data object ReferenceRoute : NavKey
