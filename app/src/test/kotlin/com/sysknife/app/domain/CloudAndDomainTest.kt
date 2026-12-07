package com.sysknife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudAndDomainTest {
  @Test
  fun cloudSubnetAccountsForProviderReservedIps() {
    val aws = CloudToolsEngine.calculateCloudSubnet(CloudProvider.AWS, "10.0.0.0/24")!!
    assertEquals(256L, aws.totalIps)
    assertEquals(5, aws.reservedIps)
    assertEquals(251L, aws.usableCloudIps)

    val azure = CloudToolsEngine.calculateCloudSubnet(CloudProvider.AZURE, "10.0.0.0/24")!!
    assertEquals(251L, azure.usableCloudIps)

    val gcp = CloudToolsEngine.calculateCloudSubnet(CloudProvider.GCP, "10.0.0.0/24")!!
    assertEquals(4, gcp.reservedIps)
    assertEquals(252L, gcp.usableCloudIps)
  }

  @Test
  fun cloudCliSnippetsIncludeExpectedProviderCommands() {
    val aws = CloudToolsEngine.buildCliSnippets(CloudProvider.AWS, "prod", "eu-central-1", "eks-1")
    assertTrue(aws.any { it.command.contains("aws eks update-kubeconfig --region eu-central-1 --name eks-1") })

    val azure = CloudToolsEngine.buildCliSnippets(CloudProvider.AZURE, "rg-prod", "westeurope", "aks-1")
    assertTrue(azure.any { it.command.contains("az aks get-credentials --resource-group rg-prod --name aks-1") })

    val gcp = CloudToolsEngine.buildCliSnippets(CloudProvider.GCP, "my-proj", "me-west1", "gke-1")
    assertTrue(gcp.any { it.command.contains("gcloud container clusters get-credentials gke-1 --region=me-west1 --project=my-proj") })
  }

  @Test
  fun localDomainConvertsBaseDnAndBuildsAdSrvQueries() {
    assertEquals("DC=corp,DC=contoso,DC=local", LocalDomainEngine.domainToBaseDn("corp.contoso.local"))
    val queries = LocalDomainEngine.buildAdSrvQueries("corp.local.")
    assertTrue(queries.any { it.second == "_ldap._tcp.dc._msdcs.corp.local" })
    assertTrue(queries.any { it.second == "_kerberos._tcp.corp.local" })
    assertTrue(queries.any { it.second == "_gc._tcp.corp.local" })
  }

  @Test
  fun remoteSecurityModesGenerateSecureCommandsAndRdpSettings() {
    val sshKeyHost =
      SavedHost(
        name = "Bastion",
        address = "10.0.1.10",
        protocol = RemoteProtocol.SSH,
        username = "ops",
        securityMode = RemoteSecurityMode.SSH_KEY,
        pinnedFingerprint = "AA:BB:CC",
      )
    assertEquals("ssh -i ~/.ssh/id_ed25519 ops@10.0.1.10", sshKeyHost.toCliCommand())
    assertEquals("SSH Key • Pinned", sshKeyHost.securityBadgeLabel)

    val telnetTls =
      SavedHost(
        name = "Core",
        address = "10.0.0.1",
        protocol = RemoteProtocol.TELNET,
        securityMode = RemoteSecurityMode.TLS,
        port = 992,
      )
    assertTrue(telnetTls.toCliCommand().contains("openssl s_client -connect 10.0.0.1:992"))
    assertEquals("telnets://10.0.0.1:992", telnetTls.toLaunchUri())

    val rdpSecure =
      SavedHost(
        name = "DC01",
        address = "10.0.1.20",
        protocol = RemoteProtocol.RDP,
        securityMode = RemoteSecurityMode.RDP_NLA_TLS,
      )
    assertTrue(rdpSecure.toRdpFileContent().contains("enablecredsspsupport:i:1"))
    assertTrue(rdpSecure.toRdpFileContent().contains("authentication level:i:2"))

    val winrmHttps =
      SavedHost(
        name = "Win01",
        address = "10.0.1.25",
        protocol = RemoteProtocol.WINRM,
        securityMode = RemoteSecurityMode.TLS,
        port = 5986,
      )
    assertTrue(winrmHttps.toCliCommand().contains("-UseSSL"))
    assertEquals("https://10.0.1.25:5986/wsman", winrmHttps.toLaunchUri())

    assertEquals("AA:BB:CC", TerminalTextSanitizer.normalizeFingerprint("SHA256: aa:bb:cc "))
  }
}
