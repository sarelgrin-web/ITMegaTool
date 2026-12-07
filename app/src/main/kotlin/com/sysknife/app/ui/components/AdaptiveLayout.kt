package com.sysknife.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.sysknife.app.ChmodRoute
import com.sysknife.app.CloudToolsRoute
import com.sysknife.app.DashboardRoute
import com.sysknife.app.DnsRoute
import com.sysknife.app.EncodersRoute
import com.sysknife.app.LocalDomainRoute
import com.sysknife.app.NetworkScannerRoute
import com.sysknife.app.PingRoute
import com.sysknife.app.PortScanRoute
import com.sysknife.app.ReferenceRoute
import com.sysknife.app.RemoteConsoleRoute
import com.sysknife.app.RemoteRoute
import com.sysknife.app.SettingsRoute
import com.sysknife.app.SubnetRoute
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.ui.domaintools.LocalDomainMode

object AdaptiveLayoutRules {
  const val EXPANDED_LANDSCAPE_MIN_WIDTH_DP = 600

  fun useQuarterSplitLayout(widthDp: Int, heightDp: Int): Boolean =
    widthDp >= EXPANDED_LANDSCAPE_MIN_WIDTH_DP && widthDp > heightDp

  fun isTopLevelSection(route: NavKey): Boolean = route !is RemoteConsoleRoute
}

private data class SectionNavItem(
  val title: String,
  val icon: ImageVector,
  val route: NavKey,
  val matches: (NavKey) -> Boolean,
)

private data class SidebarCategory(
  val title: String,
  val items: List<SectionNavItem>,
)

@Composable
fun AdaptiveQuarterScaffold(
  activeRoute: NavKey,
  savedHostCount: Int,
  localIpLabel: String,
  onSelectSection: (NavKey) -> Unit,
  content: @Composable (isExpandedLandscape: Boolean) -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedLandscape =
      AdaptiveLayoutRules.useQuarterSplitLayout(
        widthDp = maxWidth.value.toInt(),
        heightDp = maxHeight.value.toInt(),
      )

    if (!isExpandedLandscape) {
      content(false)
    } else {
      Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SectionsSidebarPane(
          activeRoute = activeRoute,
          savedHostCount = savedHostCount,
          localIpLabel = localIpLabel,
          onSelectSection = onSelectSection,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(modifier = Modifier.weight(3f).fillMaxHeight()) {
          content(true)
        }
      }
    }
  }
}

