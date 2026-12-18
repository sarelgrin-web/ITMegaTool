package com.sysknife.app.ui.wifi

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.core.content.ContextCompat
import com.sysknife.app.domain.WifiBand
import com.sysknife.app.domain.WifiNetworkDetail
import com.sysknife.app.domain.WifiScannerEngine
import com.sysknife.app.domain.WifiSecurityRisk
import com.sysknife.app.domain.WifiSortMode
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.components.shareTextAsFile
import com.sysknife.app.ui.theme.HoloAmber
import com.sysknife.app.ui.theme.HoloCoral
import com.sysknife.app.ui.theme.HoloEmerald
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiScannerScreen(
  workspace: WorkspaceViewModel,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val holo = LocalHoloTokens.current

  val requiredPermissions =
    remember {
      buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
      }.toTypedArray()
    }

  fun hasWifiScanPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

  fun executeScan() {
    val (results, note) = WifiScannerEngine.triggerAndReadNetworks(context)
    workspace.updateWifiScanResults(results, note)
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
      if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
        executeScan()
      } else {
        workspace.wifiStatusNote = "Location permission is required by Android to read nearby Wi-Fi BSSID/SSID details."
      }
    }

  var showExportMenu by remember { mutableStateOf(false) }

  val filteredNetworks =
    remember(
      workspace.wifiNetworks.toList(),
      workspace.wifiBandFilter,
      workspace.wifiInsecureOnly,
      workspace.wifiSortMode,
    ) {
      val base =
        workspace.wifiNetworks.filter { ap ->
          val bandMatch = workspace.wifiBandFilter == null || ap.band == workspace.wifiBandFilter
          val riskMatch = !workspace.wifiInsecureOnly || ap.securityRisk != WifiSecurityRisk.SECURE || ap.hasWps
          bandMatch && riskMatch
        }
      when (workspace.wifiSortMode) {
        WifiSortMode.SIGNAL -> base.sortedByDescending { it.rssiDbm }
        WifiSortMode.CHANNEL -> base.sortedWith(compareBy<WifiNetworkDetail> { it.band.ordinal }.thenBy { it.channel })
        WifiSortMode.SSID -> base.sortedBy { it.ssid.lowercase() }
      }
    }

  val congestion = remember(workspace.wifiNetworks.toList()) { WifiScannerEngine.computeChannelCongestion(workspace.wifiNetworks) }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Wi-Fi Network Scanner",
        subtitle = "RSSI • BSSID/Vendor • Band/Ch/Width • Wi-Fi 4–7 • Security",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newWifiScanTask() })
          if (workspace.wifiNetworks.isNotEmpty()) {
            Box {
              IconButton(onClick = { showExportMenu = true }) {
                Icon(Icons.Default.Share, contentDescription = "Export Wi-Fi Scan")
              }
              DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Export CSV (.csv)") },
                  onClick = {
                    showExportMenu = false
                    shareTextAsFile(context, "wifi-scan.csv", "text/csv", WifiScannerEngine.exportCsv(filteredNetworks))
                  },
                )
                DropdownMenuItem(
                  text = { Text("Export JSON (.json)") },
                  onClick = {
                    showExportMenu = false
                    shareTextAsFile(context, "wifi-scan.json", "application/json", WifiScannerEngine.exportJson(filteredNetworks))
                  },
                )
                DropdownMenuItem(
                  text = { Text("Copy Markdown Report") },
                  onClick = {
                    showExportMenu = false
                    copyToClipboard(context, "Wi-Fi Report", WifiScannerEngine.exportMarkdown(filteredNetworks))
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
      // Scan Controls & Filters Card
      SysCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = {
              if (hasWifiScanPermission()) executeScan()
              else permissionLauncher.launch(requiredPermissions)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (workspace.wifiNetworks.isEmpty()) "Scan Nearby Wi-Fi Networks" else "Rescan Wi-Fi (${workspace.wifiNetworks.size} APs)")
          }

          workspace.wifiStatusNote?.let { note ->
            Text(text = note, style = MaterialTheme.typography.bodyMedium, color = HoloAmber)
          }

          // Band & Risk Filters
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            FilterChip(
              selected = workspace.wifiBandFilter == null && !workspace.wifiInsecureOnly,
              onClick = {
                workspace.wifiBandFilter = null
                workspace.wifiInsecureOnly = false
              },
              label = { Text("All (${workspace.wifiNetworks.size})") },
            )
            listOf(WifiBand.BAND_2_4, WifiBand.BAND_5, WifiBand.BAND_6).forEach { band ->
              val count = workspace.wifiNetworks.count { it.band == band }
              FilterChip(
                selected = workspace.wifiBandFilter == band,
                onClick = { workspace.wifiBandFilter = if (workspace.wifiBandFilter == band) null else band },
                label = { Text("${band.label} ($count)") },
              )
            }
            FilterChip(
              selected = workspace.wifiInsecureOnly,
              onClick = { workspace.wifiInsecureOnly = !workspace.wifiInsecureOnly },
              label = { Text("Open / Weak / WPS") },
            )
          }

          // Sort row
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sort:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WifiSortMode.entries.forEach { mode ->
              FilterChip(
                selected = workspace.wifiSortMode == mode,
                onClick = { workspace.wifiSortMode = mode },
                label = { Text(mode.label) },
              )
            }
          }

          // Channel Congestion summary
          if (congestion.isNotEmpty()) {
            Text(
              text =
                "Busiest channels: " +
                  congestion.take(5).joinToString("  •  ") { "${it.band.label} Ch ${it.channel} (${it.apCount} APs)" },
              style = MaterialTheme.typography.labelSmall,
              color = holo.accentCyan,
            )
          }
        }
      }

      SectionHeader("Discovered Wi-Fi Networks (${filteredNetworks.size})")

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (filteredNetworks.isEmpty()) {
          item {
            SysCard {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("No Wi-Fi access points listed yet", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Tap Scan above (ensure Wi-Fi and Location Services are enabled on your Android device).",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        items(filteredNetworks, key = { "${it.bssid}_${it.frequencyMhz}" }) { ap ->
          WifiDetailCard(
            ap = ap,
            onCopyBssid = { copyToClipboard(context, "BSSID", ap.bssid) },
          )
        }
      }
    }
  }
}

