package com.sysknife.app.domain

import android.content.Context

enum class ThemeMode(val label: String, val description: String) {
  LIGHT("Light", "Bright, high-contrast daylight UI (default)"),
  DARK("Dark", "OLED dark palette for server rooms & low light"),
  AUTO("Auto", "Follow Android system appearance automatically"),
  ;

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: LIGHT
  }
}

data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.LIGHT,
  val defaultDnsServer: String = "1.1.1.1",
  val scanTimeoutMs: Int = 450,
  val scanConcurrency: Int = 40,
)

class AppSettingsStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(): AppSettings =
    AppSettings(
      themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)),
      defaultDnsServer = prefs.getString(KEY_DEFAULT_DNS, "1.1.1.1") ?: "1.1.1.1",
      scanTimeoutMs = prefs.getInt(KEY_SCAN_TIMEOUT, 450).coerceIn(150, 2000),
      scanConcurrency = prefs.getInt(KEY_SCAN_CONCURRENCY, 40).coerceIn(8, 96),
    )

  fun save(settings: AppSettings) {
    prefs
      .edit()
      .putString(KEY_THEME_MODE, settings.themeMode.name)
      .putString(KEY_DEFAULT_DNS, settings.defaultDnsServer.trim().ifBlank { "1.1.1.1" })
      .putInt(KEY_SCAN_TIMEOUT, settings.scanTimeoutMs.coerceIn(150, 2000))
      .putInt(KEY_SCAN_CONCURRENCY, settings.scanConcurrency.coerceIn(8, 96))
      .apply()
  }

  companion object {
    private const val PREFS_NAME = "itmegatool_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DEFAULT_DNS = "default_dns"
    private const val KEY_SCAN_TIMEOUT = "scan_timeout_ms"
    private const val KEY_SCAN_CONCURRENCY = "scan_concurrency"
  }
}
