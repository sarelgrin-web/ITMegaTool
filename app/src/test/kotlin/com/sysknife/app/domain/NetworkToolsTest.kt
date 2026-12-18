package com.sysknife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkToolsTest {
  @Test
  fun parsesLinuxPingOutputAndComputesStats() {
    val raw = "64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=14.6 ms"
    val sample1 = PingEngine.parsePingOutput(1, "1.1.1.1", raw, packetSizeBytes = 1472)
    assertEquals("1.1.1.1", sample1.resolvedIp)
    assertEquals(57, sample1.ttl)
    assertEquals(1472, sample1.packetSizeBytes)
    assertEquals(14.6, sample1.rttMs!!, 0.001)

    assertEquals("ping -l 1472 -t 1.1.1.1", PingEngine.buildCommandPreview("1.1.1.1", 1472, infinite = true, count = 4))
    assertEquals("ping -l 64 -n 8 8.8.8.8", PingEngine.buildCommandPreview("8.8.8.8", 64, infinite = false, count = 8))

    val sample2 = PingSample(2, "1.1.1.1", 18.6, 57)
    val sample3 = PingSample(3, "1.1.1.1", null, null, error = "Timeout")
    val stats = PingEngine.computeStats(listOf(sample1, sample2, sample3))
    assertEquals(3, stats.transmitted)
    assertEquals(2, stats.received)
    assertEquals(16.6, stats.avgMs!!, 0.001)
    assertEquals(4.0, stats.jitterMs!!, 0.001)
    assertEquals(33.333, stats.lossPercent, 0.05)
  }

  @Test
  fun dnsPacketCodecBuildsQueryAndReversesIpv4() {
    val packet = DnsPacketCodec.buildQueryPacket("example.com", DnsRecordType.A, transactionId = 0x1234)
    assertEquals(0x12.toByte(), packet[0])
    assertEquals(0x34.toByte(), packet[1])
    assertEquals("1.1.1.1.in-addr.arpa", DnsPacketCodec.toReverseArpaIfIpv4("1.1.1.1"))
    assertEquals("4.3.2.1.in-addr.arpa", DnsPacketCodec.toReverseArpaIfIpv4("1.2.3.4"))
  }

  @Test
  fun portRangeParserHandlesListsAndRanges() {
    val ports = PortScannerEngine.parsePortList("22, 80, 443, 8080-8082")
    assertEquals(listOf(22, 80, 443, 8080, 8081, 8082), ports)
  }

  @Test
  fun devUtilitiesEncodeDecodeAndHash() {
    val encoded = DevUtilities.encodeBase64("SysKnife")
    assertEquals("U3lzS25pZmU=", encoded)
    assertEquals("SysKnife", DevUtilities.decodeBase64(encoded).getOrThrow())

    val hex = DevUtilities.encodeHex("IT")
    assertEquals("4954", hex)
    assertEquals("IT", DevUtilities.decodeHex(hex).getOrThrow())

    // SHA-256 of "abc"
    assertEquals(
      "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
      DevUtilities.computeHash("abc", "SHA-256"),
    )

    val pw = DevUtilities.generatePassword(24)
    assertEquals(24, pw.length)
    assertTrue(pw.isNotBlank())
  }
}
