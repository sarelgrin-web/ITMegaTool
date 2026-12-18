package com.sysknife.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sysknife.app.ui.theme.LocalHoloTokens
import com.sysknife.app.ui.theme.MonoCodeStyle
import java.io.File

fun copyToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

fun shareTextAsFile(
  context: Context,
  fileName: String,
  mimeType: String,
  content: String,
  chooserTitle: String = "Export $fileName",
) {
  try {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, fileName)
    outFile.writeText(content, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, fileName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
  } catch (e: Exception) {
    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
  }
}

/**
 * Option 4 Holo-Console Nebula ambient background canvas with soft cyan & violet radial glows.
 * Adapts smoothly to both Dark and Light Holo-Console themes.
 */
@Composable
fun HoloNebulaBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  val holo = LocalHoloTokens.current
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(bg)
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(holo.ambientVioletGlow, Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.14f),
                radius = size.maxDimension * 0.55f,
              ),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(holo.ambientCyanGlow, Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.72f),
                radius = size.maxDimension * 0.52f,
              ),
          )
        },
    content = content,
  )
}

@Composable
fun HoloGradientDivider(modifier: Modifier = Modifier) {
  val holo = LocalHoloTokens.current
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(holo.dividerGradient),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolTopBar(
  title: String,
  subtitle: String? = null,
  onBack: () -> Unit,
  showBackButton: Boolean = true,
  actions: @Composable () -> Unit = {},
) {
  TopAppBar(
    title = {
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    navigationIcon = {
      if (showBackButton) {
        IconButton(onClick = onBack) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
          )
        }
      }
    },
    actions = { actions() },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onBackground,
      ),
  )
}

@Composable
fun NewTaskActionButton(
  onClick: () -> Unit,
  label: String = "New",
) {
  TextButton(onClick = onClick) {
    Icon(
      imageVector = Icons.Default.Add,
      contentDescription = label,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(3.dp))
    Text(text = label, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.primary,
    fontWeight = FontWeight.Bold,
    modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
  )
}

@Composable
fun CollapsibleCategoryHeader(
  title: String,
  itemCount: Int,
  expanded: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val rotation by animateFloatAsState(targetValue = if (expanded) 0f else -90f, label = "triangle")
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onToggle)
        .padding(horizontal = 4.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.ArrowDropDown,
        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(26.dp).rotate(rotation),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      shape = RoundedCornerShape(12.dp),
    ) {
      Text(
        text = "$itemCount",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
      )
    }
  }
}

/**
 * Holo-Console frosted glass card with luminous cyan-to-violet gradient border.
 */
@Composable
fun SysCard(
  modifier: Modifier = Modifier,
  borderColor: Color? = null,
  containerColor: Color? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val holo = LocalHoloTokens.current
  val border =
    if (borderColor != null) {
      BorderStroke(1.dp, borderColor)
    } else {
      BorderStroke(1.dp, holo.borderGradient)
    }
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = containerColor ?: holo.glassSurface),
    border = border,
    content = content,
  )
}

@Composable
fun CopyableCommandRow(
  label: String,
  command: String,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val holo = LocalHoloTokens.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, holo.borderGradient),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = command,
          style = MonoCodeStyle,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      IconButton(
        onClick = { copyToClipboard(context, label, command) },
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = Icons.Default.ContentCopy,
          contentDescription = "Copy $label",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun KeyValueRow(
  label: String,
  value: String,
  monospace: Boolean = true,
  copyable: Boolean = true,
) {
  val context = LocalContext.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = value,
        style =
          if (monospace) {
            MonoCodeStyle.copy(fontFamily = FontFamily.Monospace)
          } else {
            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
          },
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (copyable) {
        IconButton(
          onClick = { copyToClipboard(context, label, value) },
          modifier = Modifier.size(28.dp).padding(start = 4.dp),
        ) {
          Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = "Copy $label",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}
