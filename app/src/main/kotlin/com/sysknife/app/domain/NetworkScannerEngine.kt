package com.sysknife.app.domain

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DiscoveredDevice(
  val ip: String,
  val hostname: String?,
  val dnsName: String? = hostname,
  val macAddress: String?,
  val vendor: String?,
  val latencyMs: Long,
  val openPorts: List<Int>,
  val services: List<String>,
  val deviceType: String,
  val suggestedProtocol: RemoteProtocol,
) {
  val bestDnsName: String?
    get() = dnsName?.takeIf { it.isNotBlank() && it != ip } ?: hostname?.takeIf { it.isNotBlank() && it != ip }
}

enum class ScanScopeMode(val label: String) {
  LOCAL("Local Subnet"),
  CIDR("CIDR Block"),
  RANGE("IP Range"),
}

object NetworkScannerEngine {
  private const val MAX_SCAN_HOSTS = 1024

  val discoveryPorts: List<Int> = listOf(22, 23, 53, 80, 135, 443, 445, 3389, 5900, 8080, 8443, 9100)

  private val ouiVendors: Map<String, String> =
    mapOf(
      "00:0C:29" to "VMware",
      "00:50:56" to "VMware",
      "00:15:5D" to "Microsoft Hyper-V",
      "52:54:00" to "QEMU / KVM / Proxmox",
      "08:00:27" to "Oracle VirtualBox",
      "B8:27:EB" to "Raspberry Pi",
      "DC:A6:32" to "Raspberry Pi",
      "E4:5F:01" to "Raspberry Pi",
      "2C:CF:67" to "Raspberry Pi",
      "00:1A:1E" to "Aruba / HPE",
      "00:1B:44" to "Cisco",
      "00:25:9C" to "Cisco-Linksys",
      "F0:9F:C2" to "Ubiquiti",
      "78:8A:20" to "Ubiquiti",
      "24:5A:4C" to "Ubiquiti",
      "D4:CA:6D" to "MikroTik",
      "4C:5E:0C" to "MikroTik",
      "00:11:32" to "Synology",
      "24:5E:BE" to "QNAP",
      "3C:D9:2B" to "HP / HPE",
      "D8:9E:F3" to "Dell",
      "F8:B1:56" to "Dell",
      "54:EE:75" to "Lenovo",
      "3C:22:FB" to "Apple",
      "F0:18:98" to "Apple",
      "A4:83:E7" to "Apple",
      "28:CF:E9" to "Apple",
      "AC:BC:32" to "Apple",
      "34:97:F6" to "ASUS",
      "50:C7:BF" to "TP-Link",
      "C0:25:E9" to "TP-Link",
      "A0:40:A0" to "Netgear",
      "24:0A:C4" to "Espressif IoT",
      "30:AE:A4" to "Espressif IoT",
      "00:17:88" to "Philips Hue",
      "94:9F:3E" to "Sonos",
      "00:80:77" to "Brother Printer",
      "00:1E:8F" to "Canon",
      "3C:5A:B4" to "Google",
      "D8:3A:DD" to "Raspberry Pi",
    )

  fun lookupVendor(mac: String?): String? {
    if (mac.isNullOrBlank()) return null
    val normalized = mac.trim().uppercase().replace('-', ':')
    if (normalized.length < 8) return null
    return ouiVendors[normalized.substring(0, 8)]
  }

  fun expandCidr(cidr: String): List<String> {
    val parts = cidr.trim().split('/')
    if (parts.size != 2) return emptyList()
    val prefix = parts[1].toIntOrNull() ?: return emptyList()
    val info = SubnetCalculator.calculate(parts[0], prefix) ?: return emptyList()
    val start = SubnetCalculator.parseIpv4ToLong(info.firstUsableHost) ?: return emptyList()
    val end = SubnetCalculator.parseIpv4ToLong(info.lastUsableHost) ?: return emptyList()
    return expandLongRange(start, end)
  }

  fun expandIpRange(startIp: String, endIp: String): List<String> {
    val start = SubnetCalculator.parseIpv4ToLong(startIp) ?: return emptyList()
    val end = SubnetCalculator.parseIpv4ToLong(endIp) ?: return emptyList()
    if (end < start) return emptyList()
    return expandLongRange(start, end)
  }

  private fun expandLongRange(start: Long, end: Long): List<String> {
    val count = ((end - start) + 1L).coerceAtMost(MAX_SCAN_HOSTS.toLong()).toInt()
    return List(count) { idx -> SubnetCalculator.longToIpv4(start + idx.toLong()) }
  }

