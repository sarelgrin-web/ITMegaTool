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
  val packetSizeBytes: Int = 56,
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
  val presetPacketSizes: List<Int> = listOf(32, 56, 64, 128, 512, 1024, 1472)
  val presetCounts: List<Int> = listOf(4, 8, 16, 32)

  private val timeRegex = Regex("""time=([0-9]+(?:\.[0-9]+)?)\s*ms""", RegexOption.IGNORE_CASE)
  private val ttlRegex = Regex("""ttl=(\d+)""", RegexOption.IGNORE_CASE)
  private val ipRegex = Regex("""from\s+([0-9a-fA-F.:]+)""")

  fun buildCommandPreview(
    host: String,
    packetSizeBytes: Int,
    infinite: Boolean,
    count: Int,
  ): String {
    val cleanHost = host.trim().ifBlank { "1.1.1.1" }
    val size = packetSizeBytes.coerceIn(8, 65500)
    return if (infinite) {
      "ping -l $size -t $cleanHost"
    } else {
      "ping -l $size -n ${count.coerceIn(1, 100)} $cleanHost"
    }
  }

  fun parsePingOutput(
    sequence: Int,
    fallbackIp: String,
    output: String,
    packetSizeBytes: Int = 56,
  ): PingSample {
    val timeMatch = timeRegex.find(output)
    val ttlMatch = ttlRegex.find(output)
    val ipMatch = ipRegex.find(output)
    val rtt = timeMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    val ttl = ttlMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    val resolvedIp = ipMatch?.groupValues?.getOrNull(1)?.trimEnd(':') ?: fallbackIp

    return if (rtt != null) {
      PingSample(
        sequence = sequence,
        resolvedIp = resolvedIp,
        rttMs = rtt,
        ttl = ttl,
        packetSizeBytes = packetSizeBytes,
      )
    } else {
      PingSample(
        sequence = sequence,
        resolvedIp = resolvedIp,
        rttMs = null,
        ttl = null,
        packetSizeBytes = packetSizeBytes,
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

  fun toMarkdownReport(
    host: String,
    samples: List<PingSample>,
    packetSizeBytes: Int = 56,
    infinite: Boolean = true,
  ): String {
    val stats = computeStats(samples)
    val minStr = stats.minMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val avgStr = stats.avgMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val maxStr = stats.maxMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val jitterStr = stats.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val lossStr = String.format(Locale.US, "%.1f%%", stats.lossPercent)
    return """
      |### Ping Diagnostic Report: `$host`
      |- **Options:** `-l $packetSizeBytes` bytes${if (infinite) " • `-t` (infinite)" else ""}
      |- **Packets:** ${stats.transmitted} sent / ${stats.received} received ($lossStr loss)
      |- **Latency (min / avg / max):** $minStr / $avgStr / $maxStr
      |- **Jitter:** $jitterStr
    """.trimMargin()
  }

  suspend fun pingOnce(
    host: String,
    sequence: Int,
    packetSizeBytes: Int = 56,
    timeoutSeconds: Int = 2,
  ): PingSample =
    withContext(Dispatchers.IO) {
      val cleanHost = host.trim()
      val safeSize = packetSizeBytes.coerceIn(8, 65500)
      if (cleanHost.isEmpty()) {
        return@withContext PingSample(sequence, "", null, null, safeSize, "Empty host")
      }
      val resolvedIp =
        try {
          InetAddress.getByName(cleanHost).hostAddress ?: cleanHost
        } catch (_: Exception) {
          return@withContext PingSample(sequence, cleanHost, null, null, safeSize, "DNS resolution failed")
        }

      // Native /system/bin/ping with -s <size> (Linux equivalent of Windows -l payload size)
      try {
        val cmd =
          listOf(
            "/system/bin/ping",
            "-c",
            "1",
            "-s",
            safeSize.toString(),
            "-W",
            timeoutSeconds.toString(),
            cleanHost,
          )
        val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output =
          BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            reader.readText()
          }
        val exitCode = process.waitFor()
        if (exitCode == 0 || timeRegex.containsMatchIn(output)) {
          return@withContext parsePingOutput(sequence, resolvedIp, output, safeSize)
        }
      } catch (_: Exception) {
        // Fallback below
      }

      try {
        val startNanos = System.nanoTime()
        val reachable = InetAddress.getByName(resolvedIp).isReachable(timeoutSeconds * 1000)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        if (reachable) {
          PingSample(sequence, resolvedIp, elapsedMs, ttl = null, packetSizeBytes = safeSize)
        } else {
          PingSample(sequence, resolvedIp, null, null, safeSize, "Request timeout")
        }
      } catch (e: Exception) {
        PingSample(sequence, resolvedIp, null, null, safeSize, e.message ?: "Probe failed")
      }
    }
}
