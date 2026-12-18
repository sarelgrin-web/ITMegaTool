package com.sysknife.app.ui.chmod

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.ChmodAdvisory
import com.sysknife.app.domain.ChmodAdvisoryLevel
import com.sysknife.app.domain.ChmodCalculator
import com.sysknife.app.domain.ChmodState
import com.sysknife.app.domain.PermissionBits
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.MonoLargeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import com.sysknife.app.ui.theme.TerminalAmber
import com.sysknife.app.ui.theme.TerminalCoral
import com.sysknife.app.ui.theme.TerminalEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChmodScreen(
  workspace: WorkspaceViewModel,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val state = workspace.chmodState
  val octalInput = workspace.chmodOctalInput
  val octalError = workspace.chmodOctalError

  fun updateState(newState: ChmodState) {
    workspace.updateChmod(newState)
  }

  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Linux chmod Calculator",
        subtitle = "Octal • Symbolic • SUID/SGID/Sticky • umask",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newChmodTask() })
          IconButton(
            onClick = { copyToClipboard(context, "chmod Markdown", state.toMarkdownSummary()) },
          ) {
            Icon(
              imageVector = Icons.Default.ContentCopy,
              contentDescription = "Copy Markdown report",
            )
          }
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        // Live Octal + Symbolic Hero Card
        SysCard(
          borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "OCTAL MODE",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = state.displayOctal,
                  style = MonoLargeStyle,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "LS -L FORMAT",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = state.lsLongFormat,
                  style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                  color = TerminalEmerald,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "umask ${state.equivalentUmask}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Direct octal input + target type toggle
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = octalInput,
                onValueChange = { raw ->
                  val filtered = raw.filter { it.isDigit() }.take(4)
                  workspace.chmodOctalInput = filtered
                  val parsed =
                    ChmodCalculator.parseOctal(
                      input = filtered,
                      isDirectory = state.isDirectory,
                      targetPath = state.targetPath,
                    )
                  if (parsed != null) {
                    workspace.chmodState = parsed
                    workspace.chmodOctalError = false
                  } else {
                    workspace.chmodOctalError = filtered.isNotEmpty()
                  }
                },
                label = { Text("Octal (0-7)") },
                placeholder = { Text("755") },
                isError = octalError,
                singleLine = true,
                textStyle = MonoCodeStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
              )

              SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.2f)) {
                SegmentedButton(
                  selected = !state.isDirectory,
                  onClick = {
                    val newPath = if (state.targetPath == "/var/www/app") "script.sh" else state.targetPath
                    updateState(state.copy(isDirectory = false, targetPath = newPath))
                  },
                  shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                  icon = {
                    Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, modifier = Modifier.size(16.dp))
                  },
                ) {
                  Text("File")
                }
                SegmentedButton(
                  selected = state.isDirectory,
                  onClick = {
                    val newPath = if (state.targetPath == "script.sh") "/var/www/app" else state.targetPath
                    updateState(state.copy(isDirectory = true, targetPath = newPath))
                  },
                  shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                  icon = {
                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                  },
                ) {
                  Text("Dir")
                }
              }
            }
          }
        }

        // Permission Matrix Card
        SectionHeader("Permission Matrix")
        SysCard {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "SCOPE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.3f),
              )
              MatrixColumnHeader("Read (4)", Modifier.weight(1f))
              MatrixColumnHeader("Write (2)", Modifier.weight(1f))
              MatrixColumnHeader("Exec (1)", Modifier.weight(1f))
              Text(
                text = "OCT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(34.dp),
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionRow(
              label = "Owner (u)",
              bits = state.owner,
              onChange = { updateState(state.copy(owner = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            PermissionRow(
              label = "Group (g)",
              bits = state.group,
              onChange = { updateState(state.copy(group = it)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            PermissionRow(
              label = "Other (o)",
              bits = state.other,
              onChange = { updateState(state.copy(other = it)) },
            )
          }
        }

        // Special Bits (SUID / SGID / Sticky)
        SectionHeader("Special Bits (Leading Octal Digit: ${state.special.octalDigit})")
        SysCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = state.special.suid,
              onClick = { updateState(state.copy(special = state.special.copy(suid = !state.special.suid))) },
              label = { Text("SUID (4)") },
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = state.special.sgid,
              onClick = { updateState(state.copy(special = state.special.copy(sgid = !state.special.sgid))) },
              label = { Text("SGID (2)") },
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = state.special.sticky,
              onClick = { updateState(state.copy(special = state.special.copy(sticky = !state.special.sticky))) },
              label = { Text("Sticky (1)") },
              modifier = Modifier.weight(1f),
            )
          }
        }
      },
      secondary = {
        // Security Advisories
        state.advisories.forEach { advisory ->
          AdvisoryBanner(advisory)
        }

        // Target Path & Ready-to-Run Commands
        SectionHeader("Ready-to-Run Commands")
        OutlinedTextField(
          value = state.targetPath,
          onValueChange = { workspace.chmodState = state.copy(targetPath = it) },
          label = { Text("Target file or directory path") },
          singleLine = true,
          textStyle = MonoCodeStyle,
          modifier = Modifier.fillMaxWidth(),
        )

        CopyableCommandRow(label = "OCTAL COMMAND", command = state.numericCommand)
        CopyableCommandRow(label = "SYMBOLIC COMMAND", command = state.symbolicCommand)
        if (state.isDirectory) {
          CopyableCommandRow(label = "RECURSIVE DIRECTORY", command = state.recursiveCommand)
        }

        // Common IT / Sysadmin Presets
        SectionHeader("Common Sysadmin Presets")
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ChmodCalculator.presets.forEach { preset ->
            val isSelected =
              state.displayOctal == preset.octal || state.octal4 == preset.octal.padStart(4, '0')
            FilterChip(
              selected = isSelected,
              onClick = {
                ChmodCalculator.parseOctal(
                  input = preset.octal,
                  isDirectory = preset.isDirectory,
                  targetPath = if (preset.isDirectory) "/var/www/app" else state.targetPath,
                )?.let(::updateState)
              },
              label = {
                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                  Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              },
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}

@Composable
private fun MatrixColumnHeader(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    modifier = modifier,
  )
}

@Composable
private fun PermissionRow(
  label: String,
  bits: PermissionBits,
  onChange: (PermissionBits) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
      modifier = Modifier.weight(1.3f),
    )
    CheckboxCell(
      checked = bits.read,
      onCheckedChange = { onChange(bits.copy(read = it)) },
      modifier = Modifier.weight(1f),
    )
    CheckboxCell(
      checked = bits.write,
      onCheckedChange = { onChange(bits.copy(write = it)) },
      modifier = Modifier.weight(1f),
    )
    CheckboxCell(
      checked = bits.execute,
      onCheckedChange = { onChange(bits.copy(execute = it)) },
      modifier = Modifier.weight(1f),
    )
    Text(
      text = bits.octalDigit.toString(),
      style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
      color = MaterialTheme.colorScheme.primary,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(34.dp),
    )
  }
}

@Composable
private fun CheckboxCell(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(modifier = modifier, horizontalArrangement = Arrangement.Center) {
    Checkbox(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        CheckboxDefaults.colors(
          checkedColor = MaterialTheme.colorScheme.primary,
          checkmarkColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
  }
}

@Composable
private fun AdvisoryBanner(advisory: ChmodAdvisory) {
  val (accent, icon) =
    when (advisory.level) {
      ChmodAdvisoryLevel.DANGER -> TerminalCoral to Icons.Default.Warning
      ChmodAdvisoryLevel.WARNING -> TerminalAmber to Icons.Default.Security
      ChmodAdvisoryLevel.INFO -> TerminalEmerald to Icons.Default.Info
    }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = accent.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(20.dp).padding(top = 2.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(
          text = advisory.title,
          style = MaterialTheme.typography.labelLarge,
          color = accent,
        )
        Text(
          text = advisory.detail,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ChmodScreenPreview() {
  SysKnifeTheme(darkTheme = true) {
    ChmodScreen(workspace = WorkspaceViewModel(), onBack = {})
  }
}
