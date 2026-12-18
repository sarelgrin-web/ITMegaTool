package com.sysknife.app.ui.hacking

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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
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
import com.sysknife.app.domain.HackingToolsEngine
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.KeyValueRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.HoloAmber
import com.sysknife.app.ui.theme.HoloCoral
import com.sysknife.app.ui.theme.HoloEmerald
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle
import java.util.Locale

enum class HackingToolMode(val label: String) {
  WEB_RECON("Web Recon"),
  JWT_HASH("JWT & Hash"),
  TLS_AUDIT("TLS & Hardening"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HackingToolsScreen(
  workspace: WorkspaceViewModel,
  initialModeKey: String,
  defaultDnsServer: String,
  showBackButton: Boolean = true,
  onPingHost: (String) -> Unit,
  onScanHost: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val holo = LocalHoloTokens.current

  LaunchedEffect(initialModeKey) {
    if (initialModeKey.isNotBlank()) {
      workspace.hackingModeKey = initialModeKey
    }
  }

  val mode = HackingToolMode.entries.firstOrNull { it.name == workspace.hackingModeKey } ?: HackingToolMode.WEB_RECON

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Hacking & Security Lab",
        subtitle = "Authorized Auditing • Web Recon • JWT/Hash • TLS Hardening",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newHackingTask() })
          when (mode) {
            HackingToolMode.WEB_RECON -> {
              workspace.headerAuditResult?.takeIf { it.error == null }?.let { audit ->
                IconButton(onClick = { copyToClipboard(context, "Security Audit", audit.toMarkdownReport()) }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Copy Audit Report")
                }
              }
            }
            HackingToolMode.TLS_AUDIT -> {
              workspace.tlsAuditResult?.takeIf { it.error == null }?.let { cert ->
                IconButton(onClick = { copyToClipboard(context, "TLS Audit", cert.toMarkdownReport()) }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Copy TLS Report")
                }
              }
            }
            HackingToolMode.JWT_HASH -> Unit
          }
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          HackingToolMode.entries.forEachIndexed { idx, item ->
            SegmentedButton(
              selected = mode == item,
              onClick = { workspace.hackingModeKey = item.name },
              shape = SegmentedButtonDefaults.itemShape(idx, HackingToolMode.entries.size),
            ) {
              Text(item.label, maxLines = 1)
            }
          }
        }

        when (mode) {
          HackingToolMode.WEB_RECON -> {
            SectionHeader("Target Reconnaissance & Header Audit")
            SysCard {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = workspace.hackTargetUrl,
                  onValueChange = { workspace.hackTargetUrl = it },
                  label = { Text("Authorized Target URL or Domain") },
                  placeholder = { Text("https://example.com") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )
                Button(
                  onClick = { workspace.runHeaderAudit() },
                  enabled = !workspace.isAuditingHeaders && workspace.hackTargetUrl.isNotBlank(),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (workspace.isAuditingHeaders) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(if (workspace.isAuditingHeaders) "Auditing Headers..." else "Audit HTTP Security Headers")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilledTonalButton(
                    onClick = { workspace.runWebPathRecon() },
                    enabled = workspace.hackTargetUrl.isNotBlank(),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (workspace.isScanningPaths) "Stop (${workspace.pathScanProgress})" else "Hygiene Check")
                  }
                  FilledTonalButton(
                    onClick = { workspace.runSubdomainEnum(defaultDnsServer) },
                    enabled = workspace.hackTargetUrl.isNotBlank(),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (workspace.isEnumSubdomains) "Stop (${workspace.subdomainProgress})" else "Subdomains")
                  }
                }
              }
            }

            workspace.headerAuditResult?.let { audit ->
              SectionHeader("HTTP Security Grade")
              if (audit.error != null) {
                SysCard(borderColor = HoloCoral.copy(alpha = 0.5f)) {
                  Text(audit.error, style = MonoCodeStyle, color = HoloCoral, modifier = Modifier.padding(14.dp))
                }
              } else {
                val gradeColor =
                  when {
                    audit.score >= 85 -> HoloEmerald
                    audit.score >= 60 -> HoloAmber
                    else -> HoloCoral
                  }
                SysCard {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column {
                        Text("HTTP ${audit.statusCode} • Score ${audit.score}/100", style = MaterialTheme.typography.titleMedium)
                        audit.serverBanner?.let { Text("Server: $it", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                      }
                      Surface(color = gradeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                          text = audit.grade,
                          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                          color = gradeColor,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                      }
                    }

                    audit.checks.forEach { chk ->
                      val cColor = if (chk.present) HoloEmerald else HoloCoral
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = "${if (chk.present) "PASS" else "MISS"} • ${chk.header}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cColor,
                          )
                          Text(
                            text = chk.value ?: chk.advice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          HackingToolMode.JWT_HASH -> {
            SectionHeader("JWT Token Decoder & Security Audit")
            SysCard {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = workspace.jwtInput,
                  onValueChange = { workspace.jwtInput = it },
                  label = { Text("Paste JWT (eyJ...)") },
                  minLines = 3,
                  maxLines = 5,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )

                if (workspace.jwtInput.isNotBlank()) {
                  val jwt = remember(workspace.jwtInput) { HackingToolsEngine.inspectJwt(workspace.jwtInput) }
                  if (jwt.error != null) {
                    Text(jwt.error, style = MonoCodeStyle, color = HoloCoral)
                  } else {
                    KeyValueRow("Algorithm", jwt.algorithm, copyable = false)
                    jwt.subject?.let { KeyValueRow("Subject (sub)", it) }
                    jwt.issuer?.let { KeyValueRow("Issuer (iss)", it) }
                    jwt.expiresAtUtc?.let {
                      KeyValueRow(
                        "Expires (exp)",
                        it + if (jwt.isExpired == true) " (EXPIRED)" else " (ACTIVE)",
                        copyable = false,
                      )
                    }
                    jwt.warnings.forEach { warn ->
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = HoloCoral, modifier = Modifier.size(16.dp))
                        Text(warn, style = MaterialTheme.typography.bodyMedium, color = HoloCoral)
                      }
                    }
                    CopyableCommandRow("DECODED HEADER", jwt.headerJson)
                    CopyableCommandRow("DECODED PAYLOAD", jwt.payloadJson)
                  }
                }
              }
            }
          }

          HackingToolMode.TLS_AUDIT -> {
            SectionHeader("Live TLS / SSL Cipher & Certificate Audit")
            SysCard {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = workspace.tlsAuditHost,
                    onValueChange = { workspace.tlsAuditHost = it },
                    label = { Text("Target Host / Domain") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    textStyle = MonoCodeStyle,
                    modifier = Modifier.weight(1.7f),
                  )
                  OutlinedTextField(
                    value = workspace.tlsAuditPort,
                    onValueChange = { workspace.tlsAuditPort = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    textStyle = MonoCodeStyle,
                    modifier = Modifier.weight(0.8f),
                  )
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf("443" to "HTTPS", "8443" to "Alt HTTPS", "636" to "LDAPS", "993" to "IMAPS").forEach { (port, label) ->
                    AssistChip(
                      onClick = { workspace.tlsAuditPort = port },
                      label = { Text("$label ($port)") },
                    )
                  }
                }

                Button(
                  onClick = { workspace.runTlsSecurityAudit() },
                  enabled = !workspace.isRunningTlsAudit && workspace.tlsAuditHost.isNotBlank(),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (workspace.isRunningTlsAudit) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(if (workspace.isRunningTlsAudit) "Inspecting Handshake..." else "Inspect TLS / SSL Endpoint")
                }
              }
            }

            workspace.tlsAuditResult?.let { cert ->
              SectionHeader("TLS Handshake & Posture Findings")
              if (cert.error != null) {
                SysCard(borderColor = HoloCoral.copy(alpha = 0.5f)) {
                  Text(cert.error, style = MonoCodeStyle, color = HoloCoral, modifier = Modifier.padding(14.dp))
                }
              } else {
                val findings = remember(cert) { HackingToolsEngine.auditTlsPosture(cert) }
                SysCard {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    findings.forEach { msg ->
                      val fColor =
                        when {
                          msg.startsWith("CRITICAL") || msg.startsWith("HIGH") -> HoloCoral
                          msg.startsWith("MEDIUM") || msg.startsWith("WARNING") -> HoloAmber
                          else -> HoloEmerald
                        }
                      Text(msg, style = MaterialTheme.typography.labelLarge, color = fColor)
                    }
                    KeyValueRow("Protocol", cert.protocol, copyable = false)
                    KeyValueRow("Cipher Suite", cert.cipherSuite)
                    KeyValueRow("Subject", cert.subject)
                    KeyValueRow("Issuer", cert.issuer)
                    KeyValueRow("Validity", "${cert.validFrom} -> ${cert.validUntil} (${cert.daysRemaining}d)", copyable = false)
                    if (cert.sans.isNotEmpty()) {
                      KeyValueRow("SANs (${cert.sans.size})", cert.sans.take(6).joinToString(", "))
                    }
                    KeyValueRow("SHA-256 Pin", cert.sha256Fingerprint)
                  }
                }
              }
            }
          }
        }
      },
      secondary = {
        when (mode) {
          HackingToolMode.WEB_RECON -> {
            if (workspace.webPathFindings.isNotEmpty()) {
              SectionHeader("Discovered Hygiene & Public Endpoints (${workspace.webPathFindings.size})")
              workspace.webPathFindings.forEach { f ->
                val color =
                  when {
                    f.statusCode == 200 -> HoloEmerald
                    else -> HoloAmber
                  }
                SysCard {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(f.path, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = holo.accentCyan)
                      Text(f.note, style = MaterialTheme.typography.labelSmall, color = color)
                    }
                    Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                      Text(
                        text = "${f.statusCode}",
                        style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                        color = color,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                }
              }
            }

            if (workspace.subdomainFindings.isNotEmpty()) {
              SectionHeader("Resolved Infrastructure Subdomains (${workspace.subdomainFindings.size})")
              workspace.subdomainFindings.forEach { sub ->
                SysCard {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sub.fqdn, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = holo.accentCyan)
                    Text(sub.ips.joinToString(", "), style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      AssistChip(
                        onClick = { onPingHost(sub.ips.first()) },
                        leadingIcon = { Icon(Icons.Default.NetworkPing, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Ping") },
                      )
                      AssistChip(
                        onClick = { onScanHost(sub.ips.first()) },
                        leadingIcon = { Icon(Icons.Default.Radar, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Scan Ports") },
                      )
                    }
                  }
                }
              }
            }
          }

          HackingToolMode.JWT_HASH -> {
            SectionHeader("Hash Format & Posture Identifier")
            SysCard {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = workspace.hashInput,
                  onValueChange = { workspace.hashInput = it },
                  label = { Text("Paste Hash (MD5, SHA-256, bcrypt, Argon2, $6$...)") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )
                val matches = remember(workspace.hashInput) { HackingToolsEngine.identifyHash(workspace.hashInput) }
                matches.forEach { m ->
                  val postureColor =
                    when {
                      m.securityPosture.startsWith("Broken") || m.securityPosture.startsWith("Weak") -> HoloCoral
                      m.securityPosture.startsWith("Deprecated") || m.securityPosture.startsWith("Legacy") -> HoloAmber
                      else -> HoloEmerald
                    }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                    Text(m.confidence, style = MaterialTheme.typography.labelSmall, color = holo.accentCyan)
                  }
                  KeyValueRow("Digest / Format", m.bitLength, copyable = false)
                  Text(m.securityPosture, style = MaterialTheme.typography.bodyMedium, color = postureColor)
                }
              }
            }

            SectionHeader("Password Entropy & Policy Resilience")
            SysCard {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = workspace.entropyPasswordInput,
                  onValueChange = { workspace.entropyPasswordInput = it },
                  label = { Text("Evaluate Sample Password Strength (Offline)") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )
                if (workspace.entropyPasswordInput.isNotEmpty()) {
                  val res = remember(workspace.entropyPasswordInput) {
                    HackingToolsEngine.analyzePasswordEntropy(workspace.entropyPasswordInput)
                  }
                  val color =
                    when {
                      res.entropyBits >= 75.0 -> HoloEmerald
                      res.entropyBits >= 55.0 -> HoloAmber
                      else -> HoloCoral
                    }
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = color)
                    Text(
                      text = "${res.strengthLabel} (${String.format(Locale.US, "%.1f", res.entropyBits)} bits)",
                      style = MaterialTheme.typography.titleMedium,
                      color = color,
                    )
                  }
                  KeyValueRow("Length / Charset", "${res.length} chars / ${res.charsetSize} pool", copyable = false)
                  KeyValueRow("Unsalted Fast-Hash Resilience", res.estimatedResilience, copyable = false)
                }
              }
            }
          }

          HackingToolMode.TLS_AUDIT -> {
            SectionHeader("Security Audit & Hardening CLI Reference")
            val clis = remember(workspace.tlsAuditHost, workspace.tlsAuditPort) {
              HackingToolsEngine.buildSecurityAuditCliSnippets(workspace.tlsAuditHost, workspace.tlsAuditPort)
            }
            clis.forEach { c ->
              CopyableCommandRow(label = c.label, command = c.command)
            }
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}