  fun inferDeviceTypeAndProtocol(openPorts: List<Int>, vendor: String?): Pair<String, RemoteProtocol> {
    val portSet = openPorts.toSet()
    return when {
      9100 in portSet || vendor?.contains("Printer", true) == true || vendor == "Canon" ->
        "Network Printer" to RemoteProtocol.WEB_ADMIN
      3389 in portSet ->
        "Windows / RDP Host" to RemoteProtocol.RDP
      445 in portSet && 22 in portSet ->
        "NAS / File Server" to RemoteProtocol.SSH
      445 in portSet && 135 in portSet ->
        "Windows Workstation / Server" to RemoteProtocol.SMB
      445 in portSet ->
        "SMB / File Server" to RemoteProtocol.SMB
      22 in portSet && (80 in portSet || 443 in portSet || 8443 in portSet) ->
        "Linux Server / Appliance" to RemoteProtocol.SSH
      22 in portSet ->
        "Linux / SSH Host" to RemoteProtocol.SSH
      23 in portSet ->
        "Network Switch / Router" to RemoteProtocol.TELNET
      5900 in portSet ->
        "VNC Desktop / KVM" to RemoteProtocol.VNC
      53 in portSet && (80 in portSet || 443 in portSet) ->
        "Gateway / Router" to RemoteProtocol.WEB_ADMIN
      80 in portSet || 443 in portSet || 8080 in portSet || 8443 in portSet ->
        "Web Device / IoT" to RemoteProtocol.WEB_ADMIN
      else ->
        (vendor?.let { "$it Device" } ?: "Network Host") to RemoteProtocol.SSH
    }
  }

  fun readArpTable(): Map<String, String> {
    val map = mutableMapOf<String, String>()
    try {
      val arpFile = File("/proc/net/arp")
      if (!arpFile.canRead()) return map
      arpFile.forEachLine { line ->
        val cols = line.trim().split(Regex("\\s+"))
        if (cols.size >= 4 && cols[0] != "IP") {
          val ip = cols[0]
          val mac = cols[3].uppercase()
          if (mac != "00:00:00:00:00:00" && mac.contains(':')) {
            map[ip] = mac
          }
        }
      }
    } catch (_: Exception) {
    }
    return map
  }

  /**
   * Resolves a device's DNS name using:
   * 1) Direct RFC 1035 PTR query against the local/router/AD DNS servers (catches internal LAN & AD hostnames)
   * 2) Fallback to Android/JVM reverse lookup (`InetAddress.canonicalHostName`)
   */
  suspend fun resolveDeviceDnsName(ip: String, dnsServers: List<String>): String? {
    for (server in dnsServers.take(2)) {
      try {
        val ptrResult = DnsEngine.lookup(domain = ip, recordType = DnsRecordType.PTR, dnsServer = server, timeoutMs = 700)
        val ptr = ptrResult.answers.firstOrNull()?.data?.trim()?.trimEnd('.')
        if (!ptr.isNullOrBlank() && ptr != ip) {
          return ptr
        }
      } catch (_: Exception) {
      }
    }
    return try {
      val resolved = InetAddress.getByName(ip).canonicalHostName.trim().trimEnd('.')
      if (resolved.isNotBlank() && resolved != ip) resolved else null
    } catch (_: Exception) {
      null
    }
  }

  suspend fun scanScope(
    targets: List<String>,
    timeoutMs: Int = 450,
    concurrency: Int = 40,
    dnsServers: List<String> = emptyList(),
    onProgress: (scanned: Int, total: Int, found: DiscoveredDevice?) -> Unit,
  ): List<DiscoveredDevice> =
    withContext(Dispatchers.IO) {
      val semaphore = Semaphore(concurrency.coerceIn(4, 96))
      val lock = Any()
      var scanned = 0
      val foundDevices = mutableListOf<DiscoveredDevice>()

      coroutineScope {
        targets
          .map { ip ->
            async {
              semaphore.withPermit {
                val device = probeHost(ip, timeoutMs, dnsServers)
                val progressCount =
                  synchronized(lock) {
                    scanned++
                    if (device != null) foundDevices += device
                    scanned
                  }
                onProgress(progressCount, targets.size, device)
              }
            }
          }
          .awaitAll()
      }

      val arpTable = readArpTable()
      foundDevices
        .map { dev ->
          val mac = dev.macAddress ?: arpTable[dev.ip]
          val vendor = dev.vendor ?: lookupVendor(mac)
          val (type, proto) = inferDeviceTypeAndProtocol(dev.openPorts, vendor)
          dev.copy(macAddress = mac, vendor = vendor, deviceType = type, suggestedProtocol = proto)
        }
        .sortedBy { SubnetCalculator.parseIpv4ToLong(it.ip) ?: Long.MAX_VALUE }
    }

