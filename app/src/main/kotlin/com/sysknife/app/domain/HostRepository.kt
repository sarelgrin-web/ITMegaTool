package com.sysknife.app.domain

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object HostJsonCodec {
  fun encode(hosts: List<SavedHost>, includePrivateKeys: Boolean = false): String {
    val array = JSONArray()
    for (host in hosts) {
      array.put(
        JSONObject().apply {
          put("id", host.id)
          put("name", host.name)
          put("address", host.address)
          put("protocol", host.protocol.name)
          put("port", host.port)
          put("username", host.username)
          put("group", host.group)
          put("notes", host.notes)
          put("isFavorite", host.isFavorite)
          put("securityMode", host.securityMode.name)
          put("pinnedFingerprint", host.pinnedFingerprint)
          put("strictCertVerify", host.strictCertVerify)
          if (includePrivateKeys && host.privateKeyPem.isNotBlank()) {
            put("privateKeyPem", host.privateKeyPem)
          }
        },
      )
    }
    return array.toString(2)
  }

  fun decode(json: String): List<SavedHost> {
    if (json.isBlank()) return emptyList()
    return try {
      val array = JSONArray(json)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val proto = RemoteProtocol.fromName(obj.optString("protocol"))
          val secMode =
            if (obj.has("securityMode")) {
              RemoteSecurityMode.fromName(obj.optString("securityMode"))
            } else {
              RemoteSecurityMode.defaultFor(proto)
            }
          add(
            SavedHost(
              id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
              name = obj.optString("name", obj.optString("address", "Host")),
              address = obj.optString("address"),
              protocol = proto,
              port = obj.optInt("port", proto.recommendedPort(secMode)).coerceIn(1, 65535),
              username = obj.optString("username", ""),
              group = obj.optString("group", "General").ifBlank { "General" },
              notes = obj.optString("notes", ""),
              isFavorite = obj.optBoolean("isFavorite", false),
              securityMode = secMode,
              privateKeyPem = obj.optString("privateKeyPem", ""),
              pinnedFingerprint = obj.optString("pinnedFingerprint", ""),
              strictCertVerify = obj.optBoolean("strictCertVerify", true),
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }
}

class HostRepository(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadHosts(): List<SavedHost> {
    val raw = prefs.getString(KEY_HOSTS, null) ?: return emptyList()
    return HostJsonCodec.decode(raw).sortedWith(compareByDescending<SavedHost> { it.isFavorite }.thenBy { it.name.lowercase() })
  }

  fun saveHosts(hosts: List<SavedHost>) {
    prefs.edit().putString(KEY_HOSTS, HostJsonCodec.encode(hosts, includePrivateKeys = true)).apply()
  }

  fun upsert(host: SavedHost): List<SavedHost> {
    val current = loadHosts().toMutableList()
    val idx = current.indexOfFirst { it.id == host.id }
    if (idx >= 0) current[idx] = host else current.add(host)
    saveHosts(current)
    return loadHosts()
  }

  fun delete(id: String): List<SavedHost> {
    val updated = loadHosts().filterNot { it.id == id }
    saveHosts(updated)
    return updated
  }

  fun toggleFavorite(id: String): List<SavedHost> {
    val updated = loadHosts().map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
    saveHosts(updated)
    return loadHosts()
  }

  companion object {
    private const val PREFS_NAME = "itmegatool_hosts"
    private const val KEY_HOSTS = "saved_hosts_json"
  }
}
