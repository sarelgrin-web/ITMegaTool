package com.sysknife.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sysknife.app.domain.ThemeMode

private val DarkColorScheme =
  darkColorScheme(
    primary = TerminalCyan,
    onPrimary = Color(0xFF041E49),
    primaryContainer = TerminalCyanDark,
    onPrimaryContainer = Color(0xFFD2E3FC),
    secondary = TerminalEmerald,
    onSecondary = Color(0xFF072711),
    secondaryContainer = TerminalEmeraldDark,
    onSecondaryContainer = Color(0xFFCEEAD6),
    tertiary = TerminalViolet,
    onTertiary = Color(0xFF2E0B52),
    error = TerminalCoral,
    onError = Color(0xFF601410),
    errorContainer = TerminalCoralDark,
    onErrorContainer = Color(0xFFFAD2CF),
    background = OledBackground,
    onBackground = TextPrimaryDark,
    surface = OledSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = OledSurfaceContainer,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = OledBackground,
    surfaceContainerLow = OledSurfaceContainerLow,
    surfaceContainer = OledSurfaceContainer,
    surfaceContainerHigh = OledSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF35363A),
    outline = OledOutline,
    outlineVariant = OledOutlineVariant,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = GoogleBlue,
    onPrimary = Color.White,
    primaryContainer = GoogleBlueContainer,
    onPrimaryContainer = GoogleBlueDarkText,
    secondary = GoogleGreen,
    onSecondary = Color.White,
    secondaryContainer = GoogleGreenContainer,
    onSecondaryContainer = Color(0xFF137333),
    tertiary = GooglePurple,
    onTertiary = Color.White,
    error = GoogleRed,
    onError = Color.White,
    errorContainer = GoogleRedContainer,
    onErrorContainer = Color(0xFFA50E0E),
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceContainerLow,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = Color(0xFFF1F3F4),
    surfaceContainerHighest = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
  )

@Composable
fun SysKnifeTheme(
  themeMode: ThemeMode = ThemeMode.LIGHT,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
      ThemeMode.AUTO -> isSystemInDarkTheme()
    }

  val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}

@Composable
fun SysKnifeTheme(
  darkTheme: Boolean,
  content: @Composable () -> Unit,
) {
  SysKnifeTheme(
    themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
    content = content,
  )
}
