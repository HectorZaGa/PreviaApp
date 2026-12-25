package com.previa.app.multiplayer

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class NearbyRoomTransport(context: Context) : RoomTransport {
    override val type: RoomTransportType = RoomTransportType.NEARBY

    private val connectionsClient: ConnectionsClient =
        Nearby.getConnectionsClient(context.applicationContext)

    private val connectedClients = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var hostEndpointId: String? = null
    @Volatile private var isHostMode: Boolean = false
    @Volatile private var isClosed: Boolean = false

    private var hostListener: RoomTransport.HostListener? = null
    private var clientListener: RoomTransport.ClientListener? = null

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (isClosed) return
            val bytes = payload.asBytes() ?: return
            val text = String(bytes, Charsets.UTF_8).trim()
            if (text.isEmpty()) return
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return
            if (isHostMode) {
                hostListener?.onClientMessage(endpointId, json)
            } else if (endpointId == hostEndpointId) {
                clientListener?.onServerMessage(json)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val hostLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (isClosed) return
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (isClosed) return
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                connectedClients.add(endpointId)
                hostListener?.onClientConnected(endpointId)
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (connectedClients.remove(endpointId) && !isClosed) {
                hostListener?.onClientDisconnected(endpointId)
            }
        }
    }

    private val clientLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (isClosed) return
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (isClosed) return
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    hostEndpointId = endpointId
                    clientListener?.onConnected()
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
                    clientListener?.onClientError("La sala rechazó la conexión Nearby.")
                }
                else -> {
                    clientListener?.onClientError("No se pudo conectar por Nearby (código ${result.status.statusCode}).")
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (endpointId == hostEndpointId && !isClosed) {
                hostEndpointId = null
                clientListener?.onDisconnected("Conexión Nearby cerrada por el anfitrión.")
            }
        }
    }

    fun startHost(
        roomCode: String,
        ownerName: String,
        listener: RoomTransport.HostListener,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        close()
        isClosed = false
        isHostMode = true
        hostListener = listener

        val advertisedName = encodeEndpointName(roomCode, ownerName)
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        connectionsClient.startAdvertising(
            advertisedName,
            SERVICE_ID,
            hostLifecycleCallback,
            options
        ).addOnSuccessListener {
            if (!isClosed) onStarted()
        }.addOnFailureListener { e ->
            if (!isClosed) {
                onFailed("No se pudo anunciar la sala por Google Nearby (${e.message ?: "error"}). Verifica Bluetooth/Wi-Fi y permisos.")
            }
        }
    }

    fun startDiscovery(
        onEndpointFound: (DiscoveredEndpoint) -> Unit,
        onEndpointLost: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        connectionsClient.stopDiscovery()
        isClosed = false
        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        connectionsClient.startDiscovery(
            SERVICE_ID,
            object : EndpointDiscoveryCallback() {
                override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                    val (code, owner) = decodeEndpointName(info.endpointName)
                    onEndpointFound(
                        DiscoveredEndpoint(
                            id = endpointId,
                            name = if (code.isNotBlank()) "Sala $code" else owner,
                            roomCode = code,
                            subtitle = "Anfitrión: $owner · Nearby",
                            transportType = RoomTransportType.NEARBY
                        )
                    )
                }

                override fun onEndpointLost(endpointId: String) {
                    onEndpointLost(endpointId)
                }
            },
            options
        ).addOnFailureListener { e ->
            onError("No se pudo iniciar la búsqueda Nearby (${e.message ?: "error"}).")
        }
    }

    fun stopDiscovery() {
        runCatching { connectionsClient.stopDiscovery() }
    }

    fun connectToEndpoint(
        localPlayerName: String,
        endpointId: String,
        listener: RoomTransport.ClientListener
    ) {
        close()
        isClosed = false
        isHostMode = false
        clientListener = listener

        connectionsClient.requestConnection(
            localPlayerName.ifBlank { "Jugador" },
            endpointId,
            clientLifecycleCallback
        ).addOnFailureListener { e ->
            if (!isClosed) {
                listener.onClientError("No se pudo solicitar conexión Nearby (${e.message ?: "error"}).")
            }
        }
    }

    override fun sendToClient(clientId: String, message: JSONObject) {
        if (isClosed || !connectedClients.contains(clientId)) return
        val payload = Payload.fromBytes(message.toString().toByteArray(Charsets.UTF_8))
        connectionsClient.sendPayload(clientId, payload)
    }

    override fun broadcast(message: JSONObject) {
        if (isClosed || connectedClients.isEmpty()) return
        val payload = Payload.fromBytes(message.toString().toByteArray(Charsets.UTF_8))
        val targets = connectedClients.toList()
        if (targets.isNotEmpty()) {
            connectionsClient.sendPayload(targets, payload)
        }
    }

    override fun disconnectClient(clientId: String) {
        connectedClients.remove(clientId)
        runCatching { connectionsClient.disconnectFromEndpoint(clientId) }
    }

    override fun sendToHost(message: JSONObject) {
        val target = hostEndpointId ?: return
        if (isClosed) return
        val payload = Payload.fromBytes(message.toString().toByteArray(Charsets.UTF_8))
        connectionsClient.sendPayload(target, payload)
    }

    override fun close() {
        isClosed = true
        hostListener = null
        clientListener = null
        connectedClients.clear()
        hostEndpointId = null
        runCatching { connectionsClient.stopAdvertising() }
        runCatching { connectionsClient.stopDiscovery() }
        runCatching { connectionsClient.stopAllEndpoints() }
    }

    companion object {
        const val SERVICE_ID = "com.previa.app.nearby"

        fun isAvailable(context: Context): Boolean = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)

        private fun encodeEndpointName(roomCode: String, ownerName: String): String {
            val safeOwner = ownerName.replace("|", " ").trim().take(24).ifBlank { "Anfitrión" }
            return "PREVIA|${roomCode.uppercase()}|$safeOwner"
        }

        private fun decodeEndpointName(raw: String): Pair<String, String> {
            val parts = raw.split("|")
            return if (parts.size >= 3 && parts[0] == "PREVIA") {
                parts[1].trim().uppercase() to parts[2].trim().ifBlank { "Anfitrión" }
            } else {
                "" to raw.trim().ifBlank { "Sala PreviaApp" }
            }
        }
    }
}
