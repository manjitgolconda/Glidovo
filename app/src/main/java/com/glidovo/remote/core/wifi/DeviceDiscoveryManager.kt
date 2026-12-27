package com.glidovo.remote.core.wifi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

data class DiscoveredDesktop(
    val serverId: String,
    val name: String,
    val host: String,
    val port: Int,
    val os: String,
    val version: String,
    val capabilities: String,
    val source: String
)

/**
 * Dual local-network discovery:
 * 1. Native Android `NsdManager` (`_glidovo._tcp.`)
 * 2. Scoped hotspot-friendly UDP `48721` discovery probe (`GLV2_DISCOVER`)
 *
 * Works across Wi-Fi routers, Android mobile hotspots, and Windows mobile hotspots without
 * performing aggressive port scans.
 */
class DeviceDiscoveryManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var beaconJob: Job? = null

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _devices = MutableStateFlow<List<DiscoveredDesktop>>(emptyList())
    val devices: StateFlow<List<DiscoveredDesktop>> = _devices.asStateFlow()

    private val _diagnosticMessage = MutableStateFlow<String?>(null)
    val diagnosticMessage: StateFlow<String?> = _diagnosticMessage.asStateFlow()

    fun startDiscovery() {
        stopDiscovery()
        _devices.value = emptyList()
        _diagnosticMessage.value = null
        _isScanning.value = true

        // 1. NsdManager mDNS discovery
        try {
            multicastLock = wifiManager?.createMulticastLock("glidovo-mdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) {}
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!serviceInfo.serviceType.contains("_glidovo")) return
                    try {
                        @Suppress("DEPRECATION")
                        nsdManager?.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                val host = info.host?.hostAddress ?: return
                                val id = info.attributes["id"]?.toString(Charsets.UTF_8) ?: "$host:${info.port}"
                                val name = info.attributes["name"]?.toString(Charsets.UTF_8) ?: info.serviceName
                                val os = info.attributes["os"]?.toString(Charsets.UTF_8) ?: "Windows"
                                val ver = info.attributes["ver"]?.toString(Charsets.UTF_8) ?: "1.1.0"
                                val caps = info.attributes["caps"]?.toString(Charsets.UTF_8) ?: ""
                                addOrUpdate(DiscoveredDesktop(id, name, host, info.port, os, ver, caps, "mDNS"))
                            }
                        })
                    } catch (_: Exception) {
                    }
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    _diagnosticMessage.value = "mDNS unavailable — using direct hotspot discovery."
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            discoveryListener = listener
            nsdManager?.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
            _diagnosticMessage.value = "mDNS unavailable — using direct hotspot discovery."
        }

        // 2. Scoped UDP 48721 discovery beacon (works on Android & Windows hotspots)
        beaconJob = scope.launch(Dispatchers.IO) {
            runUdpBeaconProbe()
        }
    }

    fun stopDiscovery() {
        _isScanning.value = false
        beaconJob?.cancel()
        beaconJob = null
        discoveryListener?.let {
            try { nsdManager?.stopServiceDiscovery(it) } catch (_: Exception) {}
        }
        discoveryListener = null
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {}
        multicastLock = null
    }

    private fun runUdpBeaconProbe() {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 700
            }
            val payload = "GLV2_DISCOVER".toByteArray(Charsets.US_ASCII)
            val targets = collectBroadcastTargets()
            repeat(3) {
                for (target in targets) {
                    try {
                        socket.send(DatagramPacket(payload, payload.size, target, Glv2Codec.DISCOVERY_UDP_PORT))
                    } catch (_: Exception) {}
                }
                val buf = ByteArray(1024)
                val end = System.currentTimeMillis() + 900L
                while (System.currentTimeMillis() < end) {
                    try {
                        val resp = DatagramPacket(buf, buf.size)
                        socket.receive(resp)
                        val json = JSONObject(String(resp.data, 0, resp.length, Charsets.UTF_8))
                        if (json.optInt("v", 0) != 2) continue
                        val host = resp.address?.hostAddress ?: continue
                        val id = json.optString("id").ifBlank { "$host:${json.optInt("p")}" }
                        val dev = DiscoveredDesktop(
                            serverId = id,
                            name = json.optString("n").ifBlank { "Glidovo PC" },
                            host = host,
                            port = json.optInt("p", Glv2Codec.DEFAULT_PORT),
                            os = json.optString("os").ifBlank { "Windows" },
                            version = json.optString("ver").ifBlank { "1.1.0" },
                            capabilities = json.optString("caps"),
                            source = "UDP"
                        )
                        addOrUpdate(dev)
                    } catch (_: SocketTimeoutException) {
                        break
                    } catch (_: Exception) {}
                }
            }
            if (_devices.value.isEmpty() && _diagnosticMessage.value == null) {
                _diagnosticMessage.value = "No PC found yet. Ensure Glidovo Desktop Receiver is running on the same Wi-Fi/Hotspot and Windows Firewall allows ports 48720–48721, or use QR / Manual IP."
            }
        } catch (_: Exception) {
            _diagnosticMessage.value = "Discovery failed — try QR code pairing or enter the PC IP manually."
        } finally {
            socket?.close()
            _isScanning.value = false
        }
    }

    private fun collectBroadcastTargets(): List<InetAddress> {
        val set = LinkedHashSet<InetAddress>()
        try {
            set.add(InetAddress.getByName("255.255.255.255"))
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return set.toList()
            for (nic in interfaces) {
                if (!nic.isUp || nic.isLoopback) continue
                for (ia in nic.interfaceAddresses) {
                    val addr = ia.address
                    if (addr is Inet4Address && ia.broadcast != null) {
                        set.add(ia.broadcast)
                    }
                }
            }
        } catch (_: Exception) {}
        return set.toList()
    }

    private fun addOrUpdate(dev: DiscoveredDesktop) {
        val current = _devices.value
        val next = current.filterNot { it.serverId == dev.serverId || (it.host == dev.host && it.port == dev.port) } + dev
        _devices.value = next.sortedBy { it.name.lowercase() }
    }

    companion object {
        const val SERVICE_TYPE = "_glidovo._tcp."
    }
}
