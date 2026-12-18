package com.sysknife.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sysknife.app.domain.ChmodState
import com.sysknife.app.domain.CloudLatencyResult
import com.sysknife.app.domain.CloudProvider
import com.sysknife.app.domain.CloudToolsEngine
import com.sysknife.app.domain.DcPortCheck
import com.sysknife.app.domain.DevUtilities
import com.sysknife.app.domain.DiscoveredDevice
import com.sysknife.app.domain.DnsEngine
import com.sysknife.app.domain.DnsQueryResult
import com.sysknife.app.domain.DnsRecordType
import com.sysknife.app.domain.DomainSrvEntry
import com.sysknife.app.domain.HackingToolsEngine
import com.sysknife.app.domain.HttpSecurityAuditResult
import com.sysknife.app.domain.LocalDomainEngine
import com.sysknife.app.domain.SubdomainFinding
import com.sysknife.app.domain.WebPathFinding
import com.sysknife.app.domain.WifiBand
import com.sysknife.app.domain.WifiNetworkDetail
import com.sysknife.app.domain.WifiSortMode
import com.sysknife.app.domain.NetworkScannerEngine
import com.sysknife.app.domain.PingEngine
import com.sysknife.app.domain.PingSample
import com.sysknife.app.domain.PortScanResult
import com.sysknife.app.domain.PortScannerEngine
import com.sysknife.app.domain.RemoteProtocol
import com.sysknife.app.domain.RemoteSecurityMode
import com.sysknife.app.domain.RemoteTerminalSession
import com.sysknife.app.domain.SavedHost
import com.sysknife.app.domain.ScanScopeMode
import com.sysknife.app.domain.SshTerminalSession
import com.sysknife.app.domain.SubnetCalculator
import com.sysknife.app.domain.TelnetTerminalSession
import com.sysknife.app.domain.TlsCertInfo
import com.sysknife.app.ui.domaintools.LocalDomainMode
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Represents one live or configured SSH / Telnet console session managed across navigation switches.
 * Multiple sessions can run concurrently and be switched via tabs.
 */
class ManagedRemoteSession(
  val id: String = UUID.randomUUID().toString(),
  initialProtocol: RemoteProtocol = RemoteProtocol.SSH,
  initialHost: String = "",
  initialPort: Int = initialProtocol.defaultPort,
  initialUsername: String = "",
  initialSecurityMode: RemoteSecurityMode = RemoteSecurityMode.defaultFor(initialProtocol),
  initialPrivateKeyPem: String = "",
  initialPinnedFingerprint: String = "",
  initialStrictCertVerify: Boolean = true,
  initialLabel: String = "",
) {
  var protocol by mutableStateOf(initialProtocol)
  var host by mutableStateOf(initialHost)
  var portText by mutableStateOf(initialPort.toString())
  var username by mutableStateOf(initialUsername)
  var password by mutableStateOf("")
  var useSshKey by mutableStateOf(initialSecurityMode == RemoteSecurityMode.SSH_KEY || initialPrivateKeyPem.isNotBlank())
  var privateKeyPem by mutableStateOf(initialPrivateKeyPem)
  var keyPassphrase by mutableStateOf("")
  var useTelnetTls by mutableStateOf(initialSecurityMode == RemoteSecurityMode.TLS)
  var strictCertVerify by mutableStateOf(initialStrictCertVerify)
  var pinnedFingerprint by mutableStateOf(initialPinnedFingerprint)
  var discoveredFingerprint by mutableStateOf<String?>(null)

  var isConnecting by mutableStateOf(false)
  var isConnected by mutableStateOf(false)
  var terminalBuffer by mutableStateOf("ITMegaTool ${initialProtocol.label} Session ready.\n")
  var commandInput by mutableStateOf("")
  var customLabel by mutableStateOf(initialLabel)

  internal var liveSession: RemoteTerminalSession? = null

  val tabTitle: String
    get() =
      when {
        customLabel.isNotBlank() -> customLabel
        host.isNotBlank() -> "${protocol.label} ${host.trim()}"
        else -> "New ${protocol.label}"
      }

  fun appendText(chunk: String) {
    val updated = terminalBuffer + chunk
    terminalBuffer = if (updated.length > 36_000) updated.takeLast(36_000) else updated
  }
}

