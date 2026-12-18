package com.sysknife.app.domain

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiAndSecurityTest {
  @Test
  fun wifiFrequencyToChannelAndBandMapsAllThreeBands() {
    assertEquals(1, WifiScannerEngine.frequencyToChannel(2412))
    assertEquals(6, WifiScannerEngine.frequencyToChannel(2437))
    assertEquals(11, WifiScannerEngine.frequencyToChannel(2462))
    assertEquals(14, WifiScannerEngine.frequencyToChannel(2484))
    assertEquals(WifiBand.BAND_2_4, WifiScannerEngine.frequencyToBand(2437))

    assertEquals(36, WifiScannerEngine.frequencyToChannel(5180))
    assertEquals(149, WifiScannerEngine.frequencyToChannel(5745))
    assertEquals(WifiBand.BAND_5, WifiScannerEngine.frequencyToBand(5180))

    assertEquals(2, WifiScannerEngine.frequencyToChannel(5935))
    assertEquals(1, WifiScannerEngine.frequencyToChannel(5955))
    assertEquals(37, WifiScannerEngine.frequencyToChannel(6135))
    assertEquals(WifiBand.BAND_6, WifiScannerEngine.frequencyToBand(6135))
  }

  @Test
  fun wifiRssiAndSecurityParsingWorks() {
    assertEquals(100, WifiScannerEngine.rssiToPercent(-45))
    assertEquals(60, WifiScannerEngine.rssiToPercent(-70))
    assertEquals(0, WifiScannerEngine.rssiToPercent(-105))
    assertEquals("Excellent", WifiScannerEngine.rssiToQualityLabel(-52))
    assertEquals("Weak", WifiScannerEngine.rssiToQualityLabel(-85))

    val (wpa3Label, wpa3Risk, wpa3Wps) = WifiScannerEngine.parseSecurity("[RSN-SAE-CCMP][ESS]")
    assertTrue(wpa3Label.contains("WPA3"))
    assertEquals(WifiSecurityRisk.SECURE, wpa3Risk)
    assertFalse(wpa3Wps)

    val (wepLabel, wepRisk, wepWps) = WifiScannerEngine.parseSecurity("[WEP][WPS][ESS]")
    assertTrue(wepLabel.contains("WEP"))
    assertEquals(WifiSecurityRisk.INSECURE, wepRisk)
    assertTrue(wepWps)

    val (openLabel, openRisk, _) = WifiScannerEngine.parseSecurity("[ESS]")
    assertTrue(openLabel.contains("Open"))
    assertEquals(WifiSecurityRisk.INSECURE, openRisk)
  }

  @Test
  fun wifiCongestionAndExportFormatsContainDetails() {
    val sample =
      listOf(
        WifiNetworkDetail(
          ssid = "Corp-5G",
          isHidden = false,
          bssid = "00:1A:2B:3C:4D:5E",
          vendor = "Cisco",
          rssiDbm = -54,
          signalPercent = 92,
          signalQualityLabel = "Excellent",
          frequencyMhz = 5180,
          channel = 36,
          band = WifiBand.BAND_5,
          channelWidthLabel = "80 MHz",
          wifiStandardLabel = "Wi-Fi 6 (802.11ax)",
          securityLabel = "WPA3-SAE (AES)",
          securityRisk = WifiSecurityRisk.SECURE,
          hasWps = false,
          rawCapabilities = "[RSN-SAE-CCMP][ESS]",
          isPasspoint = false,
        ),
        WifiNetworkDetail(
          ssid = "Guest-5G",
          isHidden = false,
          bssid = "AA:BB:CC:DD:EE:FF",
          vendor = null,
          rssiDbm = -72,
          signalPercent = 56,
          signalQualityLabel = "Fair",
          frequencyMhz = 5180,
          channel = 36,
          band = WifiBand.BAND_5,
          channelWidthLabel = "80 MHz",
          wifiStandardLabel = "Wi-Fi 5 (802.11ac)",
          securityLabel = "Open (Unencrypted)",
          securityRisk = WifiSecurityRisk.INSECURE,
          hasWps = false,
          rawCapabilities = "[ESS]",
          isPasspoint = false,
        ),
      )

    val congestion = WifiScannerEngine.computeChannelCongestion(sample)
    assertEquals(1, congestion.size)
    assertEquals(36, congestion.first().channel)
    assertEquals(2, congestion.first().apCount)

    val csv = WifiScannerEngine.exportCsv(sample)
    assertTrue(csv.contains("Corp-5G"))
    assertTrue(csv.contains("00:1A:2B:3C:4D:5E"))

    val json = WifiScannerEngine.exportJson(sample)
    assertTrue(json.contains("\"networkCount\": 2"))
    assertTrue(json.contains("\"Wi-Fi 6 (802.11ax)\""))

    val md = WifiScannerEngine.exportMarkdown(sample)
    assertTrue(md.contains("| Corp-5G |"))
  }

  @Test
  fun httpHeaderGraderDistinguishesHardenedVsWeakSite() {
    val strong =
      HackingToolsEngine.gradeHeaders(
        targetUrl = "https://secure.example",
        statusCode = 200,
        headers =
          mapOf(
            "Strict-Transport-Security" to "max-age=31536000; includeSubDomains",
            "Content-Security-Policy" to "default-src 'self'",
            "X-Frame-Options" to "DENY",
            "X-Content-Type-Options" to "nosniff",
            "Referrer-Policy" to "strict-origin-when-cross-origin",
            "Permissions-Policy" to "geolocation=()",
          ),
      )
    assertEquals("A+", strong.grade)
    assertEquals(100, strong.score)

    val weak =
      HackingToolsEngine.gradeHeaders(
        targetUrl = "http://legacy.example",
        statusCode = 200,
        headers =
          mapOf(
            "Access-Control-Allow-Origin" to "*",
            "X-Powered-By" to "PHP/7.4",
          ),
      )
    assertEquals("F", weak.grade)
    assertTrue(weak.score < 20)
  }

  @Test
  fun jwtInspectorDetectsAlgNoneAndExpiredTokens() {
    val enc = Base64.getUrlEncoder().withoutPadding()
    val header = enc.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray())
    val payload = enc.encodeToString("""{"sub":"admin","iss":"auth.corp","exp":1500000000}""".toByteArray())
    val token = "$header.$payload."

    val res = HackingToolsEngine.inspectJwt(token)
    assertTrue(res.isValidStructure)
    assertEquals("none", res.algorithm)
    assertEquals("admin", res.subject)
    assertEquals(true, res.isExpired)
    assertTrue(res.warnings.any { it.contains("alg=none") })
    assertTrue(res.warnings.any { it.contains("empty signature") })
    assertTrue(res.warnings.any { it.contains("EXPIRED") })
  }

  @Test
  fun hashIdentifierAndPasswordEntropyWorkAccurately() {
    val md5Matches = HackingToolsEngine.identifyHash("5d41402abc4b2a76b9719d911017c592")
    assertTrue(md5Matches.any { it.name == "MD5" })

    val bcryptMatches = HackingToolsEngine.identifyHash("\$2b\$12\$abcdefghijklmnopqrstuv")
    assertTrue(bcryptMatches.any { it.name.contains("bcrypt") })

    val argonMatches = HackingToolsEngine.identifyHash("\$argon2id\$v=19\$m=65536,t=3,p=4\$abc\$def")
    assertTrue(argonMatches.any { it.name.contains("Argon2") })

    val weakPw = HackingToolsEngine.analyzePasswordEntropy("pass12")
    assertEquals("Very Weak", weakPw.strengthLabel)

    val strongPw = HackingToolsEngine.analyzePasswordEntropy("Correct!Horse9Battery#Staple")
    assertEquals("Very Strong", strongPw.strengthLabel)
    assertTrue(strongPw.entropyBits > 120.0)
  }

  @Test
  fun tlsPostureAuditFlagsLegacyProtocolAndExpiry() {
    val legacyCert =
      TlsCertInfo(
        host = "old.corp.local",
        port = 443,
        protocol = "TLSv1.0",
        cipherSuite = "TLS_RSA_WITH_3DES_EDE_CBC_SHA",
        subject = "CN=old.corp.local",
        issuer = "CN=CorpCA",
        validFrom = "2020-01-01",
        validUntil = "2022-01-01",
        daysRemaining = -10,
        sans = emptyList(),
        sha256Fingerprint = "AA:BB",
      )
    val findings = HackingToolsEngine.auditTlsPosture(legacyCert)
    assertTrue(findings.any { it.contains("Legacy protocol") })
    assertTrue(findings.any { it.contains("Weak cipher") })
    assertTrue(findings.any { it.contains("EXPIRED") })

    val snippets = HackingToolsEngine.buildSecurityAuditCliSnippets("https://example.com", "443")
    assertTrue(snippets.any { it.command.contains("openssl s_client -connect example.com:443") })
  }
}
