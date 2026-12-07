package com.sysknife.app.domain

import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Properties
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object TerminalTextSanitizer {
  private val ansiRegex = Regex("""\u001B\[[0-?]*[ -/]*[@-~]|\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B[@-Z\\-_]""")

  fun stripAnsi(raw: String): String = raw.replace(ansiRegex, "").replace("\r\n", "\n").replace("\r", "")

  fun normalizeFingerprint(fp: String): String = fp.trim().uppercase().replace("SHA256:", "").replace(" ", "")
}

interface RemoteTerminalSession {
  val isConnected: Boolean
  suspend fun send(text: String)
  suspend fun sendRaw(bytes: ByteArray)
  fun disconnect()
}

class SshTerminalSession private constructor(
  private val session: Session,
  private val channel: ChannelShell,
  private val outputStream: OutputStream,
) : RemoteTerminalSession {
  override val isConnected: Boolean
    get() = session.isConnected && channel.isConnected

  override suspend fun send(text: String) =
    withContext(Dispatchers.IO) {
      outputStream.write(text.toByteArray(Charsets.UTF_8))
      outputStream.flush()
    }

  override suspend fun sendRaw(bytes: ByteArray) =
    withContext(Dispatchers.IO) {
      outputStream.write(bytes)
      outputStream.flush()
    }

  override fun disconnect() {
    try {
      channel.disconnect()
    } catch (_: Exception) {
    }
    try {
      session.disconnect()
    } catch (_: Exception) {
    }
  }

  companion object {
    suspend fun connect(
      host: String,
      port: Int,
      username: String,
      password: String,
      privateKeyPem: String = "",
      keyPassphrase: String = "",
      pinnedFingerprint: String = "",
      onFingerprint: (String) -> Unit = {},
      onOutput: (String) -> Unit,
      onClosed: (String) -> Unit,
    ): SshTerminalSession =
      withContext(Dispatchers.IO) {
        val jsch = JSch()
        val useKey = privateKeyPem.isNotBlank()
        if (useKey) {
          val passBytes = keyPassphrase.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8)
          jsch.addIdentity("itmegatool-key", privateKeyPem.trim().toByteArray(Charsets.UTF_8), null, passBytes)
        }

        val session = jsch.getSession(username.trim(), host.trim(), port)
        if (!useKey && password.isNotEmpty()) {
          session.setPassword(password)
        }
        val config =
          Properties().apply {
            put("StrictHostKeyChecking", "no")
            put(
              "PreferredAuthentications",
              if (useKey) "publickey,password,keyboard-interactive" else "password,keyboard-interactive,publickey",
            )
          }
        session.setConfig(config)
        session.connect(8000)

        val hostKey = session.hostKey
        if (hostKey != null) {
          val rawKeyBytes = java.util.Base64.getDecoder().decode(hostKey.key)
          val sha256Fp =
            MessageDigest
              .getInstance("SHA-256")
              .digest(rawKeyBytes)
              .joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
          onFingerprint(sha256Fp)

          val expected = TerminalTextSanitizer.normalizeFingerprint(pinnedFingerprint)
          if (expected.isNotEmpty() && TerminalTextSanitizer.normalizeFingerprint(sha256Fp) != expected) {
            session.disconnect()
            throw SecurityException("SSH host key mismatch! Expected $expected but server presented $sha256Fp")
          }
          val authLabel = if (useKey) "Private Key" else "Password"
          onOutput("[SSH] Connected ($authLabel) to $host:$port\n[SSH] Host Key (${hostKey.type}) SHA-256: $sha256Fp\n")
        }

        val channel = session.openChannel("shell") as ChannelShell
        channel.setPty(true)
        channel.setPtyType("vt100")
        val inputStream: InputStream = channel.inputStream
        val outputStream: OutputStream = channel.outputStream
        channel.connect(5000)

        val terminal = SshTerminalSession(session, channel, outputStream)

        Thread(
            {
              val buffer = ByteArray(4096)
              try {
                while (channel.isConnected) {
                  val count = inputStream.read(buffer)
                  if (count == -1) break
                  if (count > 0) {
                    onOutput(TerminalTextSanitizer.stripAnsi(String(buffer, 0, count, Charsets.UTF_8)))
                  }
                }
                onClosed("[SSH] Session closed.")
              } catch (e: Exception) {
                onClosed("[SSH] Disconnected: ${e.message ?: "Connection closed"}")
              } finally {
                terminal.disconnect()
              }
            },
            "ssh-reader",
          )
          .start()

        terminal
      }
  }
}

