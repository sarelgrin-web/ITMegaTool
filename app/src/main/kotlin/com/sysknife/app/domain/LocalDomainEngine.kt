package com.sysknife.app.domain

import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class DomainSrvEntry(
  val serviceLabel: String,
  val queryName: String,
  val records: List<String>,
  val status: String,
)

data class DcPortCheck(
  val port: Int,
  val service: String,
  val isSecure: Boolean,
  val reachable: Boolean,
  val latencyMs: Long?,
)

data class TlsCertInfo(
  val host: String,
  val port: Int,
  val protocol: String,
  val cipherSuite: String,
  val subject: String,
  val issuer: String,
  val validFrom: String,
  val validUntil: String,
  val daysRemaining: Long,
  val sans: List<String>,
  val sha256Fingerprint: String,
  val error: String? = null,
) {
  fun toMarkdownReport(): String =
    """
    |### TLS Certificate Report: `$host:$port`
    |- **Protocol / Cipher:** `$protocol` / `$cipherSuite`
    |- **Subject:** `$subject`
    |- **Issuer:** `$issuer`
    |- **Validity:** $validFrom → $validUntil ($daysRemaining days remaining)
    |- **SHA-256 Fingerprint:** `$sha256Fingerprint`
    """.trimMargin()
}

data class DomainCliCommand(
  val label: String,
  val command: String,
)

object LocalDomainEngine {
  val dcCriticalPorts: List<Triple<Int, String, Boolean>> =
    listOf(
      Triple(53, "DNS", false),
      Triple(88, "Kerberos", true),
      Triple(135, "RPC Endpoint Mapper", false),
      Triple(389, "LDAP", false),
      Triple(445, "SMB / SYSVOL", true),
      Triple(464, "Kerberos Password", true),
      Triple(636, "LDAPS (LDAP over TLS)", true),
      Triple(3268, "Global Catalog", false),
      Triple(3269, "Global Catalog SSL", true),
      Triple(5985, "WinRM HTTP", false),
      Triple(5986, "WinRM HTTPS", true),
    )

  fun buildAdSrvQueries(domain: String): List<Pair<String, String>> {
    val clean = domain.trim().trimEnd('.')
    return listOf(
      "Domain Controllers (LDAP)" to "_ldap._tcp.dc._msdcs.$clean",
      "Kerberos KDC" to "_kerberos._tcp.$clean",
      "Global Catalog" to "_gc._tcp.$clean",
      "Kerberos Password" to "_kpasswd._tcp.$clean",
    )
  }

  /** Converts a dotted domain like `corp.contoso.local` to LDAP Base DN `DC=corp,DC=contoso,DC=local`. */
  fun domainToBaseDn(domain: String): String =
    domain
      .trim()
      .trimEnd('.')
      .split('.')
      .filter { it.isNotBlank() }
      .joinToString(",") { "DC=$it" }

  suspend fun discoverDomainSrv(domain: String, dnsServer: String): List<DomainSrvEntry> =
    withContext(Dispatchers.IO) {
      coroutineScope {
        buildAdSrvQueries(domain)
          .map { (label, fqdn) ->
            async {
              val res = DnsEngine.lookup(domain = fqdn, recordType = DnsRecordType.SRV, dnsServer = dnsServer)
              DomainSrvEntry(
                serviceLabel = label,
                queryName = fqdn,
                records = res.answers.map { it.data },
                status = res.error ?: res.rcodeName,
              )
            }
          }
          .awaitAll()
      }
    }

  suspend fun checkDomainControllerPorts(host: String, timeoutMs: Int = 900): List<DcPortCheck> =
    withContext(Dispatchers.IO) {
      val cleanHost = host.trim()
      coroutineScope {
        dcCriticalPorts
          .map { (port, service, secure) ->
            async {
              val start = System.currentTimeMillis()
              try {
                Socket().use { socket ->
                  socket.connect(InetSocketAddress(cleanHost, port), timeoutMs)
                  DcPortCheck(port, service, secure, true, (System.currentTimeMillis() - start).coerceAtLeast(1L))
                }
              } catch (_: Exception) {
                DcPortCheck(port, service, secure, false, null)
              }
            }
          }
          .awaitAll()
      }
    }

