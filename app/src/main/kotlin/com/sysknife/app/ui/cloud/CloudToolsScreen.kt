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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.CloudLatencyResult
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.CloudToolsEngine
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.KeyValueRow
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
import com.sysknife.app.ui.theme.SysKnifeTheme
import kotlinx.coroutines.launch

@Composable
fun CloudToolsScreen(
  initialProvider: CloudProvider,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var provider by remember(initialProvider) { mutableStateOf(initialProvider) }
  var projectOrGroup by remember(provider) { mutableStateOf(provider.defaultProjectOrSub) }
  var regionInput by remember(provider) { mutableStateOf(provider.defaultRegion) }
  var resourceInput by remember(provider) { mutableStateOf(provider.defaultResource) }
  var cidrInput by remember { mutableStateOf("10.10.0.0/24") }

  var isBenchmarking by remember { mutableStateOf(false) }
  var latencyResults by remember(provider) { mutableStateOf<List<CloudLatencyResult>>(emptyList()) }

  val cloudSubnet = remember(provider, cidrInput) { CloudToolsEngine.calculateCloudSubnet(provider, cidrInput) }
  val cliSnippets =
    remember(provider, projectOrGroup, regionInput, resourceInput) {
      CloudToolsEngine.buildCliSnippets(provider, projectOrGroup, regionInput, resourceInput)
    }

  val providerAccent =
    when (provider) {
      CloudProvider.AWS -> AwsOrange
      CloudProvider.AZURE -> AzureBlue
      CloudProvider.GCP -> GcpBlue
    }

  Scaffold(
    topBar = {
      ToolTopBar(
        title = "${provider.shortName} Cloud Tools",
        subtitle = "Region Latency • Cloud CIDR • ${provider.cliName} CLI Builder",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          if (latencyResults.isNotEmpty()) {
            IconButton(
              onClick = {
                copyToClipboard(
                  context,
                  "${provider.shortName} Latency Report",
                  CloudToolsEngine.benchmarkToMarkdown(provider, latencyResults),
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
        // Provider Selector
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          CloudProvider.entries.forEachIndexed { idx, item ->
            SegmentedButton(
              selected = provider == item,
              onClick = { provider = item },
              shape = SegmentedButtonDefaults.itemShape(idx, CloudProvider.entries.size),
            ) {
              Text(item.shortName, maxLines = 1)
            }
          }
        }

        // Regional Latency Benchmark
        SectionHeader("Live Regional Latency (${provider.displayName})")
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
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
                onClick = {
                  if (isBenchmarking) return@Button
                  isBenchmarking = true
                  scope.launch {
                    latencyResults = CloudToolsEngine.benchmarkRegions(provider)
                    isBenchmarking = false
                  }
                },
                enabled = !isBenchmarking,
              ) {
                if (isBenchmarking) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBenchmarking) "Testing..." else "Benchmark")
              }
            }

            if (latencyResults.isEmpty() && !isBenchmarking) {
              Text(
                text = "Tests TCP/443 handshake RTT against ${CloudToolsEngine.regionsFor(provider).size} major ${provider.shortName} regions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              val maxRtt = (latencyResults.mapNotNull { it.latencyMs }.maxOrNull() ?: 200L).coerceAtLeast(50L)
              latencyResults.forEach { res ->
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

        // Cloud VPC / Subnet Capacity Calculator
        SectionHeader("${provider.shortName} VPC / Subnet Planner")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = cidrInput,
              onValueChange = { cidrInput = it },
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
              value = projectOrGroup,
              onValueChange = { projectOrGroup = it },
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
                value = regionInput,
                onValueChange = { regionInput = it },
                label = { Text("Region") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = resourceInput,
                onValueChange = { resourceInput = it },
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

@Preview(showBackground = true)
@Composable
private fun CloudToolsScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    CloudToolsScreen(initialProvider = CloudProvider.GCP, onBack = {})
  }
}
