package com.sysknife.app.ui.encoders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.DevUtilities
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.NewTaskActionButton
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.TerminalCoral
import kotlin.math.roundToInt

private enum class CodecMode(val label: String) {
  BASE64("Base64"),
  HEX("Hex"),
  URL("URL"),
}

@Composable
fun EncodersScreen(
  workspace: WorkspaceViewModel,
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val codecMode = CodecMode.entries.getOrElse(workspace.encoderCodecIndex) { CodecMode.BASE64 }

  fun encode() {
    workspace.encoderError = null
    workspace.encoderOutput =
      when (codecMode) {
        CodecMode.BASE64 -> DevUtilities.encodeBase64(workspace.encoderInput)
        CodecMode.HEX -> DevUtilities.encodeHex(workspace.encoderInput)
        CodecMode.URL -> DevUtilities.encodeUrl(workspace.encoderInput)
      }
  }

  fun decode() {
    val res =
      when (codecMode) {
        CodecMode.BASE64 -> DevUtilities.decodeBase64(workspace.encoderInput)
        CodecMode.HEX -> DevUtilities.decodeHex(workspace.encoderInput)
        CodecMode.URL -> DevUtilities.decodeUrl(workspace.encoderInput)
      }
    res
      .onSuccess {
        workspace.encoderOutput = it
        workspace.encoderError = null
      }
      .onFailure {
        workspace.encoderError = it.message ?: "Invalid ${codecMode.label} input"
      }
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Encoders, Hashes & Keys",
        subtitle = "Base64 • Hex • URL • SHA-256 • Password Gen",
        showBackButton = showBackButton,
        onBack = onBack,
        actions = {
          NewTaskActionButton(onClick = { workspace.newEncodersTask() })
        },
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SectionHeader("Encode / Decode")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              CodecMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                  selected = codecMode == mode,
                  onClick = { workspace.encoderCodecIndex = index },
                  shape = SegmentedButtonDefaults.itemShape(index, CodecMode.entries.size),
                ) {
                  Text(mode.label)
                }
              }
            }

            OutlinedTextField(
              value = workspace.encoderInput,
              onValueChange = { workspace.encoderInput = it },
              label = { Text("Input String") },
              textStyle = MonoCodeStyle,
              minLines = 2,
              maxLines = 4,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(onClick = ::encode, modifier = Modifier.weight(1f)) {
                Text("Encode ${codecMode.label}")
              }
              FilledTonalButton(onClick = ::decode, modifier = Modifier.weight(1f)) {
                Text("Decode ${codecMode.label}")
              }
            }

            if (workspace.encoderError != null) {
              Text(text = workspace.encoderError!!, style = MaterialTheme.typography.bodyMedium, color = TerminalCoral)
            } else if (workspace.encoderOutput.isNotEmpty()) {
              CopyableCommandRow(label = "RESULT", command = workspace.encoderOutput)
            }
          }
        }
      },
      secondary = {
        SectionHeader("Cryptographic Digests (Live from Input)")
        CopyableCommandRow(label = "SHA-256", command = DevUtilities.computeHash(workspace.encoderInput, "SHA-256"))
        CopyableCommandRow(label = "SHA-1", command = DevUtilities.computeHash(workspace.encoderInput, "SHA-1"))
        CopyableCommandRow(label = "MD5", command = DevUtilities.computeHash(workspace.encoderInput, "MD5"))

        SectionHeader("Offline Secure Password Generator")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Length: ${workspace.encoderPasswordLen} chars", style = MaterialTheme.typography.labelLarge)
              Row {
                IconButton(onClick = { workspace.encoderPassword = DevUtilities.generatePassword(workspace.encoderPasswordLen) }) {
                  Icon(Icons.Default.Refresh, contentDescription = "Regenerate")
                }
                IconButton(onClick = { copyToClipboard(context, "Password", workspace.encoderPassword) }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Copy password")
                }
              }
            }

            Slider(
              value = workspace.encoderPasswordLen.toFloat(),
              onValueChange = {
                workspace.encoderPasswordLen = it.roundToInt()
                workspace.encoderPassword = DevUtilities.generatePassword(workspace.encoderPasswordLen)
              },
              valueRange = 12f..48f,
            )

            CopyableCommandRow(label = "GENERATED SECRET", command = workspace.encoderPassword)
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}
