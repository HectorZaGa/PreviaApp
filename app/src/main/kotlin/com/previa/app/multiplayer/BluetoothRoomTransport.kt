package com.previa.app.multiplayer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class BluetoothRoomTransport(context: Context) : RoomTransport {
    override val type: RoomTransportType = RoomTransportType.BLUETOOTH_CLASSIC

    private val appContext: Context = context.applicationContext
    private val adapter: BluetoothAdapter? =
        appContext.getSystemService(BluetoothManager::class.java)?.adapter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Host state
    private var serverSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private val clients = ConcurrentHashMap<String, BtClientConnection>()

    // Client state
    private var clientSocket: BluetoothSocket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null

    // Discovery state
    private var discoveryReceiver: BroadcastReceiver? = null

    private data class BtClientConnection(
        val id: String,
        val socket: BluetoothSocket,
        val writer: BufferedWriter
    )

    @SuppressLint("MissingPermission")
    fun startHost(
        listener: RoomTransport.HostListener,
        onStarted: (deviceName: String) -> Unit,
        onFailed: (String) -> Unit
    ) {
        close()
        val btAdapter = adapter
        if (btAdapter == null) {
            onFailed("Este dispositivo no tiene Bluetooth.")
            return
        }
        if (!btAdapter.isEnabled) {
            onFailed("Activa el Bluetooth en tu dispositivo antes de crear la sala.")
            return
        }

        val server = try {
            btAdapter.listenUsingInsecureRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
        } catch (se: SecurityException) {
            onFailed("Faltan permisos de Bluetooth para abrir la sala.")
            return
        } catch (e: Exception) {
            onFailed("No se pudo abrir el servidor Bluetooth (${e.message ?: "error"}).")
            return
        }

        serverSocket = server
        val localName = runCatching { btAdapter.name }.getOrNull().orEmpty().ifBlank { "Anfitrión BT" }
        onStarted(localName)

        acceptJob = scope.launch {
            try {
                while (isActive) {
                    val socket = server.accept() ?: break
                    val clientId = "bt-${UUID.randomUUID().toString().take(6)}"
                    val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
                    clients[clientId] = BtClientConnection(clientId, socket, writer)
                    listener.onClientConnected(clientId)

                    launch {
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                            while (isActive && socket.isConnected) {
                                val line = reader.readLine() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isNotEmpty()) {
                                    runCatching { JSONObject(trimmed) }.getOrNull()?.let { json ->
                                        listener.onClientMessage(clientId, json)
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // Desconexión normal
                        } finally {
                            clients.remove(clientId)
                            runCatching { socket.close() }
                            listener.onClientDisconnected(clientId)
                        }
                    }
                }
            } catch (e: Exception) {
                if (serverSocket != null) {
                    listener.onHostError("Servidor Bluetooth detenido: ${e.message ?: "desconocido"}")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun getBondedEndpoints(): List<DiscoveredEndpoint> {
        val btAdapter = adapter ?: return emptyList()
        if (!btAdapter.isEnabled) return emptyList()
        return runCatching {
            btAdapter.bondedDevices.orEmpty().mapNotNull { device ->
                val address = device.address ?: return@mapNotNull null
                val name = device.name?.trim().takeIf { !it.isNullOrBlank() } ?: address
                DiscoveredEndpoint(
                    id = address,
                    name = name,
                    subtitle = "Vinculado · $address",
                    transportType = RoomTransportType.BLUETOOTH_CLASSIC
                )
            }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun startScan(
        onDeviceFound: (DiscoveredEndpoint) -> Unit,
        onScanFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        stopScan()
        val btAdapter = adapter
        if (btAdapter == null) {
            onError("Este dispositivo no tiene Bluetooth.")
            return
        }
        if (!btAdapter.isEnabled) {
            onError("Activa el Bluetooth para buscar dispositivos cercanos.")
            return
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null && !device.address.isNullOrBlank()) {
                            val name = runCatching { device.name }.getOrNull()?.trim()
                                .takeIf { !it.isNullOrBlank() } ?: device.address
                            onDeviceFound(
                                DiscoveredEndpoint(
                                    id = device.address,
                                    name = name,
                                    subtitle = "Cercano · ${device.address}",
                                    transportType = RoomTransportType.BLUETOOTH_CLASSIC
                                )
                            )
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        onScanFinished()
                    }
                }
            }
        }

        discoveryReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            appContext.registerReceiver(receiver, filter)
        }

        try {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            if (!btAdapter.startDiscovery()) {
                onError("No se pudo iniciar el escaneo Bluetooth.")
                stopScan()
            }
        } catch (_: SecurityException) {
            onError("Faltan permisos de Bluetooth para escanear.")
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        runCatching {
            if (adapter?.isDiscovering == true) adapter.cancelDiscovery()
        }
        discoveryReceiver?.let { rec ->
            runCatching { appContext.unregisterReceiver(rec) }
        }
        discoveryReceiver = null
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(
        macAddress: String,
        listener: RoomTransport.ClientListener
    ) {
        close()
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            listener.onClientError("Activa el Bluetooth antes de conectarte.")
            return
        }

        clientReadJob = scope.launch {
            try {
                runCatching { if (btAdapter.isDiscovering) btAdapter.cancelDiscovery() }
                val device = btAdapter.getRemoteDevice(macAddress)
                val socket = device.createInsecureRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                clientSocket = socket
                clientWriter = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
                listener.onConnected()

                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (isActive && socket.isConnected) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        runCatching { JSONObject(trimmed) }.getOrNull()?.let { json ->
                            listener.onServerMessage(json)
                        }
                    }
                }
                listener.onDisconnected("Conexión Bluetooth cerrada por el anfitrión.")
            } catch (_: SecurityException) {
                listener.onClientError("Faltan permisos de Bluetooth para conectar.")
            } catch (e: Exception) {
                listener.onClientError(
                    "No se pudo conectar por Bluetooth a $macAddress (${e.message ?: "asegúrate de que la sala esté abierta"})."
                )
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
        stopScan()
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
        const val SERVICE_NAME = "PreviaAppRoom"
        val SERVICE_UUID: UUID = UUID.fromString("8f5c2d90-7b1e-4e92-a8c1-4d3b2f6a910e")

        fun isAvailable(context: Context): Boolean = runCatching {
            context.applicationContext.getSystemService(BluetoothManager::class.java)?.adapter != null
        }.getOrDefault(false)
    }
}
