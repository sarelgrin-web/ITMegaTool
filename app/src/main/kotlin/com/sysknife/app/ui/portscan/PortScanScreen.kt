package com.sysknife.app.ui.portscan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.PortScannerEngine
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.TerminalCoral
import com.sysknife.app.ui.theme.TerminalEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortScanScreen(
  workspace: WorkspaceViewModel,
  initialHost: String,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current

  LaunchedEffect(initialHost) {
    if (initialHost.isNotBlank()) {
      workspace.prefillPortScanHostIfRequested(initialHost)
    }
  }

  val isScanning = workspace.isPortScanning
  val openPorts = workspace.portScanOpen

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "TCP Port Scanner",
        subtitle = "Concurrent Socket Probe • Service Fingerprints",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newPortScanTask(initialHost.ifBlank { "192.168.1.1" }) })
          if (workspace.portScanTotal > 0) {
            IconButton(
              onClick = {
                copyToClipboard(
                  context,
                  "Port Scan Report",
                  PortScannerEngine.toMarkdownReport(workspace.portScanHostInput.trim(), workspace.portScanScanned, openPorts.toList()),
                )
              },
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Markdown Report")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SysCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = workspace.portScanHostInput,
            onValueChange = { workspace.portScanHostInput = it },
            label = { Text("Target Host / IP") },
            singleLine = true,
            enabled = !isScanning,
            textStyle = MonoCodeStyle,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = workspace.portScanSpec,
            onValueChange = { workspace.portScanSpec = it },
            label = { Text("Ports (comma list or range, e.g. 22,80,443,8000-8090)") },
            singleLine = true,
            enabled = !isScanning,
            textStyle = MonoCodeStyle,
            modifier = Modifier.fillMaxWidth(),
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            PortScannerEngine.presets.forEach { preset ->
              val spec = preset.ports.joinToString(",")
              FilterChip(
                selected = workspace.portScanSpec == spec,
                onClick = { if (!isScanning) workspace.portScanSpec = spec },
                label = { Text(preset.name) },
              )
            }
          }

          Button(
            onClick = { workspace.togglePortScan() },
            colors =
              if (isScanning) ButtonDefaults.buttonColors(containerColor = TerminalCoral)
              else ButtonDefaults.buttonColors(),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isScanning) "Stop Scan (${workspace.portScanScanned}/${workspace.portScanTotal})" else "Start TCP Scan")
          }

          if (workspace.portScanTotal > 0) {
            LinearProgressIndicator(
              progress = { (workspace.portScanScanned.toFloat() / workspace.portScanTotal.coerceAtLeast(1)).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      SectionHeader("Open Ports (${openPorts.size} found • ${workspace.portScanScanned}/${workspace.portScanTotal} scanned)")

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (openPorts.isEmpty() && !isScanning && workspace.portScanTotal > 0) {
          item {
            SysCard {
              Text(
                text = "No open TCP ports detected in the selected range.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        items(openPorts, key = { it.port }) { result ->
          SysCard(borderColor = TerminalEmerald.copy(alpha = 0.45f)) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = "${result.port}/tcp",
                  style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                  color = TerminalEmerald,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = result.serviceName,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = "${result.latencyMs} ms",
                style = MonoCodeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
