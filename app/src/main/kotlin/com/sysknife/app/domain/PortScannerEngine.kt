package com.sysknife.app.domain

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class PortScanResult(
  val port: Int,
  val serviceName: String,
  val latencyMs: Long,
)

data class PortScanPreset(
  val name: String,
  val ports: List<Int>,
)

object PortScannerEngine {
  val serviceMap: Map<Int, String> =
    mapOf(
      20 to "FTP-Data",
      21 to "FTP",
      22 to "SSH",
      23 to "Telnet",
      25 to "SMTP",
      53 to "DNS",
      67 to "DHCP",
      80 to "HTTP",
      110 to "POP3",
      123 to "NTP",
      135 to "MSRPC",
      139 to "NetBIOS",
      143 to "IMAP",
      161 to "SNMP",
      389 to "LDAP",
      443 to "HTTPS",
      445 to "SMB",
      465 to "SMTPS",
      514 to "Syslog",
      587 to "SMTP-Sub",
      636 to "LDAPS",
      993 to "IMAPS",
      995 to "POP3S",
      1433 to "MSSQL",
      1521 to "Oracle",
      2049 to "NFS",
      2375 to "Docker",
      3000 to "Dev-HTTP",
      3306 to "MySQL",
      3389 to "RDP",
      5000 to "UPnP/API",
      5432 to "PostgreSQL",
      5900 to "VNC",
      6379 to "Redis",
      6443 to "K8s-API",
      8000 to "HTTP-Alt",
      8080 to "HTTP-Proxy",
      8443 to "HTTPS-Alt",
      9090 to "Prometheus",
      9200 to "Elasticsearch",
      27017 to "MongoDB",
    )

  val presets: List<PortScanPreset> =
    listOf(
      PortScanPreset(
        "Common IT",
        listOf(21, 22, 23, 25, 53, 80, 110, 143, 443, 445, 587, 993, 3306, 3389, 5432, 6379, 8080, 8443),
      ),
      PortScanPreset("Web & Proxy", listOf(80, 443, 3000, 5000, 8000, 8080, 8443, 9090)),
      PortScanPreset("Databases", listOf(1433, 1521, 3306, 5432, 6379, 9200, 27017)),
      PortScanPreset("Remote Admin", listOf(22, 23, 389, 445, 636, 2375, 3389, 5900, 6443)),
    )

  fun parsePortList(spec: String): List<Int> {
    val ports = linkedSetOf<Int>()
    for (token in spec.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }) {
      if ('-' in token) {
        val bounds = token.split('-')
        if (bounds.size == 2) {
          val start = bounds[0].toIntOrNull()
          val end = bounds[1].toIntOrNull()
          if (start != null && end != null && start in 1..65535 && end in 1..65535 && start <= end) {
            val cappedEnd = (end).coerceAtMost(start + 1023) // guard UI against accidental 1-65535 freeze
            for (p in start..cappedEnd) ports += p
          }
        }
      } else {
        val port = token.toIntOrNull()
        if (port != null && port in 1..65535) {
          ports += port
        }
      }
    }
    return ports.toList()
  }

  suspend fun scanPorts(
    host: String,
    ports: List<Int>,
    timeoutMs: Int = 600,
    concurrency: Int = 32,
    onProgress: (scanned: Int, total: Int, openFound: PortScanResult?) -> Unit,
  ): List<PortScanResult> =
    withContext(Dispatchers.IO) {
      val semaphore = Semaphore(concurrency)
      var scanned = 0
      val lock = Any()
      val openPorts = mutableListOf<PortScanResult>()

      coroutineScope {
        ports
          .map { port ->
            async {
              semaphore.withPermit {
                val result = probeTcpPort(host.trim(), port, timeoutMs)
                val currentScanned =
                  synchronized(lock) {
                    scanned++
                    if (result != null) openPorts += result
                    scanned
                  }
                onProgress(currentScanned, ports.size, result)
              }
            }
          }
          .awaitAll()
      }

      openPorts.sortedBy { it.port }
    }

  private fun probeTcpPort(host: String, port: Int, timeoutMs: Int): PortScanResult? {
    val start = System.currentTimeMillis()
    return try {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), timeoutMs)
        val elapsed = System.currentTimeMillis() - start
        PortScanResult(
          port = port,
          serviceName = serviceMap[port] ?: "Unknown",
          latencyMs = elapsed,
        )
      }
    } catch (_: Exception) {
      null
    }
  }

  fun toMarkdownReport(host: String, scannedCount: Int, openPorts: List<PortScanResult>): String =
    buildString {
      appendLine("### TCP Port Scan: `$host`")
      appendLine("- **Ports Scanned:** $scannedCount | **Open Ports:** ${openPorts.size}")
      if (openPorts.isEmpty()) {
        appendLine("- No open TCP ports found in selected range.")
      } else {
        openPorts.forEach {
          appendLine("- `${it.port}/tcp` — ${it.serviceName} (${it.latencyMs} ms)")
        }
      }
    }
}
