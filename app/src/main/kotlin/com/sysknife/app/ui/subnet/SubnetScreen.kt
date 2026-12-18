package com.sysknife.app.ui.subnet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.SubnetCalculator
import androidx.compose.runtime.LaunchedEffect
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.MonoLargeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import com.sysknife.app.ui.theme.TerminalEmerald
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubnetScreen(
  workspace: WorkspaceViewModel,
  initialIp: String,
  initialPrefix: Int,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
  onPingHost: (String) -> Unit,
  onScanHost: (String) -> Unit,
) {
  val context = LocalContext.current
  LaunchedEffect(initialIp, initialPrefix) {
    workspace.initSubnetIfEmpty(initialIp, initialPrefix)
  }

  val subnet = remember(workspace.subnetIpInput, workspace.subnetPrefix) {
    SubnetCalculator.calculate(workspace.subnetIpInput, workspace.subnetPrefix)
  }

  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "IPv4 Subnet / CIDR",
        subtitle = "Network • Broadcast • Usable Hosts • Binary",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newSubnetTask(initialIp, initialPrefix) })
          if (subnet != null) {
            IconButton(
              onClick = { copyToClipboard(context, "Subnet Markdown", subnet.toMarkdownSummary()) },
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Markdown")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
              value = workspace.subnetIpInput,
              onValueChange = { workspace.subnetIpInput = it },
              label = { Text("IPv4 Address") },
              placeholder = { Text("192.168.1.10") },
              isError = subnet == null,
              supportingText = if (subnet == null) ({ Text("Enter a valid IPv4 address (e.g. 10.0.0.1)") }) else null,
              singleLine = true,
              textStyle = MonoCodeStyle,
              modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = "CIDR Prefix", style = MaterialTheme.typography.labelLarge)
              Text(
                text = "/${workspace.subnetPrefix}",
                style = MonoLargeStyle.copy(fontSize = 22.sp),
                color = MaterialTheme.colorScheme.primary,
              )
            }

            Slider(
              value = workspace.subnetPrefix.toFloat(),
              onValueChange = { workspace.subnetPrefix = it.roundToInt() },
              valueRange = 0f..32f,
              steps = 31,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(8, 16, 22, 24, 25, 26, 28, 30, 31, 32).forEach { commonPrefix ->
                AssistChip(
                  onClick = { workspace.subnetPrefix = commonPrefix },
                  label = { Text("/$commonPrefix", style = MonoCodeStyle) },
                )
              }
            }
          }
        }

        if (subnet != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onPingHost(subnet.firstUsableHost) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.NetworkPing, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Ping ${subnet.firstUsableHost}", maxLines = 1)
            }
            FilledTonalButton(
              onClick = { onScanHost(subnet.inputIp) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Scan Host", maxLines = 1)
            }
          }
        }
      },
      secondary = {
        if (subnet != null) {
          SectionHeader("Subnet Breakdown")
          SysCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
              KeyValueRow("CIDR Block", subnet.cidrNotation)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Network Address", subnet.networkAddress)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Broadcast Address", subnet.broadcastAddress)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Subnet Mask", subnet.subnetMask)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Wildcard Mask", subnet.wildcardMask)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("First Usable Host", subnet.firstUsableHost)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Last Usable Host", subnet.lastUsableHost)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Usable Hosts", "%,d".format(subnet.usableHosts), copyable = false)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Total Addresses", "%,d".format(subnet.totalAddresses), copyable = false)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              KeyValueRow("Class & Scope", "${subnet.ipClass} • ${subnet.addressScope}", monospace = false, copyable = false)
            }
          }

          SectionHeader("Binary Representation")
          SysCard {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("IPv4 Binary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(subnet.binaryIp, style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
              Text("Mask Binary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(subnet.binaryMask, style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold), color = TerminalEmerald)
            }
          }
        }
        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}

private val Int.sp
  get() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

@Preview(showBackground = true)
@Composable
private fun SubnetScreenPreview() {
  SysKnifeTheme(darkTheme = true) {
    SubnetScreen(
      workspace = WorkspaceViewModel(),
      initialIp = "10.20.30.45",
      initialPrefix = 24,
      onBack = {},
      onPingHost = {},
      onScanHost = {},
    )
  }
}
