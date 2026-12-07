package com.sysknife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SubnetCalculatorTest {
  @Test
  fun calculatesStandardClassC24Subnet() {
    val info = SubnetCalculator.calculate("192.168.10.42", 24)
    assertNotNull(info)
    info!!
    assertEquals("192.168.10.0", info.networkAddress)
    assertEquals("192.168.10.255", info.broadcastAddress)
    assertEquals("255.255.255.0", info.subnetMask)
    assertEquals("0.0.0.255", info.wildcardMask)
    assertEquals("192.168.10.1", info.firstUsableHost)
    assertEquals("192.168.10.254", info.lastUsableHost)
    assertEquals(254L, info.usableHosts)
    assertEquals(256L, info.totalAddresses)
    assertEquals("Private (RFC 1918)", info.addressScope)
  }

  @Test
  fun supportsRfc3021PointToPoint31AndHost32() {
    val p2p = SubnetCalculator.calculate("10.0.0.1", 31)!!
    assertEquals(2L, p2p.usableHosts)
    assertEquals("10.0.0.0", p2p.firstUsableHost)
    assertEquals("10.0.0.1", p2p.lastUsableHost)

    val host = SubnetCalculator.calculate("1.1.1.1", 32)!!
    assertEquals(1L, host.usableHosts)
    assertEquals("1.1.1.1", host.firstUsableHost)
    assertEquals("1.1.1.1", host.lastUsableHost)
    assertEquals("Public Routable", host.addressScope)
  }

  @Test
  fun rejectsInvalidInputs() {
    assertNull(SubnetCalculator.calculate("256.0.0.1", 24))
    assertNull(SubnetCalculator.calculate("10.0.0", 24))
    assertNull(SubnetCalculator.calculate("10.0.0.1", 33))
  }
}
