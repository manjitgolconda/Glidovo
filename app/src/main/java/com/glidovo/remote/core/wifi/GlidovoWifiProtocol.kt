package com.glidovo.remote.core.wifi

import org.json.JSONObject
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class Glv2MessageType(val code: Byte) {
    MOUSE_MOVE(1),
    MOUSE_BUTTON(2),
    KEY_REPORT(3),
    CONSUMER_KEY(4),
    UNICODE_TEXT(5),
    SYSTEM_ACTION(6),
    HEARTBEAT_PING(7),
    HEARTBEAT_PONG(8),
    RELEASE_ALL(9),
    DISCONNECT(10),
    CAPABILITIES(11),
    ERROR(12);

    companion object {
        fun fromCode(code: Byte): Glv2MessageType? = entries.firstOrNull { it.code == code }
    }
}

data class Glv2Message(
    val type: Glv2MessageType,
    val flags: Byte,
    val sequence: Int,
    val payload: ByteArray
)

data class Glv2UdpMotion(
    val sessionId: Long,
    val sequence: Int,
    val timestampUs: Long,
    val dx: Short,
    val dy: Short,
    val wheel: Short,
    val pan: Short
)

data class Glv2SessionKeys(
    val tcpClientToServerKey: ByteArray,
    val tcpServerToClientKey: ByteArray,
    val udpSessionKey: ByteArray
)

