package com.previa.app.multiplayer

import com.previa.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Transporte Online (4G/5G / Internet) mediante WebSockets sobre Cloudflare Workers + Durable Objects.
 * Permite jugar sin Wi-Fi local, sin Bluetooth y sin Google Nearby usando un código de sala o QR.
 */
class OnlineRoomTransport(
    private val relayBaseWsUrl: String = DEFAULT_RELAY_WS_URL
) : RoomTransport {
    override val type: RoomTransportType = RoomTransportType.ONLINE

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null
    private var pingJob: Job? = null
    private var reconnectJob: Job? = null

    @Volatile private var intentionalClose: Boolean = false
    @Volatile private var isHostMode: Boolean = false
    @Volatile private var hasEverConnected: Boolean = false
    @Volatile private var currentRoomCode: String = ""
    @Volatile private var reconnectAttempt: Int = 0

    private var hostListener: RoomTransport.HostListener? = null
    private var clientListener: RoomTransport.ClientListener? = null
    private var hostOnStarted: (() -> Unit)? = null
    private var hostOnFailed: ((String) -> Unit)? = null

    fun startHost(
        roomCode: String,
        listener: RoomTransport.HostListener,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        close()
        intentionalClose = false
        isHostMode = true
        hasEverConnected = false
        reconnectAttempt = 0
        currentRoomCode = roomCode.trim().uppercase()
        hostListener = listener
        hostOnStarted = onStarted
        hostOnFailed = onFailed

        openHostSocket()
    }

    private fun openHostSocket() {
        val url = "${relayBaseWsUrl.trimEnd('/')}/room/$currentRoomCode?role=host"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    if (intentionalClose) {
                        ws.close(1000, "Closed")
                        return
                    }
                    reconnectAttempt = 0
                    startAppPing(ws)
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    if (intentionalClose) return
                    val json = runCatching { JSONObject(text) }.getOrNull() ?: return
                    when (json.optString("type")) {
                        "PONG" -> Unit
                        "_RELAY_HOST_READY" -> {
                            val firstStart = !hasEverConnected
                            hasEverConnected = true
                            if (firstStart) {
                                hostOnStarted?.invoke()
                                hostOnStarted = null
                                hostOnFailed = null
                            }
                        }
                        "_RELAY_CLIENT_CONNECTED" -> {
                            val cid = json.optString("clientId", "")
                            if (cid.isNotBlank()) {
                                hostListener?.onClientConnected(cid)
                            }
                        }
                        "_RELAY_CLIENT_DISCONNECTED" -> {
                            val cid = json.optString("clientId", "")
                            if (cid.isNotBlank()) {
                                hostListener?.onClientDisconnected(cid)
                            }
                        }
                        "_RELAY_FROM_CLIENT" -> {
                            val cid = json.optString("clientId", "")
                            val payload = json.optJSONObject("payload")
                            if (cid.isNotBlank() && payload != null) {
                                hostListener?.onClientMessage(cid, payload)
                            }
                        }
                    }
                }

                override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                    ws.close(code, reason)
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    pingJob?.cancel()
                    if (intentionalClose) return
                    if (hasEverConnected && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                        scheduleHostReconnect()
                    } else {
                        hostListener?.onHostError("Se perdió la conexión con el servidor Online.")
                    }
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    pingJob?.cancel()
                    if (intentionalClose) return
                    if (!hasEverConnected) {
                        val fail = hostOnFailed
                        hostOnStarted = null
                        hostOnFailed = null
                        fail?.invoke(
                            "No se pudo crear la sala Online. Verifica tu conexión a internet (${t.message ?: "error de red"})."
                        )
                    } else if (reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                        scheduleHostReconnect()
                    } else {
                        hostListener?.onHostError("Conexión Online interrumpida (${t.message ?: "sin internet"}).")
                    }
                }
            }
        )
    }

    private fun scheduleHostReconnect() {
        reconnectAttempt += 1
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(1500L)
            if (isActive && !intentionalClose) {
                openHostSocket()
            }
        }
    }

    fun connectToRoom(
        roomCode: String,
        listener: RoomTransport.ClientListener
    ) {
        close()
        intentionalClose = false
        isHostMode = false
        hasEverConnected = false
        reconnectAttempt = 0
        currentRoomCode = roomCode.trim().uppercase()
        clientListener = listener

        openClientSocket()
    }

    private fun openClientSocket() {
        val url = "${relayBaseWsUrl.trimEnd('/')}/room/$currentRoomCode?role=client"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    if (intentionalClose) {
                        ws.close(1000, "Closed")
                        return
                    }
                    reconnectAttempt = 0
                    startAppPing(ws)
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    if (intentionalClose) return
                    val json = runCatching { JSONObject(text) }.getOrNull() ?: return
                    when (json.optString("type")) {
                        "PONG" -> Unit
                        "_RELAY_CONNECTED" -> {
                            hasEverConnected = true
                            clientListener?.onConnected()
                        }
                        "_RELAY_ERROR" -> {
                            val reason = json.optString("reason", "No se encontró la sala $currentRoomCode.")
                            intentionalClose = true
                            ws.close(1000, "Error received")
                            clientListener?.onClientError(reason)
                        }
                        "_RELAY_HOST_CLOSED" -> {
                            val reason = json.optString("reason", "El anfitrión cerró la sala.")
                            intentionalClose = true
                            ws.close(1000, "Host closed")
                            clientListener?.onDisconnected(reason)
                        }
                        else -> {
                            clientListener?.onServerMessage(json)
                        }
                    }
                }

                override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                    ws.close(code, reason)
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    pingJob?.cancel()
                    if (intentionalClose) return
                    if (code == 4004) {
                        clientListener?.onClientError("La sala $currentRoomCode no existe o ya fue cerrada.")
                        return
                    }
                    if (code == 4001) {
                        clientListener?.onDisconnected("El anfitrión te expulsó de la sala.")
                        return
                    }
                    if (hasEverConnected && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                        scheduleClientReconnect()
                    } else {
                        clientListener?.onDisconnected("Se cerró la conexión con la sala Online.")
                    }
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    pingJob?.cancel()
                    if (intentionalClose) return
                    if (!hasEverConnected) {
                        clientListener?.onClientError(
                            "No se pudo conectar a la sala Online. Verifica tu conexión a internet (${t.message ?: "error de red"})."
                        )
                    } else if (reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                        scheduleClientReconnect()
                    } else {
                        clientListener?.onClientError(
                            "Se perdió la conexión a internet (${t.message ?: "error de red"})."
                        )
                    }
                }
            }
        )
    }

    private fun scheduleClientReconnect() {
        reconnectAttempt += 1
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(1500L)
            if (isActive && !intentionalClose) {
                openClientSocket()
            }
        }
    }

    private fun startAppPing(ws: WebSocket) {
        pingJob?.cancel()
        pingJob = scope.launch {
            val pingPayload = """{"type":"PING"}"""
            while (isActive && !intentionalClose && webSocket === ws) {
                delay(20_000L)
                runCatching { ws.send(pingPayload) }
            }
        }
    }

    override fun sendToClient(clientId: String, message: JSONObject) {
        if (intentionalClose || !isHostMode) return
        val envelope = JSONObject().apply {
            put("type", "_RELAY_TO_CLIENT")
            put("clientId", clientId)
            put("payload", message)
        }
        webSocket?.send(envelope.toString())
    }

    override fun broadcast(message: JSONObject) {
        if (intentionalClose || !isHostMode) return
        val envelope = JSONObject().apply {
            put("type", "_RELAY_BROADCAST")
            put("payload", message)
        }
        webSocket?.send(envelope.toString())
    }

    override fun disconnectClient(clientId: String) {
        if (intentionalClose || !isHostMode) return
        val envelope = JSONObject().apply {
            put("type", "_RELAY_KICK_CLIENT")
            put("clientId", clientId)
        }
        webSocket?.send(envelope.toString())
    }

    override fun sendToHost(message: JSONObject) {
        if (intentionalClose || isHostMode) return
        webSocket?.send(message.toString())
    }

    override fun close() {
        intentionalClose = true
        pingJob?.cancel()
        pingJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        hostListener = null
        clientListener = null
        hostOnStarted = null
        hostOnFailed = null
        runCatching { webSocket?.close(1000, "Client closed") }
        webSocket = null
    }

    fun destroy() {
        close()
        scope.cancel()
        runCatching { client.dispatcher.executorService.shutdown() }
    }

    companion object {
        val DEFAULT_RELAY_WS_URL: String = BuildConfig.RELAY_WS_URL
        private const val MAX_RECONNECT_ATTEMPTS = 4
    }
}
