package com.sysknife.app.ui.remote

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.HostJsonCodec
import com.sysknife.app.domain.RemoteProbeEngine
import com.sysknife.app.domain.RemoteProbeResult
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.domain.RemoteSecurityMode
import com.sysknife.app.domain.SavedHost
import com.sysknife.app.domain.ThemeMode
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Close
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.theme.HoloEmerald
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.components.shareTextAsFile
import com.sysknife.app.ui.theme.GoogleGreen
import com.sysknife.app.ui.theme.GoogleRed
import com.sysknife.app.ui.theme.GoogleYellow
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteScreen(
  workspace: WorkspaceViewModel,
  hosts: List<SavedHost>,
  prefillAddress: String,
  prefillProtocol: RemoteProtocol?,
  showBackButton: Boolean = true,
  onSaveHost: (SavedHost) -> Unit,
  onDeleteHost: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onOpenConsole: (SavedHost, forceNew: Boolean) -> Unit,
  onResumeSession: (String) -> Unit,
  onNewBlankSession: (RemoteProtocol) -> Unit,
  onPingHost: (String) -> Unit,
  onScanHost: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var searchQuery by remember { mutableStateOf("") }
  var selectedProtocolFilter by remember { mutableStateOf<RemoteProtocol?>(null) }

  var quickProtocol by remember(prefillProtocol) { mutableStateOf(prefillProtocol ?: RemoteProtocol.SSH) }
  var quickSecurity by remember(prefillProtocol) { mutableStateOf(RemoteSecurityMode.defaultFor(prefillProtocol ?: RemoteProtocol.SSH)) }
  var quickAddress by remember(prefillAddress) { mutableStateOf(prefillAddress) }
  var quickPort by remember(prefillProtocol) {
    mutableStateOf(
      (prefillProtocol ?: RemoteProtocol.SSH)
        .recommendedPort(RemoteSecurityMode.defaultFor(prefillProtocol ?: RemoteProtocol.SSH))
        .toString(),
    )
  }
  var quickUser by remember { mutableStateOf("") }

  var editingHost by remember { mutableStateOf<SavedHost?>(null) }
  var showAddDialog by remember { mutableStateOf(false) }

  val probeResults = remember { mutableStateMapOf<String, RemoteProbeResult>() }
  val probingIds = remember { mutableStateMapOf<String, Boolean>() }

  fun launchExternalProtocol(host: SavedHost) {
    val uriStr = host.toLaunchUri()
    try {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)))
    } catch (_: Exception) {
      if (host.protocol == RemoteProtocol.RDP) {
        shareTextAsFile(
          context = context,
          fileName = "${host.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.rdp",
          mimeType = "application/x-rdp",
          content = host.toRdpFileContent(),
          chooserTitle = "Open .rdp with Remote Desktop client",
        )
      } else {
        copyToClipboard(context, "${host.protocol.label} command", host.toCliCommand())
        Toast.makeText(
          context,
          "No ${host.protocol.label} client installed — copied command to clipboard",
          Toast.LENGTH_LONG,
        ).show()
      }
    }
  }

  fun connectHost(host: SavedHost, forceNew: Boolean = false) {
    if (host.protocol.supportsBuiltInConsole) {
      onOpenConsole(host, forceNew)
    } else {
      launchExternalProtocol(host)
    }
  }

  fun probeHost(host: SavedHost) {
    if (probingIds[host.id] == true) return
    probingIds[host.id] = true
    scope.launch {
      probeResults[host.id] = RemoteProbeEngine.probe(host.address, host.port)
      probingIds[host.id] = false
    }
  }

  val filteredHosts =
    remember(hosts, searchQuery, selectedProtocolFilter) {
      val q = searchQuery.trim()
      hosts.filter { h ->
        val protoMatch = selectedProtocolFilter == null || h.protocol == selectedProtocolFilter
        val textMatch =
          q.isEmpty() ||
            h.name.contains(q, ignoreCase = true) ||
            h.address.contains(q, ignoreCase = true) ||
            h.group.contains(q, ignoreCase = true) ||
            h.username.contains(q, ignoreCase = true) ||
            h.notes.contains(q, ignoreCase = true)
        protoMatch && textMatch
      }
    }

  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Remote & Host Manager",
        subtitle = "SSH Keys • Telnet TLS • RDP NLA • VNC • SMB • WinRM",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(
            label = "New",
            onClick = { onNewBlankSession(quickProtocol.takeIf { it.supportsBuiltInConsole } ?: RemoteProtocol.SSH) },
          )
          if (hosts.isNotEmpty()) {
            IconButton(
              onClick = {
                shareTextAsFile(
                  context = context,
                  fileName = "itmegatool-hosts.json",
                  mimeType = "application/json",
                  content = HostJsonCodec.encode(hosts, includePrivateKeys = false),
                  chooserTitle = "Export Host Inventory (Keys Redacted)",
                )
              },
            ) {
              Icon(Icons.Default.Share, contentDescription = "Export Hosts")
            }
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingHost = null
          showAddDialog = true
        },
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Host")
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Active / Running Multi-Session Return Panel
      if (workspace.remoteSessions.isNotEmpty()) {
        item {
          val holo = LocalHoloTokens.current
          SysCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Active Console Sessions (${workspace.remoteSessions.size})",
                  style = MaterialTheme.typography.titleMedium,
                )
                AssistChip(
                  onClick = { onNewBlankSession(RemoteProtocol.SSH) },
                  leadingIcon = { Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("New Tab") },
                )
              }
              workspace.remoteSessions.forEach { sess ->
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable { onResumeSession(sess.id) }
                      .padding(vertical = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                      modifier =
                        Modifier
                          .size(9.dp)
                          .background(
                            color = if (sess.isConnected) HoloEmerald else holo.accentCyan,
                            shape = CircleShape,
                          ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                      Text(
                        text = sess.tabTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                      )
                      Text(
                        text =
                          if (sess.isConnected) "LIVE • Tap to return"
                          else if (sess.isConnecting) "Connecting..."
                          else "Idle • Tap to open",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sess.isConnected) HoloEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onResumeSession(sess.id) }) { Text("Resume") }
                    IconButton(
                      onClick = { workspace.closeRemoteSession(sess.id) },
                      modifier = Modifier.size(28.dp),
                    ) {
                      Icon(Icons.Default.Close, contentDescription = "Close session", modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }

      item {
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = "Quick Connect", style = MaterialTheme.typography.titleMedium)

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              RemoteProtocol.entries.forEach { proto ->
                FilterChip(
                  selected = quickProtocol == proto,
                  onClick = {
                    quickProtocol = proto
                    val defSec = RemoteSecurityMode.defaultFor(proto)
                    quickSecurity = defSec
                    quickPort = proto.recommendedPort(defSec).toString()
                  },
                  label = { Text(proto.label) },
                )
              }
            }

            // Protocol-specific security selector
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              RemoteSecurityMode.availableFor(quickProtocol).forEach { sec ->
                FilterChip(
                  selected = quickSecurity == sec,
                  onClick = {
                    quickSecurity = sec
                    quickPort = quickProtocol.recommendedPort(sec).toString()
                  },
                  leadingIcon = {
                    if (sec != RemoteSecurityMode.STANDARD) {
                      Icon(
                        imageVector = if (sec == RemoteSecurityMode.SSH_KEY) Icons.Default.Key else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  },
                  label = { Text(sec.label) },
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = quickAddress,
                onValueChange = { quickAddress = it },
                label = { Text("Host / IP") },
                placeholder = { Text("192.168.1.10") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.weight(2f),
              )
              OutlinedTextField(
                value = quickPort,
                onValueChange = { quickPort = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.9f),
              )
            }

            if (quickProtocol in setOf(RemoteProtocol.SSH, RemoteProtocol.RDP, RemoteProtocol.SFTP, RemoteProtocol.WINRM)) {
              OutlinedTextField(
                value = quickUser,
                onValueChange = { quickUser = it },
                label = { Text("Username (optional)") },
                placeholder = { Text("admin / root / Administrator") },
                singleLine = true,
                textStyle = MonoCodeStyle,
                modifier = Modifier.fillMaxWidth(),
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val portNum = quickPort.toIntOrNull()?.coerceIn(1, 65535) ?: quickProtocol.recommendedPort(quickSecurity)
                  connectHost(
                    SavedHost(
                      name = quickAddress.trim().ifBlank { "Quick Host" },
                      address = quickAddress.trim(),
                      protocol = quickProtocol,
                      port = portNum,
                      username = quickUser.trim(),
                      securityMode = quickSecurity,
                    ),
                  )
                },
                enabled = quickAddress.isNotBlank(),
                modifier = Modifier.weight(1.3f),
              ) {
                Icon(
                  imageVector =
                    if (quickProtocol.supportsBuiltInConsole) Icons.Default.Terminal else Icons.AutoMirrored.Filled.OpenInNew,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (quickProtocol.supportsBuiltInConsole) "Open ${quickProtocol.label}" else "Launch ${quickProtocol.label}")
              }

              FilledTonalButton(
                onClick = {
                  val portNum = quickPort.toIntOrNull()?.coerceIn(1, 65535) ?: quickProtocol.recommendedPort(quickSecurity)
                  onSaveHost(
                    SavedHost(
                      name = "${quickProtocol.label} ${quickAddress.trim()}",
                      address = quickAddress.trim(),
                      protocol = quickProtocol,
                      port = portNum,
                      username = quickUser.trim(),
                      securityMode = quickSecurity,
                    ),
                  )
                  Toast.makeText(context, "Saved host to inventory", Toast.LENGTH_SHORT).show()
                },
                enabled = quickAddress.isNotBlank(),
                modifier = Modifier.weight(0.9f),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save")
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          SectionHeader("Saved Hosts (${filteredHosts.size})")
          if (hosts.isNotEmpty()) {
            TextButton(onClick = { hosts.forEach { probeHost(it) } }) {
              Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Check All")
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search hosts by name, IP, group, or notes...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(28.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = selectedProtocolFilter == null,
            onClick = { selectedProtocolFilter = null },
            label = { Text("All") },
          )
          RemoteProtocol.entries.forEach { proto ->
            FilterChip(
              selected = selectedProtocolFilter == proto,
              onClick = { selectedProtocolFilter = if (selectedProtocolFilter == proto) null else proto },
              label = { Text(proto.label) },
            )
          }
        }
      }

      if (filteredHosts.isEmpty()) {
        item {
          SysCard {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = if (hosts.isEmpty()) "No saved hosts yet" else "No hosts match your filter",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Tap + to configure SSH keys, TLS certificates, RDP NLA, or save devices from the Network Scanner.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      items(filteredHosts, key = { it.id }) { host ->
        HostInventoryCard(
          host = host,
          probeResult = probeResults[host.id],
          isProbing = probingIds[host.id] == true,
          onConnect = { connectHost(host, forceNew = false) },
          onNewSession = { connectHost(host, forceNew = true) },
          onProbe = { probeHost(host) },
          onToggleFavorite = { onToggleFavorite(host.id) },
          onEdit = {
            editingHost = host
            showAddDialog = true
          },
          onDelete = { onDeleteHost(host.id) },
          onCopyCli = { copyToClipboard(context, "${host.protocol.label} CLI", host.toCliCommand()) },
          onExportRdp = {
            shareTextAsFile(
              context = context,
              fileName = "${host.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.rdp",
              mimeType = "application/x-rdp",
              content = host.toRdpFileContent(),
              chooserTitle = "Share .rdp profile",
            )
          },
          onPing = { onPingHost(host.address) },
          onScan = { onScanHost(host.address) },
        )
      }

      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  if (showAddDialog) {
    AddEditHostDialog(
      initial = editingHost,
      onDismiss = { showAddDialog = false },
      onConfirm = { saved ->
        onSaveHost(saved)
        showAddDialog = false
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HostInventoryCard(
  host: SavedHost,
  probeResult: RemoteProbeResult?,
  isProbing: Boolean,
  onConnect: () -> Unit,
  onNewSession: () -> Unit,
  onProbe: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onCopyCli: () -> Unit,
  onExportRdp: () -> Unit,
  onPing: () -> Unit,
  onScan: () -> Unit,
) {
  SysCard {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = host.protocol.label,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(text = host.name, style = MaterialTheme.typography.titleMedium)
            Text(
              text = "${host.address}:${host.port}" + if (host.username.isNotBlank()) " • ${host.username}" else "",
              style = MonoCodeStyle,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row {
          IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = if (host.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
              contentDescription = "Favorite",
              tint = if (host.isFavorite) GoogleYellow else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = GoogleRed, modifier = Modifier.size(18.dp))
          }
        }
      }

      // Security Mode Badge Row
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
          color =
            if (host.isSecureConfigured) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(8.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (host.securityMode == RemoteSecurityMode.SSH_KEY) Icons.Default.Key else Icons.Default.Lock,
              contentDescription = null,
              tint =
                if (host.isSecureConfigured) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = host.securityBadgeLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color =
                if (host.isSecureConfigured) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (host.group.isNotBlank()) {
          Text(
            text = host.group,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (host.notes.isNotBlank()) {
        Text(
          text = host.notes,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (isProbing) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
          Text("Probing ${host.address}:${host.port}...", style = MaterialTheme.typography.labelSmall)
        }
      } else if (probeResult != null) {
        val statusColor = if (probeResult.reachable) GoogleGreen else GoogleRed
        val label =
          if (probeResult.reachable) {
            "ONLINE (${probeResult.latencyMs} ms)" + (probeResult.banner?.let { " • $it" } ?: "")
          } else {
            "OFFLINE (${probeResult.error ?: "Unreachable"})"
          }
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = statusColor,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Button(onClick = onConnect) {
          Icon(
            imageVector =
              if (host.protocol.supportsBuiltInConsole) Icons.Default.Terminal else Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (host.protocol.supportsBuiltInConsole) "Connect" else "Launch")
        }
        if (host.protocol.supportsBuiltInConsole) {
          AssistChip(
            onClick = onNewSession,
            leadingIcon = { Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp)) },
            label = { Text("New Tab") },
          )
        }
        AssistChip(
          onClick = onProbe,
          leadingIcon = { Icon(Icons.Default.NetworkCheck, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Probe") },
        )
        AssistChip(
          onClick = onCopyCli,
          leadingIcon = { Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp)) },
          label = { Text("CLI") },
        )
        if (host.protocol == RemoteProtocol.RDP) {
          AssistChip(
            onClick = onExportRdp,
            leadingIcon = { Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp)) },
            label = { Text(".rdp") },
          )
        }
        AssistChip(
          onClick = onPing,
          leadingIcon = { Icon(Icons.Default.NetworkPing, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Ping") },
        )
        AssistChip(
          onClick = onScan,
          leadingIcon = { Icon(Icons.Default.Radar, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Ports") },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditHostDialog(
  initial: SavedHost?,
  onDismiss: () -> Unit,
  onConfirm: (SavedHost) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var address by remember { mutableStateOf(initial?.address ?: "") }
  var protocol by remember { mutableStateOf(initial?.protocol ?: RemoteProtocol.SSH) }
  var securityMode by remember { mutableStateOf(initial?.securityMode ?: RemoteSecurityMode.defaultFor(RemoteProtocol.SSH)) }
  var portText by remember { mutableStateOf((initial?.port ?: protocol.recommendedPort(securityMode)).toString()) }
  var username by remember { mutableStateOf(initial?.username ?: "") }
  var group by remember { mutableStateOf(initial?.group ?: "Production") }
  var notes by remember { mutableStateOf(initial?.notes ?: "") }
  var privateKeyPem by remember { mutableStateOf(initial?.privateKeyPem ?: "") }
  var pinnedFingerprint by remember { mutableStateOf(initial?.pinnedFingerprint ?: "") }
  var strictCertVerify by remember { mutableStateOf(initial?.strictCertVerify ?: true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Add Remote Host" else "Edit Remote Host") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Display Name") },
          placeholder = { Text("Prod Web 01 / Core Switch") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          RemoteProtocol.entries.forEach { proto ->
            FilterChip(
              selected = protocol == proto,
              onClick = {
                protocol = proto
                securityMode = RemoteSecurityMode.defaultFor(proto)
                portText = proto.recommendedPort(securityMode).toString()
              },
              label = { Text(proto.label) },
            )
          }
        }

        // Security Mode selector for this protocol
        Text("Security / Authentication", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          RemoteSecurityMode.availableFor(protocol).forEach { sec ->
            FilterChip(
              selected = securityMode == sec,
              onClick = {
                securityMode = sec
                portText = protocol.recommendedPort(sec).toString()
              },
              label = { Text(sec.label) },
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = address,
            onValueChange = { address = it },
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
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text("Username") },
          singleLine = true,
          textStyle = MonoCodeStyle,
          modifier = Modifier.fillMaxWidth(),
        )

        // SSH Private Key PEM input
        if (securityMode == RemoteSecurityMode.SSH_KEY) {
          OutlinedTextField(
            value = privateKeyPem,
            onValueChange = { privateKeyPem = it },
            label = { Text("SSH Private Key (PEM / OpenSSH)") },
            placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----") },
            minLines = 3,
            maxLines = 5,
            textStyle = MonoCodeStyle,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        // TLS strict CA verification toggle
        if (securityMode == RemoteSecurityMode.TLS) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = strictCertVerify, onCheckedChange = { strictCertVerify = it })
            Text(
              text = "Strict CA Certificate Verification (uncheck for self-signed certs)",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        // SHA-256 Fingerprint pinning (SSH Host Key or TLS Certificate)
        if (protocol == RemoteProtocol.SSH || securityMode == RemoteSecurityMode.TLS) {
          OutlinedTextField(
            value = pinnedFingerprint,
            onValueChange = { pinnedFingerprint = it },
            label = { Text("Pinned SHA-256 Fingerprint (optional)") },
            placeholder = { Text("AA:BB:CC:... (blocks MITM mismatch)") },
            singleLine = true,
            textStyle = MonoCodeStyle,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        OutlinedTextField(
          value = group,
          onValueChange = { group = it },
          label = { Text("Group / Environment") },
          placeholder = { Text("Production, Lab, Network, Windows") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes (rack, VLAN, purpose)") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanAddr = address.trim()
          if (cleanAddr.isNotEmpty()) {
            onConfirm(
              SavedHost(
                id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                name = name.trim().ifBlank { "${protocol.label} $cleanAddr" },
                address = cleanAddr,
                protocol = protocol,
                port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: protocol.recommendedPort(securityMode),
                username = username.trim(),
                group = group.trim().ifBlank { "General" },
                notes = notes.trim(),
                isFavorite = initial?.isFavorite ?: false,
                securityMode = securityMode,
                privateKeyPem = privateKeyPem.trim(),
                pinnedFingerprint = pinnedFingerprint.trim(),
                strictCertVerify = strictCertVerify,
              ),
            )
          }
        },
        enabled = address.isNotBlank(),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Preview(showBackground = true)
@Composable
private fun RemoteScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    RemoteScreen(
      workspace = WorkspaceViewModel(),
      hosts =
        listOf(
          SavedHost(name = "Prod Linux Bastion", address = "10.0.1.10", protocol = RemoteProtocol.SSH, username = "admin", group = "Production", isFavorite = true, securityMode = RemoteSecurityMode.SSH_KEY),
          SavedHost(name = "DC-01 Windows Server", address = "10.0.1.20", protocol = RemoteProtocol.RDP, username = "Administrator", group = "Windows", securityMode = RemoteSecurityMode.RDP_NLA_TLS),
        ),
      prefillAddress = "",
      prefillProtocol = null,
      onSaveHost = {},
      onDeleteHost = {},
      onToggleFavorite = {},
      onOpenConsole = { _, _ -> },
      onResumeSession = {},
      onNewBlankSession = {},
      onPingHost = {},
      onScanHost = {},
      onBack = {},
    )
  }
}
