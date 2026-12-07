package com.sysknife.app.domain

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object DevUtilities {
  private val secureRandom = SecureRandom()

  fun encodeBase64(input: String): String =
    Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))

  fun decodeBase64(input: String): Result<String> =
    runCatching {
      String(Base64.getDecoder().decode(input.trim()), Charsets.UTF_8)
    }

  fun encodeHex(input: String): String =
    input.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

  fun decodeHex(input: String): Result<String> =
    runCatching {
      val clean = input.replace("\\s+".toRegex(), "")
      require(clean.length % 2 == 0) { "Hex string must have an even number of characters" }
      val bytes =
        ByteArray(clean.length / 2) { i ->
          clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
      String(bytes, Charsets.UTF_8)
    }

  fun encodeUrl(input: String): String = URLEncoder.encode(input, Charsets.UTF_8.name())

  fun decodeUrl(input: String): Result<String> =
    runCatching { URLDecoder.decode(input, Charsets.UTF_8.name()) }

  fun computeHash(input: String, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
  }

  fun generatePassword(
    length: Int = 20,
    includeUppercase: Boolean = true,
    includeLowercase: Boolean = true,
    includeDigits: Boolean = true,
    includeSymbols: Boolean = true,
  ): String {
    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val lower = "abcdefghijkmnopqrstuvwxyz"
    val digits = "23456789"
    val symbols = "!@#\$%^&*_-+=?"

    val pool = buildString {
      if (includeUppercase) append(upper)
      if (includeLowercase) append(lower)
      if (includeDigits) append(digits)
      if (includeSymbols) append(symbols)
    }
    if (pool.isEmpty()) return ""

    val safeLen = length.coerceIn(6, 64)
    return buildString(safeLen) {
      repeat(safeLen) {
        append(pool[secureRandom.nextInt(pool.length)])
      }
    }
  }
}
