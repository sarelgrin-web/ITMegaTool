package com.sysknife.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sysknife.app.domain.ThemeMode

@Immutable
data class HoloDesignTokens(
  val isDark: Boolean,
  val borderGradient: Brush,
  val activePillGradient: Brush,
  val activePillFill: Brush,
  val dividerGradient: Brush,
  val ambientCyanGlow: Color,
  val ambientVioletGlow: Color,
  val glassSurface: Color,
  val sidebarSurface: Color,
  val accentCyan: Color,
  val accentViolet: Color,
)

private val DarkHoloTokens =
  HoloDesignTokens(
    isDark = true,
    borderGradient = Brush.linearGradient(listOf(HoloCyan.copy(alpha = 0.65f), HoloViolet.copy(alpha = 0.65f))),
    activePillGradient = Brush.linearGradient(listOf(HoloCyan, HoloViolet)),
    activePillFill = Brush.linearGradient(listOf(HoloCyan.copy(alpha = 0.22f), HoloViolet.copy(alpha = 0.28f))),
    dividerGradient = Brush.horizontalGradient(listOf(HoloCyan.copy(alpha = 0.7f), HoloViolet.copy(alpha = 0.7f))),
    ambientCyanGlow = HoloCyan.copy(alpha = 0.14f),
    ambientVioletGlow = HoloViolet.copy(alpha = 0.16f),
    glassSurface = HoloDarkGlassCard,
    sidebarSurface = Color(0xE60C1024),
    accentCyan = HoloCyan,
    accentViolet = HoloViolet,
  )

private val LightHoloTokens =
  HoloDesignTokens(
    isDark = false,
    borderGradient = Brush.linearGradient(listOf(HoloLightCyan.copy(alpha = 0.42f), HoloLightViolet.copy(alpha = 0.42f))),
    activePillGradient = Brush.linearGradient(listOf(HoloLightCyan, HoloLightViolet)),
    activePillFill = Brush.linearGradient(listOf(HoloLightCyan.copy(alpha = 0.13f), HoloLightViolet.copy(alpha = 0.14f))),
    dividerGradient = Brush.horizontalGradient(listOf(HoloLightCyan.copy(alpha = 0.45f), HoloLightViolet.copy(alpha = 0.45f))),
    ambientCyanGlow = HoloLightCyan.copy(alpha = 0.08f),
    ambientVioletGlow = HoloLightViolet.copy(alpha = 0.09f),
    glassSurface = HoloLightGlassCard,
    sidebarSurface = Color(0xF5F7F9FE),
    accentCyan = HoloLightCyan,
    accentViolet = HoloLightViolet,
  )

val LocalHoloTokens = staticCompositionLocalOf { LightHoloTokens }

private val DarkColorScheme =
  darkColorScheme(
    primary = HoloCyan,
    onPrimary = Color(0xFF041428),
    primaryContainer = Color(0xFF1B2554),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = HoloEmerald,
    onSecondary = Color(0xFF042014),
    secondaryContainer = Color(0xFF0A3A2E),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = HoloViolet,
    onTertiary = Color(0xFF1F0A3D),
    error = HoloCoral,
    onError = Color(0xFF3F0B0B),
    errorContainer = Color(0xFF5C141B),
    onErrorContainer = Color(0xFFFEE2E2),
    background = HoloDarkBg,
    onBackground = HoloTextPrimaryDark,
    surface = HoloDarkSurface,
    onSurface = HoloTextPrimaryDark,
    surfaceVariant = HoloDarkSurfaceHigh,
    onSurfaceVariant = HoloTextSecondaryDark,
    surfaceContainerLowest = HoloDarkBg,
    surfaceContainerLow = HoloDarkSurfaceLow,
    surfaceContainer = HoloDarkGlassCard,
    surfaceContainerHigh = HoloDarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF232C54),
    outline = HoloDarkOutline,
    outlineVariant = HoloDarkOutlineVariant,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = HoloLightCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EEFF),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = HoloLightEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = HoloLightViolet,
    onTertiary = Color.White,
    error = HoloLightCoral,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = HoloLightBg,
    onBackground = HoloTextPrimaryLight,
    surface = HoloLightSurface,
    onSurface = HoloTextPrimaryLight,
    surfaceVariant = HoloLightSurfaceLow,
    onSurfaceVariant = HoloTextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = HoloLightSurfaceLow,
    surfaceContainer = HoloLightGlassCard,
    surfaceContainerHigh = HoloLightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDCE5F7),
    outline = HoloLightOutline,
    outlineVariant = HoloLightOutlineVariant,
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
  val holoTokens = if (useDark) DarkHoloTokens else LightHoloTokens

  CompositionLocalProvider(LocalHoloTokens provides holoTokens) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
    )
  }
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
