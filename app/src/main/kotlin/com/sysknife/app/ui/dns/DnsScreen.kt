package com.sysknife.app.ui.dns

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.sysknife.app.domain.DnsEngine
import com.sysknife.app.domain.DnsRecordType
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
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
fun DnsScreen(
  workspace: WorkspaceViewModel,
  initialDomain: String,
  defaultDnsServer: String = "1.1.1.1",
  showBackButton: Boolean = true,
  onBack: () -> Unit,
  onPingHost: (String) -> Unit,
  onScanHost: (String) -> Unit,
) {
  val context = LocalContext.current

  LaunchedEffect(defaultDnsServer, initialDomain) {
    workspace.initDnsIfEmpty(defaultDnsServer)
    if (initialDomain.isNotBlank() && initialDomain != "example.com") {
      workspace.prefillDnsDomainIfRequested(initialDomain)
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "DNS Toolkit",
        subtitle = "Direct UDP/53 Resolver • Custom DNS • Chaining",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newDnsTask(defaultDnsServer) })
          workspace.dnsResult?.let { current ->
            IconButton(onClick = { copyToClipboard(context, "DNS Report", current.toMarkdownReport()) }) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Markdown Report")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = workspace.dnsDomain,
              onValueChange = { workspace.dnsDomain = it },
              label = { Text(if (workspace.dnsRecordType == DnsRecordType.PTR) "IPv4 or PTR Name" else "Domain Name") },
              placeholder = { Text("example.com") },
              singleLine = true,
              textStyle = MonoCodeStyle,
              modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              DnsRecordType.entries.forEach { type ->
                FilterChip(
                  selected = workspace.dnsRecordType == type,
                  onClick = { workspace.dnsRecordType = type },
                  label = { Text(type.label, style = MonoCodeStyle) },
                )
              }
            }

            OutlinedTextField(
              value = workspace.dnsServer,
              onValueChange = { workspace.dnsServer = it },
              label = { Text("DNS Resolver IP") },
              singleLine = true,
              textStyle = MonoCodeStyle,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              DnsEngine.commonResolvers.forEach { (ip, name) ->
                AssistChip(
                  onClick = { workspace.dnsServer = ip },
                  label = { Text("$name ($ip)", style = MaterialTheme.typography.labelSmall) },
                )
              }
            }

            Button(
              onClick = { workspace.runDnsLookup() },
              enabled = !workspace.isDnsLoading && workspace.dnsDomain.isNotBlank(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (workspace.isDnsLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(if (workspace.isDnsLoading) "Querying ${workspace.dnsServer}..." else "Query ${workspace.dnsRecordType.label} Record")
            }
          }
        }
      },
      secondary = {
        workspace.dnsResult?.let { res ->
          SectionHeader("Response (${res.rcodeName} • ${res.queryTimeMs} ms)")
          if (res.error != null) {
            SysCard(borderColor = TerminalCoral.copy(alpha = 0.5f)) {
              Text(text = res.error, style = MonoCodeStyle, color = TerminalCoral, modifier = Modifier.padding(14.dp))
            }
          } else if (res.answers.isEmpty()) {
            SysCard {
              Text(
                text = "No ${res.recordType.label} records returned by ${res.server}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            res.answers.forEach { record ->
              SysCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(text = "${record.type}  •  TTL ${record.ttl}s", style = MaterialTheme.typography.labelSmall, color = TerminalEmerald)
                    IconButton(onClick = { copyToClipboard(context, record.type, record.data) }, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.ContentCopy, contentDescription = "Copy value", modifier = Modifier.size(16.dp))
                    }
                  }
                  Text(text = record.data, style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                  if (record.type == "A" || record.type == "AAAA" || record.type == "CNAME") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      AssistChip(
                        onClick = { onPingHost(record.data) },
                        leadingIcon = { Icon(Icons.Default.NetworkPing, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Ping") },
                      )
                      AssistChip(
                        onClick = { onScanHost(record.data) },
                        leadingIcon = { Icon(Icons.Default.Radar, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Scan Ports") },
                      )
                    }
                  }
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}
