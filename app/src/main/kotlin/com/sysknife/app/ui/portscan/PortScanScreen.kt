package com.sysknife.app.ui.portscan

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.sysknife.app.domain.PortScanResult
import com.sysknife.app.domain.PortScannerEngine
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import com.sysknife.app.ui.theme.TerminalCoral
import com.sysknife.app.ui.theme.TerminalEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortScanScreen(
  initialHost: String,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var hostInput by remember(initialHost) { mutableStateOf(initialHost.ifBlank { "192.168.1.1" }) }
  var portSpec by remember { mutableStateOf(PortScannerEngine.presets.first().ports.joinToString(",")) }
  var scannedCount by remember { mutableIntStateOf(0) }
  var totalCount by remember { mutableIntStateOf(0) }
  val openPorts = remember { mutableStateListOf<PortScanResult>() }
  var scanJob by remember { mutableStateOf<Job?>(null) }
  val isScanning = scanJob?.isActive == true

  DisposableEffect(Unit) {
    onDispose { scanJob?.cancel() }
  }

  fun toggleScan() {
    if (isScanning) {
      scanJob?.cancel()
      scanJob = null
    } else {
      val ports = PortScannerEngine.parsePortList(portSpec)
      if (hostInput.isBlank() || ports.isEmpty()) return
      openPorts.clear()
      scannedCount = 0
      totalCount = ports.size
      scanJob =
        scope.launch {
          PortScannerEngine.scanPorts(
            host = hostInput,
            ports = ports,
            onProgress = { scanned, total, found ->
              scope.launch {
                withContext(Dispatchers.Main) {
                  scannedCount = scanned
                  totalCount = total
                  if (found != null) {
                    openPorts.add(found)
                    openPorts.sortBy { it.port }
                  }
                }
              }
            },
          )
          scanJob = null
        }
    }
  }

  Scaffold(
    topBar = {
      ToolTopBar(
        title = "TCP Port Scanner",
        subtitle = "Concurrent Socket Probe • Service Fingerprints",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          if (totalCount > 0) {
            IconButton(
              onClick = {
                copyToClipboard(
                  context,
                  "Port Scan Report",
                  PortScannerEngine.toMarkdownReport(hostInput.trim(), scannedCount, openPorts.toList()),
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
      SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = hostInput,
            onValueChange = { hostInput = it },
            label = { Text("Target Host / IP") },
            singleLine = true,
            enabled = !isScanning,
            textStyle = MonoCodeStyle,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = portSpec,
            onValueChange = { portSpec = it },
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
                selected = portSpec == spec,
                onClick = { if (!isScanning) portSpec = spec },
                label = { Text(preset.name) },
              )
            }
          }

          Button(
            onClick = ::toggleScan,
            colors =
              if (isScanning) {
                ButtonDefaults.buttonColors(containerColor = TerminalCoral)
              } else {
                ButtonDefaults.buttonColors()
              },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isScanning) "Stop Scan ($scannedCount/$totalCount)" else "Start TCP Scan")
          }

          if (totalCount > 0) {
            LinearProgressIndicator(
              progress = { (scannedCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      SectionHeader("Open Ports (${openPorts.size} found • $scannedCount/$totalCount scanned)")

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (openPorts.isEmpty() && !isScanning && totalCount > 0) {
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

@Preview(showBackground = true)
@Composable
private fun PortScanScreenPreview() {
  SysKnifeTheme(darkTheme = true) {
    PortScanScreen(initialHost = "192.168.1.1", onBack = {})
  }
}
