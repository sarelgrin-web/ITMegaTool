package com.sysknife.app.domain

data class SubnetInfo(
  val inputIp: String,
  val prefixLength: Int,
  val networkAddress: String,
  val broadcastAddress: String,
  val subnetMask: String,
  val wildcardMask: String,
  val firstUsableHost: String,
  val lastUsableHost: String,
  val totalAddresses: Long,
  val usableHosts: Long,
  val ipClass: String,
  val addressScope: String,
  val binaryIp: String,
  val binaryMask: String,
) {
  val cidrNotation: String
    get() = "$networkAddress/$prefixLength"

  fun toMarkdownSummary(): String =
    """
    |### IPv4 Subnet Summary (`$cidrNotation`)
    |- **Input IP:** `$inputIp/$prefixLength`
    |- **Network:** `$networkAddress`
    |- **Broadcast:** `$broadcastAddress`
    |- **Subnet Mask:** `$subnetMask`
    |- **Wildcard Mask:** `$wildcardMask`
    |- **Usable Range:** `$firstUsableHost` – `$lastUsableHost`
    |- **Usable Hosts:** `$usableHosts` (Total: `$totalAddresses`)
    |- **Class / Scope:** $ipClass ($addressScope)
    """.trimMargin()
}

object SubnetCalculator {
  fun parseIpv4ToLong(ip: String): Long? {
    val parts = ip.trim().split('.')
    if (parts.size != 4) return null
    var result = 0L
    for (part in parts) {
      if (part.isEmpty() || part.length > 3) return null
      val octet = part.toIntOrNull() ?: return null
      if (octet !in 0..255) return null
      result = (result shl 8) or octet.toLong()
    }
    return result
  }

  fun longToIpv4(value: Long): String {
    val a = (value ushr 24) and 0xFF
    val b = (value ushr 16) and 0xFF
    val c = (value ushr 8) and 0xFF
    val d = value and 0xFF
    return "$a.$b.$c.$d"
  }

  fun longToBinaryDotted(value: Long): String {
    val octets =
      listOf(
        (value ushr 24) and 0xFF,
        (value ushr 16) and 0xFF,
        (value ushr 8) and 0xFF,
        value and 0xFF,
      )
    return octets.joinToString(".") { it.toString(2).padStart(8, '0') }
  }

  fun calculate(ip: String, prefixLength: Int): SubnetInfo? {
    if (prefixLength !in 0..32) return null
    val ipLong = parseIpv4ToLong(ip) ?: return null

    val maskLong =
      if (prefixLength == 0) {
        0L
      } else {
        (0xFFFFFFFFL shl (32 - prefixLength)) and 0xFFFFFFFFL
      }
    val wildcardLong = maskLong.inv() and 0xFFFFFFFFL
    val networkLong = ipLong and maskLong
    val broadcastLong = networkLong or wildcardLong

    val totalAddresses = 1L shl (32 - prefixLength)
    val usableHosts =
      when (prefixLength) {
        32 -> 1L
        31 -> 2L // RFC 3021 point-to-point links
        else -> (totalAddresses - 2L).coerceAtLeast(0L)
      }

    val firstUsable =
      when (prefixLength) {
        32, 31 -> networkLong
        else -> networkLong + 1L
      }
    val lastUsable =
      when (prefixLength) {
        32, 31 -> broadcastLong
        else -> broadcastLong - 1L
      }

    val firstOctet = ((ipLong ushr 24) and 0xFF).toInt()
    val secondOctet = ((ipLong ushr 16) and 0xFF).toInt()

    val ipClass =
      when {
        firstOctet < 128 -> "Class A"
        firstOctet < 192 -> "Class B"
        firstOctet < 224 -> "Class C"
        firstOctet < 240 -> "Class D (Multicast)"
        else -> "Class E (Reserved)"
      }

    val scope =
      when {
        firstOctet == 10 -> "Private (RFC 1918)"
        firstOctet == 172 && secondOctet in 16..31 -> "Private (RFC 1918)"
        firstOctet == 192 && secondOctet == 168 -> "Private (RFC 1918)"
        firstOctet == 127 -> "Loopback (RFC 1122)"
        firstOctet == 169 && secondOctet == 254 -> "Link-Local (APIPA)"
        firstOctet == 100 && secondOctet in 64..127 -> "CGNAT (RFC 6598)"
        firstOctet in 224..239 -> "Multicast"
        firstOctet >= 240 -> "Reserved"
        else -> "Public Routable"
      }

    return SubnetInfo(
      inputIp = longToIpv4(ipLong),
      prefixLength = prefixLength,
      networkAddress = longToIpv4(networkLong),
      broadcastAddress = longToIpv4(broadcastLong),
      subnetMask = longToIpv4(maskLong),
      wildcardMask = longToIpv4(wildcardLong),
      firstUsableHost = longToIpv4(firstUsable),
      lastUsableHost = longToIpv4(lastUsable),
      totalAddresses = totalAddresses,
      usableHosts = usableHosts,
      ipClass = ipClass,
      addressScope = scope,
      binaryIp = longToBinaryDotted(ipLong),
      binaryMask = longToBinaryDotted(maskLong),
    )
  }
}
