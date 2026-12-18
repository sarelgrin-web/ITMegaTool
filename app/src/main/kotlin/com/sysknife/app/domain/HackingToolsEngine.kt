package com.sysknife.app.domain

import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Base64
import kotlin.math.log2
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class HeaderCheckItem(
  val header: String,
  val present: Boolean,
  val value: String?,
  val severity: String,
  val advice: String,
)

data class HttpSecurityAuditResult(
  val targetUrl: String,
  val statusCode: Int,
  val serverBanner: String?,
  val poweredBy: String?,
  val grade: String,
  val score: Int,
  val checks: List<HeaderCheckItem>,
  val error: String? = null,
) {
  fun toMarkdownReport(): String =
    buildString {
      appendLine("### HTTP Security Audit: `$targetUrl`")
      appendLine("- **Status:** `$statusCode` | **Grade:** `$grade` ($score/100)")
      serverBanner?.let { appendLine("- **Server:** `$it`") }
      poweredBy?.let { appendLine("- **X-Powered-By:** `$it`") }
      checks.forEach { c ->
        val mark = if (c.present) "✅" else "❌"
        appendLine("- $mark **${c.header}**: ${c.value ?: c.advice}")
      }
    }
}

data class WebPathFinding(
  val path: String,
  val statusCode: Int,
  val contentLength: Int,
  val note: String,
)

data class SubdomainFinding(
  val fqdn: String,
  val ips: List<String>,
)

data class JwtInspectionResult(
  val isValidStructure: Boolean,
  val headerJson: String,
  val payloadJson: String,
  val algorithm: String,
  val subject: String?,
  val issuer: String?,
  val expiresAtUtc: String?,
  val isExpired: Boolean?,
  val warnings: List<String>,
  val error: String? = null,
)

data class HashMatch(
  val name: String,
  val bitLength: String,
  val securityPosture: String,
  val confidence: String,
)

data class PasswordEntropyResult(
  val length: Int,
  val charsetSize: Int,
  val entropyBits: Double,
  val strengthLabel: String,
  val estimatedResilience: String,
)

data class SecurityCliSnippet(
  val label: String,
  val command: String,
)

object HackingToolsEngine {
  /** Standard RFC / public web hygiene & service discovery endpoints. */
  val standardHygienePaths: List<String> =
    listOf(
      "/robots.txt",
      "/sitemap.xml",
      "/.well-known/security.txt",
      "/.well-known/openid-configuration",
      "/.well-known/jwks.json",
      "/.well-known/change-password",
      "/.well-known/apple-app-site-association",
      "/.well-known/assetlinks.json",
      "/health",
      "/status",
      "/openapi.json",
      "/favicon.ico",
    )

  /** Common public infrastructure DNS prefixes for authorized inventory lookup. */
  val commonSubdomains: List<String> =
    listOf(
      "www",
      "api",
      "mail",
      "webmail",
      "autodiscover",
      "vpn",
      "sso",
      "auth",
      "portal",
      "cdn",
      "docs",
      "status",
      "ns1",
      "ns2",
      "staging",
      "dev",
    )

  fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  fun gradeHeaders(targetUrl: String, statusCode: Int, headers: Map<String, String>): HttpSecurityAuditResult {
    val lowerMap = headers.entries.associate { (k, v) -> k.lowercase() to v }
    val checks = mutableListOf<HeaderCheckItem>()
    var score = 100

    fun checkRequired(name: String, penalty: Int, severity: String, advice: String) {
      val value = lowerMap[name.lowercase()]
      val ok = !value.isNullOrBlank()
      if (!ok) score -= penalty
      checks += HeaderCheckItem(name, ok, value, severity, advice)
    }

    checkRequired("Strict-Transport-Security", 20, "High", "Add HSTS (max-age=31536000; includeSubDomains)")
    checkRequired("Content-Security-Policy", 20, "High", "Add CSP to mitigate XSS and script injection")
    checkRequired("X-Frame-Options", 15, "Medium", "Add DENY or SAMEORIGIN to prevent clickjacking")
    checkRequired("X-Content-Type-Options", 10, "Medium", "Add nosniff to prevent MIME sniffing")
    checkRequired("Referrer-Policy", 10, "Low", "Add strict-origin-when-cross-origin")
    checkRequired("Permissions-Policy", 10, "Low", "Restrict camera, geolocation, microphone APIs")

    val cors = lowerMap["access-control-allow-origin"]
    if (cors?.trim() == "*") {
      score -= 10
      checks += HeaderCheckItem("CORS Policy", false, "*", "Medium", "Wildcard Access-Control-Allow-Origin: * exposes API cross-origin")
    }

    val poweredBy = lowerMap["x-powered-by"]
    if (!poweredBy.isNullOrBlank()) {
      score -= 5
      checks += HeaderCheckItem("Version Disclosure", false, poweredBy, "Low", "Remove X-Powered-By header to reduce stack fingerprinting")
    }

    val finalScore = score.coerceIn(0, 100)
    val grade =
      when {
        finalScore >= 95 -> "A+"
        finalScore >= 85 -> "A"
        finalScore >= 75 -> "B"
        finalScore >= 60 -> "C"
        finalScore >= 45 -> "D"
        else -> "F"
      }

    return HttpSecurityAuditResult(
      targetUrl = targetUrl,
      statusCode = statusCode,
      serverBanner = lowerMap["server"],
      poweredBy = poweredBy,
      grade = grade,
      score = finalScore,
      checks = checks,
    )
  }

