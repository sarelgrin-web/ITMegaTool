package com.sysknife.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.sysknife.app.ChmodRoute
import com.sysknife.app.CloudToolsRoute
import com.sysknife.app.DnsRoute
import com.sysknife.app.EncodersRoute
import com.sysknife.app.HackingRoute
import com.sysknife.app.LocalDomainRoute
import com.sysknife.app.NetworkScannerRoute
import com.sysknife.app.PingRoute
import com.sysknife.app.PortScanRoute
import com.sysknife.app.ReferenceRoute
import com.sysknife.app.RemoteRoute
import com.sysknife.app.SubnetRoute
import com.sysknife.app.WifiScannerRoute
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.LocalNetworkSnapshot
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.HoloGradientDivider
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.domaintools.LocalDomainMode
import com.sysknife.app.ui.theme.AwsOrange
import com.sysknife.app.ui.theme.AzureBlue
import com.sysknife.app.ui.theme.GcpBlue
import com.sysknife.app.ui.theme.HoloAmber
import com.sysknife.app.ui.theme.HoloCoral
import com.sysknife.app.ui.theme.HoloCyan
import com.sysknife.app.ui.theme.HoloEmerald
import com.sysknife.app.ui.theme.HoloViolet
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme

private data class ToolEntry(
  val title: String,
  val subtitle: String,
  val category: String,
  val icon: ImageVector,
  val accent: Color,
  val route: NavKey,
  val keywords: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
  savedHostCount: Int,
  activeConsoleCount: Int = 0,
  isExpandedLandscape: Boolean = false,
  onOpenSettings: () -> Unit,
  onResumeConsoles: () -> Unit = {},
  onNavigate: (NavKey) -> Unit,
) {
  val context = LocalContext.current
  val holo = LocalHoloTokens.current
  var isSearchActive by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var networkSnapshot by remember { mutableStateOf(NetworkInfoProvider.readSnapshot(context)) }

  val categoryOrder =
    listOf(
      "Remote Control",
      "Cloud Computing",
      "Local Domains",
      "Networking",
      "Hacking",
      "Linux & Sysadmin",
      "Reference",
    )

  val allTools =
    remember(networkSnapshot, savedHostCount, activeConsoleCount) {
      listOf(
        ToolEntry(
          title = "Remote & Hosts",
          subtitle = "SSH keys, Telnet TLS, RDP NLA, VNC, SMB, WinRM ($savedHostCount)",
          category = "Remote Control",
          icon = Icons.Default.DesktopWindows,
          accent = HoloCyan,
          route = RemoteRoute(),
          keywords = "remote ssh rdp telnet vnc sftp smb winrm hosts inventory keys tls cert nla",
        ),
        ToolEntry(
          title = if (activeConsoleCount > 0) "Active Consoles ($activeConsoleCount)" else "SSH / Telnet Console",
          subtitle =
            if (activeConsoleCount > 0) "Return to live multi-tab SSH & Telnet sessions"
            else "Launch multi-tab interactive SSH & Telnet sessions",
          category = "Remote Control",
          icon = Icons.Default.Hub,
          accent = HoloEmerald,
          route = com.sysknife.app.RemoteConsoleRoute(protocolName = "SSH", host = "", port = 22),
          keywords = "ssh telnet console terminal session tabs multi live",
        ),
        ToolEntry(
          title = "Google Cloud (GCP)",
          subtitle = "Region latency, VPC CIDR & gcloud CLI builder",
          category = "Cloud Computing",
          icon = Icons.Default.Cloud,
          accent = GcpBlue,
          route = CloudToolsRoute(CloudProvider.GCP.name),
          keywords = "cloud gcp google gs gcloud gke iap compute bucket metadata latency",
        ),
        ToolEntry(
          title = "Microsoft Azure",
          subtitle = "Region latency, VNet CIDR & az CLI builder",
          category = "Cloud Computing",
          icon = Icons.Default.Cloud,
          accent = AzureBlue,
          route = CloudToolsRoute(CloudProvider.AZURE.name),
          keywords = "cloud azure microsoft az aks vnet nsg bastion imds latency",
        ),
        ToolEntry(
          title = "Amazon Web Services",
          subtitle = "Region latency, VPC CIDR & aws CLI builder",
          category = "Cloud Computing",
          icon = Icons.Default.Cloud,
          accent = AwsOrange,
          route = CloudToolsRoute(CloudProvider.AWS.name),
          keywords = "cloud aws amazon ec2 eks s3 ssm imdsv2 vpc latency",
        ),
        ToolEntry(
          title = "AD & DC Health",
          subtitle = "Domain SRV discovery, Kerberos/LDAP/SMB port matrix",
          category = "Local Domains",
          icon = Icons.Default.Domain,
          accent = HoloViolet,
          route = LocalDomainRoute(LocalDomainMode.AD_DISCOVERY.name),
          keywords = "local domain active directory ad dc srv kerberos ldap gc dcdiag nltest",
        ),
        ToolEntry(
          title = "LDAPS / TLS Certs",
          subtitle = "Inspect DC 636/3269/5986 certs, expiry & SHA-256 pin",
          category = "Local Domains",
          icon = Icons.Default.VerifiedUser,
          accent = HoloEmerald,
          route = LocalDomainRoute(LocalDomainMode.LDAPS_TLS.name),
          keywords = "ldaps tls ssl certificate expiry fingerprint sha256 domain controller 636",
        ),
        ToolEntry(
          title = "Network Scanner",
          subtitle = "Scoped LAN/CIDR/Range discovery & CSV/JSON export",
          category = "Networking",
          icon = Icons.Default.Lan,
          accent = HoloEmerald,
          route = NetworkScannerRoute,
          keywords = "network scanner lan discovery ip range cidr devices mac vendor export csv json",
        ),
        ToolEntry(
          title = "Wi-Fi Scanner",
          subtitle = "Detailed AP discovery: band, channel, RSSI, OUI & security",
          category = "Networking",
          icon = Icons.Default.Wifi,
          accent = HoloCyan,
          route = WifiScannerRoute,
          keywords = "wifi wireless wlan scanner ssid bssid rssi dbm channel 2.4 5 6 ghz wpa3 wpa2 wps",
        ),
        ToolEntry(
          title = "Subnet / CIDR",
          subtitle = "IPv4 ranges, masks, wildcards & binary",
          category = "Networking",
          icon = Icons.Default.Calculate,
          accent = HoloCyan,
          route = SubnetRoute(networkSnapshot.primaryIpv4, networkSnapshot.primaryPrefix),
          keywords = "subnet cidr ipv4 mask broadcast wildcard vlan",
        ),
        ToolEntry(
          title = "Ping Monitor",
          subtitle = "Live RTT sparkline, jitter & packet loss",
          category = "Networking",
          icon = Icons.Default.NetworkPing,
          accent = HoloCyan,
          route = PingRoute("1.1.1.1"),
          keywords = "ping icmp latency rtt jitter packet loss reachability",
        ),
        ToolEntry(
          title = "DNS Toolkit",
          subtitle = "A, AAAA, MX, TXT, NS, PTR, SRV over UDP/53",
          category = "Networking",
          icon = Icons.Default.Dns,
          accent = HoloViolet,
          route = DnsRoute("example.com"),
          keywords = "dns dig nslookup mx txt spf aaaa ptr srv resolver",
        ),
        ToolEntry(
          title = "Port Scanner",
          subtitle = "Fast TCP probe with service fingerprints",
          category = "Networking",
          icon = Icons.Default.Radar,
          accent = HoloAmber,
          route = PortScanRoute(networkSnapshot.primaryIpv4),
          keywords = "port scan tcp nmap open ports ssh http rdp",
        ),
        ToolEntry(
          title = "Web Security & Recon",
          subtitle = "HTTP header grade (A+–F), hygiene endpoints & subdomains",
          category = "Hacking",
          icon = Icons.Default.Security,
          accent = HoloCoral,
          route = HackingRoute("WEB_RECON"),
          keywords = "hacking pentest security web recon headers hsts csp subdomains audit owasp",
        ),
        ToolEntry(
          title = "JWT & Hash Lab",
          subtitle = "Offline JWT security audit, hash identifier & entropy",
          category = "Hacking",
          icon = Icons.Default.Shield,
          accent = HoloAmber,
          route = HackingRoute("JWT_HASH"),
          keywords = "hacking jwt token decoder hash md5 sha256 bcrypt argon2 password entropy",
        ),
        ToolEntry(
          title = "TLS & Hardening Audit",
          subtitle = "Live TLS/SSL cipher & cert audit + hardening CLI",
          category = "Hacking",
          icon = Icons.Default.Lock,
          accent = HoloViolet,
          route = HackingRoute("TLS_AUDIT"),
          keywords = "hacking tls ssl cipher certificate audit openssl hardening sshd ufw security",
        ),
        ToolEntry(
          title = "Linux chmod",
          subtitle = "Octal, symbolic, SUID/SGID/Sticky & umask",
          category = "Linux & Sysadmin",
          icon = Icons.Default.LockOpen,
          accent = HoloEmerald,
          route = ChmodRoute,
          keywords = "chmod permissions linux octal symbolic suid sgid sticky umask file mode",
        ),
        ToolEntry(
          title = "Encoders & Hash",
          subtitle = "Base64, Hex, URL, SHA-256 & Passwords",
          category = "Linux & Sysadmin",
          icon = Icons.Default.Code,
          accent = HoloEmerald,
          route = EncodersRoute,
          keywords = "base64 hex url encode decode sha256 md5 hash password generator",
        ),
        ToolEntry(
          title = "Cheat Sheets",
          subtitle = "Ports, HTTP codes, T568A/B & CIDR table",
          category = "Reference",
          icon = Icons.AutoMirrored.Filled.MenuBook,
          accent = HoloViolet,
          route = ReferenceRoute,
          keywords = "ports http status codes ethernet wiring t568a t568b rj45 cidr reference",
        ),
      )
    }

  val groupedTools =
    remember(searchQuery, allTools) {
      val q = searchQuery.trim()
      val matching =
        if (q.isEmpty()) {
          allTools
        } else {
          allTools.filter {
            it.title.contains(q, ignoreCase = true) ||
              it.subtitle.contains(q, ignoreCase = true) ||
              it.category.contains(q, ignoreCase = true) ||
              it.keywords.contains(q, ignoreCase = true)
          }
        }
      categoryOrder.mapNotNull { cat ->
        val list = matching.filter { it.category == cat }
        if (list.isEmpty()) null else cat to list
      }
    }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      Column {
        TopAppBar(
          title = {
            if (isSearchActive) {
              TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tools...") },
                singleLine = true,
                colors =
                  TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                  ),
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isExpandedLandscape) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(holo.activePillFill)
                        .border(1.dp, holo.borderGradient, RoundedCornerShape(10.dp)),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Hub,
                      contentDescription = null,
                      tint = holo.accentCyan,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                  text = if (isExpandedLandscape) "Overview" else "ITMegaTool",
                  style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
          },
          actions = {
            if (isSearchActive) {
              IconButton(
                onClick = {
                  searchQuery = ""
                  isSearchActive = false
                },
              ) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Close search")
              }
            } else {
              IconButton(onClick = { isSearchActive = true }) {
                Icon(imageVector = Icons.Default.Search, contentDescription = "Search tools")
              }
            }
            if (!isExpandedLandscape) {
              IconButton(onClick = onOpenSettings) {
                Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings")
              }
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        HoloGradientDivider()
      }
    },
  ) { innerPadding ->
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 260.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Frameless Holo-Console Local Telemetry Hero directly on background
      item(span = { GridItemSpan(maxLineSpan) }) {
        LocalNetworkHero(
          snapshot = networkSnapshot,
          onRefresh = { networkSnapshot = NetworkInfoProvider.readSnapshot(context) },
          onCopyIp = { copyToClipboard(context, "Local IP", "${networkSnapshot.primaryIpv4}/${networkSnapshot.primaryPrefix}") },
          onScanLan = { onNavigate(NetworkScannerRoute) },
          onInspectSubnet = { onNavigate(SubnetRoute(networkSnapshot.primaryIpv4, networkSnapshot.primaryPrefix)) },
          onPingSelf = { onNavigate(PingRoute(networkSnapshot.dnsServers.firstOrNull() ?: "1.1.1.1")) },
        )
      }

      item(span = { GridItemSpan(maxLineSpan) }) {
        HoloGradientDivider(modifier = Modifier.padding(vertical = 4.dp))
      }

      // Main Area: Always-open Holo-Console Glass Tool Buttons (no collapsing menu here)
      groupedTools.forEach { (categoryTitle, toolsInCat) ->
        item(key = "header_$categoryTitle", span = { GridItemSpan(maxLineSpan) }) {
          Text(
            text = categoryTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
          )
        }

        items(toolsInCat, key = { it.title }) { tool ->
          HoloToolButtonCard(
            tool = tool,
            onClick = {
              if (tool.route is com.sysknife.app.RemoteConsoleRoute) {
                onResumeConsoles()
              } else {
                onNavigate(tool.route)
              }
            },
          )
        }
      }

      item(span = { GridItemSpan(maxLineSpan) }) {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

/**
 * Frameless Option 4 Holo-Console network telemetry header directly on the nebula background:
 * Larger luminous IP, hostname, vertical gap before DNS, and three frosted glass buttons aligned vertically on the right.
 */
@Composable
private fun LocalNetworkHero(
  snapshot: LocalNetworkSnapshot,
  onRefresh: () -> Unit,
  onCopyIp: () -> Unit,
  onScanLan: () -> Unit,
  onInspectSubnet: () -> Unit,
  onPingSelf: () -> Unit,
) {
  val holo = LocalHoloTokens.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        ) {
          Text(
            text = snapshot.transportLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        IconButton(onClick = onCopyIp, modifier = Modifier.size(30.dp)) {
          Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = "Copy IP",
            tint = holo.accentCyan,
            modifier = Modifier.size(16.dp),
          )
        }
        IconButton(onClick = onRefresh, modifier = Modifier.size(30.dp)) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Refresh network",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "${snapshot.primaryIpv4}/${snapshot.primaryPrefix}",
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        color = holo.accentCyan,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(3.dp))

      Text(
        text = "Host: ${snapshot.hostname}",
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text =
          if (snapshot.dnsServers.isNotEmpty()) {
            "DNS: ${snapshot.dnsServers.take(2).joinToString(", ")}"
          } else {
            "DNS: Not assigned"
          },
        style = MonoCodeStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Three vertically aligned Option 4 Holo-Console frosted glass action buttons on the right
    Column(
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.width(128.dp),
    ) {
      HoloQuickActionButton(label = "Scan LAN", icon = Icons.Default.Radar, onClick = onScanLan)
      HoloQuickActionButton(label = "Subnet", icon = Icons.Default.Lan, onClick = onInspectSubnet)
      HoloQuickActionButton(label = "Ping DNS", icon = Icons.Default.NetworkPing, onClick = onPingSelf)
    }
  }
}

@Composable
private fun HoloQuickActionButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
) {
  val holo = LocalHoloTokens.current
  val shape = RoundedCornerShape(12.dp)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(38.dp)
        .clip(shape)
        .background(holo.glassSurface)
        .border(1.dp, holo.borderGradient, shape)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Start,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = holo.accentCyan,
      modifier = Modifier.size(16.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Option 4 Holo-Console Glass Tool Button:
 * Luminous cyan-to-violet border, translucent glass surface, large icon on the left, text on the right.
 */
@Composable
private fun HoloToolButtonCard(
  tool: ToolEntry,
  onClick: () -> Unit,
) {
  val holo = LocalHoloTokens.current
  Card(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = holo.glassSurface),
    border = BorderStroke(1.1.dp, holo.borderGradient),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tool.accent.copy(alpha = if (holo.isDark) 0.16f else 0.12f))
            .border(1.dp, tool.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
      ) {
        Icon(
          imageVector = tool.icon,
          contentDescription = null,
          tint = tool.accent,
          modifier = Modifier.size(30.dp),
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = tool.title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = tool.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun DashboardScreenDarkPreview() {
  SysKnifeTheme(themeMode = ThemeMode.DARK) {
    DashboardScreen(savedHostCount = 3, onOpenSettings = {}, onNavigate = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun DashboardScreenLightPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    DashboardScreen(savedHostCount = 3, onOpenSettings = {}, onNavigate = {})
  }
}
