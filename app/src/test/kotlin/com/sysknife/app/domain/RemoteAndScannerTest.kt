package com.sysknife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAndScannerTest {
  @Test
  fun themeModeDefaultsToLightAndParsesAllOptions() {
    assertEquals(ThemeMode.LIGHT, AppSettings().themeMode)
    assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey(null))
    assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("unknown"))
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey("DARK"))
    assertEquals(ThemeMode.AUTO, ThemeMode.fromKey("auto"))
  }

  @Test
  fun savedHostFormatsCliUriAndRdpFiles() {
    val sshHost = SavedHost(name = "Web01", address = "10.0.1.10", protocol = RemoteProtocol.SSH, port = 2222, username = "ubuntu")
    assertEquals("ssh -p 2222 ubuntu@10.0.1.10", sshHost.toCliCommand())
    assertEquals("ssh://ubuntu@10.0.1.10:2222", sshHost.toLaunchUri())

    val rdpHost = SavedHost(name = "DC01", address = "10.0.1.20", protocol = RemoteProtocol.RDP, username = "Admin")
    assertTrue(rdpHost.toLaunchUri().startsWith("rdp://"))
    assertTrue(rdpHost.toRdpFileContent().contains("full address:s:10.0.1.20:3389"))
    assertTrue(rdpHost.toRdpFileContent().contains("username:s:Admin"))
  }

  @Test
  fun hostJsonCodecRoundTripsHosts() {
    val original =
      listOf(
        SavedHost(id = "h1", name = "Core Switch", address = "192.168.1.1", protocol = RemoteProtocol.TELNET, group = "Network", isFavorite = true),
        SavedHost(id = "h2", name = "Windows DC", address = "192.168.1.20", protocol = RemoteProtocol.RDP, username = "Administrator", notes = "Rack A"),
      )
    val json = HostJsonCodec.encode(original)
    val decoded = HostJsonCodec.decode(json)
    assertEquals(original, decoded)
  }

  @Test
  fun terminalSanitizerStripsAnsiCodes() {
    val raw = "\u001B[32mroot@server\u001B[0m:~# ls\r\nfile.txt\r\n"
    assertEquals("root@server:~# ls\nfile.txt\n", TerminalTextSanitizer.stripAnsi(raw))
  }

  @Test
  fun networkScannerExpandsScopesInfersTypesAndExports() {
    val cidrHosts = NetworkScannerEngine.expandCidr("192.168.1.0/29")
    assertEquals(listOf("192.168.1.1", "192.168.1.2", "192.168.1.3", "192.168.1.4", "192.168.1.5", "192.168.1.6"), cidrHosts)

    val rangeHosts = NetworkScannerEngine.expandIpRange("10.0.0.10", "10.0.0.12")
    assertEquals(listOf("10.0.0.10", "10.0.0.11", "10.0.0.12"), rangeHosts)

    assertEquals("Raspberry Pi", NetworkScannerEngine.lookupVendor("b8:27:eb:12:34:56"))
    assertEquals("Ubiquiti", NetworkScannerEngine.lookupVendor("F0-9F-C2-AA-BB-CC"))

    val (type, proto) = NetworkScannerEngine.inferDeviceTypeAndProtocol(listOf(3389, 445), null)
    assertEquals("Windows / RDP Host", type)
    assertEquals(RemoteProtocol.RDP, proto)

    val devices =
      listOf(
        DiscoveredDevice(
          ip = "192.168.1.10",
          hostname = "nas.local",
          macAddress = "00:11:32:AA:BB:CC",
          vendor = "Synology",
          latencyMs = 4,
          openPorts = listOf(22, 445),
          services = listOf("SSH", "SMB"),
          deviceType = "NAS / File Server",
          suggestedProtocol = RemoteProtocol.SSH,
        ),
      )

    val csv = NetworkScannerEngine.exportCsv("192.168.1.0/24", devices)
    assertTrue(csv.contains("192.168.1.10,nas.local,00:11:32:AA:BB:CC,Synology"))

    val json = NetworkScannerEngine.exportJson("192.168.1.0/24", devices)
    assertTrue(json.contains("\"deviceCount\": 1"))
    assertTrue(json.contains("\"vendor\": \"Synology\""))

    val md = NetworkScannerEngine.exportMarkdown("192.168.1.0/24", devices)
    assertTrue(md.contains("| `192.168.1.10` | nas.local |"))
  }
}
