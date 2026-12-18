package com.sysknife.app.ui.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.CloudToolsEngine
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.AwsOrange
import com.sysknife.app.ui.theme.AzureBlue
import com.sysknife.app.ui.theme.GcpBlue
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.GoogleYellow
import com.sysknife.app.ui.theme.MonoCodeStyle

@Composable
fun CloudToolsScreen(
  workspace: WorkspaceViewModel,
  initialProvider: CloudProvider,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current

  LaunchedEffect(initialProvider) {
    workspace.switchCloudProvider(initialProvider)
  }

  val provider = workspace.cloudProvider
  val cloudSubnet = remember(provider, workspace.cloudCidr) { CloudToolsEngine.calculateCloudSubnet(provider, workspace.cloudCidr) }
  val cliSnippets =
    remember(provider, workspace.cloudProject, workspace.cloudRegion, workspace.cloudResource) {
      CloudToolsEngine.buildCliSnippets(provider, workspace.cloudProject, workspace.cloudRegion, workspace.cloudResource)
    }

  val providerAccent =
    when (provider) {
      CloudProvider.AWS -> AwsOrange
      CloudProvider.AZURE -> AzureBlue
      CloudProvider.GCP -> GcpBlue
    }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "${provider.shortName} Cloud Tools",
        subtitle = "Region Latency • Cloud CIDR • ${provider.cliName} CLI Builder",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newCloudTask() })
          if (workspace.cloudLatencyResults.isNotEmpty()) {
            IconButton(
              onClick = {
                copyToClipboard(
                  context,
                  "${provider.shortName} Latency Report",
                  CloudToolsEngine.benchmarkToMarkdown(provider, workspace.cloudLatencyResults),
                )
              },
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy benchmark")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          CloudProvider.entries.forEachIndexed { idx, item ->
            SegmentedButton(
              selected = provider == item,
              onClick = { workspace.switchCloudProvider(item) },
              shape = SegmentedButtonDefaults.itemShape(idx, CloudProvider.entries.size),
            ) {
              Text(item.shortName, maxLines = 1)
            }
          }
        }

        SectionHeader("Live Regional Latency (${provider.displayName})")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Cloud, contentDescription = null, tint = providerAccent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(provider.displayName, style = MaterialTheme.typography.titleMedium)
              }
              Button(
                onClick = { workspace.runCloudBenchmark() },
                enabled = !workspace.isCloudBenchmarking,
              ) {
                if (workspace.isCloudBenchmarking) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (workspace.isCloudBenchmarking) "Testing..." else "Benchmark")
              }
            }

            if (workspace.cloudLatencyResults.isEmpty() && !workspace.isCloudBenchmarking) {
              Text(
                text = "Tests TCP/443 handshake RTT against ${CloudToolsEngine.regionsFor(provider).size} major ${provider.shortName} regions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              val maxRtt = (workspace.cloudLatencyResults.mapNotNull { it.latencyMs }.maxOrNull() ?: 200L).coerceAtLeast(50L)
              workspace.cloudLatencyResults.forEach { res ->
                val ms = res.latencyMs
                val barColor =
                  when {
                    ms == null -> GoogleRed
                    ms < 70L -> GoogleGreen
                    ms < 160L -> GoogleYellow
                    else -> GoogleRed
                  }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "${res.region.code} (${res.region.location})",
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Text(
                      text = ms?.let { "$it ms" } ?: "Timeout",
                      style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                      color = barColor,
                    )
                  }
                  if (ms != null) {
                    LinearProgressIndicator(
                      progress = { (ms.toFloat() / maxRtt.toFloat()).coerceIn(0.05f, 1f) },
                      color = barColor,
                      modifier = Modifier.fillMaxWidth().height(5.dp),
                    )
                  }
                }
              }
            }
          }
        }

        SectionHeader("${provider.shortName} VPC / Subnet Planner")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = workspace.cloudCidr,
              onValueChange = { workspace.cloudCidr = it },
              label = { Text("Subnet CIDR (e.g. 10.10.0.0/24)") },
              singleLine = true,
              textStyle = MonoCodeStyle,
              modifier = Modifier.fillMaxWidth(),
            )
            if (cloudSubnet != null) {
              KeyValueRow("Normalized CIDR", cloudSubnet.cidr)
              KeyValueRow("Total IPs", "%,d".format(cloudSubnet.totalIps), copyable = false)
              KeyValueRow("${provider.shortName} Reserved", "${cloudSubnet.reservedIps} IPs", copyable = false)
              KeyValueRow("Actual Usable IPs", "%,d".format(cloudSubnet.usableCloudIps), copyable = false)
              Text(
                text = cloudSubnet.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      },
      secondary = {
        SectionHeader("${provider.cliName} CLI Command Builder")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = workspace.cloudProject,
              onValueChange = { workspace.cloudProject = it },
              label = {
                Text(
                  when (provider) {
                    CloudProvider.AWS -> "Profile / Account"
                    CloudProvider.AZURE -> "Resource Group"
                    CloudProvider.GCP -> "GCP Project ID"
                  },
                )
              },
              singleLine = true,
              textStyle = MonoCodeStyle,
              modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = workspace.cloudRegion,
                onValueChange = { workspace.cloudRegion = it },
                label = { Text("Region") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = workspace.cloudResource,
                onValueChange = { workspace.cloudResource = it },
                label = { Text("VM / Cluster / Bucket") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(1.2f),
              )
            }
          }
        }

        cliSnippets.forEach { snippet ->
          CopyableCommandRow(label = snippet.label, command = snippet.command)
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}
