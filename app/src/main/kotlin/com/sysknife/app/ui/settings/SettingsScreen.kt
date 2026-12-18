package com.sysknife.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.AppSettings
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  settings: AppSettings,
  savedHostCount: Int,
  showBackButton: Boolean = true,
  onUpdateSettings: (AppSettings) -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Settings",
        subtitle = "Appearance • Network Defaults • App Info",
        showBackButton = showBackButton,
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SectionHeader("Appearance")
          SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(text = "UI Theme", style = MaterialTheme.typography.titleMedium)
              Text(
                text = settings.themeMode.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                  val icon =
                    when (mode) {
                      ThemeMode.LIGHT -> Icons.Default.LightMode
                      ThemeMode.DARK -> Icons.Default.DarkMode
                      ThemeMode.AUTO -> Icons.Default.BrightnessAuto
                    }
                  SegmentedButton(
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    icon = { Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                  ) {
                    Text(mode.label)
                  }
                }
              }
            }
          }

          SectionHeader("About ITMegaTool")
          SysCard {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
              KeyValueRow("Application", "ITMegaTool v1.5", monospace = false, copyable = false)
              KeyValueRow("Visual Theme", "Holo-Console Glass (Light & Dark)", monospace = false, copyable = false)
              KeyValueRow("Saved Remote Hosts", "$savedHostCount", monospace = true, copyable = false)
              KeyValueRow("Layout", "Phone + 1:3 Foldable/Tablet Landscape", monospace = false, copyable = false)
              KeyValueRow("Telemetry & Ads", "None (100% Offline-First)", monospace = false, copyable = false)
            }
          }
        }
      },
      secondary = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SectionHeader("Network & Scanner Defaults")
          SysCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = settings.defaultDnsServer,
                onValueChange = { onUpdateSettings(settings.copy(defaultDnsServer = it)) },
                label = { Text("Default DNS Resolver") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("1.1.1.1", "8.8.8.8", "9.9.9.9").forEach { dns ->
                  AssistChip(
                    onClick = { onUpdateSettings(settings.copy(defaultDnsServer = dns)) },
                    label = { Text(dns, style = MonoCodeStyle) },
                  )
                }
              }

              Column {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Scanner Probe Timeout", style = MaterialTheme.typography.labelLarge)
                  Text("${settings.scanTimeoutMs} ms", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                  value = settings.scanTimeoutMs.toFloat(),
                  onValueChange = {
                    val snapped = ((it / 50f).roundToInt() * 50).coerceIn(150, 2000)
                    onUpdateSettings(settings.copy(scanTimeoutMs = snapped))
                  },
                  valueRange = 150f..2000f,
                )
              }

              Column {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Parallel Scan Threads", style = MaterialTheme.typography.labelLarge)
                  Text("${settings.scanConcurrency}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                  value = settings.scanConcurrency.toFloat(),
                  onValueChange = {
                    val snapped = ((it / 8f).roundToInt() * 8).coerceIn(8, 96)
                    onUpdateSettings(settings.copy(scanConcurrency = snapped))
                  },
                  valueRange = 8f..96f,
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(24.dp))
        }
      },
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    SettingsScreen(settings = AppSettings(), savedHostCount = 4, onUpdateSettings = {}, onBack = {})
  }
}
