package com.sysknife.app.ui.scanner

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.DiscoveredDevice
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.domain.NetworkScannerEngine
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.domain.SavedHost
import com.sysknife.app.domain.ScanScopeMode
import com.sysknife.app.domain.SubnetCalculator
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.components.shareTextAsFile
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.TerminalCoral
import com.sysknife.app.ui.theme.TerminalEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkScannerScreen(
  workspace: WorkspaceViewModel,
  scanTimeoutMs: Int,
  scanConcurrency: Int,
  defaultDnsServer: String,
  showBackButton: Boolean = true,
  onSaveToHosts: (SavedHost) -> Unit,
  onOpenRemote: (address: String, protocol: RemoteProtocol) -> Unit,
  onPingHost: (String) -> Unit,
  onPortScanHost: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val localSnapshot = remember { NetworkInfoProvider.readSnapshot(context) }

  val detectedCidr =
    remember(localSnapshot) {
      val safePrefix = localSnapshot.primaryPrefix.coerceIn(22, 30)
      SubnetCalculator.calculate(localSnapshot.primaryIpv4, safePrefix)?.cidrNotation ?: "192.168.1.0/24"
    }
  val defaultRangeStart =
    remember(detectedCidr) {
      SubnetCalculator.calculate(detectedCidr.substringBefore('/'), detectedCidr.substringAfter('/').toIntOrNull() ?: 24)?.firstUsableHost
        ?: "192.168.1.1"
    }
  val defaultRangeEnd =
    remember(defaultRangeStart) {
      val parts = defaultRangeStart.split('.')
      if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.50" else "192.168.1.50"
    }

  LaunchedEffect(detectedCidr) {
    workspace.initScannerDefaultsIfEmpty(detectedCidr, defaultRangeStart, defaultRangeEnd)
  }

  val targets =
    remember(workspace.scannerScopeMode, detectedCidr, workspace.scannerCidrInput, workspace.scannerRangeStart, workspace.scannerRangeEnd) {
      when (workspace.scannerScopeMode) {
        ScanScopeMode.LOCAL -> NetworkScannerEngine.expandCidr(detectedCidr)
        ScanScopeMode.CIDR -> NetworkScannerEngine.expandCidr(workspace.scannerCidrInput)
        ScanScopeMode.RANGE -> NetworkScannerEngine.expandIpRange(workspace.scannerRangeStart, workspace.scannerRangeEnd)
      }
    }

  val activeScopeLabel =
    when (workspace.scannerScopeMode) {
      ScanScopeMode.LOCAL -> detectedCidr
      ScanScopeMode.CIDR -> workspace.scannerCidrInput.trim()
      ScanScopeMode.RANGE -> "${workspace.scannerRangeStart.trim()}–${workspace.scannerRangeEnd.trim()}"
    }

  val dnsServersForPtr =
    remember(localSnapshot, defaultDnsServer) {
      (localSnapshot.dnsServers + listOf(defaultDnsServer)).filter { it.isNotBlank() }.distinct()
    }

  val devices = workspace.scannerDevices
  val isScanning = workspace.isNetworkScanning
  var showExportMenu by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Network Scanner",
        subtitle = "Scoped Discovery • DNS PTR • CSV/JSON/MD Export",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(
            onClick = { workspace.newNetworkScanTask(detectedCidr, defaultRangeStart, defaultRangeEnd) },
          )
          if (devices.isNotEmpty()) {
            Box {
              IconButton(onClick = { showExportMenu = true }) {
                Icon(Icons.Default.Share, contentDescription = "Export scan results")
              }
              DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Export CSV File (.csv)") },
                  onClick = {
                    showExportMenu = false
                    shareTextAsFile(
                      context = context,
                      fileName = "network-scan.csv",
                      mimeType = "text/csv",
                      content = NetworkScannerEngine.exportCsv(activeScopeLabel, devices.toList()),
                      chooserTitle = "Export Network Scan (CSV)",
                    )
                  },
                )
                DropdownMenuItem(
                  text = { Text("Export JSON File (.json)") },
                  onClick = {
                    showExportMenu = false
                    shareTextAsFile(
                      context = context,
                      fileName = "network-scan.json",
                      mimeType = "application/json",
                      content = NetworkScannerEngine.exportJson(activeScopeLabel, devices.toList()),
                      chooserTitle = "Export Network Scan (JSON)",
                    )
                  },
                )
                DropdownMenuItem(
                  text = { Text("Export Markdown Report (.md)") },
                  onClick = {
                    showExportMenu = false
                    shareTextAsFile(
                      context = context,
                      fileName = "network-scan.md",
                      mimeType = "text/markdown",
                      content = NetworkScannerEngine.exportMarkdown(activeScopeLabel, devices.toList()),
                      chooserTitle = "Export Network Scan (Markdown)",
                    )
                  },
                )
                DropdownMenuItem(
                  text = { Text("Copy CSV to Clipboard") },
                  onClick = {
                    showExportMenu = false
                    copyToClipboard(context, "CSV Scan", NetworkScannerEngine.exportCsv(activeScopeLabel, devices.toList()))
                  },
                )
                DropdownMenuItem(
                  text = { Text("Copy Markdown Table") },
                  onClick = {
                    showExportMenu = false
                    copyToClipboard(context, "Markdown Scan", NetworkScannerEngine.exportMarkdown(activeScopeLabel, devices.toList()))
                  },
                )
              }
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
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ScanScopeMode.entries.forEachIndexed { idx, mode ->
              SegmentedButton(
                selected = workspace.scannerScopeMode == mode,
                onClick = { if (!isScanning) workspace.scannerScopeMode = mode },
                shape = SegmentedButtonDefaults.itemShape(idx, ScanScopeMode.entries.size),
              ) {
                Text(mode.label, maxLines = 1)
              }
            }
          }

          when (workspace.scannerScopeMode) {
            ScanScopeMode.LOCAL -> {
              Text(
                text = "Detected subnet: $detectedCidr (${targets.size} hosts)",
                style = MonoCodeStyle,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            ScanScopeMode.CIDR -> {
              OutlinedTextField(
                value = workspace.scannerCidrInput,
                onValueChange = { workspace.scannerCidrInput = it },
                label = { Text("CIDR Scope (e.g. 192.168.1.0/24 or 10.0.0.0/26)") },
                singleLine = true,
                enabled = !isScanning,
                textStyle = MonoCodeStyle,
                supportingText = {
                  Text(
                    if (targets.isNotEmpty()) "${targets.size} hosts queued (max 1,024 per scan)"
                    else "Enter a valid IPv4 CIDR block",
                  )
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
            ScanScopeMode.RANGE -> {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = workspace.scannerRangeStart,
                  onValueChange = { workspace.scannerRangeStart = it },
                  label = { Text("Start IP") },
                  singleLine = true,
                  enabled = !isScanning,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = workspace.scannerRangeEnd,
                  onValueChange = { workspace.scannerRangeEnd = it },
                  label = { Text("End IP") },
                  singleLine = true,
                  enabled = !isScanning,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(1f),
                )
              }
              Text(
                text =
                  if (targets.isNotEmpty()) "${targets.size} hosts in range (max 1,024 per scan)"
                  else "Enter valid start ≤ end IPv4 addresses",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Button(
            onClick = {
              if (!isScanning && targets.isEmpty()) {
                Toast.makeText(context, "Invalid scan scope — check CIDR or IP range", Toast.LENGTH_SHORT).show()
              } else {
                workspace.startOrStopNetworkScan(
                  targets = targets,
                  timeoutMs = scanTimeoutMs,
                  concurrency = scanConcurrency,
                  dnsServers = dnsServersForPtr,
                )
              }
            },
            enabled = targets.isNotEmpty() || isScanning,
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
            Text(
              if (isScanning) "Stop Scan (${workspace.scannerScannedCount} / ${workspace.scannerTotalCount})"
              else "Scan ${targets.size} Hosts",
            )
          }

          if (workspace.scannerTotalCount > 0) {
            LinearProgressIndicator(
              progress = { (workspace.scannerScannedCount.toFloat() / workspace.scannerTotalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SectionHeader("Discovered Devices (${devices.size})")
        if (devices.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(
              onClick = {
                shareTextAsFile(
                  context = context,
                  fileName = "network-scan.csv",
                  mimeType = "text/csv",
                  content = NetworkScannerEngine.exportCsv(activeScopeLabel, devices.toList()),
                )
              },
              label = { Text("CSV") },
            )
            AssistChip(
              onClick = {
                shareTextAsFile(
                  context = context,
                  fileName = "network-scan.json",
                  mimeType = "application/json",
                  content = NetworkScannerEngine.exportJson(activeScopeLabel, devices.toList()),
                )
              },
              label = { Text("JSON") },
            )
          }
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (devices.isEmpty() && !isScanning && workspace.scannerTotalCount > 0) {
          item {
            SysCard {
              Text(
                text = "No responsive hosts found in $activeScopeLabel. Try increasing the probe timeout in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        items(devices, key = { it.ip }) { device ->
          DiscoveredDeviceCard(
            device = device,
            onCopyIp = { copyToClipboard(context, "IP", device.ip) },
            onCopyDns = { device.bestDnsName?.let { copyToClipboard(context, "DNS Name", it) } },
            onSaveHost = {
              onSaveToHosts(
                SavedHost(
                  name = device.bestDnsName ?: "${device.deviceType} (${device.ip})",
                  address = device.ip,
                  protocol = device.suggestedProtocol,
                  port = device.suggestedProtocol.defaultPort,
                  group = "Discovered",
                  notes =
                    buildString {
                      append(device.deviceType)
                      device.bestDnsName?.let { append(" | DNS: $it") }
                      device.macAddress?.let { append(" | MAC: $it") }
                      device.vendor?.let { append(" ($it)") }
                      if (device.openPorts.isNotEmpty()) append(" | Ports: ${device.openPorts.joinToString(",")}")
                    },
                ),
              )
              Toast.makeText(context, "Saved ${device.ip} to Remote Hosts", Toast.LENGTH_SHORT).show()
            },
            onConnect = { onOpenRemote(device.ip, device.suggestedProtocol) },
            onPing = { onPingHost(device.ip) },
            onPortScan = { onPortScanHost(device.ip) },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoveredDeviceCard(
  device: DiscoveredDevice,
  onCopyIp: () -> Unit,
  onCopyDns: () -> Unit,
  onSaveHost: () -> Unit,
  onConnect: () -> Unit,
  onPing: () -> Unit,
  onPortScan: () -> Unit,
) {
  val holo = LocalHoloTokens.current
  val resolvedDns = device.bestDnsName

  SysCard {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = device.ip,
            style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
            color = holo.accentCyan,
          )
          IconButton(onClick = onCopyIp, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy IP", modifier = Modifier.size(14.dp))
          }
        }
        Surface(
          color = TerminalEmerald.copy(alpha = 0.14f),
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = "${device.latencyMs} ms",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = TerminalEmerald,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      // Prominent DNS Name row for every discovered device
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Dns,
          contentDescription = null,
          tint = if (resolvedDns != null) holo.accentViolet else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "DNS: ${resolvedDns ?: "Unresolved"}",
          style = MonoCodeStyle.copy(fontWeight = if (resolvedDns != null) FontWeight.SemiBold else FontWeight.Normal),
          color = if (resolvedDns != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (resolvedDns != null) {
          IconButton(onClick = onCopyDns, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy DNS name", modifier = Modifier.size(13.dp))
          }
        }
      }

      Text(
        text = device.deviceType,
        style = MaterialTheme.typography.titleMedium,
      )

      if (device.macAddress != null || device.vendor != null) {
        Text(
          text = listOfNotNull(device.macAddress, device.vendor).joinToString("  •  "),
          style = MonoCodeStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (device.openPorts.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          device.openPorts.forEachIndexed { idx, port ->
            val svc = device.services.getOrNull(idx) ?: ""
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = "$port/$svc",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(2.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AssistChip(
          onClick = onSaveHost,
          leadingIcon = { Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Save Host") },
        )
        AssistChip(
          onClick = onConnect,
          leadingIcon = { Icon(Icons.Default.Terminal, null, modifier = Modifier.size(16.dp)) },
          label = { Text(device.suggestedProtocol.label) },
        )
        AssistChip(
          onClick = onPing,
          leadingIcon = { Icon(Icons.Default.NetworkPing, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Ping") },
        )
        AssistChip(
          onClick = onPortScan,
          leadingIcon = { Icon(Icons.Default.Radar, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Ports") },
        )
      }
    }
  }
}
