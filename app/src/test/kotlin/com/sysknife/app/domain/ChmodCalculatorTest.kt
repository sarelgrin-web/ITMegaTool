package com.sysknife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChmodCalculatorTest {
  @Test
  fun default755FormatsCorrectly() {
    val state = ChmodState()
    assertEquals("755", state.displayOctal)
    assertEquals("0755", state.octal4)
    assertEquals("-rwxr-xr-x", state.lsLongFormat)
    assertEquals("u=rwx,g=rx,o=rx", state.symbolicClause)
    assertEquals("chmod 755 script.sh", state.numericCommand)
  }

  @Test
  fun specialBitsFormatLowerAndUpperCaseCorrectly() {
    // 4755: SUID + owner exec -> lowercase 's'
    val suidExec = ChmodCalculator.parseOctal("4755", isDirectory = false)
    assertNotNull(suidExec)
    assertEquals("-rwsr-xr-x", suidExec!!.lsLongFormat)
    assertEquals("4755", suidExec.displayOctal)

    // 4644: SUID without owner exec -> uppercase 'S'
    val suidNoExec = ChmodCalculator.parseOctal("4644", isDirectory = false)
    assertNotNull(suidNoExec)
    assertEquals("-rwSr--r--", suidNoExec!!.lsLongFormat)

    // 1777 directory: sticky + other exec -> lowercase 't'
    val stickyDir = ChmodCalculator.parseOctal("1777", isDirectory = true)
    assertNotNull(stickyDir)
    assertEquals("drwxrwxrwt", stickyDir!!.lsLongFormat)

    // 1776 directory: sticky without other exec -> uppercase 'T'
    val stickyNoExec = ChmodCalculator.parseOctal("1776", isDirectory = true)
    assertNotNull(stickyNoExec)
    assertEquals("drwxrwxrwT", stickyNoExec!!.lsLongFormat)

    // 2775 directory: SGID + group exec -> lowercase 's'
    val sgidDir = ChmodCalculator.parseOctal("2775", isDirectory = true)
    assertNotNull(sgidDir)
    assertEquals("drwxrwsr-x", sgidDir!!.lsLongFormat)
  }

  @Test
  fun umaskCalculationsMatchPosix() {
    val file644 = ChmodCalculator.parseOctal("644", isDirectory = false)!!
    assertEquals("0022", file644.equivalentUmask)

    val dir750 = ChmodCalculator.parseOctal("750", isDirectory = true)!!
    assertEquals("0027", dir750.equivalentUmask)
  }

  @Test
  fun securityAdvisoriesDetect777AndSshSafeKeys() {
    val danger777 = ChmodCalculator.parseOctal("777", isDirectory = false)!!
    assertTrue(danger777.advisories.any { it.level == ChmodAdvisoryLevel.DANGER })

    val ssh600 = ChmodCalculator.parseOctal("600", isDirectory = false)!!
    assertTrue(ssh600.advisories.any { it.level == ChmodAdvisoryLevel.INFO })
  }

  @Test
  fun invalidOctalReturnsNull() {
    assertNull(ChmodCalculator.parseOctal("888"))
    assertNull(ChmodCalculator.parseOctal("75"))
    assertNull(ChmodCalculator.parseOctal("12345"))
    assertNull(ChmodCalculator.parseOctal("rwx"))
  }
}
