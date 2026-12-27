package com.glidovo.remote.core.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.util.Base64
import com.glidovo.remote.core.hid.HidConstants
import com.glidovo.remote.core.transport.ConnectionMode
import com.glidovo.remote.core.transport.GlidovoSystemAction
import com.glidovo.remote.core.transport.InputTransport
import com.glidovo.remote.core.transport.NetworkPerformanceMonitor
import com.glidovo.remote.core.transport.TransportMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

sealed interface WifiConnectionState {
    data object Disconnected : WifiConnectionState
    data class Connecting(val host: String, val port: Int, val label: String) : WifiConnectionState
    data class Connected(val serverId: String, val serverName: String, val host: String, val port: Int, val mode: ConnectionMode) : WifiConnectionState
    data class Error(val message: String) : WifiConnectionState
}

/**
 * Production GLV2 Wi-Fi / Hotspot transport:
 * - Encrypted TCP channel (`48720`) for handshake, pairing, buttons, keyboard, media, Unicode, system actions & heartbeats.
 * - Encrypted UDP channel (`48720`) for low-latency relative pointer motion (seamless TCP fallback if blocked).
 * - Automatic exponential reconnect backoff and network-change detection.
 * - Always sends `RELEASE_ALL` on disconnect to prevent stuck keys or mouse buttons.
 */
