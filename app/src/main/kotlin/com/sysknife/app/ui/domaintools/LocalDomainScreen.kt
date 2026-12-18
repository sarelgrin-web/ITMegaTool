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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.LocalDomainEngine
import com.sysknife.app.domain.NetworkInfoProvider
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.GoogleAmberText
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.MonoCodeStyle

enum class LocalDomainMode(val label: String) {
  AD_DISCOVERY("AD & DC Health"),
  LDAPS_TLS("LDAPS / TLS Cert"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalDomainScreen(
  workspace: WorkspaceViewModel,
  initialMode: LocalDomainMode = LocalDomainMode.AD_DISCOVERY,
  defaultDnsServer: String = "1.1.1.1",
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val localDns = remember { NetworkInfoProvider.readSnapshot(context).dnsServers.firstOrNull() ?: defaultDnsServer }

  LaunchedEffect(localDns, initialMode) {
    workspace.initLocalDomainDnsIfEmpty(localDns)
    workspace.localDomainMode = initialMode
  }

  val adminCommands =
    remember(workspace.localDomainInput, workspace.localDomainDcHost) {
      LocalDomainEngine.buildAdminCommands(workspace.localDomainInput, workspace.localDomainDcHost)
    }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Local Domains & AD",
        subtitle = "SRV Discovery • DC Health Matrix • LDAPS / TLS Certs",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newLocalDomainTask(localDns) })
          workspace.localDomainCertInfo?.takeIf { it.error == null }?.let { cert ->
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
              selected = workspace.localDomainMode == item,
              onClick = { workspace.localDomainMode = item },
              shape = SegmentedButtonDefaults.itemShape(idx, LocalDomainMode.entries.size),
            ) {
              Text(item.label, maxLines = 1)
            }
          }
        }

        if (workspace.localDomainMode == LocalDomainMode.AD_DISCOVERY) {
          SectionHeader("Active Directory / Domain Discovery")
          SysCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = workspace.localDomainInput,
                onValueChange = { workspace.localDomainInput = it },
                label = { Text("Local AD Domain (FQDN)") },
                placeholder = { Text("corp.contoso.local") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                supportingText = { Text("Base DN: ${LocalDomainEngine.domainToBaseDn(workspace.localDomainInput)}") },
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = workspace.localDomainDnsServer,
                onValueChange = { workspace.localDomainDnsServer = it },
                label = { Text("Local DNS / Domain Controller IP") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { workspace.runLocalDomainSrv() },
                  enabled = !workspace.isLocalDomainDiscovering && workspace.localDomainInput.isNotBlank(),
                  modifier = Modifier.weight(1f),
                ) {
                  if (workspace.isLocalDomainDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("SRV Lookup")
                }

                FilledTonalButton(
                  onClick = { workspace.runLocalDomainDcHealth() },
                  enabled = !workspace.isLocalDomainCheckingDc && workspace.localDomainDnsServer.isNotBlank(),
                  modifier = Modifier.weight(1f),
                ) {
                  if (workspace.isLocalDomainCheckingDc) {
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

          if (workspace.localDomainSrvResults.isNotEmpty()) {
            SectionHeader("AD SRV Records")
            workspace.localDomainSrvResults.forEach { entry ->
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
          SysCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = workspace.localDomainDcHost,
                  onValueChange = { workspace.localDomainDcHost = it },
                  label = { Text("DC / Server Host or IP") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                  value = workspace.localDomainTlsPort,
                  onValueChange = { workspace.localDomainTlsPort = it.filter { c -> c.isDigit() }.take(5) },
                  label = { Text("Port") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(0.9f),
                )
              }

              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("636" to "LDAPS", "3269" to "GC-SSL", "5986" to "WinRM-S", "443" to "HTTPS").forEach { (port, label) ->
                  AssistChip(onClick = { workspace.localDomainTlsPort = port }, label = { Text("$label ($port)") })
                }
              }

              Button(
                onClick = { workspace.runLocalDomainTlsInspect() },
                enabled = !workspace.isLocalDomainInspectingTls && workspace.localDomainDcHost.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
              ) {
                if (workspace.isLocalDomainInspectingTls) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (workspace.isLocalDomainInspectingTls) "Inspecting TLS..." else "Inspect TLS Certificate")
              }
            }
          }

          workspace.localDomainCertInfo?.let { cert ->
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
        if (workspace.localDomainDcChecks.isNotEmpty()) {
          SectionHeader("Domain Controller Port Matrix (${workspace.localDomainDcHost})")
          SysCard {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              workspace.localDomainDcChecks.forEach { check ->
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