@Composable
private fun SectionsSidebarPane(
  activeRoute: NavKey,
  savedHostCount: Int,
  localIpLabel: String,
  onSelectSection: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
) {
  val categories =
    remember(savedHostCount) {
      listOf(
        SidebarCategory(
          title = "Remote Control",
          items =
            listOf(
              SectionNavItem(
                if (savedHostCount > 0) "Remote & Hosts ($savedHostCount)" else "Remote & Hosts",
                Icons.Default.DesktopWindows,
                RemoteRoute(),
              ) { it is RemoteRoute || it is RemoteConsoleRoute },
            ),
        ),
        SidebarCategory(
          title = "Cloud Computing",
          items =
            listOf(
              SectionNavItem("Google Cloud (GCP)", Icons.Default.Cloud, CloudToolsRoute(CloudProvider.GCP.name)) {
                it is CloudToolsRoute && it.providerName.equals("GCP", true)
              },
              SectionNavItem("Microsoft Azure", Icons.Default.Cloud, CloudToolsRoute(CloudProvider.AZURE.name)) {
                it is CloudToolsRoute && it.providerName.equals("AZURE", true)
              },
              SectionNavItem("Amazon AWS", Icons.Default.Cloud, CloudToolsRoute(CloudProvider.AWS.name)) {
                it is CloudToolsRoute && it.providerName.equals("AWS", true)
              },
            ),
        ),
        SidebarCategory(
          title = "Local Domains",
          items =
            listOf(
              SectionNavItem("AD & DC Health", Icons.Default.Domain, LocalDomainRoute(LocalDomainMode.AD_DISCOVERY.name)) {
                it is LocalDomainRoute && it.modeName == LocalDomainMode.AD_DISCOVERY.name
              },
              SectionNavItem("LDAPS / TLS Cert", Icons.Default.VerifiedUser, LocalDomainRoute(LocalDomainMode.LDAPS_TLS.name)) {
                it is LocalDomainRoute && it.modeName == LocalDomainMode.LDAPS_TLS.name
              },
            ),
        ),
        SidebarCategory(
          title = "Networking",
          items =
            listOf(
              SectionNavItem("Network Scanner", Icons.Default.Lan, NetworkScannerRoute) { it is NetworkScannerRoute },
              SectionNavItem("Subnet / CIDR", Icons.Default.Calculate, SubnetRoute()) { it is SubnetRoute },
              SectionNavItem("Ping Monitor", Icons.Default.NetworkPing, PingRoute()) { it is PingRoute },
              SectionNavItem("DNS Toolkit", Icons.Default.Dns, DnsRoute()) { it is DnsRoute },
              SectionNavItem("Port Scanner", Icons.Default.Radar, PortScanRoute()) { it is PortScanRoute },
            ),
        ),
        SidebarCategory(
          title = "Linux & Sysadmin",
          items =
            listOf(
              SectionNavItem("Linux chmod", Icons.Default.LockOpen, ChmodRoute) { it is ChmodRoute },
              SectionNavItem("Encoders & Hash", Icons.Default.Code, EncodersRoute) { it is EncodersRoute },
            ),
        ),
        SidebarCategory(
          title = "Reference",
          items =
            listOf(
              SectionNavItem("Cheat Sheets", Icons.AutoMirrored.Filled.MenuBook, ReferenceRoute) { it is ReferenceRoute },
            ),
        ),
      )
    }

  // All categories default to closed (false)
  val expandedState = remember { mutableStateMapOf<String, Boolean>() }

  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Terminal,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text(
            text = "ITMegaTool",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = localIpLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      SidebarPillRow(
        title = "Overview",
        icon = Icons.Default.Dashboard,
        selected = activeRoute is DashboardRoute,
        onClick = { onSelectSection(DashboardRoute) },
      )

      Spacer(modifier = Modifier.height(6.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(6.dp))

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        categories.forEach { category ->
          val expanded = expandedState[category.title] ?: false
          val triangleRotation by animateFloatAsState(if (expanded) 0f else -90f, label = "sidebar-triangle")

          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expandedState[category.title] = !expanded }
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.ArrowDropDown,
              contentDescription = if (expanded) "Collapse ${category.title}" else "Expand ${category.title}",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp).rotate(triangleRotation),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = category.title,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              category.items.forEach { item ->
                SidebarPillRow(
                  title = item.title,
                  icon = item.icon,
                  selected = item.matches(activeRoute),
                  onClick = { onSelectSection(item.route) },
                )
              }
            }
          }
        }
      }

      // Standalone Settings item outside all categories
      HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 8.dp),
      )
      SidebarPillRow(
        title = "Settings",
        icon = Icons.Default.Settings,
        selected = activeRoute is SettingsRoute,
        onClick = { onSelectSection(SettingsRoute) },
      )
    }
  }
}

@Composable
private fun SidebarPillRow(
  title: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val bgColor =
    if (selected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surface
  val contentColor =
    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(bgColor)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Text(
      text = title,
      style =
        MaterialTheme.typography.bodyMedium.copy(
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        ),
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun AdaptiveTwoPaneContent(
  modifier: Modifier = Modifier,
  wideThreshold: Dp = 560.dp,
  primaryWeight: Float = 1f,
  secondaryWeight: Float = 1f,
  primary: @Composable () -> Unit,
  secondary: @Composable () -> Unit,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    if (maxWidth >= wideThreshold) {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Column(
          modifier = Modifier.weight(primaryWeight).fillMaxHeight().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          primary()
        }
        Column(
          modifier = Modifier.weight(secondaryWeight).fillMaxHeight().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          secondary()
        }
      }
    } else {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        primary()
        secondary()
      }
    }
  }
}
