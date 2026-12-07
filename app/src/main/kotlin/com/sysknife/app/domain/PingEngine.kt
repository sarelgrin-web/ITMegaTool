package com.sysknife.app.domain

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PingSample(
  val sequence: Int,
  val resolvedIp: String,
  val rttMs: Double?,
  val ttl: Int?,
  val error: String? = null,
) {
  val isSuccess: Boolean
    get() = rttMs != null
}

data class PingStats(
  val transmitted: Int,
  val received: Int,
  val lossPercent: Double,
  val minMs: Double?,
  val avgMs: Double?,
  val maxMs: Double?,
  val jitterMs: Double?,
)

object PingEngine {
  private val timeRegex = Regex("""time=([0-9]+(?:\.[0-9]+)?)\s*ms""", RegexOption.IGNORE_CASE)
  private val ttlRegex = Regex("""ttl=(\d+)""", RegexOption.IGNORE_CASE)
  private val ipRegex = Regex("""from\s+([0-9a-fA-F.:]+)""")

  fun parsePingOutput(sequence: Int, fallbackIp: String, output: String): PingSample {
    val timeMatch = timeRegex.find(output)
    val ttlMatch = ttlRegex.find(output)
    val ipMatch = ipRegex.find(output)
    val rtt = timeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val ttl = ttlMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    val resolvedIp = ipMatch?.groupValues?.getOrNull(1)?.trimEnd(':') ?: fallbackIp

    return if (rtt != null) {
      PingSample(sequence = sequence, resolvedIp = resolvedIp, rttMs = rtt, ttl = ttl)
    } else {
      PingSample(
        sequence = sequence,
        resolvedIp = resolvedIp,
        rttMs = null,
        ttl = null,
        error = "Request timeout",
      )
    }
  }

  fun computeStats(samples: List<PingSample>): PingStats {
    if (samples.isEmpty()) {
      return PingStats(0, 0, 0.0, null, null, null, null)
    }
    val rtts = samples.mapNotNull { it.rttMs }
    val transmitted = samples.size
    val received = rtts.size
    val lossPercent = ((transmitted - received).toDouble() / transmitted.toDouble()) * 100.0

    val jitter =
      if (rtts.size >= 2) {
        rtts.zipWithNext { a, b -> abs(b - a) }.average()
      } else {
        null
      }

    return PingStats(
      transmitted = transmitted,
      received = received,
      lossPercent = lossPercent,
      minMs = rtts.minOrNull(),
      avgMs = if (rtts.isNotEmpty()) rtts.average() else null,
      maxMs = rtts.maxOrNull(),
      jitterMs = jitter,
    )
  }

  fun toMarkdownReport(host: String, samples: List<PingSample>): String {
    val stats = computeStats(samples)
    val minStr = stats.minMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val avgStr = stats.avgMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val maxStr = stats.maxMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val jitterStr = stats.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val lossStr = String.format(Locale.US, "%.1f%%", stats.lossPercent)
    return """
      |### Ping Diagnostic Report: `$host`
      |- **Packets:** ${stats.transmitted} sent / ${stats.received} received ($lossStr loss)
      |- **Latency (min / avg / max):** $minStr / $avgStr / $maxStr
      |- **Jitter:** $jitterStr
    """.trimMargin()
  }

  suspend fun pingOnce(host: String, sequence: Int, timeoutSeconds: Int = 2): PingSample =
    withContext(Dispatchers.IO) {
      val cleanHost = host.trim()
      if (cleanHost.isEmpty()) {
        return@withContext PingSample(sequence, "", null, null, "Empty host")
      }
      val resolvedIp =
        try {
          InetAddress.getByName(cleanHost).hostAddress ?: cleanHost
        } catch (e: Exception) {
          return@withContext PingSample(sequence, cleanHost, null, null, "DNS resolution failed")
        }

      // Try native /system/bin/ping first (gives accurate ICMP RTT & TTL on Android without root)
      try {
        val cmd = listOf("/system/bin/ping", "-c", "1", "-W", timeoutSeconds.toString(), cleanHost)
        val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output =
          BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            reader.readText()
          }
        val exitCode = process.waitFor()
        if (exitCode == 0 || timeRegex.containsMatchIn(output)) {
          return@withContext parsePingOutput(sequence, resolvedIp, output)
        }
      } catch (_: Exception) {
        // Fallback to JVM InetAddress reachability probe below
      }

      // Fallback reachability probe
      try {
        val startNanos = System.nanoTime()
        val reachable = InetAddress.getByName(resolvedIp).isReachable(timeoutSeconds * 1000)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        if (reachable) {
          PingSample(sequence, resolvedIp, elapsedMs, ttl = null)
        } else {
          PingSample(sequence, resolvedIp, null, null, "Request timeout")
        }
      } catch (e: Exception) {
        PingSample(sequence, resolvedIp, null, null, e.message ?: "Probe failed")
      }
    }
}
