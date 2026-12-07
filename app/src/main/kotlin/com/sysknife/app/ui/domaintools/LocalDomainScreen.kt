package com.sysknife.app.ui.domaintools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import com.sysknife.app.domain.DcPortCheck
import com.sysknife.app.domain.DomainSrvEntry
import com.sysknife.app.domain.LocalDomainEngine
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.domain.TlsCertInfo
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.GoogleAmberText
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import kotlinx.coroutines.launch

enum class LocalDomainMode(val label: String) {
  AD_DISCOVERY("AD & DC Health"),
  LDAPS_TLS("LDAPS / TLS Cert"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalDomainScreen(
  initialMode: LocalDomainMode = LocalDomainMode.AD_DISCOVERY,
  defaultDnsServer: String = "1.1.1.1",
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val localDns = remember { NetworkInfoProvider.readSnapshot(context).dnsServers.firstOrNull() ?: defaultDnsServer }

  var mode by remember(initialMode) { mutableStateOf(initialMode) }
  var domainInput by remember { mutableStateOf("corp.local") }
  var dnsServerInput by remember { mutableStateOf(localDns) }
  var dcHostInput by remember { mutableStateOf(localDns) }
  var tlsPortInput by remember { mutableStateOf("636") }

  var isDiscovering by remember { mutableStateOf(false) }
  var srvResults by remember { mutableStateOf<List<DomainSrvEntry>>(emptyList()) }

  var isCheckingDc by remember { mutableStateOf(false) }
  var dcChecks by remember { mutableStateOf<List<DcPortCheck>>(emptyList()) }

  var isInspectingTls by remember { mutableStateOf(false) }
  var certInfo by remember { mutableStateOf<TlsCertInfo?>(null) }

  val adminCommands = remember(domainInput, dcHostInput) { LocalDomainEngine.buildAdminCommands(domainInput, dcHostInput) }

  Scaffold(
    topBar = {
      ToolTopBar(
        title = "Local Domains & AD",
        subtitle = "SRV Discovery • DC Health Matrix • LDAPS / TLS Certs",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          certInfo?.takeIf { it.error == null }?.let { cert ->
            IconButton(onClick = { copyToClipboard(context, "TLS Cert Report", cert.toMarkdownReport()) }) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy TLS Report")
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
          LocalDomainMode.entries.forEachIndexed { idx, item ->
            SegmentedButton(
              selected = mode == item,
              onClick = { mode = item },
              shape = SegmentedButtonDefaults.itemShape(idx, LocalDomainMode.entries.size),
            ) {
              Text(item.label, maxLines = 1)
            }
          }
        }

        if (mode == LocalDomainMode.AD_DISCOVERY) {
          SectionHeader("Active Directory / Domain Discovery")
          SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = domainInput,
                onValueChange = { domainInput = it },
                label = { Text("Local AD Domain (FQDN)") },
                placeholder = { Text("corp.contoso.local") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                supportingText = { Text("Base DN: ${LocalDomainEngine.domainToBaseDn(domainInput)}") },
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = dnsServerInput,
                onValueChange = { dnsServerInput = it },
                label = { Text("Local DNS / Domain Controller IP") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = {
                    if (isDiscovering) return@Button
                    isDiscovering = true
                    scope.launch {
                      srvResults = LocalDomainEngine.discoverDomainSrv(domainInput, dnsServerInput)
                      isDiscovering = false
                    }
                  },
                  enabled = !isDiscovering && domainInput.isNotBlank(),
                  modifier = Modifier.weight(1f),
                ) {
                  if (isDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("SRV Lookup")
                }

                FilledTonalButton(
                  onClick = {
                    if (isCheckingDc) return@FilledTonalButton
                    dcHostInput = dnsServerInput
                    isCheckingDc = true
                    scope.launch {
                      dcChecks = LocalDomainEngine.checkDomainControllerPorts(dnsServerInput)
                      isCheckingDc = false
                    }
                  },
                  enabled = !isCheckingDc && dnsServerInput.isNotBlank(),
                  modifier = Modifier.weight(1f),
                ) {
                  if (isCheckingDc) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("DC Health")
                }
              }
            }
          }

          if (srvResults.isNotEmpty()) {
            SectionHeader("AD SRV Records")
            srvResults.forEach { entry ->
              SysCard {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(entry.serviceLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                      text = entry.status,
                      style = MaterialTheme.typography.labelSmall,
                      color = if (entry.records.isNotEmpty()) GoogleGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(entry.queryName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  if (entry.records.isEmpty()) {
                    Text("No SRV records returned", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  } else {
                    entry.records.forEach { rec ->
                      Text(rec, style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                    }
                  }
                }
              }
            }
          }
        } else {
          SectionHeader("LDAPS / Enterprise TLS Inspector")
          SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = dcHostInput,
                  onValueChange = { dcHostInput = it },
                  label = { Text("DC / Server Host or IP") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                  value = tlsPortInput,
                  onValueChange = { tlsPortInput = it.filter { c -> c.isDigit() }.take(5) },
                  label = { Text("Port") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(0.9f),
                )
              }

              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("636" to "LDAPS", "3269" to "GC-SSL", "5986" to "WinRM-S", "443" to "HTTPS").forEach { (port, label) ->
                  AssistChip(onClick = { tlsPortInput = port }, label = { Text("$label ($port)") })
                }
              }

              Button(
                onClick = {
                  if (isInspectingTls) return@Button
                  val p = tlsPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 636
                  isInspectingTls = true
                  scope.launch {
                    certInfo = LocalDomainEngine.inspectTlsCertificate(dcHostInput, p)
                    isInspectingTls = false
                  }
                },
                enabled = !isInspectingTls && dcHostInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
              ) {
                if (isInspectingTls) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isInspectingTls) "Inspecting TLS..." else "Inspect TLS Certificate")
              }
            }
          }

          certInfo?.let { cert ->
            SectionHeader("Certificate Details")
            if (cert.error != null) {
              SysCard(borderColor = GoogleRed.copy(alpha = 0.5f)) {
                Text(cert.error, style = MonoCodeStyle, color = GoogleRed, modifier = Modifier.padding(14.dp))
              }
            } else {
              val expiryColor =
                when {
                  cert.daysRemaining <= 7 -> GoogleRed
                  cert.daysRemaining <= 30 -> GoogleAmberText
                  else -> GoogleGreen
                }
              SysCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.GppGood, contentDescription = null, tint = expiryColor)
                    Text(
                      text = if (cert.daysRemaining >= 0) "Valid (${cert.daysRemaining} days left)" else "EXPIRED",
                      style = MaterialTheme.typography.titleMedium,
                      color = expiryColor,
                    )
                  }
                  KeyValueRow("Protocol", cert.protocol, copyable = false)
                  KeyValueRow("Cipher", cert.cipherSuite, copyable = false)
                  KeyValueRow("Valid Window", "${cert.validFrom} → ${cert.validUntil}", copyable = false)
                  KeyValueRow("Subject", cert.subject)
                  KeyValueRow("Issuer", cert.issuer)
                  if (cert.sans.isNotEmpty()) {
                    KeyValueRow("SANs", cert.sans.take(4).joinToString(", "))
                  }
                  CopyableCommandRow(label = "SHA-256 FINGERPRINT (FOR CERT PINNING)", command = cert.sha256Fingerprint)
                }
              }
            }
          }
        }
      },
      secondary = {
        if (dcChecks.isNotEmpty()) {
          SectionHeader("Domain Controller Port Matrix ($dcHostInput)")
          SysCard {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              dcChecks.forEach { check ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = "${check.port}",
                      style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.width(52.dp),
                    )
                    Text(text = check.service, style = MaterialTheme.typography.bodyMedium)
                  }
                  Surface(
                    color = (if (check.reachable) GoogleGreen else GoogleRed).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                  ) {
                    Text(
                      text = if (check.reachable) "OPEN (${check.latencyMs} ms)" else "CLOSED",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = if (check.reachable) GoogleGreen else GoogleRed,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }
          }
        }

        SectionHeader("Local Domain & AD Diagnostics CLI")
        adminCommands.forEach { cmd ->
          CopyableCommandRow(label = cmd.label, command = cmd.command)
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun LocalDomainScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    LocalDomainScreen(onBack = {})
  }
}
