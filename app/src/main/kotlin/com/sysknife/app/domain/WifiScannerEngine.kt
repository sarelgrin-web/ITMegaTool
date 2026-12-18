package com.sysknife.app.domain

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

enum class WifiBand(val label: String) {
  BAND_2_4("2.4 GHz"),
  BAND_5("5 GHz"),
  BAND_6("6 GHz"),
  UNKNOWN("Other"),
}

enum class WifiSecurityRisk {
  SECURE,
  MODERATE,
  INSECURE,
}

data class WifiNetworkDetail(
  val ssid: String,
  val isHidden: Boolean,
  val bssid: String,
  val vendor: String?,
  val rssiDbm: Int,
  val signalPercent: Int,
  val signalQualityLabel: String,
  val frequencyMhz: Int,
  val channel: Int,
  val band: WifiBand,
  val channelWidthLabel: String,
  val wifiStandardLabel: String,
  val securityLabel: String,
  val securityRisk: WifiSecurityRisk,
  val hasWps: Boolean,
  val rawCapabilities: String,
  val isPasspoint: Boolean,
)

enum class WifiSortMode(val label: String) {
  SIGNAL("Signal"),
  CHANNEL("Channel"),
  SSID("Name"),
}

data class ChannelCongestionEntry(
  val band: WifiBand,
  val channel: Int,
  val apCount: Int,
)

object WifiScannerEngine {
  /** Maps IEEE 802.11 center frequency (MHz) to exact Wi-Fi channel number (2.4, 5, and 6 GHz). */
  fun frequencyToChannel(freqMhz: Int): Int =
    when {
      freqMhz == 2484 -> 14
      freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
      freqMhz in 5170..5885 -> (freqMhz - 5000) / 5
      freqMhz == 5935 -> 2
      freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
      else -> 0
    }

  fun frequencyToBand(freqMhz: Int): WifiBand =
    when {
      freqMhz in 2400..2500 -> WifiBand.BAND_2_4
      freqMhz in 5000..5900 -> WifiBand.BAND_5
      freqMhz in 5925..7125 -> WifiBand.BAND_6
      else -> WifiBand.UNKNOWN
    }

  /** Converts RSSI dBm (-100..-30) to 0..100% quality percentage and human label. */
  fun rssiToPercent(rssiDbm: Int): Int =
    when {
      rssiDbm >= -50 -> 100
      rssiDbm <= -100 -> 0
      else -> (2 * (rssiDbm + 100)).coerceIn(0, 100)
    }

  fun rssiToQualityLabel(rssiDbm: Int): String =
    when {
      rssiDbm >= -55 -> "Excellent"
      rssiDbm >= -67 -> "Good"
      rssiDbm >= -78 -> "Fair"
      else -> "Weak"
    }

  /** Parses Android ScanResult capabilities string (e.g. `[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]`) into security label & risk. */
  fun parseSecurity(capabilities: String): Triple<String, WifiSecurityRisk, Boolean> {
    val cap = capabilities.uppercase()
    val hasWps = cap.contains("WPS")
    val hasSae = cap.contains("SAE") || cap.contains("WPA3")
    val hasWpa2 = cap.contains("WPA2") || cap.contains("RSN")
    val hasWpa = cap.contains("[WPA-")
    val hasEap = cap.contains("EAP")
    val hasWep = cap.contains("WEP")
    val hasOwe = cap.contains("OWE")
    val hasTkip = cap.contains("TKIP")

    val (label, risk) =
      when {
        hasWep -> "WEP (Broken / Insecure)" to WifiSecurityRisk.INSECURE
        hasSae && hasWpa2 && hasEap -> "WPA2/WPA3-Enterprise" to WifiSecurityRisk.SECURE
        hasSae && hasWpa2 -> "WPA2/WPA3-SAE Transition" to WifiSecurityRisk.SECURE
        hasSae -> "WPA3-SAE (AES)" to WifiSecurityRisk.SECURE
        hasWpa2 && hasEap -> "WPA2-Enterprise (802.1X)" to WifiSecurityRisk.SECURE
        hasWpa2 && hasTkip -> "WPA2-PSK (TKIP/AES Mixed)" to WifiSecurityRisk.MODERATE
        hasWpa2 -> "WPA2-PSK (AES/CCMP)" to WifiSecurityRisk.SECURE
        hasWpa -> "WPA-PSK (Legacy)" to WifiSecurityRisk.MODERATE
        hasOwe -> "OWE (Enhanced Open)" to WifiSecurityRisk.SECURE
        else -> "Open (Unencrypted)" to WifiSecurityRisk.INSECURE
      }

    return Triple(label, risk, hasWps)
  }