class TelnetTerminalSession private constructor(
  private val socket: Socket,
  private val outputStream: OutputStream,
) : RemoteTerminalSession {
  override val isConnected: Boolean
    get() = socket.isConnected && !socket.isClosed

  override suspend fun send(text: String) =
    withContext(Dispatchers.IO) {
      outputStream.write(text.toByteArray(Charsets.UTF_8))
      outputStream.flush()
    }

  override suspend fun sendRaw(bytes: ByteArray) =
    withContext(Dispatchers.IO) {
      outputStream.write(bytes)
      outputStream.flush()
    }

  override fun disconnect() {
    try {
      socket.close()
    } catch (_: Exception) {
    }
  }

  companion object {
    private const val IAC = 255
    private const val DONT = 254
    private const val DO = 253
    private const val WONT = 252
    private const val WILL = 251
    private const val SB = 250
    private const val SE = 240

    suspend fun connect(
      host: String,
      port: Int,
      useTls: Boolean = false,
      strictCertVerify: Boolean = true,
      pinnedFingerprint: String = "",
      onFingerprint: (String) -> Unit = {},
      onOutput: (String) -> Unit,
      onClosed: (String) -> Unit,
    ): TelnetTerminalSession =
      withContext(Dispatchers.IO) {
        val socket: Socket =
          if (useTls) {
            val factory: SSLSocketFactory =
              if (strictCertVerify) {
                SSLSocketFactory.getDefault() as SSLSocketFactory
              } else {
                val trustAll =
                  arrayOf<TrustManager>(
                    object : X509TrustManager {
                      override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                      override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                      override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                    },
                  )
                SSLContext.getInstance("TLS").apply { init(null, trustAll, SecureRandom()) }.socketFactory
              }
            val tlsSocket = factory.createSocket() as SSLSocket
            tlsSocket.connect(InetSocketAddress(host.trim(), port), 6000)
            tlsSocket.startHandshake()

            val cert = tlsSocket.session.peerCertificates.firstOrNull() as? X509Certificate
            if (cert != null) {
              val sha256 =
                MessageDigest
                  .getInstance("SHA-256")
                  .digest(cert.encoded)
                  .joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
              onFingerprint(sha256)
              val expected = TerminalTextSanitizer.normalizeFingerprint(pinnedFingerprint)
              if (expected.isNotEmpty() && TerminalTextSanitizer.normalizeFingerprint(sha256) != expected) {
                tlsSocket.close()
                throw SecurityException("TLS certificate fingerprint mismatch! Expected $expected but got $sha256")
              }
              onOutput("[TELNET+TLS] Connected (${tlsSocket.session.protocol}) to $host:$port\n[TLS] Cert SHA-256: $sha256\n")
            }
            tlsSocket
          } else {
            Socket().apply { connect(InetSocketAddress(host.trim(), port), 6000) }.also {
              onOutput("[TELNET] Connected (plaintext) to $host:$port\n")
            }
          }

        val input = socket.getInputStream()
        val output = socket.getOutputStream()
        val terminal = TelnetTerminalSession(socket, output)

        Thread(
            {
              val buf = ByteArray(2048)
              try {
                while (!socket.isClosed) {
                  val read = input.read(buf)
                  if (read == -1) break
                  val cleanBytes = mutableListOf<Byte>()
                  var i = 0
                  while (i < read) {
                    val b = buf[i].toInt() and 0xFF
                    if (b == IAC && i + 1 < read) {
                      val cmd = buf[i + 1].toInt() and 0xFF
                      when (cmd) {
                        DO, DONT, WILL, WONT -> {
                          if (i + 2 < read) {
                            val opt = buf[i + 2].toInt() and 0xFF
                            val reply = if (cmd == DO) WONT else if (cmd == WILL) DONT else -1
                            if (reply != -1) {
                              synchronized(output) {
                                output.write(byteArrayOf(IAC.toByte(), reply.toByte(), opt.toByte()))
                                output.flush()
                              }
                            }
                            i += 3
                          } else {
                            i += 2
                          }
                        }
                        SB -> {
                          i += 2
                          while (i + 1 < read && !((buf[i].toInt() and 0xFF) == IAC && (buf[i + 1].toInt() and 0xFF) == SE)) {
                            i++
                          }
                          i += 2
                        }
                        else -> i += 2
                      }
                    } else {
                      cleanBytes += buf[i]
                      i++
                    }
                  }

                  if (cleanBytes.isNotEmpty()) {
                    onOutput(TerminalTextSanitizer.stripAnsi(String(cleanBytes.toByteArray(), Charsets.UTF_8)))
                  }
                }
                onClosed("[TELNET] Connection closed by remote host.")
              } catch (e: Exception) {
                onClosed("[TELNET] Disconnected: ${e.message ?: "Closed"}")
              } finally {
                terminal.disconnect()
              }
            },
            "telnet-reader",
          )
          .start()

        terminal
      }
  }
}
