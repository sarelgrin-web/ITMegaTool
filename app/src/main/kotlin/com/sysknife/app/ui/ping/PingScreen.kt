package com.sysknife.app.ui.ping

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.PingEngine
import com.sysknife.app.domain.PingSample
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.TerminalAmber
import com.sysknife.app.ui.theme.TerminalCoral
import com.sysknife.app.ui.theme.TerminalCyan
import com.sysknife.app.ui.theme.TerminalEmerald
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PingScreen(
  workspace: WorkspaceViewModel,
  initialHost: String,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
  onScanHost: (String) -> Unit,
  onDnsLookup: (String) -> Unit,
) {
  val context = LocalContext.current

  LaunchedEffect(initialHost) {
    if (initialHost.isNotBlank()) {
      workspace.prefillPingHostIfRequested(initialHost)
    }
  }

  var customSizeText by remember(workspace.pingPacketSizeBytes) {
    mutableStateOf(workspace.pingPacketSizeBytes.toString())
  }

  val isRunning = workspace.isPinging
  val samples = workspace.pingSamples
  val stats = PingEngine.computeStats(samples)
  val commandPreview =
    PingEngine.buildCommandPreview(
      host = workspace.pingHostInput,
      packetSizeBytes = workspace.pingPacketSizeBytes,
      infinite = workspace.pingInfinite,
      count = workspace.pingCount,
    )

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Ping & Latency Monitor",
        subtitle = commandPreview,
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newPingTask() })
          if (samples.isNotEmpty()) {
            IconButton(
              onClick = {
                copyToClipboard(
                  context,
                  "Ping Report",
                  PingEngine.toMarkdownReport(
                    host = workspace.pingHostInput.trim(),
                    samples = samples.toList(),
                    packetSizeBytes = workspace.pingPacketSizeBytes,
                    infinite = workspace.pingInfinite,
                  ),
                )
              },
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Markdown Report")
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
      // Target input + Start/Stop
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = workspace.pingHostInput,
          onValueChange = { workspace.pingHostInput = it },
          label = { Text("Host or IP") },
          placeholder = { Text("1.1.1.1 or google.com") },
          singleLine = true,
          enabled = !isRunning,
          textStyle = MonoCodeStyle,
          modifier = Modifier.weight(1f),
        )

        Button(
          onClick = { if (isRunning) workspace.stopPing() else workspace.startPing() },
          colors =
            if (isRunning) ButtonDefaults.buttonColors(containerColor = TerminalCoral)
            else ButtonDefaults.buttonColors(),
          modifier = Modifier.height(54.dp),
        ) {
          Icon(
            imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (isRunning) "Stop" else "Start",
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (isRunning) "Stop" else "Ping")
        }
      }

      // Ping Options Card: -l packet size & -t infinite mode
      SysCard {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Packet Size (-l bytes)", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
              value = customSizeText,
              onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(5)
                customSizeText = digits
                digits.toIntOrNull()?.coerceIn(8, 65500)?.let { workspace.pingPacketSizeBytes = it }
              },
              singleLine = true,
              enabled = !isRunning,
              textStyle = MonoCodeStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.width(104.dp),
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            PingEngine.presetPacketSizes.forEach { size ->
              FilterChip(
                selected = workspace.pingPacketSizeBytes == size,
                enabled = !isRunning,
                onClick = {
                  workspace.pingPacketSizeBytes = size
                  customSizeText = size.toString()
                },
                label = {
                  Text(if (size == 1472) "1472 (MTU)" else "${size}B", style = MonoCodeStyle)
                },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = workspace.pingInfinite,
                enabled = !isRunning,
                onCheckedChange = { workspace.pingInfinite = it },
              )
              Text(
                text = "Infinite Ping (-t)",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }

            if (workspace.pingInfinite && isRunning) {
              Button(
                onClick = { workspace.stopPing() },
                colors = ButtonDefaults.buttonColors(containerColor = TerminalCoral),
              ) {
                Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("End Ping Loop")
              }
            }
          }

          if (!workspace.pingInfinite) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("Count:", style = MaterialTheme.typography.labelLarge)
              PingEngine.presetCounts.forEach { cnt ->
                FilterChip(
                  selected = workspace.pingCount == cnt,
                  enabled = !isRunning,
                  onClick = { workspace.pingCount = cnt },
                  label = { Text("$cnt") },
                )
              }
            }
          }
        }
      }

      // Quick targets + Tool chaining
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
          onClick = { if (!isRunning) workspace.pingHostInput = "1.1.1.1" },
          label = { Text("1.1.1.1", style = MonoCodeStyle) },
        )
        AssistChip(
          onClick = { if (!isRunning) workspace.pingHostInput = "8.8.8.8" },
          label = { Text("8.8.8.8", style = MonoCodeStyle) },
        )
        AssistChip(
          onClick = { onScanHost(workspace.pingHostInput.trim()) },
          leadingIcon = { Icon(Icons.Default.Radar, null, modifier = Modifier.size(16.dp)) },
          label = { Text("Scan") },
        )
        AssistChip(
          onClick = { onDnsLookup(workspace.pingHostInput.trim()) },
          leadingIcon = { Icon(Icons.Default.Dns, null, modifier = Modifier.size(16.dp)) },
          label = { Text("DNS") },
        )
      }

      // Live Stats + Sparkline
      SysCard {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            MetricTile("AVG", stats.avgMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—", TerminalCyan)
            MetricTile("MIN", stats.minMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—", TerminalEmerald)
            MetricTile("MAX", stats.maxMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—", TerminalAmber)
            MetricTile(
              "LOSS",
              String.format(Locale.US, "%.0f%%", stats.lossPercent),
              if (stats.lossPercent > 0.0) TerminalCoral else TerminalEmerald,
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          LatencySparkline(
            samples = samples.take(30).reversed(),
            modifier = Modifier.fillMaxWidth().height(64.dp),
          )
        }
      }

      SectionHeader("ICMP / Probe Feed (${stats.received}/${stats.transmitted})")

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(samples, key = { it.sequence }) { sample ->
          SysCard {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "#${sample.sequence}  ${sample.resolvedIp}  (${sample.packetSizeBytes}B)",
                  style = MonoCodeStyle,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (sample.ttl != null) {
                  Text(
                    text = "TTL=${sample.ttl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Text(
                text =
                  sample.rttMs?.let { String.format(Locale.US, "%.1f ms", it) }
                    ?: (sample.error ?: "Timeout"),
                style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                color =
                  when {
                    sample.rttMs == null -> TerminalCoral
                    sample.rttMs < 50.0 -> TerminalEmerald
                    sample.rttMs < 120.0 -> TerminalAmber
                    else -> TerminalCoral
                  },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricTile(label: String, value: String, color: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text = value, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = color)
  }
}

@Composable
private fun LatencySparkline(
  samples: List<PingSample>,
  modifier: Modifier = Modifier,
) {
  val lineColor = TerminalCyan
  val gridColor = MaterialTheme.colorScheme.outlineVariant

  Canvas(modifier = modifier) {
    drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
    drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.dp.toPx())

    val rtts = samples.mapNotNull { it.rttMs }
    if (rtts.size < 2) return@Canvas

    val maxVal = (rtts.maxOrNull() ?: 100.0).coerceAtLeast(10.0)
    val stepX = size.width / (samples.size - 1).coerceAtLeast(1)

    val path = Path()
    var started = false
    samples.forEachIndexed { idx, sample ->
      val rtt = sample.rttMs ?: return@forEachIndexed
      val x = idx * stepX
      val y = size.height - ((rtt / maxVal).toFloat() * (size.height - 12f)) - 6f
      if (!started) {
        path.moveTo(x, y)
        started = true
      } else {
        path.lineTo(x, y)
      }
      drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(x, y))
    }

    drawPath(
      path = path,
      color = lineColor,
      style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
    )
  }
}
