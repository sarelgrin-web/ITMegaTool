package com.sysknife.app.domain

import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class RemoteSecurityMode(
  val label: String,
  val badge: String,
) {
  STANDARD("Standard / Password", "Standard"),
  SSH_KEY("SSH Private Key (PEM)", "SSH Key"),
  TLS("TLS / Certificate", "TLS"),
  RDP_NLA_TLS("RDP NLA + TLS Enforced", "NLA + TLS"),
  ;

  companion object {
    fun fromName(name: String?): RemoteSecurityMode =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: STANDARD

    fun availableFor(protocol: RemoteProtocol): List<RemoteSecurityMode> =
      when (protocol) {
        RemoteProtocol.SSH, RemoteProtocol.SFTP -> listOf(STANDARD, SSH_KEY)
        RemoteProtocol.RDP -> listOf(RDP_NLA_TLS, STANDARD)
        RemoteProtocol.TELNET -> listOf(STANDARD, TLS)
        RemoteProtocol.VNC -> listOf(STANDARD, TLS)
        RemoteProtocol.WINRM -> listOf(TLS, STANDARD)
        RemoteProtocol.WEB_ADMIN -> listOf(TLS, STANDARD)
        RemoteProtocol.SMB -> listOf(TLS, STANDARD)
      }

    fun defaultFor(protocol: RemoteProtocol): RemoteSecurityMode =
      when (protocol) {
        RemoteProtocol.RDP -> RDP_NLA_TLS
        RemoteProtocol.WEB_ADMIN, RemoteProtocol.WINRM -> TLS
        else -> STANDARD
      }
  }
}

enum class RemoteProtocol(
  val label: String,
  val defaultPort: Int,
  val securePort: Int,
  val supportsBuiltInConsole: Boolean,
  val description: String,
) {
  SSH("SSH", 22, 22, true, "Secure Shell — password or private key + host-key pin"),
  RDP("RDP", 3389, 3389, false, "Remote Desktop — NLA + TLS launcher & .rdp profile"),
  TELNET("Telnet", 23, 992, true, "Telnet / Raw TCP — optional Telnet over TLS (992)"),
  VNC("VNC", 5900, 5900, false, "Virtual Network Computing — optional VeNCrypt TLS"),
  SFTP("SFTP", 22, 22, false, "SSH File Transfer — password or private key"),
  SMB("SMB", 445, 445, false, "Windows / NAS File Share — SMBv3 encryption ready"),
  WINRM("WinRM", 5985, 5986, false, "Windows Remote Management — HTTP (5985) or HTTPS (5986)"),
  WEB_ADMIN("Web Admin", 80, 443, false, "HTTPS Admin Console (Proxmox, ESXi, Firewall, iLO)"),
  ;

  fun recommendedPort(securityMode: RemoteSecurityMode): Int =
    when {
      securityMode == RemoteSecurityMode.TLS -> securePort
      this == WEB_ADMIN -> 443
      else -> defaultPort
    }

  companion object {
    fun fromName(name: String?): RemoteProtocol =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SSH
  }
}