@Composable
private fun WifiDetailCard(
  ap: WifiNetworkDetail,
  onCopyBssid: () -> Unit,
) {
  val holo = LocalHoloTokens.current
  val signalColor =
    when {
      ap.rssiDbm >= -60 -> HoloEmerald
      ap.rssiDbm >= -75 -> HoloAmber
      else -> HoloCoral
    }
  val secColor =
    when (ap.securityRisk) {
      WifiSecurityRisk.SECURE -> HoloEmerald
      WifiSecurityRisk.MODERATE -> HoloAmber
      WifiSecurityRisk.INSECURE -> HoloCoral
    }

  SysCard {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      // SSID + Signal dBm
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Wifi, contentDescription = null, tint = signalColor, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = ap.ssid,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (ap.isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = signalColor.copy(alpha = 0.14f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "${ap.rssiDbm} dBm (${ap.signalPercent}%)",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = signalColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      LinearProgressIndicator(
        progress = { ap.signalPercent / 100f },
        color = signalColor,
        modifier = Modifier.fillMaxWidth().height(5.dp),
      )

      // BSSID + Vendor
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "BSSID: ${ap.bssid}" + (ap.vendor?.let { "  •  $it" } ?: ""),
          style = MonoCodeStyle,
          color = holo.accentCyan,
        )
        IconButton(onClick = onCopyBssid, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Default.ContentCopy, contentDescription = "Copy BSSID", modifier = Modifier.size(14.dp))
        }
      }

      // Security + WPS badges
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = secColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (ap.securityRisk == WifiSecurityRisk.INSECURE) Icons.Default.LockOpen else Icons.Default.Lock,
              contentDescription = null,
              tint = secColor,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = ap.securityLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = secColor,
            )
          }
        }
        if (ap.hasWps) {
          Surface(color = HoloAmber.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(Icons.Default.Warning, contentDescription = null, tint = HoloAmber, modifier = Modifier.size(12.dp))
              Text("WPS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HoloAmber)
            }
          }
        }
      }

      // RF Telemetry details
      KeyValueRow("Band & Channel", "${ap.band.label} • Ch ${ap.channel} (${ap.frequencyMhz} MHz)", copyable = false)
      KeyValueRow("Width & Standard", "${ap.channelWidthLabel} • ${ap.wifiStandardLabel}", copyable = false)
      KeyValueRow("Signal Quality", ap.signalQualityLabel, monospace = false, copyable = false)
      if (ap.rawCapabilities.isNotBlank()) {
        Text(
          text = ap.rawCapabilities,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