  private suspend fun probeHost(ip: String, timeoutMs: Int, dnsServers: List<String>): DiscoveredDevice? {
    val start = System.currentTimeMillis()
    var reachable = false
    var firstLatency = 0L

    try {
      val addr = InetAddress.getByName(ip)
      if (addr.isReachable(timeoutMs)) {
        reachable = true
        firstLatency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
      }
    } catch (_: Exception) {
    }

    val openPorts = mutableListOf<Int>()
    val probePorts = if (reachable) discoveryPorts else listOf(22, 80, 443, 445, 3389, 8080)
    for (port in probePorts) {
      val pStart = System.currentTimeMillis()
      try {
        Socket().use { socket ->
          socket.connect(InetSocketAddress(ip, port), (timeoutMs / 2).coerceAtLeast(150))
          openPorts += port
          if (!reachable) {
            reachable = true
            firstLatency = (System.currentTimeMillis() - pStart).coerceAtLeast(1L)
          }
        }
      } catch (_: Exception) {
      }
    }

    if (!reachable) return null

    if (probePorts.size < discoveryPorts.size) {
      for (port in discoveryPorts) {
        if (port in probePorts) continue
        try {
          Socket().use { socket ->
            socket.connect(InetSocketAddress(ip, port), (timeoutMs / 2).coerceAtLeast(150))
            openPorts += port
          }
        } catch (_: Exception) {
        }
      }
    }

    val dnsName = resolveDeviceDnsName(ip, dnsServers)
    val sortedPorts = openPorts.distinct().sorted()
    val services = sortedPorts.map { PortScannerEngine.serviceMap[it] ?: "Port $it" }
    val (deviceType, suggestedProtocol) = inferDeviceTypeAndProtocol(sortedPorts, null)

    return DiscoveredDevice(
      ip = ip,
      hostname = dnsName,
      dnsName = dnsName,
      macAddress = null,
      vendor = null,
      latencyMs = firstLatency,
      openPorts = sortedPorts,
      services = services,
      deviceType = deviceType,
      suggestedProtocol = suggestedProtocol,
    )
  }

  fun exportCsv(scopeLabel: String, devices: List<DiscoveredDevice>): String =
    buildString {
      appendLine("Scope,IP,DNSName,MAC,Vendor,DeviceType,LatencyMs,OpenPorts,Services")
      for (d in devices) {
        val cols =
          listOf(
            scopeLabel,
            d.ip,
            d.bestDnsName ?: "",
            d.macAddress ?: "",
            d.vendor ?: "",
            d.deviceType,
            d.latencyMs.toString(),
            d.openPorts.joinToString(";"),
            d.services.joinToString(";"),
          ).map { csvEscape(it) }
        appendLine(cols.joinToString(","))
      }
    }

  fun exportJson(scopeLabel: String, devices: List<DiscoveredDevice>): String {
    val root =
      JSONObject().apply {
        put("tool", "ITMegaTool Network Scanner")
        put("scope", scopeLabel)
        put("scannedAtUtc", Instant.now().toString())
        put("deviceCount", devices.size)
        val arr = JSONArray()
        for (d in devices) {
          arr.put(
            JSONObject().apply {
              put("ip", d.ip)
              put("dnsName", d.bestDnsName ?: JSONObject.NULL)
              put("hostname", d.bestDnsName ?: JSONObject.NULL)
              put("macAddress", d.macAddress ?: JSONObject.NULL)
              put("vendor", d.vendor ?: JSONObject.NULL)
              put("deviceType", d.deviceType)
              put("latencyMs", d.latencyMs)
              put("openPorts", JSONArray(d.openPorts))
              put("services", JSONArray(d.services))
              put("suggestedProtocol", d.suggestedProtocol.label)
            },
          )
        }
        put("devices", arr)
      }
    return root.toString(2)
  }

  fun exportMarkdown(scopeLabel: String, devices: List<DiscoveredDevice>): String =
    buildString {
      appendLine("### ITMegaTool Network Scan Report (`$scopeLabel`)")
      appendLine("- **Devices Discovered:** ${devices.size}")
      appendLine()
      appendLine("| IP | DNS Name | MAC / Vendor | Type | Latency | Open Ports |")
      appendLine("| --- | --- | --- | --- | --- | --- |")
      for (d in devices) {
        val macVendor = listOfNotNull(d.macAddress, d.vendor).joinToString(" • ").ifBlank { "—" }
        val ports =
          if (d.openPorts.isEmpty()) "—" else d.openPorts.joinToString(", ") { "$it (${PortScannerEngine.serviceMap[it] ?: "?"})" }
        appendLine("| `${d.ip}` | ${d.bestDnsName ?: "—"} | $macVendor | ${d.deviceType} | ${d.latencyMs} ms | $ports |")
      }
    }

  private fun csvEscape(value: String): String {
    val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
  }
}
