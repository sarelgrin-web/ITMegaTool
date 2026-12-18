package com.sysknife.app.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.ui.ManagedRemoteSession
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.components.shareTextAsFile
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.HoloEmerald
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle

@Composable
fun RemoteConsoleScreen(
  workspace: WorkspaceViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val holo = LocalHoloTokens.current

  // Ensure at least one session exists
  LaunchedEffect(workspace.remoteSessions.size) {
    if (workspace.remoteSessions.isEmpty()) {
      workspace.createNewRemoteSession(RemoteProtocol.SSH)
    }
  }

  val activeSession: ManagedRemoteSession = workspace.activeRemoteSession ?: return
  val outputScroll = rememberScrollState()

  LaunchedEffect(activeSession.id, activeSession.terminalBuffer.length) {
    outputScroll.scrollTo(outputScroll.maxValue)
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "${activeSession.protocol.label} Console (${workspace.remoteSessions.size})",
        subtitle =
          when {
            activeSession.isConnected && activeSession.protocol == RemoteProtocol.SSH ->
              "LIVE (SSH${if (activeSession.useSshKey) " Key" else ""}) • ${activeSession.host}:${activeSession.portText}"
            activeSession.isConnected && activeSession.useTelnetTls ->
              "LIVE (Telnet TLS) • ${activeSession.host}:${activeSession.portText}"
            activeSession.isConnected ->
              "LIVE • ${activeSession.host}:${activeSession.portText}"
            else ->
              "Ready • ${activeSession.host.ifBlank { "Enter host" }}"
          },
        onBack = onBack,
        actions = {
          NewTaskActionButton(
            label = "New",
            onClick = { workspace.createNewRemoteSession(activeSession.protocol) },
          )
          activeSession.discoveredFingerprint?.let { fp ->
            IconButton(onClick = { copyToClipboard(context, "SHA-256 Fingerprint", fp) }) {
              Icon(Icons.Default.Lock, contentDescription = "Copy Host/Cert SHA-256")
            }
          }
          IconButton(onClick = { copyToClipboard(context, "Terminal Log", activeSession.terminalBuffer) }) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy transcript")
          }
          IconButton(
            onClick = {
              shareTextAsFile(
                context = context,
                fileName = "${activeSession.protocol.label.lowercase()}-${activeSession.host.replace(Regex("[^A-Za-z0-9.-]"), "_")}.log",
                mimeType = "text/plain",
                content = activeSession.terminalBuffer,
                chooserTitle = "Export Session Transcript",
              )
            },
          ) {
            Icon(Icons.Default.Share, contentDescription = "Export transcript")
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
          .padding(horizontal = 14.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Multi-Session Tab Bar
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        workspace.remoteSessions.forEach { sess ->
          val selected = sess.id == activeSession.id
          val shape = RoundedCornerShape(12.dp)
          val tabBgModifier =
            if (selected) Modifier.background(holo.activePillFill)
            else Modifier.background(holo.glassSurface)
          Row(
            modifier =
              Modifier
                .clip(shape)
                .then(tabBgModifier)
                .border(1.dp, if (selected) holo.activePillGradient else holo.borderGradient, shape)
                .clickable { workspace.selectRemoteSession(sess.id) }
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(
                    when {
                      sess.isConnected -> HoloEmerald
                      sess.isConnecting -> holo.accentCyan
                      else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                  ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = sess.tabTitle,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
              onClick = {
                workspace.closeRemoteSession(sess.id)
                if (workspace.remoteSessions.isEmpty()) onBack()
              },
              modifier = Modifier.size(22.dp),
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close session", modifier = Modifier.size(14.dp))
            }
          }
        }

        AssistChip(
          onClick = { workspace.createNewRemoteSession(RemoteProtocol.SSH) },
          leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("SSH") },
        )
        AssistChip(
          onClick = { workspace.createNewRemoteSession(RemoteProtocol.TELNET) },
          leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Telnet") },
        )
      }

      if (!activeSession.isConnected) {
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = activeSession.protocol == RemoteProtocol.SSH,
                onClick = {
                  activeSession.protocol = RemoteProtocol.SSH
                  if (activeSession.portText == "23" || activeSession.portText == "992") activeSession.portText = "22"
                },
                label = { Text("SSH") },
              )
              FilterChip(
                selected = activeSession.protocol == RemoteProtocol.TELNET,
                onClick = {
                  activeSession.protocol = RemoteProtocol.TELNET
                  if (activeSession.portText == "22") activeSession.portText = if (activeSession.useTelnetTls) "992" else "23"
                },
                label = { Text("Telnet") },
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = activeSession.host,
                onValueChange = { activeSession.host = it },
                label = { Text("Host / IP") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(2f),
              )
              OutlinedTextField(
                value = activeSession.portText,
                onValueChange = { activeSession.portText = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.9f),
              )
            }

            if (activeSession.protocol == RemoteProtocol.SSH) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = !activeSession.useSshKey,
                  onClick = { activeSession.useSshKey = false },
                  label = { Text("Password") },
                )
                FilterChip(
                  selected = activeSession.useSshKey,
                  onClick = { activeSession.useSshKey = true },
                  leadingIcon = { Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("Private Key (PEM)") },
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = activeSession.username,
                  onValueChange = { activeSession.username = it },
                  label = { Text("Username") },
                  placeholder = { Text("root") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = if (activeSession.useSshKey) activeSession.keyPassphrase else activeSession.password,
                  onValueChange = { if (activeSession.useSshKey) activeSession.keyPassphrase = it else activeSession.password = it },
                  label = { Text(if (activeSession.useSshKey) "Key Passphrase (opt)" else "Password") },
                  singleLine = true,
                  visualTransformation = PasswordVisualTransformation(),
                  modifier = Modifier.weight(1f),
                )
              }

              if (activeSession.useSshKey) {
                OutlinedTextField(
                  value = activeSession.privateKeyPem,
                  onValueChange = { activeSession.privateKeyPem = it },
                  label = { Text("Private Key PEM (Ed25519 / RSA / ECDSA)") },
                  placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----") },
                  minLines = 2,
                  maxLines = 4,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            } else {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = activeSession.useTelnetTls,
                  onClick = {
                    activeSession.useTelnetTls = !activeSession.useTelnetTls
                    activeSession.portText = if (activeSession.useTelnetTls) "992" else "23"
                  },
                  leadingIcon = { Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("Telnet over TLS (992)") },
                )
                if (activeSession.useTelnetTls) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = activeSession.strictCertVerify, onCheckedChange = { activeSession.strictCertVerify = it })
                    Text("Strict CA", style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }

            if (activeSession.protocol == RemoteProtocol.SSH || activeSession.useTelnetTls) {
              OutlinedTextField(
                value = activeSession.pinnedFingerprint,
                onValueChange = { activeSession.pinnedFingerprint = it },
                label = { Text("Pinned SHA-256 Fingerprint (optional MITM guard)") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )
            }

            Button(
              onClick = { workspace.connectOrDisconnectRemote(activeSession.id) },
              enabled = !activeSession.isConnecting && activeSession.host.isNotBlank() && (!activeSession.useSshKey || activeSession.privateKeyPem.isNotBlank()),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (activeSession.isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connecting...")
              } else {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  when {
                    activeSession.protocol == RemoteProtocol.SSH && activeSession.useSshKey -> "Connect SSH (Key Auth)"
                    activeSession.protocol == RemoteProtocol.TELNET && activeSession.useTelnetTls -> "Connect Telnet over TLS"
                    else -> "Connect ${activeSession.protocol.label}"
                  },
                )
              }
            }
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "LIVE BACKGROUND SESSION • ${activeSession.host}:${activeSession.portText}",
            style = MaterialTheme.typography.labelSmall,
            color = GoogleGreen,
          )
          Button(
            onClick = { workspace.connectOrDisconnectRemote(activeSession.id) },
            colors = ButtonDefaults.buttonColors(containerColor = GoogleRed),
          ) {
            Text("Disconnect")
          }
        }
      }

      // Terminal Viewport
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A0D18))
            .border(1.dp, holo.borderGradient, RoundedCornerShape(12.dp))
            .padding(12.dp),
      ) {
        Text(
          text = activeSession.terminalBuffer,
          color = Color(0xFFE8EAED),
          fontFamily = FontFamily.Monospace,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          modifier = Modifier.fillMaxSize().verticalScroll(outputScroll),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AssistChip(onClick = { workspace.sendControlToRemote(activeSession.id, 3, "Ctrl+C") }, enabled = activeSession.isConnected, label = { Text("Ctrl+C") })
        AssistChip(onClick = { workspace.sendControlToRemote(activeSession.id, 9, "Tab") }, enabled = activeSession.isConnected, label = { Text("Tab") })
        AssistChip(onClick = { workspace.sendControlToRemote(activeSession.id, 27, "Esc") }, enabled = activeSession.isConnected, label = { Text("Esc") })
        AssistChip(onClick = { workspace.sendLineToRemote(activeSession.id, "uname -a") }, enabled = activeSession.isConnected, label = { Text("uname -a") })
        AssistChip(onClick = { workspace.sendLineToRemote(activeSession.id, "ip a") }, enabled = activeSession.isConnected, label = { Text("ip a") })
        AssistChip(onClick = { workspace.sendLineToRemote(activeSession.id, "ls -la") }, enabled = activeSession.isConnected, label = { Text("ls -la") })
        AssistChip(onClick = { workspace.sendLineToRemote(activeSession.id, "show ip int brief") }, enabled = activeSession.isConnected, label = { Text("show ip int br") })
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = activeSession.commandInput,
          onValueChange = { activeSession.commandInput = it },
          placeholder = { Text(if (activeSession.isConnected) "Type command..." else "Connect to send commands") },
          enabled = activeSession.isConnected,
          singleLine = true,
          textStyle = MonoCodeStyle,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions =
            KeyboardActions(
              onSend = {
                workspace.sendLineToRemote(activeSession.id, activeSession.commandInput)
                activeSession.commandInput = ""
              },
            ),
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = {
            workspace.sendLineToRemote(activeSession.id, activeSession.commandInput)
            activeSession.commandInput = ""
          },
          enabled = activeSession.isConnected,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send command",
            tint = if (activeSession.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
