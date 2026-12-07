package com.sysknife.app.ui.remote

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.domain.RemoteSecurityMode
import com.sysknife.app.domain.RemoteTerminalSession
import com.sysknife.app.domain.SshTerminalSession
import com.sysknife.app.domain.TelnetTerminalSession
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.components.shareTextAsFile
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RemoteConsoleScreen(
  protocol: RemoteProtocol,
  initialHost: String,
  initialPort: Int,
  initialUsername: String,
  initialSecurityMode: RemoteSecurityMode = RemoteSecurityMode.STANDARD,
  initialPrivateKeyPem: String = "",
  initialPinnedFingerprint: String = "",
  initialStrictCertVerify: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var host by remember(initialHost) { mutableStateOf(initialHost) }
  var portText by remember(initialPort) { mutableStateOf(initialPort.toString()) }
  var username by remember(initialUsername) { mutableStateOf(initialUsername) }
  var password by remember { mutableStateOf("") }
  var useSshKey by remember(initialSecurityMode, initialPrivateKeyPem) {
    mutableStateOf(initialSecurityMode == RemoteSecurityMode.SSH_KEY || initialPrivateKeyPem.isNotBlank())
  }
  var privateKeyPem by remember(initialPrivateKeyPem) { mutableStateOf(initialPrivateKeyPem) }
  var keyPassphrase by remember { mutableStateOf("") }
  var useTelnetTls by remember(initialSecurityMode) { mutableStateOf(initialSecurityMode == RemoteSecurityMode.TLS) }
  var strictCertVerify by remember(initialStrictCertVerify) { mutableStateOf(initialStrictCertVerify) }
  var pinnedFingerprint by remember(initialPinnedFingerprint) { mutableStateOf(initialPinnedFingerprint) }
  var discoveredFingerprint by remember { mutableStateOf<String?>(null) }

  var session by remember { mutableStateOf<RemoteTerminalSession?>(null) }
  var isConnecting by remember { mutableStateOf(false) }
  var isConnected by remember { mutableStateOf(false) }
  var terminalBuffer by remember { mutableStateOf("ITMegaTool ${protocol.label} Secure Console ready.\n") }
  var commandInput by remember { mutableStateOf("") }

  val outputScroll = rememberScrollState()

  LaunchedEffect(terminalBuffer.length) {
    outputScroll.scrollTo(outputScroll.maxValue)
  }

  DisposableEffect(Unit) {
    onDispose { session?.disconnect() }
  }

  fun appendOutput(chunk: String) {
    scope.launch(Dispatchers.Main) {
      val updated = terminalBuffer + chunk
      terminalBuffer = if (updated.length > 32_000) updated.takeLast(32_000) else updated
    }
  }

  fun connectOrDisconnect() {
    if (isConnected || session != null) {
      session?.disconnect()
      session = null
      isConnected = false
      appendOutput("\n[LOCAL] Disconnected.\n")
      return
    }

    val port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: protocol.defaultPort
    isConnecting = true
    discoveredFingerprint = null
    appendOutput("\n[LOCAL] Connecting to $host:$port via ${protocol.label}...\n")

    scope.launch {
      try {
        val newSession: RemoteTerminalSession =
          if (protocol == RemoteProtocol.SSH) {
            SshTerminalSession.connect(
              host = host,
              port = port,
              username = username.ifBlank { "root" },
              password = password,
              privateKeyPem = if (useSshKey) privateKeyPem else "",
              keyPassphrase = keyPassphrase,
              pinnedFingerprint = pinnedFingerprint,
              onFingerprint = { fp -> scope.launch(Dispatchers.Main) { discoveredFingerprint = fp } },
              onOutput = ::appendOutput,
              onClosed = { msg ->
                appendOutput("\n$msg\n")
                scope.launch(Dispatchers.Main) {
                  isConnected = false
                  session = null
                }
              },
            )
          } else {
            TelnetTerminalSession.connect(
              host = host,
              port = port,
              useTls = useTelnetTls,
              strictCertVerify = strictCertVerify,
              pinnedFingerprint = pinnedFingerprint,
              onFingerprint = { fp -> scope.launch(Dispatchers.Main) { discoveredFingerprint = fp } },
              onOutput = ::appendOutput,
              onClosed = { msg ->
                appendOutput("\n$msg\n")
                scope.launch(Dispatchers.Main) {
                  isConnected = false
                  session = null
                }
              },
            )
          }
        withContext(Dispatchers.Main) {
          session = newSession
          isConnected = true
          isConnecting = false
        }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          isConnecting = false
          isConnected = false
          appendOutput("[ERROR] ${e.message ?: "Connection failed"}\n")
        }
      }
    }
  }

  fun sendLine(line: String) {
    val active = session ?: return
    scope.launch {
      try {
        val eol = if (protocol == RemoteProtocol.TELNET) "\r\n" else "\n"
        active.send(line + eol)
      } catch (e: Exception) {
        appendOutput("\n[SEND ERROR] ${e.message}\n")
      }
    }
  }

  fun sendControlByte(byteValue: Int, label: String) {
    val active = session ?: return
    scope.launch {
      try {
        active.sendRaw(byteArrayOf(byteValue.toByte()))
      } catch (e: Exception) {
        appendOutput("\n[$label ERROR] ${e.message}\n")
      }
    }
  }

  Scaffold(
    topBar = {
      ToolTopBar(
        title = "${protocol.label} Console",
        subtitle =
          when {
            isConnected && protocol == RemoteProtocol.SSH -> "Connected (SSH${if (useSshKey) " Key" else ""}) • $host:$portText"
            isConnected && useTelnetTls -> "Connected (Telnet TLS) • $host:$portText"
            isConnected -> "Connected • $host:$portText"
            else -> "Disconnected • $host:$portText"
          },
        onBack = onBack,
        actions = {
          discoveredFingerprint?.let { fp ->
            IconButton(onClick = { copyToClipboard(context, "SHA-256 Fingerprint", fp) }) {
              Icon(Icons.Default.Lock, contentDescription = "Copy Host/Cert SHA-256")
            }
          }
          IconButton(onClick = { copyToClipboard(context, "Terminal Log", terminalBuffer) }) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy transcript")
          }
          IconButton(
            onClick = {
              shareTextAsFile(
                context = context,
                fileName = "${protocol.label.lowercase()}-${host.replace(Regex("[^A-Za-z0-9.-]"), "_")}.log",
                mimeType = "text/plain",
                content = terminalBuffer,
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
          .padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!isConnected) {
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                label = { Text("Host / IP") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(2f),
              )
              OutlinedTextField(
                value = portText,
                onValueChange = { portText = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.9f),
              )
            }

            if (protocol == RemoteProtocol.SSH) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = !useSshKey,
                  onClick = { useSshKey = false },
                  label = { Text("Password") },
                )
                FilterChip(
                  selected = useSshKey,
                  onClick = { useSshKey = true },
                  leadingIcon = { Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("Private Key (PEM)") },
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = username,
                  onValueChange = { username = it },
                  label = { Text("Username") },
                  placeholder = { Text("root") },
                  singleLine = true,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = if (useSshKey) keyPassphrase else password,
                  onValueChange = { if (useSshKey) keyPassphrase = it else password = it },
                  label = { Text(if (useSshKey) "Key Passphrase (opt)" else "Password") },
                  singleLine = true,
                  visualTransformation = PasswordVisualTransformation(),
                  modifier = Modifier.weight(1f),
                )
              }

              if (useSshKey) {
                OutlinedTextField(
                  value = privateKeyPem,
                  onValueChange = { privateKeyPem = it },
                  label = { Text("Private Key PEM (Ed25519 / RSA / ECDSA)") },
                  placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----") },
                  minLines = 2,
                  maxLines = 4,
                  textStyle = MonoCodeStyle,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            } else {
              // Telnet TLS toggle
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = useTelnetTls,
                  onClick = {
                    useTelnetTls = !useTelnetTls
                    portText = if (useTelnetTls) "992" else "23"
                  },
                  leadingIcon = { Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("Telnet over TLS (992)") },
                )
                if (useTelnetTls) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = strictCertVerify, onCheckedChange = { strictCertVerify = it })
                    Text("Strict CA", style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }

            if (protocol == RemoteProtocol.SSH || useTelnetTls) {
              OutlinedTextField(
                value = pinnedFingerprint,
                onValueChange = { pinnedFingerprint = it },
                label = { Text("Pinned SHA-256 Fingerprint (optional MITM guard)") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )
            }

            Button(
              onClick = ::connectOrDisconnect,
              enabled = !isConnecting && host.isNotBlank() && (!useSshKey || privateKeyPem.isNotBlank()),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connecting...")
              } else {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  when {
                    protocol == RemoteProtocol.SSH && useSshKey -> "Connect SSH (Key Auth)"
                    protocol == RemoteProtocol.TELNET && useTelnetTls -> "Connect Telnet over TLS"
                    else -> "Connect ${protocol.label}"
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
            text = "LIVE SESSION • $host:$portText",
            style = MaterialTheme.typography.labelSmall,
            color = GoogleGreen,
          )
          Button(
            onClick = ::connectOrDisconnect,
            colors = ButtonDefaults.buttonColors(containerColor = GoogleRed),
          ) {
            Text("Disconnect")
          }
        }
      }

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF131314))
            .padding(12.dp),
      ) {
        Text(
          text = terminalBuffer,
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
        AssistChip(onClick = { sendControlByte(3, "Ctrl+C") }, enabled = isConnected, label = { Text("Ctrl+C") })
        AssistChip(onClick = { sendControlByte(9, "Tab") }, enabled = isConnected, label = { Text("Tab") })
        AssistChip(onClick = { sendControlByte(27, "Esc") }, enabled = isConnected, label = { Text("Esc") })
        AssistChip(onClick = { sendLine("uname -a") }, enabled = isConnected, label = { Text("uname -a") })
        AssistChip(onClick = { sendLine("ip a") }, enabled = isConnected, label = { Text("ip a") })
        AssistChip(onClick = { sendLine("ls -la") }, enabled = isConnected, label = { Text("ls -la") })
        AssistChip(onClick = { sendLine("show ip int brief") }, enabled = isConnected, label = { Text("show ip int br") })
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = commandInput,
          onValueChange = { commandInput = it },
          placeholder = { Text(if (isConnected) "Type command..." else "Connect to send commands") },
          enabled = isConnected,
          singleLine = true,
          textStyle = MonoCodeStyle,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions =
            KeyboardActions(
              onSend = {
                sendLine(commandInput)
                commandInput = ""
              },
            ),
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = {
            sendLine(commandInput)
            commandInput = ""
          },
          enabled = isConnected,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send command",
            tint = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun RemoteConsolePreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    RemoteConsoleScreen(
      protocol = RemoteProtocol.SSH,
      initialHost = "10.0.1.10",
      initialPort = 22,
      initialUsername = "admin",
      initialSecurityMode = RemoteSecurityMode.SSH_KEY,
      onBack = {},
    )
  }
}
