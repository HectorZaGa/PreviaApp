package com.previa.app.multiplayer

import org.json.JSONObject

/**
 * Interfaz común para los transportes multiplayer de PreviaApp:
 * - Wi-Fi TCP + QR (implementado)
 * - Google Nearby Connections (próxima fase)
 * - Bluetooth clásico RFCOMM (próxima fase)
 */
interface RoomTransport {
    val type: RoomTransportType

    interface HostListener {
        fun onClientConnected(clientId: String)
        fun onClientMessage(clientId: String, message: JSONObject)
        fun onClientDisconnected(clientId: String)
        fun onHostError(message: String)
    }

    interface ClientListener {
        fun onConnected()
        fun onServerMessage(message: JSONObject)
        fun onDisconnected(reason: String?)
        fun onClientError(message: String)
    }

    fun sendToClient(clientId: String, message: JSONObject)
    fun broadcast(message: JSONObject)
    fun disconnectClient(clientId: String)
    fun sendToHost(message: JSONObject)
    fun close()
}
