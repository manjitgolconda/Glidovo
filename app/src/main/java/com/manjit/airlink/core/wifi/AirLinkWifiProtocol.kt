package com.manjit.airlink.core.wifi

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class WifiPacketType(val code: Byte) {
    MOUSE_MOVE(1),
    MOUSE_BUTTON(2),
    KEY_EVENT(3),
    CONSUMER_KEY(4),
    HEARTBEAT(5),
    RELEASE_ALL(6),
    ACK(7);

    companion object {
        fun fromCode(code: Byte): WifiPacketType? = entries.firstOrNull { it.code == code }
    }
}

data class WifiPacket(
    val type: WifiPacketType,
    val sequence: Int,
    val timestampUs: Long,
    val payload: ByteArray,
    val flags: Byte = 0
)

/**
 * Framed binary wire protocol shared byte-for-byte with `windows-receiver/Protocol/AirLinkPacket.cs`.
 *
 * Layout (big-endian):
 * `[magic:4 "AL01"][version:1 = 1][type:1][flags:1][reserved:1][seq:4][timestampUs:8][payload:N]`
 *
 * NOTE: Including this protocol library does NOT add `INTERNET` permission to the default
 * Bluetooth-only Android build.
 */
object WifiPacketCodec {
    val MAGIC: ByteArray = byteArrayOf('A'.code.toByte(), 'L'.code.toByte(), '0'.code.toByte(), '1'.code.toByte())
    const val VERSION: Byte = 1
    const val HEADER_SIZE = 20
    const val MAX_PAYLOAD_SIZE = 256

    fun encode(packet: WifiPacket): ByteArray {
        require(packet.payload.size <= MAX_PAYLOAD_SIZE) { "Payload exceeds $MAX_PAYLOAD_SIZE bytes" }
        val buf = ByteBuffer.allocate(HEADER_SIZE + packet.payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.put(MAGIC)
        buf.put(VERSION)
        buf.put(packet.type.code)
        buf.put(packet.flags)
        buf.put(0)
        buf.putInt(packet.sequence)
        buf.putLong(packet.timestampUs)
        buf.put(packet.payload)
        return buf.array()
    }

    fun decode(bytes: ByteArray): WifiPacket? {
        if (bytes.size < HEADER_SIZE || bytes.size > HEADER_SIZE + MAX_PAYLOAD_SIZE) return null
        if (bytes[0] != MAGIC[0] || bytes[1] != MAGIC[1] || bytes[2] != MAGIC[2] || bytes[3] != MAGIC[3]) return null
        if (bytes[4] != VERSION) return null
        val type = WifiPacketType.fromCode(bytes[5]) ?: return null
        val flags = bytes[6]
        val buf = ByteBuffer.wrap(bytes, 8, bytes.size - 8).order(ByteOrder.BIG_ENDIAN)
        val seq = buf.int
        val ts = buf.long
        val payload = ByteArray(buf.remaining())
        buf.get(payload)
        return WifiPacket(type = type, sequence = seq, timestampUs = ts, payload = payload, flags = flags)
    }
}

/**
 * Rejects stale/duplicate/out-of-order mouse motion packets while preserving reliable button/key
 * transitions without dropping out-of-order deliveries inside a sliding window.
 */
class SequenceTracker(private val reliableWindow: Int = 256) {
    private var hasMotion = false
    private var lastMotionSeq = 0
    private val seenReliable = LinkedHashSet<Int>()

    /** Returns true if this motion packet is strictly newer (wrap-safe signed 32-bit comparison). */
    fun acceptMotion(seq: Int): Boolean {
        if (!hasMotion) {
            hasMotion = true
            lastMotionSeq = seq
            return true
        }
        val diff = seq - lastMotionSeq
        if (diff <= 0) return false
        lastMotionSeq = seq
        return true
    }

    /** Returns true if this reliable control/button/key packet has not been processed recently. */
    fun acceptReliable(seq: Int): Boolean {
        if (!seenReliable.add(seq)) return false
        while (seenReliable.size > reliableWindow) {
            val oldest = seenReliable.iterator()
            if (oldest.hasNext()) {
                oldest.next()
                oldest.remove()
            }
        }
        return true
    }

    fun reset() {
        hasMotion = false
        lastMotionSeq = 0
        seenReliable.clear()
    }
}

/**
 * Standard authenticated encryption using JDK/Android `AES/GCM/NoPadding` (256-bit key,
 * 12-byte random nonce prepended to ciphertext, 128-bit GCM authentication tag).
 * No custom cryptographic primitives are used.
 */
class WifiSessionCipher(keyBytes: ByteArray) {
    private val secretKey: SecretKeySpec
    private val rng = SecureRandom()

    init {
        require(keyBytes.size == KEY_BYTES) { "AES-256-GCM requires a $KEY_BYTES-byte key" }
        secretKey = SecretKeySpec(keyBytes.copyOf(), "AES")
    }

    fun encrypt(plaintext: ByteArray, associatedData: ByteArray? = null): ByteArray {
        val nonce = ByteArray(NONCE_BYTES)
        rng.nextBytes(nonce)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, nonce))
        if (associatedData != null) cipher.updateAAD(associatedData)
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(NONCE_BYTES + ciphertext.size).also { out ->
            System.arraycopy(nonce, 0, out, 0, NONCE_BYTES)
            System.arraycopy(ciphertext, 0, out, NONCE_BYTES, ciphertext.size)
        }
    }

    fun decrypt(frame: ByteArray, associatedData: ByteArray? = null): ByteArray {
        require(frame.size >= NONCE_BYTES + TAG_BYTES) { "Encrypted frame too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(TAG_BITS, frame, 0, NONCE_BYTES)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        if (associatedData != null) cipher.updateAAD(associatedData)
        return cipher.doFinal(frame, NONCE_BYTES, frame.size - NONCE_BYTES)
    }

    companion object {
        const val KEY_BYTES = 32
        const val NONCE_BYTES = 12
        const val TAG_BYTES = 16
        private const val TAG_BITS = TAG_BYTES * 8
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PBKDF2_ITERATIONS = 100_000

        fun deriveSessionKey(pin: String, salt: ByteArray): ByteArray {
            require(pin.length >= 6) { "Pairing PIN must be at least 6 characters" }
            require(salt.size >= 16) { "Salt must be at least 16 bytes" }
            val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BYTES * 8)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            return factory.generateSecret(spec).encoded
        }
    }
}