  private fun formatChannelWidth(widthCode: Int): String =
    when (widthCode) {
      ScanResult.CHANNEL_WIDTH_20MHZ -> "20 MHz"
      ScanResult.CHANNEL_WIDTH_40MHZ -> "40 MHz"
      ScanResult.CHANNEL_WIDTH_80MHZ -> "80 MHz"
      ScanResult.CHANNEL_WIDTH_160MHZ -> "160 MHz"
      ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> "80+80 MHz"
      else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && widthCode == ScanResult.CHANNEL_WIDTH_320MHZ) "320 MHz" else "20 MHz"
    }

  private fun formatWifiStandard(result: ScanResult): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "802.11"
    return when (result.wifiStandard) {
      ScanResult.WIFI_STANDARD_LEGACY -> "802.11a/b/g"
      ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
      ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
      ScanResult.WIFI_STANDARD_11AX ->
        if (frequencyToBand(result.frequency) == WifiBand.BAND_6) "Wi-Fi 6E (802.11ax)" else "Wi-Fi 6 (802.11ax)"
      else ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && result.wifiStandard == ScanResult.WIFI_STANDARD_11BE) {
          "Wi-Fi 7 (802.11be)"
        } else {
          "802.11"
        }
    }
  }

  fun computeChannelCongestion(networks: List<WifiNetworkDetail>): List<ChannelCongestionEntry> =
    networks
      .filter { it.channel > 0 }
      .groupBy { it.band to it.channel }
      .map { (key, list) -> ChannelCongestionEntry(key.first, key.second, list.size) }
      .sortedWith(compareByDescending<ChannelCongestionEntry> { it.apCount }.thenBy { it.channel })

  @SuppressLint("MissingPermission")
  @Suppress("DEPRECATION")
  fun triggerAndReadNetworks(context: Context): Pair<List<WifiNetworkDetail>, String?> {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      ?: return emptyList<WifiNetworkDetail>() to "Wi-Fi service unavailable on this device"

    if (!wm.isWifiEnabled) {
      return emptyList<WifiNetworkDetail>() to "Wi-Fi is turned off. Enable Wi-Fi to scan nearby access points."
    }

    var note: String? = null
    try {
      val started = wm.startScan()
      if (!started) {
        note = "Android throttled active scan (showing freshest cached AP table)"
      }
    } catch (_: Exception) {
      note = "Showing cached Wi-Fi scan results"
    }

    val rawResults: List<ScanResult> =
      try {
        wm.scanResults ?: emptyList()
      } catch (e: SecurityException) {
        return emptyList<WifiNetworkDetail>() to "Location / Nearby Wi-Fi permission required to read Wi-Fi networks"
      }

    val parsed =
      rawResults
        .map { sr ->
          val rawSsid =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              sr.wifiSsid?.toString()?.trim('"') ?: ""
            } else {
              sr.SSID ?: ""
            }
          val isHidden = rawSsid.isBlank()
          val bssid = (sr.BSSID ?: "00:00:00:00:00:00").uppercase()
          val freq = sr.frequency
          val (secLabel, secRisk, hasWps) = parseSecurity(sr.capabilities ?: "")

          WifiNetworkDetail(
            ssid = if (isHidden) "<Hidden Network>" else rawSsid,
            isHidden = isHidden,
            bssid = bssid,
            vendor = NetworkScannerEngine.lookupVendor(bssid),
            rssiDbm = sr.level,
            signalPercent = rssiToPercent(sr.level),
            signalQualityLabel = rssiToQualityLabel(sr.level),
            frequencyMhz = freq,
            channel = frequencyToChannel(freq),
            band = frequencyToBand(freq),
            channelWidthLabel = formatChannelWidth(sr.channelWidth),
            wifiStandardLabel = formatWifiStandard(sr),
            securityLabel = secLabel,
            securityRisk = secRisk,
            hasWps = hasWps,
            rawCapabilities = sr.capabilities ?: "",
            isPasspoint = sr.isPasspointNetwork,
          )
        }
        .sortedByDescending { it.rssiDbm }

    return parsed to note
  }

  fun exportCsv(networks: List<WifiNetworkDetail>): String =
    buildString {
      appendLine("SSID,BSSID,Vendor,RSSI_dBm,SignalPct,Band,Channel,FreqMHz,Width,Standard,Security,WPS")
      networks.forEach { n ->
        val cols =
          listOf(
            n.ssid,
            n.bssid,
            n.vendor ?: "",
            n.rssiDbm.toString(),
            "${n.signalPercent}%",
            n.band.label,
            n.channel.toString(),
            n.frequencyMhz.toString(),
            n.channelWidthLabel,
            n.wifiStandardLabel,
            n.securityLabel,
            if (n.hasWps) "Yes" else "No",
          ).map { "\"${it.replace("\"", "\"\"")}\"" }
        appendLine(cols.joinToString(","))
      }
    }

  fun exportJson(networks: List<WifiNetworkDetail>): String {
    val root =
      JSONObject().apply {
        put("tool", "ITMegaTool Wi-Fi Scanner")
        put("scannedAtUtc", Instant.now().toString())
        put("networkCount", networks.size)
        val arr = JSONArray()
        networks.forEach { n ->
          arr.put(
            JSONObject().apply {
              put("ssid", n.ssid)
              put("hidden", n.isHidden)
              put("bssid", n.bssid)
              put("vendor", n.vendor ?: JSONObject.NULL)
              put("rssiDbm", n.rssiDbm)
              put("signalPercent", n.signalPercent)
              put("band", n.band.label)
              put("channel", n.channel)
              put("frequencyMhz", n.frequencyMhz)
              put("channelWidth", n.channelWidthLabel)
              put("standard", n.wifiStandardLabel)
              put("security", n.securityLabel)
              put("wps", n.hasWps)
              put("capabilities", n.rawCapabilities)
            },
          )
        }
        put("networks", arr)
      }
    return root.toString(2)
  }

  fun exportMarkdown(networks: List<WifiNetworkDetail>): String =
    buildString {
      appendLine("### ITMegaTool Wi-Fi Scan Report (${networks.size} APs)")
      appendLine("| SSID | BSSID / Vendor | Signal | Band / Ch / Width | Standard | Security |")
      appendLine("| --- | --- | --- | --- | --- | --- |")
      networks.forEach { n ->
        val vendorPart = n.vendor?.let { " ($it)" } ?: ""
        val wpsPart = if (n.hasWps) " [WPS]" else ""
        appendLine("| ${n.ssid} | `${n.bssid}`$vendorPart | `${n.rssiDbm} dBm` (${n.signalPercent}%) | ${n.band.label} Ch ${n.channel} (${n.channelWidthLabel}) | ${n.wifiStandardLabel} | ${n.securityLabel}$wpsPart |")
      }
    }
}
