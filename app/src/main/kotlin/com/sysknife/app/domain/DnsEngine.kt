package com.sysknife.app.domain

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DnsRecordType(val code: Int, val label: String) {
  A(1, "A"),
  NS(2, "NS"),
  CNAME(5, "CNAME"),
  PTR(12, "PTR"),
  MX(15, "MX"),
  TXT(16, "TXT"),
  AAAA(28, "AAAA"),
  SRV(33, "SRV"),
  ;

  companion object {
    fun fromCode(code: Int): String = entries.firstOrNull { it.code == code }?.label ?: "TYPE$code"
  }
}

data class DnsAnswerRecord(
  val name: String,
  val type: String,
  val ttl: Long,
  val data: String,
)

data class DnsQueryResult(
  val domain: String,
  val recordType: DnsRecordType,
  val server: String,
  val queryTimeMs: Long,
  val rcodeName: String,
  val answers: List<DnsAnswerRecord>,
  val error: String? = null,
) {
  fun toMarkdownReport(): String = buildString {
    appendLine("### DNS Lookup: `$domain` (`${recordType.label}`)")
    appendLine("- **Resolver:** `$server` | **Status:** `$rcodeName` | **Time:** ${queryTimeMs} ms")
    if (error != null) {
      appendLine("- **Error:** $error")
    } else if (answers.isEmpty()) {
      appendLine("- No records returned.")
    } else {
      answers.forEach { rec ->
        appendLine("- `${rec.type}` `${rec.data}` (TTL ${rec.ttl}s)")
      }
    }
  }
}

/**
 * Pure-Kotlin RFC 1035 DNS packet encoder & decoder over UDP port 53.
 * Works with public resolvers (1.1.1.1, 8.8.8.8, 9.9.9.9) and private corporate/LAN DNS servers.
 */
object DnsPacketCodec {
  fun buildQueryPacket(domain: String, type: DnsRecordType, transactionId: Int = Random.nextInt(0, 65536)): ByteArray {
    val out = ByteArrayOutputStream()
    // Header (12 bytes)
    out.write((transactionId shr 8) and 0xFF)
    out.write(transactionId and 0xFF)
    out.write(0x01) // Flags: RD = 1 (recursion desired)
    out.write(0x00)
    out.write(0x00)
    out.write(0x01) // QDCOUNT = 1
    out.write(0x00)
    out.write(0x00) // ANCOUNT = 0
    out.write(0x00)
    out.write(0x00) // NSCOUNT = 0
    out.write(0x00)
    out.write(0x00) // ARCOUNT = 0

    // QNAME
    val normalized = domain.trim().trimEnd('.')
    if (normalized.isNotEmpty()) {
      for (label in normalized.split('.')) {
        val bytes = label.toByteArray(Charsets.UTF_8)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
      }
    }
    out.write(0x00) // root terminator

    // QTYPE
    out.write((type.code shr 8) and 0xFF)
    out.write(type.code and 0xFF)
    // QCLASS = IN (1)
    out.write(0x00)
    out.write(0x01)

    return out.toByteArray()
  }

  fun parseResponsePacket(data: ByteArray, length: Int): Pair<String, List<DnsAnswerRecord>> {
    if (length < 12) return "MALFORMED" to emptyList()
    val flags = readU16(data, 2)
    val rcode = flags and 0x0F
    val rcodeName =
      when (rcode) {
        0 -> "NOERROR"
        1 -> "FORMERR"
        2 -> "SERVFAIL"
        3 -> "NXDOMAIN"
        4 -> "NOTIMP"
        5 -> "REFUSED"
        else -> "RCODE($rcode)"
      }

    val qdCount = readU16(data, 4)
    val anCount = readU16(data, 6)
    var offset = 12

    // Skip Question section
    repeat(qdCount) {
      val (_, nextOffset) = readDomainName(data, offset, length)
      offset = nextOffset + 4 // QTYPE + QCLASS
      if (offset > length) return rcodeName to emptyList()
    }

    // Parse Answer section
    val answers = mutableListOf<DnsAnswerRecord>()
    repeat(anCount) {
      if (offset >= length) return@repeat
      val (name, afterName) = readDomainName(data, offset, length)
      if (afterName + 10 > length) return@repeat
      val typeCode = readU16(data, afterName)
      val ttl = readU32(data, afterName + 4)
      val rdLength = readU16(data, afterName + 8)
      val rdataStart = afterName + 10
      val rdataEnd = rdataStart + rdLength
      if (rdataEnd > length) return@repeat

      val formattedData =
        when (typeCode) {
          DnsRecordType.A.code -> {
            if (rdLength == 4) {
              (0 until 4).joinToString(".") { (data[rdataStart + it].toInt() and 0xFF).toString() }
            } else {
              bytesToHex(data, rdataStart, rdLength)
            }
          }
          DnsRecordType.AAAA.code -> {
            if (rdLength == 16) {
              try {
                InetAddress.getByAddress(data.copyOfRange(rdataStart, rdataEnd)).hostAddress ?: ""
              } catch (_: Exception) {
                bytesToHex(data, rdataStart, rdLength)
              }
            } else {
              bytesToHex(data, rdataStart, rdLength)
            }
          }
          DnsRecordType.NS.code,
          DnsRecordType.CNAME.code,
          DnsRecordType.PTR.code -> {
            readDomainName(data, rdataStart, length).first
          }
          DnsRecordType.MX.code -> {
            if (rdLength >= 3) {
              val pref = readU16(data, rdataStart)
              val exchange = readDomainName(data, rdataStart + 2, length).first
              "$pref $exchange"
            } else {
              bytesToHex(data, rdataStart, rdLength)
            }
          }
          DnsRecordType.SRV.code -> {
            if (rdLength >= 7) {
              val priority = readU16(data, rdataStart)
              val weight = readU16(data, rdataStart + 2)
              val port = readU16(data, rdataStart + 4)
              val target = readDomainName(data, rdataStart + 6, length).first
              "$priority $weight $port $target"
            } else {
              bytesToHex(data, rdataStart, rdLength)
            }
          }
          DnsRecordType.TXT.code -> {
            val sb = StringBuilder()
            var p = rdataStart
            while (p < rdataEnd) {
              val segLen = data[p].toInt() and 0xFF
              p++
              val end = (p + segLen).coerceAtMost(rdataEnd)
              sb.append(String(data, p, end - p, Charsets.UTF_8))
              p = end
            }
            sb.toString()
          }
          else -> bytesToHex(data, rdataStart, rdLength)
        }

      answers +=
        DnsAnswerRecord(
          name = name,
          type = DnsRecordType.fromCode(typeCode),
          ttl = ttl,
          data = formattedData,
        )
      offset = rdataEnd
    }

    return rcodeName to answers
  }

