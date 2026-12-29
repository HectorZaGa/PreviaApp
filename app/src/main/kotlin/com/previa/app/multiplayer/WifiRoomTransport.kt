package com.previa.app.multiplayer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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
    private var keepAliveJob: Job? = null
    @Volatile private var intentionalClose: Boolean = false

    private data class ClientConnection(
        val id: String,
        val socket: Socket,
        val writer: BufferedWriter
    )

    fun startHost(preferredPort: Int = DEFAULT_PORT, listener: RoomTransport.HostListener): Int {
        close()
        intentionalClose = false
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
                    runCatching {
                        socket.keepAlive = true
                        socket.tcpNoDelay = true
                    }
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
                                        if (json.optString("type") != "PING") {
                                            listener.onClientMessage(clientId, json)
                                        }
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
                if (!server.isClosed && !intentionalClose) {
                    listener.onHostError("Error en servidor Wi-Fi: ${e.message ?: "desconocido"}")
                }
            }
        }

        // Ping periódico para mantener vivos los sockets en segundo plano (MIUI/HyperOS)
        keepAliveJob = scope.launch {
            val pingJson = JSONObject().apply { put("type", "PING") }
            while (isActive && !server.isClosed) {
                delay(10_000L)
                if (clients.isNotEmpty()) {
                    broadcast(pingJson)
                }
            }
        }
        return boundPort
    }

    fun connectToHost(hostIps: List<String>, port: Int, listener: RoomTransport.ClientListener) {
        close()
        intentionalClose = false
        val orderedIps = orderTargetsByLocalSubnet(hostIps)
        if (orderedIps.isEmpty()) {
            listener.onClientError("No se encontró una dirección IP válida del anfitrión.")
            return
        }
        clientReadJob = scope.launch {
            val localCandidates = getLocalWifiIpCandidates()
            val primaryTarget = orderedIps.first()

            // Detección inmediata cuando no hay Wi-Fi / Hotspot activo (ej. usando solo datos móviles 4G/5G)
            if (localCandidates.isEmpty() && primaryTarget != "127.0.0.1") {
                listener.onClientError(
                    "No estás conectado a una red Wi-Fi. Conéctate al mismo Wi-Fi o Hotspot que el anfitrión e inténtalo de nuevo."
                )
                return@launch
            }

            var hasEverConnected = false
            var reconnectAttempt = 0
            val maxReconnectAttempts = 4

            while (isActive && !intentionalClose) {
                var connectedSocket: Socket? = null
                var lastError: Exception? = null
                val perAttemptTimeoutMs = if (orderedIps.size > 1) 2800 else 4500

                for (candidateIp in orderedIps) {
                    if (!isActive || intentionalClose) break
                    val attemptSocket = Socket()
                    try {
                        attemptSocket.keepAlive = true
                        attemptSocket.tcpNoDelay = true
                        attemptSocket.connect(InetSocketAddress(candidateIp, port), perAttemptTimeoutMs)
                        connectedSocket = attemptSocket
                        break
                    } catch (e: Exception) {
                        lastError = e
                        runCatching { attemptSocket.close() }
                    }
                }

                if (connectedSocket == null) {
                    if (intentionalClose) return@launch
                    if (hasEverConnected && reconnectAttempt < maxReconnectAttempts) {
                        reconnectAttempt += 1
                        delay(1300L)
                        continue
                    }
                    val currentLocalIps = getLocalWifiIpCandidates()
                    val errorMsg = buildConnectionErrorMessage(
                        localIps = currentLocalIps,
                        targetIps = orderedIps,
                        port = port,
                        lastError = lastError
                    )
                    listener.onClientError(errorMsg)
                    return@launch
                }

                hasEverConnected = true
                reconnectAttempt = 0

                try {
                    clientSocket = connectedSocket
                    clientWriter = BufferedWriter(OutputStreamWriter(connectedSocket.getOutputStream(), Charsets.UTF_8))
                    listener.onConnected()

                    keepAliveJob?.cancel()
                    keepAliveJob = scope.launch {
                        val pingJson = JSONObject().apply { put("type", "PING") }
                        while (isActive && !intentionalClose && clientSocket == connectedSocket && !connectedSocket.isClosed) {
                            delay(10_000L)
                            sendToHost(pingJson)
                        }
                    }

                    val reader = BufferedReader(InputStreamReader(connectedSocket.getInputStream(), Charsets.UTF_8))
                    while (isActive && !intentionalClose && !connectedSocket.isClosed) {
                        val line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) {
                            runCatching { JSONObject(trimmed) }.getOrNull()?.let { json ->
                                if (json.optString("type") != "PING") {
                                    listener.onServerMessage(json)
                                }
                            }
                        }
                    }

                    if (intentionalClose) return@launch
                    reconnectAttempt += 1
                    if (reconnectAttempt <= maxReconnectAttempts) {
                        runCatching { connectedSocket.close() }
                        clientSocket = null
                        clientWriter = null
                        delay(1200L)
                        continue
                    }
                    listener.onDisconnected("Conexión cerrada por el anfitrión.")
                    return@launch
                } catch (e: Exception) {
                    if (intentionalClose) return@launch
                    runCatching { connectedSocket.close() }
                    clientSocket = null
                    clientWriter = null
                    reconnectAttempt += 1
                    if (reconnectAttempt <= maxReconnectAttempts) {
                        delay(1200L)
                        continue
                    }
                    listener.onClientError("Conexión interrumpida (${e.message ?: "error de red"})")
                    return@launch
                } finally {
                    keepAliveJob?.cancel()
                    keepAliveJob = null
                }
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
        intentionalClose = true
        keepAliveJob?.cancel()
        keepAliveJob = null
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

        private fun buildConnectionErrorMessage(
            localIps: List<String>,
            targetIps: List<String>,
            port: Int,
            lastError: Exception?
        ): String {
            val primaryTarget = targetIps.firstOrNull().orEmpty()
            val rawDetail = lastError?.message.orEmpty()
            val fromCarrierCgnat = rawDetail.contains("from /100.") || (rawDetail.contains("from /10.") && localIps.isEmpty())

            if (localIps.isEmpty() || fromCarrierCgnat) {
                return "No estás conectado a la misma red Wi-Fi (parece que estás usando datos móviles). Conéctate al mismo Wi-Fi o Hotspot que el anfitrión e inténtalo de nuevo."
            }

            val localPrefixes = localIps.map { subnetPrefix24(it) }.toSet()
            val sharesSubnet = targetIps.any { subnetPrefix24(it) in localPrefixes }
            if (!sharesSubnet) {
                val localIp = localIps.first()
                return "No estás en la misma red Wi-Fi o Hotspot que el anfitrión (tu red: $localIp, sala: $primaryTarget). Conéctate a la misma red Wi-Fi e inténtalo de nuevo."
            }

            return "No se pudo conectar a la sala ($primaryTarget:$port). Verifica que el anfitrión siga con la sala abierta e inténtalo de nuevo."
        }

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