/**
 * Activity-scoped persistent workspace holding live state and background jobs for EVERY tool.
 * Switching sections or folding/unfolding never drops active SSH/Telnet sessions, scans, or ping loops.
 * Each task exposes a `new*()` method so the user can explicitly start a fresh task at any time.
 */
class WorkspaceViewModel : ViewModel() {

  // ======================================================
  // 1) Multi-Session Remote Consoles (SSH & Telnet / TLS)
  // ======================================================
  val remoteSessions = mutableStateListOf<ManagedRemoteSession>()
  var activeRemoteSessionId by mutableStateOf<String?>(null)

  val activeRemoteSession: ManagedRemoteSession?
    get() = remoteSessions.firstOrNull { it.id == activeRemoteSessionId } ?: remoteSessions.firstOrNull()

  val liveRemoteSessionCount: Int
    get() = remoteSessions.count { it.isConnected || it.isConnecting }

  fun openSessionForHost(host: SavedHost, forceNew: Boolean = false): String {
    if (!forceNew) {
      val existing =
        remoteSessions.firstOrNull {
          it.protocol == host.protocol &&
            it.host.equals(host.address.trim(), ignoreCase = true) &&
            it.portText == host.port.toString() &&
            it.username == host.username
        }
      if (existing != null) {
        activeRemoteSessionId = existing.id
        return existing.id
      }
    }
    val session =
      ManagedRemoteSession(
        initialProtocol = host.protocol,
        initialHost = host.address,
        initialPort = host.port,
        initialUsername = host.username,
        initialSecurityMode = host.securityMode,
        initialPrivateKeyPem = host.privateKeyPem,
        initialPinnedFingerprint = host.pinnedFingerprint,
        initialStrictCertVerify = host.strictCertVerify,
        initialLabel = host.name,
      )
    remoteSessions.add(session)
    activeRemoteSessionId = session.id
    return session.id
  }

  fun createNewRemoteSession(protocol: RemoteProtocol = RemoteProtocol.SSH): String {
    val session = ManagedRemoteSession(initialProtocol = protocol)
    remoteSessions.add(session)
    activeRemoteSessionId = session.id
    return session.id
  }

  fun selectRemoteSession(id: String) {
    if (remoteSessions.any { it.id == id }) {
      activeRemoteSessionId = id
    }
  }

