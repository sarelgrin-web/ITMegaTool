package com.sysknife.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sysknife.app.LocalDomainRoute
import com.sysknife.app.NetworkScannerRoute
import com.sysknife.app.PingRoute
import com.sysknife.app.PortScanRoute
import com.sysknife.app.ReferenceRoute
import com.sysknife.app.RemoteRoute
import com.sysknife.app.SubnetRoute
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.LocalNetworkSnapshot
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.CollapsibleCategoryHeader
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.domaintools.LocalDomainMode
import com.sysknife.app.ui.theme.AwsOrange
import com.sysknife.app.ui.theme.AzureBlue
import com.sysknife.app.ui.theme.GcpBlue
import com.sysknife.app.ui.theme.GoogleAmberText
import com.sysknife.app.ui.theme.GoogleBlue
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GooglePurple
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
  isExpandedLandscape: Boolean = false,
  onOpenSettings: () -> Unit,
  onNavigate: (NavKey) -> Unit,
) {
  val context = LocalContext.current
  var isSearchActive by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var networkSnapshot by remember { mutableStateOf(NetworkInfoProvider.readSnapshot(context)) }
  // All categories default to closed (false)
  val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

  val categoryOrder =
    listOf(
      "Remote Control",
      "Cloud Computing",
      "Local Domains",
      "Networking",
      "Linux & Sysadmin",
      "Reference",
    )

  val allTools =
    remember(networkSnapshot, savedHostCount) {
      listOf(
        ToolEntry(
          title = "Remote & Hosts",
          subtitle = "SSH keys, Telnet TLS, RDP NLA, VNC, SMB, WinRM ($savedHostCount)",
          category = "Remote Control",
          icon = Icons.Default.DesktopWindows,
          accent = GoogleBlue,
          route = RemoteRoute(),
          keywords = "remote ssh rdp telnet vnc sftp smb winrm hosts inventory keys tls cert nla",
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
          accent = GooglePurple,
          route = LocalDomainRoute(LocalDomainMode.AD_DISCOVERY.name),
          keywords = "local domain active directory ad dc srv kerberos ldap gc dcdiag nltest",
        ),
        ToolEntry(
          title = "LDAPS / TLS Certs",
          subtitle = "Inspect DC 636/3269/5986 certs, expiry & SHA-256 pin",
          category = "Local Domains",
          icon = Icons.Default.VerifiedUser,
          accent = GoogleGreen,
          route = LocalDomainRoute(LocalDomainMode.LDAPS_TLS.name),
          keywords = "ldaps tls ssl certificate expiry fingerprint sha256 domain controller 636",
        ),
        ToolEntry(
          title = "Network Scanner",
          subtitle = "Scoped LAN/CIDR/Range discovery & CSV/JSON export",
          category = "Networking",
          icon = Icons.Default.Lan,
          accent = GoogleGreen,
          route = NetworkScannerRoute,
          keywords = "network scanner lan discovery ip range cidr devices mac vendor export csv json",
        ),
        ToolEntry(
          title = "Subnet / CIDR",
          subtitle = "IPv4 ranges, masks, wildcards & binary",
          category = "Networking",
          icon = Icons.Default.Calculate,
          accent = GoogleBlue,
          route = SubnetRoute(networkSnapshot.primaryIpv4, networkSnapshot.primaryPrefix),
          keywords = "subnet cidr ipv4 mask broadcast wildcard vlan",
        ),
        ToolEntry(
          title = "Ping Monitor",
          subtitle = "Live RTT sparkline, jitter & packet loss",
          category = "Networking",
          icon = Icons.Default.NetworkPing,
          accent = GoogleBlue,
          route = PingRoute("1.1.1.1"),
          keywords = "ping icmp latency rtt jitter packet loss reachability",
        ),
        ToolEntry(
          title = "DNS Toolkit",
          subtitle = "A, AAAA, MX, TXT, NS, PTR, SRV over UDP/53",
          category = "Networking",
          icon = Icons.Default.Dns,
          accent = GooglePurple,
          route = DnsRoute("example.com"),
          keywords = "dns dig nslookup mx txt spf aaaa ptr srv resolver",
        ),
        ToolEntry(
          title = "Port Scanner",
          subtitle = "Fast TCP probe with service fingerprints",
          category = "Networking",
          icon = Icons.Default.Radar,
          accent = GoogleAmberText,
          route = PortScanRoute(networkSnapshot.primaryIpv4),
          keywords = "port scan tcp nmap open ports ssh http rdp",
        ),
        ToolEntry(
          title = "Linux chmod",
          subtitle = "Octal, symbolic, SUID/SGID/Sticky & umask",
          category = "Linux & Sysadmin",
          icon = Icons.Default.LockOpen,
          accent = GoogleGreen,
          route = ChmodRoute,
          keywords = "chmod permissions linux octal symbolic suid sgid sticky umask file mode",
        ),
        ToolEntry(
          title = "Encoders & Hash",
          subtitle = "Base64, Hex, URL, SHA-256 & Passwords",
          category = "Linux & Sysadmin",
          icon = Icons.Default.Code,
          accent = GoogleGreen,
          route = EncodersRoute,
          keywords = "base64 hex url encode decode sha256 md5 hash password generator",
        ),
        ToolEntry(
          title = "Cheat Sheets",
          subtitle = "Ports, HTTP codes, T568A/B & CIDR table",
          category = "Reference",
          icon = Icons.AutoMirrored.Filled.MenuBook,
          accent = GooglePurple,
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
    topBar = {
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
                Icon(
                  imageVector = Icons.Default.Terminal,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(26.dp),
                )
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
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { innerPadding ->
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 260.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Main Local Interface Info directly on the background (no card/box)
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
        HorizontalDivider(
          color = MaterialTheme.colorScheme.outlineVariant,
          modifier = Modifier.padding(vertical = 4.dp),
        )
      }

      // Collapsible Categories (closed by default; auto-expand during active search)
      groupedTools.forEach { (categoryTitle, toolsInCat) ->
        val isExpanded = searchQuery.isNotBlank() || (expandedCategories[categoryTitle] ?: false)

        item(key = "cat_$categoryTitle", span = { GridItemSpan(maxLineSpan) }) {
          CollapsibleCategoryHeader(
            title = categoryTitle,
            itemCount = toolsInCat.size,
            expanded = isExpanded,
            onToggle = { expandedCategories[categoryTitle] = !isExpanded },
          )
        }

        if (isExpanded) {
          items(toolsInCat, key = { it.title }) { tool ->
            ToolCard(tool = tool, onClick = { onNavigate(tool.route) })
          }
        }
      }

      item(span = { GridItemSpan(maxLineSpan) }) {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

/**
 * Main interface overview rendered directly on the background (no box/card):
 * Larger IP, hostname, generous vertical gap before DNS, and three action buttons aligned vertically on the right.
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
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left column: Transport badge, Large IP, Hostname, vertical spacing, DNS
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(12.dp),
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
            tint = MaterialTheme.colorScheme.primary,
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

      // Larger IP readout
      Text(
        text = "${snapshot.primaryIpv4}/${snapshot.primaryPrefix}",
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(3.dp))

      // Hostname
      Text(
        text = "Host: ${snapshot.hostname}",
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      // Generous vertical space between IP/Hostname and DNS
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

    // Right column: 3 buttons vertically aligned
    Column(
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.width(120.dp),
    ) {
      FilledTonalButton(
        onClick = onScanLan,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.fillMaxWidth().height(36.dp),
      ) {
        Text("Scan LAN", style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
      FilledTonalButton(
        onClick = onInspectSubnet,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.fillMaxWidth().height(36.dp),
      ) {
        Text("Subnet", style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
      FilledTonalButton(
        onClick = onPingSelf,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.fillMaxWidth().height(36.dp),
      ) {
        Text("Ping DNS", style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
    }
  }
}

/**
 * Horizontal tool card: larger icon on the left, title & description on the right.
 */
@Composable
private fun ToolCard(
  tool: ToolEntry,
  onClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = tool.accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.size(54.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = tool.icon,
            contentDescription = null,
            tint = tool.accent,
            modifier = Modifier.size(30.dp),
          )
        }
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
private fun DashboardScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    DashboardScreen(savedHostCount = 3, onOpenSettings = {}, onNavigate = {})
  }
}