class WiFiTransport(
    context: Context,
    private val securityManager: SecurityManager,
    private val scope: CoroutineScope
) : InputTransport {

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val perfMonitor = NetworkPerformanceMonitor()

    @Volatile private var activeMode: ConnectionMode = ConnectionMode.WIFI
    override val mode: ConnectionMode get() = activeMode

    @Volatile private var tcpSocket: Socket? = null
    @Volatile private var tcpOut: OutputStream? = null
    @Volatile private var udpSocket: DatagramSocket? = null
    @Volatile private var udpAddr: InetAddress? = null
    @Volatile private var udpPort: Int = Glv2Codec.DEFAULT_PORT
    @Volatile private var sessionKeys: Glv2SessionKeys? = null
    @Volatile private var sessionIdLong: Long = 0L
    @Volatile private var tcpAad: ByteArray? = null
    @Volatile private var udpAvailable: Boolean = false
    @Volatile private var connectedSinceMs: Long = 0L

    private val sendLock = Any()
    private val tcpSendCounter = AtomicLong(0L)
    private val udpSeq = AtomicInteger(0)
    private val tcpSeq = AtomicInteger(0)

    private var readerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var lastReconnectTarget: TrustedWifiHost? = null
    private var userDisconnected = false
    private var networkCallbackRegistered = false

    private val _state = MutableStateFlow<WifiConnectionState>(WifiConnectionState.Disconnected)
    val state: StateFlow<WifiConnectionState> = _state.asStateFlow()

    private val _metrics = MutableStateFlow(TransportMetrics(activeTransport = ConnectionMode.WIFI))
    override val metrics: StateFlow<TransportMetrics> = _metrics.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    override val isReady: Boolean
        get() = _state.value is WifiConnectionState.Connected && tcpOut != null && sessionKeys != null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            if (_state.value is WifiConnectionState.Connected) {
                _events.tryEmit("Network lost — releasing inputs and waiting to reconnect.")
                handleDrop("Network lost")
            }
        }
    }

    fun setConnectionMode(newMode: ConnectionMode) {
        if (newMode == ConnectionMode.WIFI || newMode == ConnectionMode.HOTSPOT) {
            activeMode = newMode
        }
    }

    fun connectWithQr(payload: PairingQrPayload, mode: ConnectionMode = ConnectionMode.WIFI) {
        activeMode = mode
        val nowSec = System.currentTimeMillis() / 1000L
        if (payload.expiresAtEpochSec in 1 until nowSec) {
            _state.value = WifiConnectionState.Error("QR code expired — click 'New Code' on Desktop Receiver.")
            return
        }
        val token = try {
            Base64.decode(payload.tokenBase64, Base64.DEFAULT)
        } catch (_: Exception) {
            _state.value = WifiConnectionState.Error("Invalid QR pairing token.")
            return
        }
        userDisconnected = false
        reconnectJob?.cancel()
        scope.launch(Dispatchers.IO) {
            var lastErr = "Could not reach any host address in QR code."
            for (ip in payload.hostIps) {
                val ok = connectInternal(
                    host = ip,
                    port = payload.port,
                    authMode = "qr",
                    authSecret = token,
                    expectedPin = null,
                    label = payload.serverName
                )
                if (ok) return@launch
                lastErr = (_state.value as? WifiConnectionState.Error)?.message ?: lastErr
            }
            _state.value = WifiConnectionState.Error(lastErr)
        }
    }

    fun connectWithPin(host: String, port: Int, pin: String, label: String = host, mode: ConnectionMode = ConnectionMode.WIFI) {
        activeMode = mode
        if (pin.length < 6) {
            _state.value = WifiConnectionState.Error("PIN must be 6 digits.")
            return
        }
        userDisconnected = false
        reconnectJob?.cancel()
        scope.launch(Dispatchers.IO) {
            connectInternal(host.trim(), port, "pin", null, pin.trim(), label)
        }
    }

    fun connectTrusted(trusted: TrustedWifiHost, mode: ConnectionMode = activeMode) {
        activeMode = mode
        val key = try {
            Base64.decode(trusted.trustKeyBase64, Base64.NO_WRAP)
        } catch (_: Exception) {
            _state.value = WifiConnectionState.Error("Stored pairing credential corrupted. Please re-pair.")
            return
        }
        lastReconnectTarget = trusted
        userDisconnected = false
        reconnectJob?.cancel()
        scope.launch(Dispatchers.IO) {
            connectInternal(trusted.host, trusted.port, "trusted", key, null, trusted.name)
        }
    }

    private fun connectInternal(
        host: String,
        port: Int,
        authMode: String,
        authSecret: ByteArray?,
        expectedPin: String?,
        label: String
    ): Boolean {
        closeSocketsOnly()
        _state.value = WifiConnectionState.Connecting(host, port, label)
        perfMonitor.reset()

        return try {
            val socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(host, port), 5_000)
            socket.soTimeout = 10_000
            val out = socket.getOutputStream()
            val input = socket.getInputStream()

            // 1. Send ClientHello
            val clientEcdh = Glv2Crypto.createEphemeralKeyPair()
            val cpk = Glv2Crypto.exportPublicKeySpki(clientEcdh)
            val cnonce = Glv2Crypto.randomBytes(16)
            val clientName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val helloJson = JSONObject().apply {
                put("t", "hello")
                put("v", Glv2Codec.PROTOCOL_VERSION.toInt())
                put("cid", securityManager.clientDeviceId)
                put("cn", clientName)
                put("cpk", Base64.encodeToString(cpk, Base64.NO_WRAP))
                put("cnonce", Base64.encodeToString(cnonce, Base64.NO_WRAP))
                put("mode", authMode)
            }
            out.write(Glv2Codec.encodeTcpFrame(helloJson.toString().toByteArray(Charsets.UTF_8)))
            out.flush()

            // 2. Read ServerHello
            val helloOkRaw = Glv2Codec.readTcpFrame(input) ?: run {
                socket.close()
                _state.value = WifiConnectionState.Error("Receiver closed connection during handshake.")
                return false
            }
            val helloOk = JSONObject(String(helloOkRaw, Charsets.UTF_8))
            if (helloOk.optString("t") == "err") {
                socket.close()
                _state.value = WifiConnectionState.Error(helloOk.optString("msg", "Handshake rejected."))
                return false
            }

            val serverId = helloOk.getString("sid")
            val serverName = helloOk.optString("sn", label)
            val serverOs = helloOk.optString("os", "Windows")
            val spk = Base64.decode(helloOk.getString("spk"), Base64.NO_WRAP)
            val snonce = Base64.decode(helloOk.getString("snonce"), Base64.NO_WRAP)
            val salt = Base64.decode(helloOk.optString("salt", ""), Base64.NO_WRAP)
            val sessBytes = Base64.decode(helloOk.getString("sess"), Base64.NO_WRAP)
            val sessLong = ByteBuffer.wrap(sessBytes).order(ByteOrder.BIG_ENDIAN).long

            val authKey = when (authMode) {
                "pin" -> Glv2Crypto.derivePinAuthKey(expectedPin!!, salt)
                else -> authSecret!!
            }

            val shared = Glv2Crypto.deriveEcdhSharedSecret(clientEcdh, spk)
            val keys = Glv2Crypto.deriveSessionKeys(shared, cnonce, snonce)
            val transcript = Glv2Crypto.computeTranscriptHash(cpk, spk, cnonce, snonce, sessBytes)
            val mac = Glv2Crypto.computeHmac(authKey, transcript)
            val aad = Glv2Codec.encodeTcpAad(sessBytes)

            // 3. Send ClientAuth (server prompts user approval if qr/pin)
            socket.soTimeout = 45_000
            val authJson = JSONObject().apply {
                put("t", "auth")
                put("mac", Base64.encodeToString(mac, Base64.NO_WRAP))
            }
            out.write(Glv2Codec.encodeTcpFrame(authJson.toString().toByteArray(Charsets.UTF_8)))
            out.flush()

            // 4. Read encrypted CAPABILITIES frame (carries new trustKey for qr/pin pairing)
            val firstFrame = Glv2Codec.readTcpFrame(input) ?: run {
                socket.close()
                _state.value = WifiConnectionState.Error("Pairing declined or timed out.")
                return false
            }
            // If server replied with plaintext JSON error before encryption
            if (firstFrame.firstOrNull() == '{'.code.toByte()) {
                val errObj = JSONObject(String(firstFrame, Charsets.UTF_8))
                socket.close()
                _state.value = WifiConnectionState.Error(errObj.optString("msg", "Authentication failed."))
                return false
            }
            if (firstFrame.size < 8 + Glv2Crypto.TAG_BYTES) {
                socket.close()
                _state.value = WifiConnectionState.Error("Invalid server capabilities frame.")
                return false
            }

            val sCounter = ByteBuffer.wrap(firstFrame, 0, 8).order(ByteOrder.BIG_ENDIAN).long
            val sNonce = Glv2Crypto.buildTcpNonce(Glv2Crypto.DIR_SERVER_TO_CLIENT, sCounter)
            val capsPlain = Glv2Crypto.tryAesGcmDecrypt(
                keys.tcpServerToClientKey, sNonce, firstFrame.copyOfRange(8, firstFrame.size), aad
            ) ?: run {
                socket.close()
                _state.value = WifiConnectionState.Error("Failed to decrypt server confirmation.")
                return false
            }
            val capsMsg = Glv2Codec.decodeInnerMessage(capsPlain)
            val capsJson = JSONObject(String(capsMsg?.payload ?: ByteArray(0), Charsets.UTF_8))
            val newTrustB64 = capsJson.optString("trustKey", "")
            val remoteUdpPort = capsJson.optInt("udpPort", port)

            if (newTrustB64.isNotBlank() && newTrustB64 != "null") {
                val saved = TrustedWifiHost(serverId, serverName, host, port, serverOs, newTrustB64, System.currentTimeMillis())
                securityManager.saveTrustedHost(saved)
                lastReconnectTarget = saved
            } else {
                securityManager.getTrustedHost(serverId)?.let {
                    val updated = it.copy(host = host, port = port, lastConnectedMs = System.currentTimeMillis())
                    securityManager.saveTrustedHost(updated)
                    lastReconnectTarget = updated
                }
            }

            socket.soTimeout = 0
            tcpSocket = socket
            tcpOut = out
            sessionKeys = keys
            sessionIdLong = sessLong
            tcpAad = aad
            tcpSendCounter.set(0L)
            udpSeq.set(0)
            tcpSeq.set(0)
            connectedSinceMs = System.currentTimeMillis()

            // Set up UDP socket for low-latency pointer motion (falls back to TCP if unreachable)
            try {
                udpAddr = InetAddress.getByName(host)
                udpPort = remoteUdpPort
                udpSocket = DatagramSocket()
                udpAvailable = true
            } catch (_: Exception) {
                udpAvailable = false
            }

            registerNetworkCallback()
            _state.value = WifiConnectionState.Connected(serverId, serverName, host, port, activeMode)
            _metrics.value = perfMonitor.snapshot(activeMode, serverName, "$host:$port", connectedSinceMs, udpAvailable)
            _events.tryEmit("Connected to $serverName via ${activeMode.label}")

            startReaderAndHeartbeat(socket, keys, aad, sCounter + 1L, serverName, "$host:$port")
            true
        } catch (e: Exception) {
            closeSocketsOnly()
            _state.value = WifiConnectionState.Error(e.message ?: "Unable to connect to $host:$port")
            false
        }
    }

    private fun startReaderAndHeartbeat(
        socket: Socket,
        keys: Glv2SessionKeys,
        aad: ByteArray,
        initialServerCounter: Long,
        serverName: String,
        endpoint: String
    ) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            var expectedCounter = initialServerCounter
            try {
                val input = socket.getInputStream()
                while (isActive && !socket.isClosed) {
                    val frame = Glv2Codec.readTcpFrame(input) ?: break
                    if (frame.size < 8 + Glv2Crypto.TAG_BYTES) break
                    val counter = ByteBuffer.wrap(frame, 0, 8).order(ByteOrder.BIG_ENDIAN).long
                    if (counter != expectedCounter) break
                    expectedCounter++
                    val nonce = Glv2Crypto.buildTcpNonce(Glv2Crypto.DIR_SERVER_TO_CLIENT, counter)
                    val plain = Glv2Crypto.tryAesGcmDecrypt(
                        keys.tcpServerToClientKey, nonce, frame.copyOfRange(8, frame.size), aad
                    ) ?: break
                    val msg = Glv2Codec.decodeInnerMessage(plain) ?: break
                    if (msg.type == Glv2MessageType.HEARTBEAT_PONG && msg.payload.size >= 16) {
                        val bb = ByteBuffer.wrap(msg.payload).order(ByteOrder.BIG_ENDIAN)
                        val sentNs = bb.long
                        val udpRecv = bb.int.toLong() and 0xFFFFFFFFL
                        val udpDrop = bb.int.toLong() and 0xFFFFFFFFL
                        perfMonitor.recordRttNanos(System.nanoTime() - sentNs)
                        perfMonitor.recordUdpStats(udpRecv, udpDrop)
                        _metrics.value = perfMonitor.snapshot(activeMode, serverName, endpoint, connectedSinceMs, udpAvailable)
                    } else if (msg.type == Glv2MessageType.DISCONNECT) {
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                if (!userDisconnected && tcpSocket === socket) {
                    handleDrop("Connection interrupted")
                }
            }
        }

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && isReady) {
                val payload = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(System.nanoTime()).array()
                sendTcpEncrypted(Glv2MessageType.HEARTBEAT_PING, payload)
                delay(1_000L)
            }
        }
    }

    override fun sendHidReport(reportId: Byte, data: ByteArray): Boolean {
        if (!isReady) return false
        return when (reportId) {
            HidConstants.REPORT_ID_MOUSE -> {
                if (data.size < 5) return false
                val buttons = data[0].toInt() and 0x1F
                val dx = data[1].toInt()
                val dy = data[2].toInt()
                val wheel = data[3].toInt()
                val pan = data[4].toInt()
                val bOk = sendTcpEncrypted(Glv2MessageType.MOUSE_BUTTON, byteArrayOf(buttons.toByte()))
                if (dx != 0 || dy != 0 || wheel != 0 || pan != 0) {
                    sendMotion(dx, dy, wheel, pan)
                } else bOk
            }
            HidConstants.REPORT_ID_KEYBOARD -> {
                if (data.size < 8) return false
                sendTcpEncrypted(Glv2MessageType.KEY_REPORT, data.copyOf(8))
            }
            HidConstants.REPORT_ID_CONSUMER -> {
                if (data.size < 2) return false
                val usage = (data[0].toInt() and 0xFF) or ((data[1].toInt() and 0xFF) shl 8)
                val payload = ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(usage.toShort()).array()
                sendTcpEncrypted(Glv2MessageType.CONSUMER_KEY, payload)
            }
            else -> false
        }
    }

    override fun sendUnicodeText(text: String): Boolean {
        if (!isReady || text.isEmpty()) return false
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > 4096) return false
        return sendTcpEncrypted(Glv2MessageType.UNICODE_TEXT, bytes)
    }

    override fun sendSystemAction(action: GlidovoSystemAction): Boolean {
        if (!isReady) return false
        return sendTcpEncrypted(Glv2MessageType.SYSTEM_ACTION, byteArrayOf(action.code))
    }

    override fun releaseAll() {
        if (isReady) sendTcpEncrypted(Glv2MessageType.RELEASE_ALL, ByteArray(0))
    }

    fun disconnect() {
        userDisconnected = true
        reconnectJob?.cancel()
        try {
            if (isReady) {
                sendTcpEncrypted(Glv2MessageType.RELEASE_ALL, ByteArray(0))
                sendTcpEncrypted(Glv2MessageType.DISCONNECT, ByteArray(0))
            }
        } catch (_: Exception) {}
        closeSocketsOnly()
        _state.value = WifiConnectionState.Disconnected
        _metrics.value = TransportMetrics(activeTransport = activeMode)
    }

    private fun sendMotion(dx: Int, dy: Int, wheel: Int, pan: Int): Boolean {
        val keys = sessionKeys ?: return false
        val uSock = udpSocket
        val addr = udpAddr
        if (udpAvailable && uSock != null && addr != null) {
            try {
                val seq = udpSeq.incrementAndGet()
                val motion = Glv2UdpMotion(
                    sessionId = sessionIdLong,
                    sequence = seq,
                    timestampUs = System.nanoTime() / 1_000L,
                    dx = dx.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort(),
                    dy = dy.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort(),
                    wheel = wheel.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort(),
                    pan = pan.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                )
                val wire = Glv2Codec.encodeUdpMotion(motion, keys.udpSessionKey)
                uSock.send(DatagramPacket(wire, wire.size, addr, udpPort))
                return true
            } catch (_: Exception) {
                // Seamless fallback to reliable encrypted TCP
                udpAvailable = false
            }
        }
        val payload = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
            .putShort(dx.toShort()).putShort(dy.toShort())
            .putShort(wheel.toShort()).putShort(pan.toShort())
            .array()
        return sendTcpEncrypted(Glv2MessageType.MOUSE_MOVE, payload)
    }

    private fun sendTcpEncrypted(type: Glv2MessageType, payload: ByteArray): Boolean {
        val out = tcpOut ?: return false
        val keys = sessionKeys ?: return false
        val aad = tcpAad ?: return false
        return try {
            synchronized(sendLock) {
                val counter = tcpSendCounter.getAndIncrement()
                val nonce = Glv2Crypto.buildTcpNonce(Glv2Crypto.DIR_CLIENT_TO_SERVER, counter)
                val inner = Glv2Codec.encodeInnerMessage(Glv2Message(type, 0, tcpSeq.incrementAndGet(), payload))
                val sealed = Glv2Crypto.aesGcmEncrypt(keys.tcpClientToServerKey, nonce, inner, aad)
                val body = ByteArray(8 + sealed.size)
                ByteBuffer.wrap(body, 0, 8).order(ByteOrder.BIG_ENDIAN).putLong(counter)
                System.arraycopy(sealed, 0, body, 8, sealed.size)
                out.write(Glv2Codec.encodeTcpFrame(body))
                out.flush()
            }
            true
        } catch (_: Exception) {
            if (!userDisconnected) handleDrop("Write failed")
            false
        }
    }

    private fun handleDrop(reason: String) {
        closeSocketsOnly()
        _state.value = WifiConnectionState.Disconnected
        _metrics.value = TransportMetrics(activeTransport = activeMode)
        val target = lastReconnectTarget ?: return
        if (userDisconnected) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            val delays = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
            for (waitMs in delays) {
                delay(waitMs)
                if (userDisconnected) return@launch
                _events.tryEmit("$reason — reconnecting to ${target.name}…")
                val key = try { Base64.decode(target.trustKeyBase64, Base64.NO_WRAP) } catch (_: Exception) { return@launch }
                if (connectInternal(target.host, target.port, "trusted", key, null, target.name)) return@launch
            }
        }
    }

    private fun closeSocketsOnly() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        readerJob?.cancel()
        readerJob = null
        try { tcpSocket?.close() } catch (_: Exception) {}
        tcpSocket = null
        tcpOut = null
        try { udpSocket?.close() } catch (_: Exception) {}
        udpSocket = null
        sessionKeys = null
        tcpAad = null
        udpAvailable = false
        unregisterNetworkCallback()
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        } catch (_: Exception) {}
    }

    private fun unregisterNetworkCallback() {
        if (!networkCallbackRegistered) return
        try { connectivityManager?.unregisterNetworkCallback(networkCallback) } catch (_: Exception) {}
        networkCallbackRegistered = false
    }

    fun cleanup() {
        disconnect()
    }
}