  /**
   * Performs a live TLS handshake against LDAPS (636), GC-SSL (3269), WinRM-HTTPS (5986), or HTTPS (443)
   * and extracts full certificate metadata & SHA-256 fingerprint (even for internal/self-signed enterprise CAs).
   */
  suspend fun inspectTlsCertificate(host: String, port: Int = 636, timeoutMs: Int = 4000): TlsCertInfo =
    withContext(Dispatchers.IO) {
      val cleanHost = host.trim()
      try {
        val trustAll =
          arrayOf<TrustManager>(
            object : X509TrustManager {
              override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
              override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
              override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            },
          )
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAll, SecureRandom())
        val socket = sslContext.socketFactory.createSocket() as SSLSocket
        socket.use { tls ->
          tls.connect(InetSocketAddress(cleanHost, port), timeoutMs)
          tls.soTimeout = timeoutMs
          tls.startHandshake()
          val session = tls.session
          val cert = session.peerCertificates.firstOrNull() as? X509Certificate
            ?: throw IllegalStateException("No X.509 certificate returned")

          val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
          val daysLeft = ((cert.notAfter.time - Date().time) / (1000L * 60 * 60 * 24))
          val sans =
            try {
              cert.subjectAlternativeNames?.mapNotNull { it.getOrNull(1)?.toString() } ?: emptyList()
            } catch (_: Exception) {
              emptyList()
            }
          val sha256 =
            MessageDigest
              .getInstance("SHA-256")
              .digest(cert.encoded)
              .joinToString(":") { "%02X".format(it.toInt() and 0xFF) }

          TlsCertInfo(
            host = cleanHost,
            port = port,
            protocol = session.protocol ?: "TLS",
            cipherSuite = session.cipherSuite ?: "Unknown",
            subject = cert.subjectX500Principal.name,
            issuer = cert.issuerX500Principal.name,
            validFrom = fmt.format(cert.notBefore),
            validUntil = fmt.format(cert.notAfter),
            daysRemaining = daysLeft,
            sans = sans,
            sha256Fingerprint = sha256,
          )
        }
      } catch (e: Exception) {
        TlsCertInfo(
          host = cleanHost,
          port = port,
          protocol = "—",
          cipherSuite = "—",
          subject = "—",
          issuer = "—",
          validFrom = "—",
          validUntil = "—",
          daysRemaining = 0,
          sans = emptyList(),
          sha256Fingerprint = "",
          error = e.message ?: "TLS handshake failed",
        )
      }
    }

  fun buildAdminCommands(domain: String, dcHost: String): List<DomainCliCommand> {
    val cleanDomain = domain.trim().ifBlank { "corp.local" }
    val cleanDc = dcHost.trim().ifBlank { "dc01.$cleanDomain" }
    val baseDn = domainToBaseDn(cleanDomain)
    return listOf(
      DomainCliCommand("LOCATE DOMAIN CONTROLLERS", "nltest /dclist:$cleanDomain"),
      DomainCliCommand("DC HEALTH CHECK", "dcdiag /s:$cleanDc /test:DNS /test:Connectivity"),
      DomainCliCommand("AD REPLICATION SUMMARY", "repadmin /replsummary"),
      DomainCliCommand("POWERSHELL AD DOMAIN INFO", "Get-ADDomainController -Discover -DomainName $cleanDomain"),
      DomainCliCommand("VERIFY SECURE CHANNEL", "Test-ComputerSecureChannel -Verbose"),
      DomainCliCommand("LDAPS ROOTDSE QUERY (LINUX)", "ldapsearch -H ldaps://$cleanDc:636 -x -b \"$baseDn\" -s base"),
      DomainCliCommand("LINUX SSSD / REALMD DISCOVER", "realm discover $cleanDomain"),
    )
  }
}