data class PairingQrPayload(
    val version: Int,
    val serverId: String,
    val serverName: String,
    val os: String,
    val port: Int,
    val hostIps: List<String>,
    val tokenBase64: String,
    val expiresAtEpochSec: Long
) {
    companion object {
        fun parse(jsonText: String): PairingQrPayload? {
            return try {
                val obj = JSONObject(jsonText)
                val v = obj.optInt("v", 0)
                if (v != 2) return null
                val ipsArr = obj.optJSONArray("h") ?: return null
                val ips = List(ipsArr.length()) { ipsArr.optString(it) }.filter { it.isNotBlank() }
                val token = obj.optString("t").trim()
                val sid = obj.optString("id").trim()
                val port = obj.optInt("p", 0)
                if (ips.isEmpty() || token.isEmpty() || sid.isEmpty() || port !in 1..65535) return null
                PairingQrPayload(
                    version = v,
                    serverId = sid,
                    serverName = obj.optString("n").ifBlank { "Glidovo PC" },
                    os = obj.optString("os").ifBlank { "Windows" },
                    port = port,
                    hostIps = ips,
                    tokenBase64 = token,
                    expiresAtEpochSec = obj.optLong("exp", 0L)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * Byte-for-byte GLV2 binary codec shared with `desktop/src/Glidovo.Receiver/Protocol/Glv2Codec.cs`.
 */
object Glv2Codec {
    val MAGIC: ByteArray = byteArrayOf('G'.code.toByte(), 'L'.code.toByte(), 'V'.code.toByte(), '2'.code.toByte())
    const val PROTOCOL_VERSION: Byte = 2
    const val DEFAULT_PORT = 48720
    const val DISCOVERY_UDP_PORT = 48721
    const val MAX_TCP_FRAME_SIZE = 65_536
    const val INNER_HEADER_SIZE = 6
    const val UDP_HEADER_SIZE = 20
    const val UDP_PLAIN_SIZE = 16
    const val UDP_TAG_SIZE = 16
    const val UDP_WIRE_SIZE = UDP_HEADER_SIZE + UDP_PLAIN_SIZE + UDP_TAG_SIZE // 52 bytes

    fun encodeTcpAad(sessionId8: ByteArray): ByteArray {
        require(sessionId8.size >= 8)
        val out = ByteArray(13)
        System.arraycopy(MAGIC, 0, out, 0, 4)
        out[4] = PROTOCOL_VERSION
        System.arraycopy(sessionId8, 0, out, 5, 8)
        return out
    }

    fun encodeInnerMessage(msg: Glv2Message): ByteArray {
        val buf = ByteBuffer.allocate(INNER_HEADER_SIZE + msg.payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.put(msg.type.code)
        buf.put(msg.flags)
        buf.putInt(msg.sequence)
        buf.put(msg.payload)
        return buf.array()
    }

    fun decodeInnerMessage(plain: ByteArray): Glv2Message? {
        if (plain.size < INNER_HEADER_SIZE) return null
        val type = Glv2MessageType.fromCode(plain[0]) ?: return null
        val flags = plain[1]
        val buf = ByteBuffer.wrap(plain, 2, plain.size - 2).order(ByteOrder.BIG_ENDIAN)
        val seq = buf.int
        val payload = ByteArray(buf.remaining())
        buf.get(payload)
        return Glv2Message(type, flags, seq, payload)
    }

    fun encodeUdpMotion(m: Glv2UdpMotion, udpSessionKey: ByteArray): ByteArray {
        val header = ByteBuffer.allocate(UDP_HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
        header.put(MAGIC)
        header.put(PROTOCOL_VERSION)
        header.put(0)
        header.putShort(0)
        header.putLong(m.sessionId)
        header.putInt(m.sequence)
        val headerBytes = header.array()

        val plain = ByteBuffer.allocate(UDP_PLAIN_SIZE).order(ByteOrder.BIG_ENDIAN)
        plain.putLong(m.timestampUs)
        plain.putShort(m.dx)
        plain.putShort(m.dy)
        plain.putShort(m.wheel)
        plain.putShort(m.pan)

        val nonce = Glv2Crypto.buildUdpNonce(m.sequence)
        val sealed = Glv2Crypto.aesGcmEncrypt(udpSessionKey, nonce, plain.array(), headerBytes)

        val wire = ByteArray(UDP_HEADER_SIZE + sealed.size)
        System.arraycopy(headerBytes, 0, wire, 0, UDP_HEADER_SIZE)
        System.arraycopy(sealed, 0, wire, UDP_HEADER_SIZE, sealed.size)
        return wire
    }

    fun decodeUdpMotion(wire: ByteArray, udpSessionKey: ByteArray): Glv2UdpMotion? {
        if (wire.size != UDP_WIRE_SIZE) return null
        if (wire[0] != MAGIC[0] || wire[1] != MAGIC[1] || wire[2] != MAGIC[2] || wire[3] != MAGIC[3]) return null
        if (wire[4] != PROTOCOL_VERSION) return null
        val header = wire.copyOfRange(0, UDP_HEADER_SIZE)
        val hb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        hb.position(8)
        val sessionId = hb.long
        val seq = hb.int
        val nonce = Glv2Crypto.buildUdpNonce(seq)
        val plain = Glv2Crypto.tryAesGcmDecrypt(udpSessionKey, nonce, wire.copyOfRange(UDP_HEADER_SIZE, wire.size), header) ?: return null
        if (plain.size != UDP_PLAIN_SIZE) return null
        val pb = ByteBuffer.wrap(plain).order(ByteOrder.BIG_ENDIAN)
        return Glv2UdpMotion(sessionId, seq, pb.long, pb.short, pb.short, pb.short, pb.short)
    }

    fun encodeTcpFrame(payload: ByteArray): ByteArray {
        require(payload.isNotEmpty() && payload.size <= MAX_TCP_FRAME_SIZE) { "Invalid TCP frame length: ${payload.size}" }
        val out = ByteBuffer.allocate(4 + payload.size).order(ByteOrder.BIG_ENDIAN)
        out.putInt(payload.size)
        out.put(payload)
        return out.array()
    }

    fun readTcpFrame(input: InputStream): ByteArray? {
        return try {
            val dis = DataInputStream(input)
            val len = dis.readInt()
            if (len <= 0 || len > MAX_TCP_FRAME_SIZE) return null
            val body = ByteArray(len)
            dis.readFully(body)
            body
        } catch (_: EOFException) {
            null
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Standard cryptographic primitives matching `desktop/src/Glidovo.Receiver/Protocol/Glv2Crypto.cs`:
 * ECDH P-256 (SPKI DER), RFC 5869 HKDF-SHA256, PBKDF2-HMAC-SHA256 (100k iterations), HMAC-SHA256, AES-256-GCM.
 */
object Glv2Crypto {
    const val KEY_BYTES = 32
    const val NONCE_BYTES = 12
    const val TAG_BYTES = 16
    const val PBKDF2_ITERATIONS = 100_000
    const val DIR_CLIENT_TO_SERVER = 1
    const val DIR_SERVER_TO_CLIENT = 2
    const val DIR_UDP_MOTION = 3

    private val HKDF_INFO = "GLV2-KEYS-v2".toByteArray(Charsets.UTF_8)
    private val rng = SecureRandom()

    fun createEphemeralKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), rng)
        return kpg.generateKeyPair()
    }

    fun exportPublicKeySpki(kp: KeyPair): ByteArray = kp.public.encoded

    fun deriveEcdhSharedSecret(local: KeyPair, peerPublicKeySpki: ByteArray): ByteArray {
        val peerPub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerPublicKeySpki))
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(local.private)
        ka.doPhase(peerPub, true)
        return ka.generateSecret()
    }

    fun computeTranscriptHash(
        clientPubSpki: ByteArray,
        serverPubSpki: ByteArray,
        clientNonce: ByteArray,
        serverNonce: ByteArray,
        sessionId: ByteArray
    ): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        sha.update(clientPubSpki)
        sha.update(serverPubSpki)
        sha.update(clientNonce)
        sha.update(serverNonce)
        sha.update(sessionId)
        return sha.digest()
    }

    /** RFC 5869 HKDF-SHA256 matching .NET 8 `HKDF.DeriveKey(HashAlgorithmName.SHA256, ...)`. */
    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
        val prk = computeHmac(effectiveSalt, ikm)
        val out = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copy = minOf(t.size, length - offset)
            System.arraycopy(t, 0, out, offset, copy)
            offset += copy
            counter++
        }
        return out
    }

    fun deriveSessionKeys(sharedSecret: ByteArray, clientNonce: ByteArray, serverNonce: ByteArray): Glv2SessionKeys {
        val salt = ByteArray(clientNonce.size + serverNonce.size)
        System.arraycopy(clientNonce, 0, salt, 0, clientNonce.size)
        System.arraycopy(serverNonce, 0, salt, clientNonce.size, serverNonce.size)
        val okm = hkdfSha256(sharedSecret, salt, HKDF_INFO, KEY_BYTES * 3)
        return Glv2SessionKeys(
            tcpClientToServerKey = okm.copyOfRange(0, 32),
            tcpServerToClientKey = okm.copyOfRange(32, 64),
            udpSessionKey = okm.copyOfRange(64, 96)
        )
    }

    fun derivePinAuthKey(pin: String, salt: ByteArray): ByteArray {
        require(pin.length >= 6) { "PIN must be at least 6 digits" }
        require(salt.size >= 16) { "Salt must be at least 16 bytes" }
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BYTES * 8)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun computeHmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun buildTcpNonce(direction: Int, counter: Long): ByteArray =
        ByteBuffer.allocate(NONCE_BYTES).order(ByteOrder.BIG_ENDIAN).putInt(direction).putLong(counter).array()

    fun buildUdpNonce(sequence: Int): ByteArray =
        ByteBuffer.allocate(NONCE_BYTES).order(ByteOrder.BIG_ENDIAN)
            .putInt(DIR_UDP_MOTION)
            .putLong(sequence.toLong() and 0xFFFFFFFFL)
            .array()

    fun aesGcmEncrypt(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext)
    }

    fun tryAesGcmDecrypt(key: ByteArray, nonce: ByteArray, ciphertextAndTag: ByteArray, aad: ByteArray): ByteArray? {
        if (ciphertextAndTag.size < TAG_BYTES) return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertextAndTag)
        } catch (_: Exception) {
            null
        }
    }

    fun randomBytes(count: Int): ByteArray = ByteArray(count).also { rng.nextBytes(it) }
}

/** Rejects stale/duplicate/reordered UDP motion packets (wrap-safe 32-bit comparison). */
class SequenceTracker {
    private var hasMotion = false
    private var lastMotion = 0
    var receivedCount = 0L
        private set
    var droppedOrStaleCount = 0L
        private set

    fun acceptMotion(seq: Int): Boolean {
        if (!hasMotion) {
            hasMotion = true
            lastMotion = seq
            receivedCount++
            return true
        }
        val diff = seq - lastMotion
        if (diff <= 0) {
            droppedOrStaleCount++
            return false
        }
        if (diff > 1) droppedOrStaleCount += (diff - 1)
        lastMotion = seq
        receivedCount++
        return true
    }

    fun reset() {
        hasMotion = false
        lastMotion = 0
        receivedCount = 0L
        droppedOrStaleCount = 0L
    }
}