  /** Converts an IPv4 address like `1.1.1.1` into `1.1.1.1.in-addr.arpa` for PTR queries. */
  fun toReverseArpaIfIpv4(input: String): String {
    val trimmed = input.trim()
    val parts = trimmed.split('.')
    if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
      return parts.reversed().joinToString(".") + ".in-addr.arpa"
    }
    return trimmed
  }

  private fun readDomainName(data: ByteArray, startOffset: Int, length: Int): Pair<String, Int> {
    val labels = mutableListOf<String>()
    var offset = startOffset
    var nextOffsetAfterPointer = -1
    var jumps = 0

    while (offset < length && jumps < 16) {
      val len = data[offset].toInt() and 0xFF
      if (len == 0) {
        if (nextOffsetAfterPointer == -1) nextOffsetAfterPointer = offset + 1
        break
      }
      if ((len and 0xC0) == 0xC0) {
        if (offset + 1 >= length) break
        val pointer = ((len and 0x3F) shl 8) or (data[offset + 1].toInt() and 0xFF)
        if (nextOffsetAfterPointer == -1) nextOffsetAfterPointer = offset + 2
        offset = pointer
        jumps++
      } else {
        offset++
        if (offset + len > length) break
        labels += String(data, offset, len, Charsets.UTF_8)
        offset += len
      }
    }

    val finalNext = if (nextOffsetAfterPointer != -1) nextOffsetAfterPointer else (offset + 1).coerceAtMost(length)
    return labels.joinToString(".") to finalNext
  }

  private fun readU16(data: ByteArray, offset: Int): Int =
    ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

  private fun readU32(data: ByteArray, offset: Int): Long =
    ((data[offset].toLong() and 0xFF) shl 24) or
      ((data[offset + 1].toLong() and 0xFF) shl 16) or
      ((data[offset + 2].toLong() and 0xFF) shl 8) or
      (data[offset + 3].toLong() and 0xFF)

  private fun bytesToHex(data: ByteArray, start: Int, len: Int): String =
    (start until (start + len).coerceAtMost(data.size))
      .joinToString("") { "%02x".format(data[it].toInt() and 0xFF) }
}

object DnsEngine {
  val commonResolvers =
    listOf(
      "1.1.1.1" to "Cloudflare",
      "8.8.8.8" to "Google",
      "9.9.9.9" to "Quad9",
    )

  suspend fun lookup(
    domain: String,
    recordType: DnsRecordType,
    dnsServer: String = "1.1.1.1",
    timeoutMs: Int = 3500,
  ): DnsQueryResult =
    withContext(Dispatchers.IO) {
      val queryName =
        if (recordType == DnsRecordType.PTR) {
          DnsPacketCodec.toReverseArpaIfIpv4(domain)
        } else {
          domain.trim()
        }

      if (queryName.isEmpty()) {
        return@withContext DnsQueryResult(
          domain = domain,
          recordType = recordType,
          server = dnsServer,
          queryTimeMs = 0,
          rcodeName = "ERROR",
          answers = emptyList(),
          error = "Enter a domain or IP address",
        )
      }

      val startTime = System.currentTimeMillis()
      try {
        val packet = DnsPacketCodec.buildQueryPacket(queryName, recordType)
        val serverAddr = InetAddress.getByName(dnsServer.trim())
        DatagramSocket().use { socket ->
          socket.soTimeout = timeoutMs
          val sendPacket = DatagramPacket(packet, packet.size, serverAddr, 53)
          socket.send(sendPacket)

          val recvBuf = ByteArray(2048)
          val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
          socket.receive(recvPacket)

          val elapsed = System.currentTimeMillis() - startTime
          val (rcode, answers) = DnsPacketCodec.parseResponsePacket(recvBuf, recvPacket.length)
          DnsQueryResult(
            domain = queryName,
            recordType = recordType,
            server = dnsServer,
            queryTimeMs = elapsed,
            rcodeName = rcode,
            answers = answers,
          )
        }
      } catch (e: Exception) {
        val elapsed = System.currentTimeMillis() - startTime
        DnsQueryResult(
          domain = queryName,
          recordType = recordType,
          server = dnsServer,
          queryTimeMs = elapsed,
          rcodeName = "TIMEOUT/ERR",
          answers = emptyList(),
          error = e.message ?: "DNS query failed",
        )
      }
    }
}