data class SavedHost(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val address: String,
  val protocol: RemoteProtocol = RemoteProtocol.SSH,
  val port: Int = protocol.recommendedPort(RemoteSecurityMode.defaultFor(protocol)),
  val username: String = "",
  val group: String = "General",
  val notes: String = "",
  val isFavorite: Boolean = false,
  val securityMode: RemoteSecurityMode = RemoteSecurityMode.defaultFor(protocol),
  val privateKeyPem: String = "",
  val pinnedFingerprint: String = "",
  val strictCertVerify: Boolean = true,
) {
  val isSecureConfigured: Boolean
    get() =
      securityMode != RemoteSecurityMode.STANDARD ||
        privateKeyPem.isNotBlank() ||
        pinnedFingerprint.isNotBlank() ||
        protocol == RemoteProtocol.SSH ||
        protocol == RemoteProtocol.SFTP

  val securityBadgeLabel: String
    get() =
      buildString {
        append(securityMode.badge)
        if (pinnedFingerprint.isNotBlank()) append(" • Pinned")
      }

  fun toCliCommand(): String {
    val userPrefix = if (username.isNotBlank()) "${username.trim()}@" else ""
    return when (protocol) {
      RemoteProtocol.SSH -> {
        val keyFlag = if (securityMode == RemoteSecurityMode.SSH_KEY) "-i ~/.ssh/id_ed25519 " else ""
        val portFlag = if (port != 22) "-p $port " else ""
        "ssh $keyFlag$portFlag$userPrefix$address".trim()
      }
      RemoteProtocol.TELNET ->
        if (securityMode == RemoteSecurityMode.TLS) {
          "openssl s_client -connect $address:$port -quiet"
        } else {
          "telnet $address $port"
        }
      RemoteProtocol.RDP -> {
        val nla = if (securityMode == RemoteSecurityMode.RDP_NLA_TLS) " /sec:nla /cert:tofu" else ""
        if (username.isNotBlank()) "xfreerdp /v:$address:$port /u:$username$nla"
        else "mstsc /v:$address:$port"
      }
      RemoteProtocol.VNC ->
        if (securityMode == RemoteSecurityMode.TLS) "vncviewer -SecurityTypes=TLSVnc,X509Vnc $address:$port"
        else "vncviewer $address:$port"
      RemoteProtocol.SFTP -> {
        val keyFlag = if (securityMode == RemoteSecurityMode.SSH_KEY) "-i ~/.ssh/id_ed25519 " else ""
        val portFlag = if (port != 22) "-P $port " else ""
        "sftp $keyFlag$portFlag$userPrefix$address".trim()
      }
      RemoteProtocol.SMB ->
        if (securityMode == RemoteSecurityMode.TLS) "smbclient //$address/share --option='client smb encrypt=required'"
        else "\\\\$address\\"
      RemoteProtocol.WINRM -> {
        val sslFlag = if (securityMode == RemoteSecurityMode.TLS) " -UseSSL" else ""
        val credFlag = if (username.isNotBlank()) " -Credential $username" else ""
        "Enter-PSSession -ComputerName $address -Port $port$sslFlag$credFlag"
      }
      RemoteProtocol.WEB_ADMIN -> {
        val scheme = if (securityMode == RemoteSecurityMode.TLS) "https" else "http"
        val defaultP = if (scheme == "https") 443 else 80
        if (port == defaultP) "$scheme://$address" else "$scheme://$address:$port"
      }
    }
  }

  fun toLaunchUri(): String {
    val encodedAddr = URLEncoder.encode("$address:$port", Charsets.UTF_8.name())
    val encodedUser = URLEncoder.encode(username.trim(), Charsets.UTF_8.name())
    return when (protocol) {
      RemoteProtocol.RDP -> {
        val base = "rdp://full%20address=s:$encodedAddr"
        val withUser = if (username.isNotBlank()) "$base&username=s:$encodedUser" else base
        if (securityMode == RemoteSecurityMode.RDP_NLA_TLS) {
          "$withUser&enablecredsspsupport=i:1&authentication%20level=i:2"
        } else {
          withUser
        }
      }
      RemoteProtocol.SSH -> {
        val userPart = if (username.isNotBlank()) "$encodedUser@" else ""
        "ssh://$userPart$address:$port"
      }
      RemoteProtocol.TELNET ->
        if (securityMode == RemoteSecurityMode.TLS) "telnets://$address:$port" else "telnet://$address:$port"
      RemoteProtocol.VNC -> "vnc://$address:$port"
      RemoteProtocol.SFTP -> {
        val userPart = if (username.isNotBlank()) "$encodedUser@" else ""
        "sftp://$userPart$address:$port"
      }
      RemoteProtocol.SMB -> "smb://$address/"
      RemoteProtocol.WINRM -> {
        val scheme = if (securityMode == RemoteSecurityMode.TLS) "https" else "http"
        "$scheme://$address:$port/wsman"
      }
      RemoteProtocol.WEB_ADMIN -> {
        val scheme = if (securityMode == RemoteSecurityMode.TLS) "https" else "http"
        "$scheme://$address:$port"
      }
    }
  }

  fun toRdpFileContent(): String =
    buildString {
      appendLine("full address:s:$address:$port")
      if (username.isNotBlank()) appendLine("username:s:$username")
      appendLine("prompt for credentials:i:1")
      if (securityMode == RemoteSecurityMode.RDP_NLA_TLS) {
        appendLine("enablecredsspsupport:i:1")
        appendLine("authentication level:i:2")
        appendLine("negotiate security layer:i:1")
      } else {
        appendLine("enablecredsspsupport:i:0")
        appendLine("authentication level:i:0")
      }
      appendLine("administrative session:i:0")
      appendLine("screen mode id:i:2")
      appendLine("use multimon:i:0")
      appendLine("compression:i:1")
    }
}

data class RemoteProbeResult(
  val reachable: Boolean,
  val latencyMs: Long,
  val banner: String? = null,
  val error: String? = null,
)

object RemoteProbeEngine {
  suspend fun probe(address: String, port: Int, timeoutMs: Int = 1500): RemoteProbeResult =
    withContext(Dispatchers.IO) {
      val cleanHost = address.trim()
      if (cleanHost.isEmpty()) {
        return@withContext RemoteProbeResult(false, 0, error = "Empty host")
      }
      val start = System.currentTimeMillis()
      try {
        Socket().use { socket ->
          socket.connect(InetSocketAddress(cleanHost, port), timeoutMs)
          val elapsed = System.currentTimeMillis() - start
          socket.soTimeout = 450
          val banner =
            try {
              val buf = ByteArray(256)
              val read = socket.getInputStream().read(buf)
              if (read > 0) {
                String(buf, 0, read, Charsets.UTF_8)
                  .replace(Regex("[^\\x20-\\x7E]"), "")
                  .trim()
                  .take(80)
                  .ifBlank { null }
              } else {
                null
              }
            } catch (_: Exception) {
              null
            }
          RemoteProbeResult(reachable = true, latencyMs = elapsed, banner = banner)
        }
      } catch (e: Exception) {
        val elapsed = System.currentTimeMillis() - start
        RemoteProbeResult(reachable = false, latencyMs = elapsed, error = e.message ?: "Unreachable")
      }
    }
}
