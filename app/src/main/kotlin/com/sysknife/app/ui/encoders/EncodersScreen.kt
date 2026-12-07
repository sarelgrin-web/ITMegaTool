package com.sysknife.app.ui.encoders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.DevUtilities
import com.sysknife.app.ui.components.AdaptiveTwoPaneContent
import com.sysknife.app.ui.components.CopyableCommandRow
import com.sysknife.app.ui.components.SectionHeader
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.components.copyToClipboard
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme
import com.sysknife.app.ui.theme.TerminalCoral
import kotlin.math.roundToInt

private enum class CodecMode(val label: String) {
  BASE64("Base64"),
  HEX("Hex"),
  URL("URL"),
}

@Composable
fun EncodersScreen(
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var codecMode by remember { mutableStateOf(CodecMode.BASE64) }
  var rawInput by remember { mutableStateOf("sysknife:admin@10.0.0.1") }
  var outputText by remember { mutableStateOf(DevUtilities.encodeBase64("sysknife:admin@10.0.0.1")) }
  var codecError by remember { mutableStateOf<String?>(null) }

  var passwordLength by remember { mutableIntStateOf(20) }
  var generatedPassword by remember { mutableStateOf(DevUtilities.generatePassword(20)) }

  fun encode() {
    codecError = null
    outputText =
      when (codecMode) {
        CodecMode.BASE64 -> DevUtilities.encodeBase64(rawInput)
        CodecMode.HEX -> DevUtilities.encodeHex(rawInput)
        CodecMode.URL -> DevUtilities.encodeUrl(rawInput)
      }
  }

  fun decode() {
    val res =
      when (codecMode) {
        CodecMode.BASE64 -> DevUtilities.decodeBase64(rawInput)
        CodecMode.HEX -> DevUtilities.decodeHex(rawInput)
        CodecMode.URL -> DevUtilities.decodeUrl(rawInput)
      }
    res
      .onSuccess {
        outputText = it
        codecError = null
      }
      .onFailure {
        codecError = it.message ?: "Invalid ${codecMode.label} input"
      }
  }

  Scaffold(
    topBar = {
      ToolTopBar(
        title = "Encoders, Hashes & Keys",
        subtitle = "Base64 • Hex • URL • SHA-256 • Password Gen",
        showBackButton = showBackButton,
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    AdaptiveTwoPaneContent(
      modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp),
      primary = {
        SectionHeader("Encode / Decode")
        SysCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              CodecMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                  selected = codecMode == mode,
                  onClick = { codecMode = mode },
                  shape = SegmentedButtonDefaults.itemShape(index, CodecMode.entries.size),
                ) {
                  Text(mode.label)
                }
              }
            }

            OutlinedTextField(
              value = rawInput,
              onValueChange = { rawInput = it },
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

            if (codecError != null) {
              Text(text = codecError!!, style = MaterialTheme.typography.bodyMedium, color = TerminalCoral)
            } else if (outputText.isNotEmpty()) {
              CopyableCommandRow(label = "RESULT", command = outputText)
            }
          }
        }
      },
      secondary = {
        SectionHeader("Cryptographic Digests (Live from Input)")
        CopyableCommandRow(label = "SHA-256", command = DevUtilities.computeHash(rawInput, "SHA-256"))
        CopyableCommandRow(label = "SHA-1", command = DevUtilities.computeHash(rawInput, "SHA-1"))
        CopyableCommandRow(label = "MD5", command = DevUtilities.computeHash(rawInput, "MD5"))

        SectionHeader("Offline Secure Password Generator")
        SysCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Length: $passwordLength chars", style = MaterialTheme.typography.labelLarge)
              Row {
                IconButton(onClick = { generatedPassword = DevUtilities.generatePassword(passwordLength) }) {
                  Icon(Icons.Default.Refresh, contentDescription = "Regenerate")
                }
                IconButton(onClick = { copyToClipboard(context, "Password", generatedPassword) }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Copy password")
                }
              }
            }

            Slider(
              value = passwordLength.toFloat(),
              onValueChange = {
                passwordLength = it.roundToInt()
                generatedPassword = DevUtilities.generatePassword(passwordLength)
              },
              valueRange = 12f..48f,
            )

            CopyableCommandRow(label = "GENERATED SECRET", command = generatedPassword)
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      },
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun EncodersScreenPreview() {
  SysKnifeTheme(darkTheme = true) {
    EncodersScreen(onBack = {})
  }
}
