package com.previa.app.multiplayer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WifiRoomTransport : RoomTransport {
    override val type: RoomTransportType = RoomTransportType.WIFI_QR

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Host state
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val clients = ConcurrentHashMap<String, ClientConnection>()

    // Client state
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null

    private data class ClientConnection(
        val id: String,
        val socket: Socket,
        val writer: BufferedWriter
    )

    fun startHost(preferredPort: Int = DEFAULT_PORT, listener: RoomTransport.HostListener): Int {
        close()
        val server = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(preferredPort))
            }
        } catch (_: Exception) {
            ServerSocket(0)
        }
        serverSocket = server
        val boundPort = server.localPort

        acceptJob = scope.launch {
            try {
                while (isActive && !server.isClosed) {
                    val socket = server.accept()
                    val clientId = UUID.randomUUID().toString().take(8)
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    val conn = ClientConnection(clientId, socket, writer)
                    clients[clientId] = conn
                    listener.onClientConnected(clientId)

                    launch {
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                            while (isActive && !socket.isClosed) {
                                val line = reader.readLine() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isNotEmpty()) {
                                    runCatching { JSONObject(trimmed) }.getOrNull()?.let { json ->
                                        listener.onClientMessage(clientId, json)
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // Desconexión normal o socket cerrado
                        } finally {
                            clients.remove(clientId)
                            runCatching { socket.close() }
                            listener.onClientDisconnected(clientId)
                        }
                    }
                }
            } catch (e: Exception) {
                if (!server.isClosed) {
                    listener.onHostError("Error en servidor Wi-Fi: ${e.message ?: "desconocido"}")
                }
            }
        }
        return boundPort
    }

    fun connectToHost(hostIps: List<String>, port: Int, listener: RoomTransport.ClientListener) {
        close()
        val orderedIps = orderTargetsByLocalSubnet(hostIps)
        if (orderedIps.isEmpty()) {
            listener.onClientError("No se encontró una dirección IP válida del anfitrión.")
            return
        }
        clientReadJob = scope.launch {
            var connectedSocket: Socket? = null
            var lastError: Exception? = null
            val perAttemptTimeoutMs = if (orderedIps.size > 1) 2800 else 5500

            for (candidateIp in orderedIps) {
                if (!isActive) break
                val attemptSocket = Socket()
                try {
                    attemptSocket.connect(InetSocketAddress(candidateIp, port), perAttemptTimeoutMs)
                    connectedSocket = attemptSocket
                    break
                } catch (e: Exception) {
                    lastError = e
                    runCatching { attemptSocket.close() }
                }
            }

            if (connectedSocket == null) {
                val localIp = getLocalWifiIpAddress()
                val primaryTarget = orderedIps.first()
                val subnetHint = if (localIp != "127.0.0.1" && subnetPrefix24(localIp) != subnetPrefix24(primaryTarget)) {
                    " Asegúrate de que ambos celulares estén en el mismo Wi-Fi o Hotspot (tu IP: $localIp, sala: $primaryTarget)."
                } else {
                    ""
                }
                listener.onClientError(
                    "No se pudo conectar a $primaryTarget:$port (${lastError?.message ?: "tiempo agotado"}).$subnetHint"
                )
                return@launch
            }

            try {
                clientSocket = connectedSocket
                clientWriter = BufferedWriter(OutputStreamWriter(connectedSocket.getOutputStream(), Charsets.UTF_8))
                listener.onConnected()

                val reader = BufferedReader(InputStreamReader(connectedSocket.getInputStream(), Charsets.UTF_8))
                while (isActive && !connectedSocket.isClosed) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        runCatching { JSONObject(trimmed) }.getOrNull()?.let { json ->
                            listener.onServerMessage(json)
                        }
                    }
                }
                listener.onDisconnected("Conexión cerrada por el anfitrión.")
            } catch (e: Exception) {
                listener.onClientError("Conexión interrumpida (${e.message ?: "error de red"})")
            } finally {
                runCatching { clientSocket?.close() }
                clientSocket = null
                clientWriter = null
            }
        }
    }

    override fun sendToClient(clientId: String, message: JSONObject) {
        val conn = clients[clientId] ?: return
        val line = message.toString()
        scope.launch {
            synchronized(conn.writer) {
                runCatching {
                    conn.writer.write(line)
                    conn.writer.newLine()
                    conn.writer.flush()
                }
            }
        }
    }

    override fun broadcast(message: JSONObject) {
        val line = message.toString()
        val snapshot = clients.values.toList()
        scope.launch {
            snapshot.forEach { conn ->
                synchronized(conn.writer) {
                    runCatching {
                        conn.writer.write(line)
                        conn.writer.newLine()
                        conn.writer.flush()
                    }
                }
            }
        }
    }

    override fun disconnectClient(clientId: String) {
        val conn = clients.remove(clientId) ?: return
        scope.launch {
            runCatching { conn.socket.close() }
        }
    }

    override fun sendToHost(message: JSONObject) {
        val writer = clientWriter ?: return
        val line = message.toString()
        scope.launch {
            synchronized(writer) {
                runCatching {
                    writer.write(line)
                    writer.newLine()
                    writer.flush()
                }
            }
        }
    }

    override fun close() {
        acceptJob?.cancel()
        acceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null
        clients.values.forEach { runCatching { it.socket.close() } }
        clients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
    }

    fun destroy() {
        close()
        scope.cancel()
    }

    companion object {
        const val DEFAULT_PORT = 28970

        private val IGNORED_IFACE_PREFIXES = listOf(
            "tun", "tap", "ppp", "wg", "tailscale",
            "rmnet", "r_rmnet", "ccmni", "pdp", "seth_lte", "clat", "v4-", "dummy", "lo"
        )

        private fun isPrivateIpv4(ip: String): Boolean {
            if (ip.startsWith("192.168.") || ip.startsWith("10.")) return true
            if (ip.startsWith("172.")) {
                val second = ip.split(".").getOrNull(1)?.toIntOrNull() ?: return false
                return second in 16..31
            }
            return false
        }

        private fun subnetPrefix24(ip: String): String =
            ip.split(".").take(3).joinToString(".")

        private fun orderTargetsByLocalSubnet(hostIps: List<String>): List<String> {
            val cleaned = hostIps.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.size <= 1) return cleaned
            val localPrefixes = getLocalWifiIpCandidates().map { subnetPrefix24(it) }.toSet()
            return cleaned.sortedBy { ip ->
                if (subnetPrefix24(ip) in localPrefixes) 0 else 1
            }
        }

        /**
         * Devuelve todas las IPv4 locales candidatas de interfaces Wi-Fi / Hotspot / LAN,
         * filtrando interfaces de datos móviles (rmnet/ccmni), VPN (tun/wg/tailscale) y dummy,
         * priorizando wlan0 / 192.168.x.x primero.
         */
        fun getLocalWifiIpCandidates(): List<String> {
            val candidates = mutableListOf<Pair<Int, String>>()
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                    val name = ni.name.lowercase()
                    if (IGNORED_IFACE_PREFIXES.any { name.startsWith(it) }) continue

                    val ifacePriority = when {
                        name == "wlan0" -> 10
                        name.startsWith("wlan") -> 20
                        name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 25
                        name.startsWith("eth") -> 35
                        else -> 50
                    }
                    for (addr in ni.inetAddresses.toList()) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (!isPrivateIpv4(ip)) continue
                            val rangeBonus = when {
                                ip.startsWith("192.168.") -> 0
                                ip.startsWith("10.") -> 3
                                else -> 6 // 172.16-31 suele ser secundario / tethering / virtual
                            }
                            candidates.add((ifacePriority + rangeBonus) to ip)
                        }
                    }
                }
            }
            return candidates
                .sortedBy { it.first }
                .map { it.second }
                .distinct()
        }

        /**
         * Obtiene la IP IPv4 local principal de la interfaz Wi-Fi o Hotspot Android (wlan0 / ap0 / swlan0).
         */
        fun getLocalWifiIpAddress(): String =
            getLocalWifiIpCandidates().firstOrNull() ?: "127.0.0.1"
    }
}
