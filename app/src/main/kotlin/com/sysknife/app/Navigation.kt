package com.sysknife.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sysknife.app.domain.AppSettings
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.domain.RemoteSecurityMode
import com.sysknife.app.domain.SavedHost
import com.sysknife.app.ui.chmod.ChmodScreen
import com.sysknife.app.ui.cloud.CloudToolsScreen
import com.sysknife.app.ui.components.AdaptiveQuarterScaffold
import com.sysknife.app.ui.dashboard.DashboardScreen
import com.sysknife.app.ui.dns.DnsScreen
import com.sysknife.app.ui.domaintools.LocalDomainMode
import com.sysknife.app.ui.domaintools.LocalDomainScreen
import com.sysknife.app.ui.encoders.EncodersScreen
import com.sysknife.app.ui.ping.PingScreen
import com.sysknife.app.ui.portscan.PortScanScreen
import com.sysknife.app.ui.reference.ReferenceScreen
import com.sysknife.app.ui.remote.RemoteConsoleScreen
import com.sysknife.app.ui.remote.RemoteScreen
import com.sysknife.app.ui.scanner.NetworkScannerScreen
import com.sysknife.app.ui.settings.SettingsScreen
import com.sysknife.app.ui.subnet.SubnetScreen

@Composable
fun MainNavigation(
  settings: AppSettings,
  savedHosts: List<SavedHost>,
  onUpdateSettings: (AppSettings) -> Unit,
  onSaveHost: (SavedHost) -> Unit,
  onDeleteHost: (String) -> Unit,
  onToggleFavoriteHost: (String) -> Unit,
) {
  val context = LocalContext.current
  val backStack = rememberNavBackStack(DashboardRoute)
  val localSnapshot = remember { NetworkInfoProvider.readSnapshot(context) }
  val activeRoute: NavKey = backStack.lastOrNull() ?: DashboardRoute

  fun selectTopLevelSection(target: NavKey) {
    val resolvedTarget =
      when (target) {
        is SubnetRoute -> SubnetRoute(localSnapshot.primaryIpv4, localSnapshot.primaryPrefix)
        is PortScanRoute -> PortScanRoute(localSnapshot.primaryIpv4)
        else -> target
      }
    while (backStack.size > 1) {
      backStack.removeLastOrNull()
    }
    if (resolvedTarget !is DashboardRoute) {
      backStack.add(resolvedTarget)
    }
  }

  AdaptiveQuarterScaffold(
    activeRoute = activeRoute,
    savedHostCount = savedHosts.size,
    localIpLabel = "${localSnapshot.primaryIpv4}/${localSnapshot.primaryPrefix}",
    onSelectSection = ::selectTopLevelSection,
  ) { isExpandedLandscape ->
    val showTopLevelBack = !isExpandedLandscape

    NavDisplay(
      backStack = backStack,
      onBack = { backStack.removeLastOrNull() },
      entryProvider =
        entryProvider {
          entry<DashboardRoute> {
            DashboardScreen(
              savedHostCount = savedHosts.size,
              isExpandedLandscape = isExpandedLandscape,
              onOpenSettings = { backStack.add(SettingsRoute) },
              onNavigate = { route -> backStack.add(route) },
            )
          }
          entry<SettingsRoute> {
            SettingsScreen(
              settings = settings,
              savedHostCount = savedHosts.size,
              showBackButton = showTopLevelBack,
              onUpdateSettings = onUpdateSettings,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<CloudToolsRoute> { key ->
            CloudToolsScreen(
              initialProvider = CloudProvider.fromName(key.providerName),
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<LocalDomainRoute> { key ->
            val mode =
              LocalDomainMode.entries.firstOrNull { it.name == key.modeName } ?: LocalDomainMode.AD_DISCOVERY
            LocalDomainScreen(
              initialMode = mode,
              defaultDnsServer = settings.defaultDnsServer,
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<RemoteRoute> { key ->
            val proto = key.prefillProtocolName.takeIf { it.isNotBlank() }?.let { RemoteProtocol.fromName(it) }
            RemoteScreen(
              hosts = savedHosts,
              prefillAddress = key.prefillAddress,
              prefillProtocol = proto,
              showBackButton = showTopLevelBack,
              onSaveHost = onSaveHost,
              onDeleteHost = onDeleteHost,
              onToggleFavorite = onToggleFavoriteHost,
              onOpenConsole = { hostObj ->
                backStack.add(
                  RemoteConsoleRoute(
                    hostId = hostObj.id,
                    protocolName = hostObj.protocol.name,
                    host = hostObj.address,
                    port = hostObj.port,
                    username = hostObj.username,
                    securityModeName = hostObj.securityMode.name,
                  ),
                )
              },
              onPingHost = { host -> backStack.add(PingRoute(host)) },
              onScanHost = { host -> backStack.add(PortScanRoute(host)) },
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<RemoteConsoleRoute> { key ->
            val savedMatch = savedHosts.firstOrNull { it.id == key.hostId }
            RemoteConsoleScreen(
              protocol = RemoteProtocol.fromName(key.protocolName),
              initialHost = key.host,
              initialPort = key.port,
              initialUsername = key.username,
              initialSecurityMode = savedMatch?.securityMode ?: RemoteSecurityMode.fromName(key.securityModeName),
              initialPrivateKeyPem = savedMatch?.privateKeyPem ?: "",
              initialPinnedFingerprint = savedMatch?.pinnedFingerprint ?: "",
              initialStrictCertVerify = savedMatch?.strictCertVerify ?: true,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<NetworkScannerRoute> {
            NetworkScannerScreen(
              scanTimeoutMs = settings.scanTimeoutMs,
              scanConcurrency = settings.scanConcurrency,
              showBackButton = showTopLevelBack,
              onSaveToHosts = onSaveHost,
              onOpenRemote = { address, protocol ->
                backStack.add(RemoteRoute(prefillAddress = address, prefillProtocolName = protocol.name))
              },
              onPingHost = { host -> backStack.add(PingRoute(host)) },
              onPortScanHost = { host -> backStack.add(PortScanRoute(host)) },
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<ChmodRoute> {
            ChmodScreen(
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<SubnetRoute> { key ->
            SubnetScreen(
              initialIp = key.initialIp,
              initialPrefix = key.initialPrefix,
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
              onPingHost = { host -> backStack.add(PingRoute(host)) },
              onScanHost = { host -> backStack.add(PortScanRoute(host)) },
            )
          }
          entry<PingRoute> { key ->
            PingScreen(
              initialHost = key.initialHost,
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
              onScanHost = { host -> backStack.add(PortScanRoute(host)) },
              onDnsLookup = { host -> backStack.add(DnsRoute(host)) },
            )
          }
          entry<DnsRoute> { key ->
            DnsScreen(
              initialDomain = key.initialDomain,
              defaultDnsServer = settings.defaultDnsServer,
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
              onPingHost = { host -> backStack.add(PingRoute(host)) },
              onScanHost = { host -> backStack.add(PortScanRoute(host)) },
            )
          }
          entry<PortScanRoute> { key ->
            PortScanScreen(
              initialHost = key.initialHost,
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<EncodersRoute> {
            EncodersScreen(
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
          entry<ReferenceRoute> {
            ReferenceScreen(
              showBackButton = showTopLevelBack,
              onBack = { backStack.removeLastOrNull() },
            )
          }
        },
    )
  }
}
