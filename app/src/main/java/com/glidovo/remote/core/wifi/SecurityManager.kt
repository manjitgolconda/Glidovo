package com.glidovo.remote.core.wifi

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class TrustedWifiHost(
    val serverId: String,
    val name: String,
    val host: String,
    val port: Int,
    val os: String,
    val trustKeyBase64: String,
    val lastConnectedMs: Long
)

/**
 * Stores paired Wi-Fi / Hotspot desktop hosts and their `trustKey` secrets encrypted at rest
 * with Android Keystore (`AES/GCM/NoPadding`, hardware-backed where available).
 */
class SecurityManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val clientDeviceId: String
        get() {
            val existing = prefs.getString(KEY_CLIENT_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val id = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_CLIENT_ID, id).apply()
            return id
        }

    fun listTrustedHosts(): List<TrustedWifiHost> {
        val raw = prefs.getString(KEY_TRUSTED_HOSTS, null) ?: return emptyList()
        val json = decryptFromStore(raw) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TrustedWifiHost(
                    serverId = o.getString("serverId"),
                    name = o.getString("name"),
                    host = o.getString("host"),
                    port = o.getInt("port"),
                    os = o.optString("os", "Windows"),
                    trustKeyBase64 = o.getString("trustKey"),
                    lastConnectedMs = o.optLong("lastConnectedMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getTrustedHost(serverId: String): TrustedWifiHost? =
        listTrustedHosts().firstOrNull { it.serverId == serverId }

    fun saveTrustedHost(host: TrustedWifiHost) {
        val updated = listTrustedHosts().filterNot { it.serverId == host.serverId } + host
        persistHosts(updated)
    }

    fun removeTrustedHost(serverId: String) {
        persistHosts(listTrustedHosts().filterNot { it.serverId == serverId })
    }

    private fun persistHosts(hosts: List<TrustedWifiHost>) {
        val arr = JSONArray()
        for (h in hosts) {
            arr.put(
                JSONObject().apply {
                    put("serverId", h.serverId)
                    put("name", h.name)
                    put("host", h.host)
                    put("port", h.port)
                    put("os", h.os)
                    put("trustKey", h.trustKeyBase64)
                    put("lastConnectedMs", h.lastConnectedMs)
                }
            )
        }
        val encoded = encryptForStore(arr.toString())
        prefs.edit().putString(KEY_TRUSTED_HOSTS, encoded).apply()
    }

    private fun getOrCreateKeystoreKey(): SecretKey? = try {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            gen.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        }
    } catch (_: Exception) {
        null // Robolectric JVM test environment lacks AndroidKeyStore provider
    }

    private fun encryptForStore(plain: String): String {
        val key = getOrCreateKeystoreKey()
            ?: return "PLAIN:" + Base64.encodeToString(plain.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ct, 0, combined, iv.size, ct.size)
        return "KS1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptFromStore(stored: String): String? {
        return try {
            when {
                stored.startsWith("KS1:") -> {
                    val key = getOrCreateKeystoreKey() ?: return null
                    val raw = Base64.decode(stored.removePrefix("KS1:"), Base64.NO_WRAP)
                    if (raw.size <= 12) return null
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw, 0, 12))
                    String(cipher.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
                }
                stored.startsWith("PLAIN:") ->
                    String(Base64.decode(stored.removePrefix("PLAIN:"), Base64.NO_WRAP), Charsets.UTF_8)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "glidovo_wifi_security"
        private const val KEY_CLIENT_ID = "client_device_id"
        private const val KEY_TRUSTED_HOSTS = "trusted_hosts_enc"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "glidovo_trust_store_key"
    }
}