  suspend fun auditHttpSecurityHeaders(rawUrl: String, timeoutMs: Int = 5000): HttpSecurityAuditResult =
    withContext(Dispatchers.IO) {
      val urlStr = normalizeUrl(rawUrl)
      if (urlStr.isEmpty()) {
        return@withContext HttpSecurityAuditResult("", 0, null, null, "—", 0, emptyList(), "Enter a target URL")
      }
      try {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          instanceFollowRedirects = true
          connectTimeout = timeoutMs
          readTimeout = timeoutMs
          setRequestProperty("User-Agent", "ITMegaTool-SecAudit/1.5")
        }
        try {
          val code = conn.responseCode
          val flatHeaders = mutableMapOf<String, String>()
          conn.headerFields.forEach { (k, values) ->
            if (k != null && !values.isNullOrEmpty()) {
              flatHeaders[k] = values.joinToString("; ")
            }
          }
          gradeHeaders(urlStr, code, flatHeaders)
        } finally {
          conn.disconnect()
        }
      } catch (e: Exception) {
        HttpSecurityAuditResult(urlStr, 0, null, null, "—", 0, emptyList(), e.message ?: "Request failed")
      }
    }

  suspend fun scanHygienePaths(
    rawBaseUrl: String,
    paths: List<String> = standardHygienePaths,
    timeoutMs: Int = 2500,
    onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
  ): List<WebPathFinding> =
    withContext(Dispatchers.IO) {
      val base = normalizeUrl(rawBaseUrl).trimEnd('/')
      if (base.isEmpty()) return@withContext emptyList()
      val sem = Semaphore(6)
      val lock = Any()
      var done = 0

      coroutineScope {
        paths
          .map { rawPath ->
            async {
              sem.withPermit {
                val cleanPath = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
                val finding =
                  try {
                    val conn = (URL("$base$cleanPath").openConnection() as HttpURLConnection).apply {
                      requestMethod = "GET"
                      instanceFollowRedirects = false
                      connectTimeout = timeoutMs
                      readTimeout = timeoutMs
                      setRequestProperty("User-Agent", "ITMegaTool-SecAudit/1.5")
                    }
                    try {
                      val code = conn.responseCode
                      val len = conn.contentLength.coerceAtLeast(0)
                      if (code in setOf(200, 204, 301, 302, 307, 401, 403)) {
                        val note =
                          when {
                            code == 200 && cleanPath == "/.well-known/security.txt" -> "RFC 9116 Security Policy Present"
                            code == 200 -> "Accessible"
                            code == 401 -> "Auth Required"
                            code == 403 -> "Restricted (403)"
                            else -> "Redirect -> ${conn.getHeaderField("Location") ?: ""}"
                          }
                        WebPathFinding(cleanPath, code, len, note)
                      } else {
                        null
                      }
                    } finally {
                      conn.disconnect()
                    }
                  } catch (_: Exception) {
                    null
                  }
                val count = synchronized(lock) { ++done }
                onProgress(count, paths.size)
                finding
              }
            }
          }
          .awaitAll()
          .filterNotNull()
          .sortedBy { it.statusCode }
      }
    }

  suspend fun enumerateSubdomains(
    domain: String,
    dnsServer: String = "1.1.1.1",
    onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
  ): List<SubdomainFinding> =
    withContext(Dispatchers.IO) {
      val cleanDomain = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/').trimEnd('.')
      if (cleanDomain.isEmpty()) return@withContext emptyList()
      val sem = Semaphore(8)
      val lock = Any()
      var done = 0

      coroutineScope {
        commonSubdomains
          .map { prefix ->
            async {
              sem.withPermit {
                val fqdn = "$prefix.$cleanDomain"
                val res = DnsEngine.lookup(domain = fqdn, recordType = DnsRecordType.A, dnsServer = dnsServer, timeoutMs = 1500)
                val ips = res.answers.map { it.data }.filter { it.isNotBlank() }
                val count = synchronized(lock) { ++done }
                onProgress(count, commonSubdomains.size)
                if (ips.isNotEmpty()) SubdomainFinding(fqdn, ips) else null
              }
            }
          }
          .awaitAll()
          .filterNotNull()
          .sortedBy { it.fqdn }
      }
    }

  /** Decodes and security-audits a JSON Web Token (JWT) completely offline. */
  fun inspectJwt(rawToken: String): JwtInspectionResult {
    val clean = rawToken.trim().removePrefix("Bearer ").trim()
    val parts = clean.split('.')
    if (parts.size !in 2..3) {
      return JwtInspectionResult(false, "", "", "—", null, null, null, null, emptyList(), "Invalid JWT format (expected header.payload.signature)")
    }
    return try {
      val decoder = Base64.getUrlDecoder()
      val headerStr = String(decoder.decode(padBase64Url(parts[0])), Charsets.UTF_8)
      val payloadStr = String(decoder.decode(padBase64Url(parts[1])), Charsets.UTF_8)
      val headerObj = JSONObject(headerStr)
      val payloadObj = JSONObject(payloadStr)

      val alg = headerObj.optString("alg", "unknown")
      val sub = payloadObj.optString("sub").ifBlank { null }
      val iss = payloadObj.optString("iss").ifBlank { null }
      val exp = if (payloadObj.has("exp")) payloadObj.optLong("exp", -1L) else -1L
      val nowSec = Instant.now().epochSecond
      val expUtc = if (exp > 0) Instant.ofEpochSecond(exp).toString() else null
      val isExpired = if (exp > 0) exp < nowSec else null

      val warnings = mutableListOf<String>()
      if (alg.equals("none", ignoreCase = true)) {
        warnings += "CRITICAL: alg=none disables signature verification!"
      }
      if (parts.size < 3 || parts[2].isBlank()) {
        warnings += "CRITICAL: Token has an empty signature segment."
      }
      if (alg.startsWith("HS", ignoreCase = true)) {
        warnings += "Symmetric HMAC ($alg): ensure high-entropy secret & strict algorithm pinning."
      }
      if (exp <= 0) {
        warnings += "No 'exp' claim — token never expires automatically."
      } else if (isExpired == true) {
        warnings += "Token is EXPIRED ($expUtc)."
      }

      JwtInspectionResult(
        isValidStructure = true,
        headerJson = headerObj.toString(2),
        payloadJson = payloadObj.toString(2),
        algorithm = alg,
        subject = sub,
        issuer = iss,
        expiresAtUtc = expUtc,
        isExpired = isExpired,
        warnings = warnings,
      )
    } catch (e: Exception) {
      JwtInspectionResult(false, "", "", "—", null, null, null, null, emptyList(), "Failed to decode JWT: ${e.message}")
    }
  }

  private fun padBase64Url(input: String): String {
    val rem = input.length % 4
    return if (rem == 0) input else input + "=".repeat(4 - rem)
  }

  /** Identifies cryptographic & password hash formats and reports defensive security posture. */
  fun identifyHash(rawHash: String): List<HashMatch> {
    val h = rawHash.trim()
    if (h.isEmpty()) return emptyList()
    val matches = mutableListOf<HashMatch>()

    when {
      h.startsWith("\$2a\$") || h.startsWith("\$2b\$") || h.startsWith("\$2y\$") ->
        matches += HashMatch("bcrypt (Blowfish KDF)", "184-bit salted", "Strong — adaptive password hash (verify cost >= 12)", "High")
      h.startsWith("\$argon2") ->
        matches += HashMatch("Argon2id / Argon2i", "Variable salted", "Recommended — OWASP modern memory-hard password KDF", "High")
      h.startsWith("\$6\$") ->
        matches += HashMatch("Linux SHA-512 crypt (/etc/shadow)", "512-bit salted", "Acceptable — prefer yescrypt or Argon2id for new systems", "High")
      h.startsWith("\$5\$") ->
        matches += HashMatch("Linux SHA-256 crypt (/etc/shadow)", "256-bit salted", "Legacy — upgrade PAM to yescrypt or SHA-512 crypt", "High")
      h.startsWith("\$1\$") ->
        matches += HashMatch("Linux MD5 crypt", "128-bit salted", "Weak / Deprecated — migrate immediately to yescrypt/Argon2id", "High")
      h.startsWith("\$y\$") ->
        matches += HashMatch("Linux yescrypt (/etc/shadow)", "Memory-hard salted", "Strong — modern default on Debian/Ubuntu/RHEL", "High")
      h.startsWith("*") && h.length == 41 && h.substring(1).all { it.isHexChar() } ->
        matches += HashMatch("MySQL 4.1+ (Double SHA-1)", "160-bit unsalted", "Weak / Legacy — migrate accounts to caching_sha2_password", "High")
      h.count { it == '.' } == 2 && h.startsWith("eyJ") ->
        matches += HashMatch("JSON Web Token (JWT)", "Base64URL", "Inspect claims & signature algorithm in JWT Decoder", "High")
      h.all { it.isHexChar() } -> {
        when (h.length) {
          32 -> {
            matches += HashMatch("MD5", "128-bit hex", "Broken — collision-vulnerable; never use for passwords or integrity", "High")
            matches += HashMatch("NTLM (MD4-based)", "128-bit hex", "Weak — legacy Windows auth; enforce Kerberos/AES where possible", "High")
          }
          40 -> {
            matches += HashMatch("SHA-1", "160-bit hex", "Deprecated — collision-vulnerable; replace with SHA-256+", "High")
          }
          64 -> {
            matches += HashMatch("SHA-256", "256-bit hex", "Strong for file/TLS integrity (use Argon2id/bcrypt for passwords)", "High")
            matches += HashMatch("SHA3-256 / BLAKE2s", "256-bit hex", "Strong modern cryptographic digest", "Medium")
          }
          96 -> {
            matches += HashMatch("SHA-384", "384-bit hex", "Strong — CNSA / TLS 1.3 compliant cryptographic digest", "High")
          }
          128 -> {
            matches += HashMatch("SHA-512", "512-bit hex", "Strong for integrity checks (use salted KDF for passwords)", "High")
            matches += HashMatch("SHA3-512 / BLAKE2b", "512-bit hex", "Strong modern 512-bit cryptographic digest", "Medium")
          }
        }
      }
    }

    if (matches.isEmpty()) {
      matches += HashMatch("Unrecognized / Custom Format (${h.length} chars)", "${h.length * 4}-bit est.", "Verify encoding (Base64, salted PHC string, or proprietary KDF)", "Low")
    }
    return matches
  }

  private fun Char.isHexChar(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

  /** Computes password keyspace entropy in bits and offline brute-force resilience estimate. */
  fun analyzePasswordEntropy(password: String): PasswordEntropyResult {
    if (password.isEmpty()) {
      return PasswordEntropyResult(0, 0, 0.0, "Empty", "Instant")
    }
    var charset = 0
    if (password.any { it in 'a'..'z' }) charset += 26
    if (password.any { it in 'A'..'Z' }) charset += 26
    if (password.any { it in '0'..'9' }) charset += 10
    if (password.any { !it.isLetterOrDigit() }) charset += 33
    val safeCharset = charset.coerceAtLeast(1)
    val bits = password.length * log2(safeCharset.toDouble())

    val strength =
      when {
        bits < 36.0 -> "Very Weak"
        bits < 55.0 -> "Weak"
        bits < 75.0 -> "Moderate"
        bits < 100.0 -> "Strong"
        else -> "Very Strong"
      }

    // Worst-case unsalted fast-hash model at 10^10 guesses/sec
    val seconds = 2.0.pow((bits - 1.0).coerceAtMost(200.0)) / 1e10
    val resilience =
      when {
        seconds < 1.0 -> "< 1 second"
        seconds < 60.0 -> "${seconds.toLong()} seconds"
        seconds < 3600.0 -> "${(seconds / 60).toLong()} minutes"
        seconds < 86400.0 -> "${(seconds / 3600).toLong()} hours"
        seconds < 31_536_000.0 -> "${(seconds / 86400).toLong()} days"
        seconds < 31_536_000.0 * 1_000_000.0 -> "${(seconds / 31_536_000.0).toLong()} years"
        else -> "> 1 million years"
      }

    return PasswordEntropyResult(password.length, safeCharset, bits, strength, resilience)
  }

  /** Evaluates a live TLS/SSL certificate & handshake snapshot for security hardening issues. */
  fun auditTlsPosture(cert: TlsCertInfo): List<String> {
    if (cert.error != null) return listOf("Handshake failed: ${cert.error}")
    val findings = mutableListOf<String>()
    val proto = cert.protocol.uppercase()
    if (proto.contains("TLSV1.0") || proto == "TLSV1" || proto.contains("TLSV1.1") || proto.contains("SSLV")) {
      findings += "HIGH: Legacy protocol ($proto) — disable TLS 1.0/1.1 and enforce TLS 1.2 or 1.3."
    }
    val cipher = cert.cipherSuite.uppercase()
    if (listOf("RC4", "DES", "3DES", "NULL", "EXPORT", "MD5", "ANON").any { cipher.contains(it) }) {
      findings += "HIGH: Weak cipher suite negotiated ($cipher)."
    } else if (cipher.contains("CBC")) {
      findings += "MEDIUM: CBC cipher negotiated ($cipher) — prefer AEAD suites (GCM / CHACHA20)."
    }
    when {
      cert.daysRemaining < 0 -> findings += "CRITICAL: Certificate is EXPIRED (${cert.validUntil})."
      cert.daysRemaining <= 30 -> findings += "WARNING: Certificate expires soon (${cert.daysRemaining} days remaining)."
    }
    if (cert.sans.isEmpty()) {
      findings += "INFO: No Subject Alternative Names (SANs) detected on leaf certificate."
    }
    if (findings.isEmpty()) {
      findings += "PASS: Modern TLS posture (${cert.protocol}, ${cert.daysRemaining}d validity remaining)."
    }
    return findings
  }

  /** Defensive security auditing & host hardening CLI reference commands. */
  fun buildSecurityAuditCliSnippets(targetHost: String, port: String): List<SecurityCliSnippet> {
    val cleanHost =
      targetHost
        .trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .ifBlank { "example.com" }
    val cleanPort = port.trim().filter { it.isDigit() }.ifBlank { "443" }
    val cleanUrl = if (cleanPort == "443") "https://$cleanHost" else "https://$cleanHost:$cleanPort"
    return listOf(
      SecurityCliSnippet(
        "OPENSSL TLS HANDSHAKE & CERT",
        "openssl s_client -connect $cleanHost:$cleanPort -servername $cleanHost -brief </dev/null",
      ),
      SecurityCliSnippet(
        "CURL SECURITY HEADERS",
        "curl -sSI $cleanUrl | grep -iE 'strict-transport|content-security|x-frame|x-content-type|referrer|permissions|server'",
      ),
      SecurityCliSnippet(
        "DIG DNSSEC & TXT POLICY",
        "dig +dnssec +short $cleanHost A AAAA TXT && dig +short TXT _dmarc.$cleanHost",
      ),
      SecurityCliSnippet(
        "LINUX LISTENING SOCKETS",
        "ss -tulpn",
      ),
      SecurityCliSnippet(
        "SSHD HARDENING AUDIT",
        "sshd -T | grep -iE 'permitrootlogin|passwordauthentication|pubkeyauthentication|ciphers'",
      ),
      SecurityCliSnippet(
        "UFW FIREWALL RULES",
        "sudo ufw status verbose",
      ),
      SecurityCliSnippet(
        "CERTBOT CERT EXPIRY CHECK",
        "sudo certbot certificates",
      ),
    )
  }
}