  fun connectOrDisconnectRemote(sessionId: String) {
    val target = remoteSessions.firstOrNull { it.id == sessionId } ?: return
    if (target.isConnected || target.liveSession != null) {
      target.liveSession?.disconnect()
      target.liveSession = null
      target.isConnected = false
      target.isConnecting = false
      target.appendText("\n[LOCAL] Disconnected.\n")
      return
    }

    val port = target.portText.toIntOrNull()?.coerceIn(1, 65535) ?: target.protocol.defaultPort
    target.isConnecting = true
    target.discoveredFingerprint = null
    target.appendText("\n[LOCAL] Connecting to ${target.host}:$port via ${target.protocol.label}...\n")

    viewModelScope.launch {
      try {
        val newSession: RemoteTerminalSession =
          if (target.protocol == RemoteProtocol.SSH) {
            SshTerminalSession.connect(
              host = target.host,
              port = port,
              username = target.username.ifBlank { "root" },
              password = target.password,
              privateKeyPem = if (target.useSshKey) target.privateKeyPem else "",
              keyPassphrase = target.keyPassphrase,
              pinnedFingerprint = target.pinnedFingerprint,
              onFingerprint = { fp -> viewModelScope.launch(Dispatchers.Main) { target.discoveredFingerprint = fp } },
              onOutput = { chunk -> viewModelScope.launch(Dispatchers.Main) { target.appendText(chunk) } },
              onClosed = { msg ->
                viewModelScope.launch(Dispatchers.Main) {
                  target.appendText("\n$msg\n")
                  target.isConnected = false
                  target.isConnecting = false
                  target.liveSession = null
                }
              },
            )
          } else {
            TelnetTerminalSession.connect(
              host = target.host,
              port = port,
              useTls = target.useTelnetTls,
              strictCertVerify = target.strictCertVerify,
              pinnedFingerprint = target.pinnedFingerprint,
              onFingerprint = { fp -> viewModelScope.launch(Dispatchers.Main) { target.discoveredFingerprint = fp } },
              onOutput = { chunk -> viewModelScope.launch(Dispatchers.Main) { target.appendText(chunk) } },
              onClosed = { msg ->
                viewModelScope.launch(Dispatchers.Main) {
                  target.appendText("\n$msg\n")
                  target.isConnected = false
                  target.isConnecting = false
                  target.liveSession = null
                }
              },
            )
          }
        withContext(Dispatchers.Main) {
          target.liveSession = newSession
          target.isConnected = true
          target.isConnecting = false
        }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          target.isConnecting = false
          target.isConnected = false
          target.appendText("[ERROR] ${e.message ?: "Connection failed"}\n")
        }
      }
    }
  }

  fun sendLineToRemote(sessionId: String, line: String) {
    val target = remoteSessions.firstOrNull { it.id == sessionId } ?: return
    val active = target.liveSession ?: return
    viewModelScope.launch {
      try {
        val eol = if (target.protocol == RemoteProtocol.TELNET) "\r\n" else "\n"
        active.send(line + eol)
      } catch (e: Exception) {
        withContext(Dispatchers.Main) { target.appendText("\n[SEND ERROR] ${e.message}\n") }
      }
    }
  }

  fun sendControlToRemote(sessionId: String, byteValue: Int, label: String) {
    val target = remoteSessions.firstOrNull { it.id == sessionId } ?: return
    val active = target.liveSession ?: return
    viewModelScope.launch {
      try {
        active.sendRaw(byteArrayOf(byteValue.toByte()))
      } catch (e: Exception) {
        withContext(Dispatchers.Main) { target.appendText("\n[$label ERROR] ${e.message}\n") }
      }
    }
  }

  fun closeRemoteSession(sessionId: String) {
    val idx = remoteSessions.indexOfFirst { it.id == sessionId }
    if (idx >= 0) {
      remoteSessions[idx].liveSession?.disconnect()
      remoteSessions.removeAt(idx)
      if (activeRemoteSessionId == sessionId) {
        activeRemoteSessionId = remoteSessions.firstOrNull()?.id
      }
    }
  }

  // ======================================================
  // 2) Network Scanner State (persisted across navigation)
  // ======================================================
  var scannerScopeMode by mutableStateOf(ScanScopeMode.LOCAL)
  var scannerCidrInput by mutableStateOf("")
  var scannerRangeStart by mutableStateOf("")
  var scannerRangeEnd by mutableStateOf("")
  val scannerDevices = mutableStateListOf<DiscoveredDevice>()
  var scannerScannedCount by mutableIntStateOf(0)
  var scannerTotalCount by mutableIntStateOf(0)
  var isNetworkScanning by mutableStateOf(false)
  private var networkScanJob: Job? = null

  fun initScannerDefaultsIfEmpty(detectedCidr: String, defaultStart: String, defaultEnd: String) {
    if (scannerCidrInput.isBlank()) scannerCidrInput = detectedCidr
    if (scannerRangeStart.isBlank()) scannerRangeStart = defaultStart
    if (scannerRangeEnd.isBlank()) scannerRangeEnd = defaultEnd
  }

  fun startOrStopNetworkScan(
    targets: List<String>,
    timeoutMs: Int,
    concurrency: Int,
    dnsServers: List<String>,
  ) {
    if (isNetworkScanning) {
      networkScanJob?.cancel()
      networkScanJob = null
      isNetworkScanning = false
      return
    }
    if (targets.isEmpty()) return
    scannerDevices.clear()
    scannerScannedCount = 0
    scannerTotalCount = targets.size
    isNetworkScanning = true

    networkScanJob =
      viewModelScope.launch {
        try {
          val enriched =
            NetworkScannerEngine.scanScope(
              targets = targets,
              timeoutMs = timeoutMs,
              concurrency = concurrency,
              dnsServers = dnsServers,
              onProgress = { scanned, total, found ->
                viewModelScope.launch(Dispatchers.Main) {
                  scannerScannedCount = scanned
                  scannerTotalCount = total
                  if (found != null) {
                    scannerDevices.add(found)
                    scannerDevices.sortBy { SubnetCalculator.parseIpv4ToLong(it.ip) ?: Long.MAX_VALUE }
                  }
                }
              },
            )
          withContext(Dispatchers.Main) {
            scannerDevices.clear()
            scannerDevices.addAll(enriched)
            isNetworkScanning = false
            networkScanJob = null
          }
        } catch (_: Exception) {
          withContext(Dispatchers.Main) {
            isNetworkScanning = false
            networkScanJob = null
          }
        }
      }
  }

  fun newNetworkScanTask(detectedCidr: String, defaultStart: String, defaultEnd: String) {
    networkScanJob?.cancel()
    networkScanJob = null
    isNetworkScanning = false
    scannerDevices.clear()
    scannerScannedCount = 0
    scannerTotalCount = 0
    scannerScopeMode = ScanScopeMode.LOCAL
    scannerCidrInput = detectedCidr
    scannerRangeStart = defaultStart
    scannerRangeEnd = defaultEnd
  }

  // ======================================================
  // 3) Ping Monitor State (-l size, -t infinite + End Loop)
  // ======================================================
  var pingHostInput by mutableStateOf("1.1.1.1")
  var pingPacketSizeBytes by mutableIntStateOf(56)
  var pingInfinite by mutableStateOf(true)
  var pingCount by mutableIntStateOf(4)
  val pingSamples = mutableStateListOf<PingSample>()
  var isPinging by mutableStateOf(false)
  private var pingJob: Job? = null

  fun prefillPingHostIfRequested(host: String) {
    val clean = host.trim()
    if (clean.isNotEmpty() && clean != pingHostInput && !isPinging) {
      pingHostInput = clean
    }
  }

  fun startPing() {
    if (isPinging) return
    val target = pingHostInput.trim()
    if (target.isEmpty()) return
    pingSamples.clear()
    isPinging = true
    val size = pingPacketSizeBytes.coerceIn(8, 65500)
    val infinite = pingInfinite
    val maxCount = pingCount.coerceIn(1, 100)

    pingJob =
      viewModelScope.launch {
        try {
          var seq = 1
          while (isActive && (infinite || seq <= maxCount)) {
            val sample = PingEngine.pingOnce(host = target, sequence = seq, packetSizeBytes = size)
            withContext(Dispatchers.Main) {
              pingSamples.add(0, sample)
              if (pingSamples.size > 200) pingSamples.removeAt(pingSamples.lastIndex)
            }
            seq++
            if (infinite || seq <= maxCount) delay(850L)
          }
        } finally {
          withContext(Dispatchers.Main) {
            isPinging = false
            pingJob = null
          }
        }
      }
  }

  fun stopPing() {
    pingJob?.cancel()
    pingJob = null
    isPinging = false
  }

  fun newPingTask() {
    stopPing()
    pingSamples.clear()
    pingHostInput = "1.1.1.1"
    pingPacketSizeBytes = 56
    pingInfinite = true
    pingCount = 4
  }

  // ======================================================
  // 4) Port Scanner State
  // ======================================================
  var portScanHostInput by mutableStateOf("192.168.1.1")
  var portScanSpec by mutableStateOf(PortScannerEngine.presets.first().ports.joinToString(","))
  var portScanScanned by mutableIntStateOf(0)
  var portScanTotal by mutableIntStateOf(0)
  val portScanOpen = mutableStateListOf<PortScanResult>()
  var isPortScanning by mutableStateOf(false)
  private var portScanJob: Job? = null

  fun prefillPortScanHostIfRequested(host: String) {
    val clean = host.trim()
    if (clean.isNotEmpty() && !isPortScanning) {
      portScanHostInput = clean
    }
  }

  fun togglePortScan() {
    if (isPortScanning) {
      portScanJob?.cancel()
      portScanJob = null
      isPortScanning = false
      return
    }
    val ports = PortScannerEngine.parsePortList(portScanSpec)
    if (portScanHostInput.isBlank() || ports.isEmpty()) return
    portScanOpen.clear()
    portScanScanned = 0
    portScanTotal = ports.size
    isPortScanning = true
    portScanJob =
      viewModelScope.launch {
        try {
          PortScannerEngine.scanPorts(
            host = portScanHostInput,
            ports = ports,
            onProgress = { scanned, total, found ->
              viewModelScope.launch(Dispatchers.Main) {
                portScanScanned = scanned
                portScanTotal = total
                if (found != null) {
                  portScanOpen.add(found)
                  portScanOpen.sortBy { it.port }
                }
              }
            },
          )
        } finally {
          withContext(Dispatchers.Main) {
            isPortScanning = false
            portScanJob = null
          }
        }
      }
  }

  fun newPortScanTask(defaultHost: String = "192.168.1.1") {
    portScanJob?.cancel()
    portScanJob = null
    isPortScanning = false
    portScanOpen.clear()
    portScanScanned = 0
    portScanTotal = 0
    portScanHostInput = defaultHost
    portScanSpec = PortScannerEngine.presets.first().ports.joinToString(",")
  }

  // ======================================================
  // 5) DNS Toolkit State
  // ======================================================
  var dnsDomain by mutableStateOf("example.com")
  var dnsRecordType by mutableStateOf(DnsRecordType.A)
  var dnsServer by mutableStateOf("")
  var isDnsLoading by mutableStateOf(false)
  var dnsResult by mutableStateOf<DnsQueryResult?>(null)

  fun initDnsIfEmpty(defaultDns: String) {
    if (dnsServer.isBlank()) dnsServer = defaultDns.ifBlank { "1.1.1.1" }
  }

  fun prefillDnsDomainIfRequested(domain: String) {
    val clean = domain.trim()
    if (clean.isNotEmpty() && !isDnsLoading) dnsDomain = clean
  }

  fun runDnsLookup() {
    if (isDnsLoading) return
    isDnsLoading = true
    viewModelScope.launch {
      val res = DnsEngine.lookup(domain = dnsDomain, recordType = dnsRecordType, dnsServer = dnsServer.ifBlank { "1.1.1.1" })
      withContext(Dispatchers.Main) {
        dnsResult = res
        isDnsLoading = false
      }
    }
  }

  fun newDnsTask(defaultDns: String) {
    dnsDomain = ""
    dnsRecordType = DnsRecordType.A
    dnsServer = defaultDns.ifBlank { "1.1.1.1" }
    dnsResult = null
    isDnsLoading = false
  }

  // ======================================================
  // 6) Linux chmod State
  // ======================================================
  var chmodState by mutableStateOf(ChmodState())
  var chmodOctalInput by mutableStateOf(chmodState.displayOctal)
  var chmodOctalError by mutableStateOf(false)

  fun updateChmod(newState: ChmodState) {
    chmodState = newState
    chmodOctalInput = newState.displayOctal
    chmodOctalError = false
  }

  fun newChmodTask() {
    updateChmod(ChmodState())
  }

  // ======================================================
  // 7) Subnet / CIDR State
  // ======================================================
  var subnetIpInput by mutableStateOf("")
  var subnetPrefix by mutableIntStateOf(24)

  fun initSubnetIfEmpty(ip: String, prefix: Int) {
    if (subnetIpInput.isBlank()) {
      subnetIpInput = ip.ifBlank { "192.168.1.10" }
      subnetPrefix = prefix.coerceIn(0, 32)
    }
  }

  fun newSubnetTask(defaultIp: String, defaultPrefix: Int) {
    subnetIpInput = defaultIp.ifBlank { "192.168.1.10" }
    subnetPrefix = defaultPrefix.coerceIn(0, 32)
  }

  // ======================================================
  // 8) Encoders & Hashes State
  // ======================================================
  var encoderCodecIndex by mutableIntStateOf(0) // 0=Base64, 1=Hex, 2=URL
  var encoderInput by mutableStateOf("itmegatool:admin@10.0.0.1")
  var encoderOutput by mutableStateOf(DevUtilities.encodeBase64("itmegatool:admin@10.0.0.1"))
  var encoderError by mutableStateOf<String?>(null)
  var encoderPasswordLen by mutableIntStateOf(20)
  var encoderPassword by mutableStateOf(DevUtilities.generatePassword(20))

  fun newEncodersTask() {
    encoderCodecIndex = 0
    encoderInput = ""
    encoderOutput = ""
    encoderError = null
    encoderPasswordLen = 20
    encoderPassword = DevUtilities.generatePassword(20)
  }

  // ======================================================
  // 9) Cloud Computing State
  // ======================================================
  var cloudProvider by mutableStateOf(CloudProvider.GCP)
  var cloudProject by mutableStateOf(CloudProvider.GCP.defaultProjectOrSub)
  var cloudRegion by mutableStateOf(CloudProvider.GCP.defaultRegion)
  var cloudResource by mutableStateOf(CloudProvider.GCP.defaultResource)
  var cloudCidr by mutableStateOf("10.10.0.0/24")
  var isCloudBenchmarking by mutableStateOf(false)
  var cloudLatencyResults by mutableStateOf<List<CloudLatencyResult>>(emptyList())

  fun switchCloudProvider(provider: CloudProvider) {
    if (cloudProvider != provider) {
      cloudProvider = provider
      cloudProject = provider.defaultProjectOrSub
      cloudRegion = provider.defaultRegion
      cloudResource = provider.defaultResource
      cloudLatencyResults = emptyList()
    }
  }

  fun runCloudBenchmark() {
    if (isCloudBenchmarking) return
    val p = cloudProvider
    isCloudBenchmarking = true
    viewModelScope.launch {
      val res = CloudToolsEngine.benchmarkRegions(p)
      withContext(Dispatchers.Main) {
        if (cloudProvider == p) cloudLatencyResults = res
        isCloudBenchmarking = false
      }
    }
  }

  fun newCloudTask() {
    cloudProject = cloudProvider.defaultProjectOrSub
    cloudRegion = cloudProvider.defaultRegion
    cloudResource = cloudProvider.defaultResource
    cloudCidr = "10.10.0.0/24"
    cloudLatencyResults = emptyList()
    isCloudBenchmarking = false
  }

  // ======================================================
  // 10) Local Domains State
  // ======================================================
  var localDomainMode by mutableStateOf(LocalDomainMode.AD_DISCOVERY)
  var localDomainInput by mutableStateOf("corp.local")
  var localDomainDnsServer by mutableStateOf("")
  var localDomainDcHost by mutableStateOf("")
  var localDomainTlsPort by mutableStateOf("636")
  var isLocalDomainDiscovering by mutableStateOf(false)
  var localDomainSrvResults by mutableStateOf<List<DomainSrvEntry>>(emptyList())
  var isLocalDomainCheckingDc by mutableStateOf(false)
  var localDomainDcChecks by mutableStateOf<List<DcPortCheck>>(emptyList())
  var isLocalDomainInspectingTls by mutableStateOf(false)
  var localDomainCertInfo by mutableStateOf<TlsCertInfo?>(null)

  fun initLocalDomainDnsIfEmpty(localDns: String) {
    if (localDomainDnsServer.isBlank()) localDomainDnsServer = localDns
    if (localDomainDcHost.isBlank()) localDomainDcHost = localDns
  }

  fun runLocalDomainSrv() {
    if (isLocalDomainDiscovering) return
    isLocalDomainDiscovering = true
    viewModelScope.launch {
      val res = LocalDomainEngine.discoverDomainSrv(localDomainInput, localDomainDnsServer)
      withContext(Dispatchers.Main) {
        localDomainSrvResults = res
        isLocalDomainDiscovering = false
      }
    }
  }

  fun runLocalDomainDcHealth() {
    if (isLocalDomainCheckingDc) return
    localDomainDcHost = localDomainDnsServer
    isLocalDomainCheckingDc = true
    viewModelScope.launch {
      val res = LocalDomainEngine.checkDomainControllerPorts(localDomainDnsServer)
      withContext(Dispatchers.Main) {
        localDomainDcChecks = res
        isLocalDomainCheckingDc = false
      }
    }
  }

  fun runLocalDomainTlsInspect() {
    if (isLocalDomainInspectingTls) return
    val p = localDomainTlsPort.toIntOrNull()?.coerceIn(1, 65535) ?: 636
    isLocalDomainInspectingTls = true
    viewModelScope.launch {
      val res = LocalDomainEngine.inspectTlsCertificate(localDomainDcHost, p)
      withContext(Dispatchers.Main) {
        localDomainCertInfo = res
        isLocalDomainInspectingTls = false
      }
    }
  }

  fun newLocalDomainTask(localDns: String) {
    localDomainInput = "corp.local"
    localDomainDnsServer = localDns
    localDomainDcHost = localDns
    localDomainTlsPort = "636"
    localDomainSrvResults = emptyList()
    localDomainDcChecks = emptyList()
    localDomainCertInfo = null
    isLocalDomainDiscovering = false
    isLocalDomainCheckingDc = false
    isLocalDomainInspectingTls = false
  }

  // ======================================================
  // 11) Wi-Fi Network Scanner State
  // ======================================================
  val wifiNetworks = mutableStateListOf<WifiNetworkDetail>()
  var wifiStatusNote by mutableStateOf<String?>(null)
  var wifiBandFilter by mutableStateOf<WifiBand?>(null)
  var wifiInsecureOnly by mutableStateOf(false)
  var wifiSortMode by mutableStateOf(WifiSortMode.SIGNAL)
  var wifiLastScannedCount by mutableIntStateOf(0)

  fun updateWifiScanResults(results: List<WifiNetworkDetail>, note: String?) {
    wifiNetworks.clear()
    wifiNetworks.addAll(results)
    wifiStatusNote = note
    wifiLastScannedCount = results.size
  }

  fun newWifiScanTask() {
    wifiNetworks.clear()
    wifiStatusNote = null
    wifiBandFilter = null
    wifiInsecureOnly = false
    wifiSortMode = WifiSortMode.SIGNAL
    wifiLastScannedCount = 0
  }

  // ======================================================
  // 12) Hacking & Security Auditing State
  // ======================================================
  var hackingModeKey by mutableStateOf("WEB_RECON")
  var hackTargetUrl by mutableStateOf("https://example.com")
  var isAuditingHeaders by mutableStateOf(false)
  var headerAuditResult by mutableStateOf<HttpSecurityAuditResult?>(null)

  var isScanningPaths by mutableStateOf(false)
  var pathScanProgress by mutableStateOf("")
  val webPathFindings = mutableStateListOf<WebPathFinding>()

  var isEnumSubdomains by mutableStateOf(false)
  var subdomainProgress by mutableStateOf("")
  val subdomainFindings = mutableStateListOf<SubdomainFinding>()

  var jwtInput by mutableStateOf("")
  var hashInput by mutableStateOf("")
  var entropyPasswordInput by mutableStateOf("")

  var tlsAuditHost by mutableStateOf("example.com")
  var tlsAuditPort by mutableStateOf("443")
  var isRunningTlsAudit by mutableStateOf(false)
  var tlsAuditResult by mutableStateOf<TlsCertInfo?>(null)

  private var hackReconJob: Job? = null

  fun runHeaderAudit() {
    if (isAuditingHeaders) return
    isAuditingHeaders = true
    viewModelScope.launch {
      val res = HackingToolsEngine.auditHttpSecurityHeaders(hackTargetUrl)
      withContext(Dispatchers.Main) {
        headerAuditResult = res
        isAuditingHeaders = false
      }
    }
  }

  fun runWebPathRecon() {
    if (isScanningPaths) {
      hackReconJob?.cancel()
      isScanningPaths = false
      return
    }
    webPathFindings.clear()
    isScanningPaths = true
    pathScanProgress = "0/${HackingToolsEngine.standardHygienePaths.size}"
    hackReconJob =
      viewModelScope.launch {
        try {
          val found =
            HackingToolsEngine.scanHygienePaths(hackTargetUrl) { done, total ->
              viewModelScope.launch(Dispatchers.Main) { pathScanProgress = "$done/$total" }
            }
          withContext(Dispatchers.Main) {
            webPathFindings.clear()
            webPathFindings.addAll(found)
          }
        } finally {
          withContext(Dispatchers.Main) { isScanningPaths = false }
        }
      }
  }

  fun runSubdomainEnum(dnsServer: String) {
    if (isEnumSubdomains) {
      hackReconJob?.cancel()
      isEnumSubdomains = false
      return
    }
    subdomainFindings.clear()
    isEnumSubdomains = true
    subdomainProgress = "0/${HackingToolsEngine.commonSubdomains.size}"
    hackReconJob =
      viewModelScope.launch {
        try {
          val found =
            HackingToolsEngine.enumerateSubdomains(hackTargetUrl, dnsServer) { done, total ->
              viewModelScope.launch(Dispatchers.Main) { subdomainProgress = "$done/$total" }
            }
          withContext(Dispatchers.Main) {
            subdomainFindings.clear()
            subdomainFindings.addAll(found)
          }
        } finally {
          withContext(Dispatchers.Main) { isEnumSubdomains = false }
        }
      }
  }

  fun runTlsSecurityAudit() {
    if (isRunningTlsAudit) return
    val port = tlsAuditPort.toIntOrNull()?.coerceIn(1, 65535) ?: 443
    val cleanHost = tlsAuditHost.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
    if (cleanHost.isEmpty()) return
    isRunningTlsAudit = true
    viewModelScope.launch {
      val res = LocalDomainEngine.inspectTlsCertificate(cleanHost, port)
      withContext(Dispatchers.Main) {
        tlsAuditResult = res
        isRunningTlsAudit = false
      }
    }
  }

  fun newHackingTask() {
    hackReconJob?.cancel()
    isAuditingHeaders = false
    headerAuditResult = null
    isScanningPaths = false
    pathScanProgress = ""
    webPathFindings.clear()
    isEnumSubdomains = false
    subdomainProgress = ""
    subdomainFindings.clear()
    jwtInput = ""
    hashInput = ""
    entropyPasswordInput = ""
    tlsAuditHost = "example.com"
    tlsAuditPort = "443"
    isRunningTlsAudit = false
    tlsAuditResult = null
  }

  override fun onCleared() {
    super.onCleared()
    pingJob?.cancel()
    networkScanJob?.cancel()
    portScanJob?.cancel()
    hackReconJob?.cancel()
    remoteSessions.forEach { it.liveSession?.disconnect() }
  }
}
