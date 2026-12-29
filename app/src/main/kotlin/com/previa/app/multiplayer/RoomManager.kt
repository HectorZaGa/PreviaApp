package com.previa.app.multiplayer

import android.content.Context
import android.os.SystemClock
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceType
import com.previa.app.data.PreviaScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import kotlin.random.Random

object RoomManager {
    private const val PREFS_NAME = "previa_prefs"
    private const val KEY_PLAYER_NAME = "multiplayer_player_name"

    private val _state = MutableStateFlow(RoomState())
    val state: StateFlow<RoomState> = _state.asStateFlow()

    private val _discoveredEndpoints = MutableStateFlow<List<DiscoveredEndpoint>>(emptyList())
    val discoveredEndpoints: StateFlow<List<DiscoveredEndpoint>> = _discoveredEndpoints.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var hostStartJob: Job? = null
    private var hostShuffleJob: Job? = null
    private var qrAutoJoinJob: Job? = null
    private var activeTransport: RoomTransport? = null
    private var discoveryNearbyTransport: NearbyRoomTransport? = null
    private var discoveryBtTransport: BluetoothRoomTransport? = null

    private fun closeActiveTransport() {
        val current = activeTransport
        activeTransport = null
        when (current) {
            is WifiRoomTransport -> current.destroy()
            is BluetoothRoomTransport -> current.destroy()
            is OnlineRoomTransport -> current.destroy()
            else -> current?.close()
        }
    }

    // Estado secreto de Adivina Quién mantenido únicamente en el host
    private val hostGwSubmissions = mutableMapOf<String, String>()
    private val hostGwBlocked = mutableMapOf<String, MutableSet<String>>()
    private var hostGwTurnStartMs: Long = 0L

    fun loadSavedPlayerName(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PLAYER_NAME, "")
            .orEmpty()

    fun savePlayerName(context: Context, name: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYER_NAME, name.trim())
            .apply()
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(5) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    fun createWifiRoom(
        ownerName: String,
        ownerAppearance: DiceAppearanceState,
        diceType: DiceType,
        diceCount: Int,
        rulesState: DiceRulesState
    ) {
        leaveRoom()
        val cleanName = ownerName.trim().ifBlank { "Anfitrión" }
        val ownerId = "host-${UUID.randomUUID().toString().take(6)}"
        val roomCode = generateRoomCode()

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = true,
            transportType = RoomTransportType.WIFI_QR,
            roomCode = roomCode,
            localPlayerId = ownerId,
            localPlayerName = cleanName,
            statusMessage = "Abriendo sala Wi-Fi..."
        )

        hostStartJob = ioScope.launch {
            val candidateIps = WifiRoomTransport.getLocalWifiIpCandidates()
            val ip = candidateIps.firstOrNull() ?: "127.0.0.1"
            val transport = WifiRoomTransport()

            val boundPort = try {
                transport.startHost(
                    preferredPort = WifiRoomTransport.DEFAULT_PORT,
                    listener = object : RoomTransport.HostListener {
                        override fun onClientConnected(clientId: String) = Unit

                        override fun onClientMessage(clientId: String, message: JSONObject) {
                            handleHostIncomingMessage(clientId, message)
                        }

                        override fun onClientDisconnected(clientId: String) {
                            handleClientLeft(clientId)
                        }

                        override fun onHostError(message: String) {
                            _state.update { it.copy(errorMessage = message) }
                        }
                    }
                )
            } catch (e: Exception) {
                transport.destroy()
                if (isActive) {
                    _state.value = RoomState(
                        errorMessage = "No se pudo abrir la sala Wi-Fi: ${e.message ?: "error desconocido"}"
                    )
                }
                return@launch
            }

            if (!isActive) {
                transport.destroy()
                return@launch
            }

            activeTransport = transport
            val initialValues = if (diceType.isPercentilePair) listOf(0, 0, 0) else List(3) { diceType.sides }

            _state.value = RoomState(
                isActive = true,
                isConnecting = false,
                isOwner = true,
                transportType = RoomTransportType.WIFI_QR,
                roomCode = roomCode,
                hostIp = ip,
                hostCandidateIps = candidateIps,
                hostPort = boundPort,
                localPlayerId = ownerId,
                localPlayerName = cleanName,
                players = listOf(
                    RoomPlayer(
                        id = ownerId,
                        name = cleanName,
                        isOwner = true,
                        diceAppearance = ownerAppearance
                    )
                ),
                activeScreen = PreviaScreen.MultiplayerLobby,
                diceState = RoomDiceState(
                    diceType = diceType,
                    diceCount = diceCount,
                    rulesState = rulesState,
                    turnIndex = 0,
                    showRosterFirst = true,
                    lastValues = initialValues
                ),
                statusMessage = "Sala creada en $ip:$boundPort"
            )
        }
    }

    fun joinWifiRoom(
        hostIp: String,
        port: Int,
        roomCode: String,
        playerName: String,
        appearance: DiceAppearanceState,
        candidateIps: List<String> = emptyList()
    ) {
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }
        val allTargets = (listOf(hostIp.trim()) + candidateIps.map { it.trim() })
            .filter { it.isNotEmpty() }
            .distinct()
        val transport = WifiRoomTransport()
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.WIFI_QR,
            roomCode = roomCode.trim().uppercase(),
            hostIp = hostIp.trim(),
            hostCandidateIps = allTargets,
            hostPort = port,
            localPlayerName = cleanName,
            statusMessage = "Conectando a ${hostIp.trim()}:$port..."
        )

        transport.connectToHost(
            hostIps = allTargets,
            port = port,
            listener = object : RoomTransport.ClientListener {
                override fun onConnected() {
                    val joinMsg = JSONObject().apply {
                        put("type", "JOIN")
                        put("name", cleanName)
                        put("roomCode", roomCode.trim().uppercase())
                        put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                    }
                    transport.sendToHost(joinMsg)
                }

                override fun onServerMessage(message: JSONObject) {
                    handleClientIncomingMessage(message)
                }

                override fun onDisconnected(reason: String?) {
                    _state.update { cur ->
                        if (!cur.isActive && !cur.isConnecting) cur
                        else RoomState(errorMessage = reason ?: "Se perdió la conexión con la sala.")
                    }
                }

                override fun onClientError(message: String) {
                    _state.value = RoomState(errorMessage = message)
                }
            }
        )
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun leaveRoom() {
        hostStartJob?.cancel()
        hostStartJob = null
        hostShuffleJob?.cancel()
        hostShuffleJob = null
        qrAutoJoinJob?.cancel()
        qrAutoJoinJob = null
        hostGwSubmissions.clear()
        hostGwBlocked.clear()
        stopDiscovery()
        closeActiveTransport()
        _state.value = RoomState()
    }

    // --- Descubrimiento (Google Nearby y Bluetooth clásico) ---

    fun stopDiscovery() {
        discoveryNearbyTransport?.stopDiscovery()
        discoveryNearbyTransport?.close()
        discoveryNearbyTransport = null
        discoveryBtTransport?.destroy()
        discoveryBtTransport = null
        _isDiscovering.value = false
    }

    fun startNearbyDiscovery(context: Context) {
        stopDiscovery()
        _discoveredEndpoints.value = emptyList()
        clearError()
        val nearby = NearbyRoomTransport(context)
        discoveryNearbyTransport = nearby
        _isDiscovering.value = true
        nearby.startDiscovery(
            onEndpointFound = { endpoint ->
                _discoveredEndpoints.update { list ->
                    (list.filterNot { it.id == endpoint.id } + endpoint)
                }
            },
            onEndpointLost = { endpointId ->
                _discoveredEndpoints.update { list ->
                    list.filterNot { it.id == endpointId }
                }
            },
            onError = { err ->
                _isDiscovering.value = false
                _state.update { it.copy(errorMessage = err) }
            }
        )
    }

    fun startBluetoothScan(context: Context) {
        stopDiscovery()
        clearError()
        val bt = BluetoothRoomTransport(context)
        discoveryBtTransport = bt
        val bonded = bt.getBondedEndpoints()
        _discoveredEndpoints.value = bonded
        _isDiscovering.value = true
        bt.startScan(
            onDeviceFound = { endpoint ->
                _discoveredEndpoints.update { list ->
                    if (list.any { it.id == endpoint.id }) list else list + endpoint
                }
            },
            onScanFinished = {
                _isDiscovering.value = false
            },
            onError = { err ->
                _isDiscovering.value = false
                _state.update { it.copy(errorMessage = err) }
            }
        )
    }

    // --- Crear / Unirse por Google Nearby ---

    fun createNearbyRoom(
        context: Context,
        ownerName: String,
        ownerAppearance: DiceAppearanceState,
        diceType: DiceType,
        diceCount: Int,
        rulesState: DiceRulesState
    ) {
        leaveRoom()
        val cleanName = ownerName.trim().ifBlank { "Anfitrión" }
        val ownerId = "host-${UUID.randomUUID().toString().take(6)}"
        val roomCode = generateRoomCode()
        val transport = NearbyRoomTransport(context)
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = true,
            transportType = RoomTransportType.NEARBY,
            roomCode = roomCode,
            localPlayerId = ownerId,
            localPlayerName = cleanName,
            statusMessage = "Anunciando sala por Google Nearby..."
        )

        val initialValues = if (diceType.isPercentilePair) listOf(0, 0, 0) else List(3) { diceType.sides }
        transport.startHost(
            roomCode = roomCode,
            ownerName = cleanName,
            listener = object : RoomTransport.HostListener {
                override fun onClientConnected(clientId: String) = Unit
                override fun onClientMessage(clientId: String, message: JSONObject) {
                    handleHostIncomingMessage(clientId, message)
                }
                override fun onClientDisconnected(clientId: String) {
                    handleClientLeft(clientId)
                }
                override fun onHostError(message: String) {
                    _state.update { it.copy(errorMessage = message) }
                }
            },
            onStarted = {
                _state.value = RoomState(
                    isActive = true,
                    isConnecting = false,
                    isOwner = true,
                    transportType = RoomTransportType.NEARBY,
                    roomCode = roomCode,
                    localPlayerId = ownerId,
                    localPlayerName = cleanName,
                    players = listOf(
                        RoomPlayer(
                            id = ownerId,
                            name = cleanName,
                            isOwner = true,
                            diceAppearance = ownerAppearance
                        )
                    ),
                    activeScreen = PreviaScreen.MultiplayerLobby,
                    diceState = RoomDiceState(
                        diceType = diceType,
                        diceCount = diceCount,
                        rulesState = rulesState,
                        turnIndex = 0,
                        showRosterFirst = true,
                        lastValues = initialValues
                    ),
                    statusMessage = "Sala visible por Google Nearby"
                )
            },
            onFailed = { err ->
                closeActiveTransport()
                _state.value = RoomState(errorMessage = err)
            }
        )
    }

    fun joinNearbyRoom(
        context: Context,
        endpoint: DiscoveredEndpoint,
        playerName: String,
        appearance: DiceAppearanceState
    ) {
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }
        val transport = NearbyRoomTransport(context)
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.NEARBY,
            roomCode = endpoint.roomCode,
            localPlayerName = cleanName,
            statusMessage = "Conectando por Nearby a ${endpoint.name}..."
        )

        transport.connectToEndpoint(
            localPlayerName = cleanName,
            endpointId = endpoint.id,
            listener = object : RoomTransport.ClientListener {
                override fun onConnected() {
                    val joinMsg = JSONObject().apply {
                        put("type", "JOIN")
                        put("name", cleanName)
                        put("roomCode", endpoint.roomCode)
                        put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                    }
                    transport.sendToHost(joinMsg)
                }

                override fun onServerMessage(message: JSONObject) {
                    handleClientIncomingMessage(message)
                }

                override fun onDisconnected(reason: String?) {
                    _state.update { cur ->
                        if (!cur.isActive && !cur.isConnecting) cur
                        else RoomState(errorMessage = reason ?: "Se perdió la conexión Nearby.")
                    }
                }

                override fun onClientError(message: String) {
                    _state.value = RoomState(errorMessage = message)
                }
            }
        )
    }

    // --- Crear / Unirse por Bluetooth clásico (RFCOMM) ---

    fun createBluetoothRoom(
        context: Context,
        ownerName: String,
        ownerAppearance: DiceAppearanceState,
        diceType: DiceType,
        diceCount: Int,
        rulesState: DiceRulesState
    ) {
        leaveRoom()
        val cleanName = ownerName.trim().ifBlank { "Anfitrión" }
        val ownerId = "host-${UUID.randomUUID().toString().take(6)}"
        val roomCode = generateRoomCode()
        val transport = BluetoothRoomTransport(context)
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = true,
            transportType = RoomTransportType.BLUETOOTH_CLASSIC,
            roomCode = roomCode,
            localPlayerId = ownerId,
            localPlayerName = cleanName,
            statusMessage = "Abriendo sala Bluetooth clásico..."
        )

        val initialValues = if (diceType.isPercentilePair) listOf(0, 0, 0) else List(3) { diceType.sides }
        transport.startHost(
            listener = object : RoomTransport.HostListener {
                override fun onClientConnected(clientId: String) = Unit
                override fun onClientMessage(clientId: String, message: JSONObject) {
                    handleHostIncomingMessage(clientId, message)
                }
                override fun onClientDisconnected(clientId: String) {
                    handleClientLeft(clientId)
                }
                override fun onHostError(message: String) {
                    _state.update { it.copy(errorMessage = message) }
                }
            },
            onStarted = { btDeviceName ->
                _state.value = RoomState(
                    isActive = true,
                    isConnecting = false,
                    isOwner = true,
                    transportType = RoomTransportType.BLUETOOTH_CLASSIC,
                    roomCode = roomCode,
                    hostIp = btDeviceName,
                    localPlayerId = ownerId,
                    localPlayerName = cleanName,
                    players = listOf(
                        RoomPlayer(
                            id = ownerId,
                            name = cleanName,
                            isOwner = true,
                            diceAppearance = ownerAppearance
                        )
                    ),
                    activeScreen = PreviaScreen.MultiplayerLobby,
                    diceState = RoomDiceState(
                        diceType = diceType,
                        diceCount = diceCount,
                        rulesState = rulesState,
                        turnIndex = 0,
                        showRosterFirst = true,
                        lastValues = initialValues
                    ),
                    statusMessage = "Sala Bluetooth abierta ($btDeviceName)"
                )
            },
            onFailed = { err ->
                closeActiveTransport()
                _state.value = RoomState(errorMessage = err)
            }
        )
    }

    fun joinBluetoothRoom(
        context: Context,
        endpoint: DiscoveredEndpoint,
        playerName: String,
        appearance: DiceAppearanceState
    ) {
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }
        val transport = BluetoothRoomTransport(context)
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.BLUETOOTH_CLASSIC,
            roomCode = "",
            hostIp = endpoint.name,
            localPlayerName = cleanName,
            statusMessage = "Conectando por Bluetooth a ${endpoint.name}..."
        )

        transport.connectToDevice(
            macAddress = endpoint.id,
            listener = object : RoomTransport.ClientListener {
                override fun onConnected() {
                    val joinMsg = JSONObject().apply {
                        put("type", "JOIN")
                        put("name", cleanName)
                        put("roomCode", "")
                        put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                    }
                    transport.sendToHost(joinMsg)
                }

                override fun onServerMessage(message: JSONObject) {
                    handleClientIncomingMessage(message)
                }

                override fun onDisconnected(reason: String?) {
                    _state.update { cur ->
                        if (!cur.isActive && !cur.isConnecting) cur
                        else RoomState(errorMessage = reason ?: "Se perdió la conexión Bluetooth.")
                    }
                }

                override fun onClientError(message: String) {
                    _state.value = RoomState(errorMessage = message)
                }
            }
        )
    }

    // --- Crear / Unirse por Online (4G/5G — Cloudflare Workers WebSocket) ---

    fun createOnlineRoom(
        ownerName: String,
        ownerAppearance: DiceAppearanceState,
        diceType: DiceType,
        diceCount: Int,
        rulesState: DiceRulesState
    ) {
        leaveRoom()
        val cleanName = ownerName.trim().ifBlank { "Anfitrión" }
        val ownerId = "host-${UUID.randomUUID().toString().take(6)}"
        val roomCode = generateRoomCode()
        val transport = OnlineRoomTransport()
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = true,
            transportType = RoomTransportType.ONLINE,
            roomCode = roomCode,
            localPlayerId = ownerId,
            localPlayerName = cleanName,
            statusMessage = "Creando sala Online ($roomCode)..."
        )

        val initialValues = if (diceType.isPercentilePair) listOf(0, 0, 0) else List(3) { diceType.sides }
        transport.startHost(
            roomCode = roomCode,
            listener = object : RoomTransport.HostListener {
                override fun onClientConnected(clientId: String) = Unit
                override fun onClientMessage(clientId: String, message: JSONObject) {
                    handleHostIncomingMessage(clientId, message)
                }
                override fun onClientDisconnected(clientId: String) {
                    handleClientLeft(clientId)
                }
                override fun onHostError(message: String) {
                    _state.update { it.copy(errorMessage = message) }
                }
            },
            onStarted = {
                _state.value = RoomState(
                    isActive = true,
                    isConnecting = false,
                    isOwner = true,
                    transportType = RoomTransportType.ONLINE,
                    roomCode = roomCode,
                    localPlayerId = ownerId,
                    localPlayerName = cleanName,
                    players = listOf(
                        RoomPlayer(
                            id = ownerId,
                            name = cleanName,
                            isOwner = true,
                            diceAppearance = ownerAppearance
                        )
                    ),
                    activeScreen = PreviaScreen.MultiplayerLobby,
                    diceState = RoomDiceState(
                        diceType = diceType,
                        diceCount = diceCount,
                        rulesState = rulesState,
                        turnIndex = 0,
                        showRosterFirst = true,
                        lastValues = initialValues
                    ),
                    statusMessage = "Sala Online activa (4G/5G)"
                )
            },
            onFailed = { err ->
                closeActiveTransport()
                _state.value = RoomState(errorMessage = err)
            }
        )
    }

    fun joinOnlineRoom(
        roomCode: String,
        playerName: String,
        appearance: DiceAppearanceState
    ) {
        val cleanCode = roomCode.trim().uppercase()
        if (cleanCode.length < 3) {
            _state.update { it.copy(errorMessage = "Ingresa un código de sala válido.") }
            return
        }
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }
        val transport = OnlineRoomTransport()
        activeTransport = transport

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.ONLINE,
            roomCode = cleanCode,
            localPlayerName = cleanName,
            statusMessage = "Conectando a la sala Online $cleanCode..."
        )

        transport.connectToRoom(
            roomCode = cleanCode,
            listener = object : RoomTransport.ClientListener {
                override fun onConnected() {
                    val joinMsg = JSONObject().apply {
                        put("type", "JOIN")
                        put("name", cleanName)
                        put("roomCode", cleanCode)
                        put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                    }
                    transport.sendToHost(joinMsg)
                }

                override fun onServerMessage(message: JSONObject) {
                    handleClientIncomingMessage(message)
                }

                override fun onDisconnected(reason: String?) {
                    _state.update { cur ->
                        if (!cur.isActive && !cur.isConnecting) cur
                        else RoomState(errorMessage = reason ?: "Se perdió la conexión con la sala Online.")
                    }
                }

                override fun onClientError(message: String) {
                    _state.value = RoomState(errorMessage = message)
                }
            }
        )
    }

    // --- Auto-conexión por QR Universal para Nearby y Bluetooth ---

    fun joinNearbyByCode(
        context: Context,
        roomCode: String,
        playerName: String,
        appearance: DiceAppearanceState
    ) {
        val targetCode = roomCode.trim().uppercase()
        if (targetCode.isEmpty()) return
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.NEARBY,
            roomCode = targetCode,
            localPlayerName = cleanName,
            statusMessage = "Buscando sala Nearby $targetCode..."
        )

        val nearby = NearbyRoomTransport(context)
        discoveryNearbyTransport = nearby
        var matched = false

        nearby.startDiscovery(
            onEndpointFound = { endpoint ->
                if (!matched && endpoint.roomCode.equals(targetCode, ignoreCase = true)) {
                    matched = true
                    qrAutoJoinJob?.cancel()
                    qrAutoJoinJob = null
                    stopDiscovery()
                    joinNearbyRoom(
                        context = context,
                        endpoint = endpoint,
                        playerName = cleanName,
                        appearance = appearance
                    )
                }
            },
            onEndpointLost = {},
            onError = { err ->
                if (!matched) {
                    stopDiscovery()
                    _state.value = RoomState(errorMessage = err)
                }
            }
        )

        qrAutoJoinJob = ioScope.launch {
            delay(15_000L)
            if (isActive && !matched) {
                stopDiscovery()
                _state.value = RoomState(
                    errorMessage = "No se encontró la sala Nearby $targetCode cerca de ti. Verifica que el anfitrión siga con la sala abierta y ambos tengan Bluetooth/Wi-Fi activos."
                )
            }
        }
    }

    fun joinBluetoothByName(
        context: Context,
        btDeviceName: String,
        roomCode: String,
        playerName: String,
        appearance: DiceAppearanceState
    ) {
        val targetName = btDeviceName.trim()
        leaveRoom()
        val cleanName = playerName.trim().ifBlank { "Jugador" }

        val bt = BluetoothRoomTransport(context)
        val bondedMatch = if (targetName.isNotEmpty()) {
            bt.getBondedEndpoints().firstOrNull { it.name.equals(targetName, ignoreCase = true) }
        } else null

        if (bondedMatch != null) {
            bt.destroy()
            joinBluetoothRoom(
                context = context,
                endpoint = bondedMatch,
                playerName = cleanName,
                appearance = appearance
            )
            return
        }

        _state.value = RoomState(
            isActive = false,
            isConnecting = true,
            isOwner = false,
            transportType = RoomTransportType.BLUETOOTH_CLASSIC,
            roomCode = roomCode.trim().uppercase(),
            hostIp = targetName,
            localPlayerName = cleanName,
            statusMessage = if (targetName.isNotEmpty()) {
                "Buscando dispositivo Bluetooth \"$targetName\"..."
            } else {
                "Buscando sala Bluetooth cercana..."
            }
        )

        discoveryBtTransport = bt
        var matched = false

        bt.startScan(
            onDeviceFound = { endpoint ->
                val matchesName = targetName.isNotEmpty() && endpoint.name.equals(targetName, ignoreCase = true)
                if (!matched && matchesName) {
                    matched = true
                    qrAutoJoinJob?.cancel()
                    qrAutoJoinJob = null
                    stopDiscovery()
                    joinBluetoothRoom(
                        context = context,
                        endpoint = endpoint,
                        playerName = cleanName,
                        appearance = appearance
                    )
                }
            },
            onScanFinished = {
                if (!matched) {
                    qrAutoJoinJob?.cancel()
                    qrAutoJoinJob = null
                    stopDiscovery()
                    _state.value = RoomState(
                        errorMessage = "No se encontró el dispositivo Bluetooth \"$targetName\". Pídele al anfitrión que pulse 'Hacer visible' o vinculen ambos celulares primero."
                    )
                }
            },
            onError = { err ->
                if (!matched) {
                    qrAutoJoinJob?.cancel()
                    qrAutoJoinJob = null
                    stopDiscovery()
                    _state.value = RoomState(errorMessage = err)
                }
            }
        )

        qrAutoJoinJob = ioScope.launch {
            delay(15_000L)
            if (isActive && !matched) {
                stopDiscovery()
                _state.value = RoomState(
                    errorMessage = "No se encontró el dispositivo Bluetooth \"$targetName\". Pídele al anfitrión que pulse 'Hacer visible' e inténtalo de nuevo."
                )
            }
        }
    }

    // --- Acciones del Owner ---

    fun reorderPlayer(fromIndex: Int, toIndex: Int) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        if (fromIndex !in cur.players.indices || toIndex !in cur.players.indices || fromIndex == toIndex) return

        val mutable = cur.players.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)

        _state.update {
            it.copy(
                players = mutable,
                diceState = it.diceState.copy(turnIndex = it.diceState.turnIndex.coerceIn(0, (mutable.size - 1).coerceAtLeast(0)))
            )
        }
        broadcastCurrentState()
    }

    fun kickPlayer(playerId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner || playerId == cur.localPlayerId) return
        val target = cur.players.firstOrNull { it.id == playerId } ?: return

        if (target.deviceId == cur.localPlayerId) {
            removePlayerOnHost(playerId)
            return
        }

        val remainingOnDevice = cur.players.count { it.deviceId == target.deviceId && it.id != playerId }
        if (target.isDevicePrimary || remainingOnDevice == 0) {
            activeTransport?.sendToClient(
                target.deviceId,
                JSONObject().apply {
                    put("type", "KICK")
                    put("reason", "El anfitrión te expulsó de la sala.")
                }
            )
            activeTransport?.disconnectClient(target.deviceId)
            handleClientLeft(target.deviceId)
        } else {
            removePlayerOnHost(playerId)
        }
    }

    private fun removePlayerOnHost(playerId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        hostGwSubmissions.remove(playerId)
        hostGwBlocked.remove(playerId)
        val remaining = cur.players.filterNot { it.id == playerId }
        val nextTurn = if (remaining.isEmpty()) 0 else cur.diceState.turnIndex.mod(remaining.size)
        _state.update { st ->
            st.copy(
                players = remaining,
                diceState = st.diceState.copy(turnIndex = nextTurn),
                guessWhoState = st.guessWhoState.copy(
                    submittedPlayerIds = st.guessWhoState.submittedPlayerIds - playerId,
                    readyPlayerIds = st.guessWhoState.readyPlayerIds - playerId
                )
            )
        }
        broadcastCurrentState()
    }

    fun launchGame(screen: PreviaScreen) {
        launchGameInternal(screen = screen, pushReturnOrigin = null, preserveDiceState = false)
    }

    fun launchLinkedGame(target: PreviaScreen) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val origin = cur.activeScreen.takeIf {
            it != PreviaScreen.Menu && it != PreviaScreen.MultiplayerLobby && it != target
        }
        launchGameInternal(screen = target, pushReturnOrigin = origin, preserveDiceState = false)
    }

    fun returnToPreviousGame() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val target = cur.returnStack.lastOrNull()
        if (target == null) {
            returnToLobby()
            return
        }
        val poppedStack = cur.returnStack.dropLast(1)
        hostShuffleJob?.cancel()
        hostShuffleJob = null
        _state.update { st ->
            st.copy(
                activeScreen = target,
                returnStack = poppedStack,
                diceState = if (target == PreviaScreen.Dice) {
                    st.diceState.copy(showRosterFirst = false)
                } else {
                    st.diceState
                }
            )
        }
        broadcastCurrentState()
    }

    private fun launchGameInternal(
        screen: PreviaScreen,
        pushReturnOrigin: PreviaScreen?,
        preserveDiceState: Boolean
    ) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return

        hostShuffleJob?.cancel()
        hostShuffleJob = null

        val updatedDice = if (screen == PreviaScreen.Dice && !preserveDiceState) {
            val initVals = if (cur.diceState.diceType.isPercentilePair) listOf(0, 0, 0)
            else List(3) { cur.diceState.diceType.sides }
            cur.diceState.copy(
                turnIndex = 0,
                showRosterFirst = true,
                lastRollId = 0,
                lastRollerId = null,
                lastRollerName = null,
                lastRollerAppearance = null,
                lastValues = initVals,
                lastMatchedRules = emptyList()
            )
        } else {
            cur.diceState
        }

        val updatedGuessWho = if (screen == PreviaScreen.GuessWho) {
            hostGwSubmissions.clear()
            hostGwBlocked.clear()
            RoomGuessWhoState(
                phase = RoomGuessWhoPhase.SETUP,
                config = cur.guessWhoState.config
            )
        } else {
            cur.guessWhoState
        }

        val nextReturnStack = if (pushReturnOrigin != null) {
            if (cur.returnStack.lastOrNull() == pushReturnOrigin) cur.returnStack
            else cur.returnStack + pushReturnOrigin
        } else {
            emptyList()
        }

        _state.update {
            it.copy(
                activeScreen = screen,
                returnStack = nextReturnStack,
                diceState = updatedDice,
                guessWhoState = updatedGuessWho
            )
        }
        broadcastCurrentState()
    }

    fun returnToLobby() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        hostShuffleJob?.cancel()
        hostShuffleJob = null
        _state.update {
            it.copy(
                activeScreen = PreviaScreen.MultiplayerLobby,
                returnStack = emptyList()
            )
        }
        broadcastCurrentState()
    }

    fun startDiceTable() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        _state.update {
            it.copy(diceState = it.diceState.copy(showRosterFirst = false))
        }
        broadcastCurrentState()
    }

    fun updateDiceConfig(diceType: DiceType, diceCount: Int, rulesState: DiceRulesState) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return

        val typeChanged = cur.diceState.diceType != diceType || cur.diceState.diceCount != diceCount
        val resetValues = if (typeChanged) {
            if (diceType.isPercentilePair) listOf(0, 0, 0) else List(3) { diceType.sides }
        } else {
            cur.diceState.lastValues
        }

        _state.update {
            it.copy(
                diceState = it.diceState.copy(
                    diceType = diceType,
                    diceCount = diceCount,
                    rulesState = rulesState,
                    lastValues = resetValues,
                    lastMatchedRules = if (typeChanged) emptyList() else it.diceState.lastMatchedRules
                )
            )
        }
        broadcastCurrentState()
    }

    // --- Acciones de cualquier jugador (Owner o Invitado) ---

    fun addLocalPlayer(name: String, appearance: DiceAppearanceState) {
        val cur = _state.value
        if (!cur.isActive) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return

        if (cur.isOwner) {
            handleHostAddLocalPlayer(cur.localPlayerId, cleanName, appearance)
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "ADD_LOCAL_PLAYER")
                    put("name", cleanName)
                    put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                }
            )
        }
    }

    fun removeLocalPlayer(playerId: String) {
        val cur = _state.value
        if (!cur.isActive) return
        val target = cur.players.firstOrNull { it.id == playerId } ?: return
        if (target.deviceId != cur.localPlayerId || target.isDevicePrimary) return

        if (cur.isOwner) {
            removePlayerOnHost(playerId)
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "REMOVE_LOCAL_PLAYER")
                    put("playerId", playerId)
                }
            )
        }
    }

    fun updateMyDiceAppearance(appearance: DiceAppearanceState, targetPlayerId: String? = null) {
        val cur = _state.value
        if (!cur.isActive) return
        val resolvedId = targetPlayerId?.takeIf { it.isNotBlank() } ?: cur.localPlayerId

        if (cur.isOwner) {
            _state.update { st ->
                st.copy(
                    players = st.players.map { p ->
                        if (p.id == resolvedId && p.deviceId == st.localPlayerId) {
                            p.copy(diceAppearance = appearance)
                        } else p
                    }
                )
            }
            broadcastCurrentState()
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "UPDATE_APPEARANCE")
                    put("playerId", resolvedId)
                    put("appearance", RoomJsonCodec.encodeAppearance(appearance))
                }
            )
        }
    }

    fun requestDiceRoll() {
        val cur = _state.value
        if (!cur.isActive || !cur.isLocalPlayersTurn || cur.diceState.showRosterFirst) return

        if (cur.isOwner) {
            performAuthoritativeDiceRoll(cur.localPlayerId)
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "ROLL_REQUEST")
                }
            )
        }
    }

    // --- Adivina Quién Multiplayer ---

    fun updateGuessWhoConfig(config: RoomGuessWhoConfig) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        _state.update { st ->
            st.copy(guessWhoState = st.guessWhoState.copy(config = config))
        }
        broadcastCurrentState()
    }

    fun openGuessWhoSubmissions() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        hostShuffleJob?.cancel()
        hostShuffleJob = null
        hostGwSubmissions.clear()
        hostGwBlocked.clear()
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    phase = RoomGuessWhoPhase.SUBMIT_AND_READY,
                    submittedPlayerIds = emptySet(),
                    readyPlayerIds = emptySet(),
                    assignments = emptyList(),
                    currentTurnIndex = 0,
                    pendingOutcomeGuessed = null,
                    pendingOutcomeText = null,
                    pendingOutcomePrompt = "",
                    localSubmitError = null
                )
            )
        }
        broadcastCurrentState()
    }

    fun clearGuessWhoLocalError() {
        _state.update { st ->
            st.copy(guessWhoState = st.guessWhoState.copy(localSubmitError = null))
        }
    }

    fun submitGuessWhoPrompt(prompt: String, playerId: String? = null) {
        val cur = _state.value
        if (!cur.isActive) return
        val resolvedId = playerId?.takeIf { it.isNotBlank() } ?: cur.localPlayerId
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            _state.update { st ->
                st.copy(guessWhoState = st.guessWhoState.copy(localSubmitError = "Escribe una palabra o personaje antes de enviar."))
            }
            return
        }
        if (cur.isOwner) {
            handleHostGuessWhoSubmit(cur.localPlayerId, resolvedId, trimmed)
        } else {
            clearGuessWhoLocalError()
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "GW_SUBMIT_PROMPT")
                    put("playerId", resolvedId)
                    put("prompt", trimmed)
                }
            )
        }
    }

    fun toggleGuessWhoReady(ready: Boolean, playerId: String? = null) {
        val cur = _state.value
        if (!cur.isActive) return
        val resolvedId = playerId?.takeIf { it.isNotBlank() } ?: cur.localPlayerId
        if (cur.isOwner) {
            handleHostGuessWhoReady(cur.localPlayerId, resolvedId, ready)
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "GW_TOGGLE_READY")
                    put("playerId", resolvedId)
                    put("ready", ready)
                }
            )
        }
    }

    fun startGuessWhoShuffle() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        val playerIds = cur.players.map { it.id }.toSet()
        if (cur.players.size < 2) return
        if (!playerIds.all { it in gw.submittedPlayerIds && it in gw.readyPlayerIds }) return
        runAuthoritativeGuessWhoShuffle(allowSelfOverride = gw.config.allowSelfOnConflict)
    }

    fun enableSelfOnConflictAndReshuffle() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    config = st.guessWhoState.config.copy(allowSelfOnConflict = true)
                )
            )
        }
        runAuthoritativeGuessWhoShuffle(allowSelfOverride = true)
    }

    fun revealGuessWhoTurn() {
        val cur = _state.value
        if (!cur.isActive) return
        val active = cur.guessWhoState.activeAssignment ?: return
        if (!cur.isOwner && !cur.isPlayerOnThisDevice(active.playerId)) return
        if (cur.isOwner) {
            handleHostGuessWhoReveal(cur.localPlayerId)
        } else {
            activeTransport?.sendToHost(JSONObject().apply { put("type", "GW_REVEAL_TURN") })
        }
    }

    fun finishGuessWhoTurn(guessed: Boolean) {
        val cur = _state.value
        if (!cur.isActive) return
        val active = cur.guessWhoState.activeAssignment ?: return
        if (!cur.isOwner && !cur.isPlayerOnThisDevice(active.playerId)) return
        if (cur.isOwner) {
            handleHostGuessWhoFinishTurn(cur.localPlayerId, guessed)
        } else {
            activeTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "GW_FINISH_TURN")
                    put("guessed", guessed)
                }
            )
        }
    }

    fun nextGuessWhoTurn() {
        val cur = _state.value
        if (!cur.isActive) return
        val active = cur.guessWhoState.activeAssignment
        if (!cur.isOwner && (active == null || !cur.isPlayerOnThisDevice(active.playerId))) return
        if (cur.isOwner) {
            handleHostGuessWhoNextTurn(cur.localPlayerId)
        } else {
            activeTransport?.sendToHost(JSONObject().apply { put("type", "GW_NEXT_TURN") })
        }
    }

    fun restartGuessWhoNewRound(backToSetup: Boolean) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        hostShuffleJob?.cancel()
        hostShuffleJob = null
        hostGwSubmissions.clear()
        hostGwBlocked.clear()
        _state.update { st ->
            st.copy(
                guessWhoState = RoomGuessWhoState(
                    phase = if (backToSetup) RoomGuessWhoPhase.SETUP else RoomGuessWhoPhase.SUBMIT_AND_READY,
                    config = st.guessWhoState.config
                )
            )
        }
        broadcastCurrentState()
    }

    // --- Lógica interna del Host ---

    private fun handleHostIncomingMessage(clientId: String, msg: JSONObject) {
        when (msg.optString("type")) {
            "JOIN" -> {
                val cur = _state.value
                val sentCode = msg.optString("roomCode", "").trim().uppercase()
                if (sentCode.isNotEmpty() && sentCode != cur.roomCode) {
                    activeTransport?.sendToClient(
                        clientId,
                        JSONObject().apply {
                            put("type", "KICK")
                            put("reason", "Código de sala incorrecto.")
                        }
                    )
                    activeTransport?.disconnectClient(clientId)
                    return
                }
                val rawName = msg.optString("name", "Jugador").trim().ifBlank { "Jugador" }
                val existingNames = cur.players.map { it.name.lowercase() }.toSet()
                var uniqueName = rawName
                var suffix = 2
                while (uniqueName.lowercase() in existingNames) {
                    uniqueName = "$rawName $suffix"
                    suffix += 1
                }
                val appearance = RoomJsonCodec.decodeAppearance(msg.optJSONObject("appearance"))
                val newPlayer = RoomPlayer(
                    id = clientId,
                    name = uniqueName,
                    isOwner = false,
                    diceAppearance = appearance
                )
                _state.update { st ->
                    st.copy(players = st.players.filterNot { it.id == clientId } + newPlayer)
                }
                activeTransport?.sendToClient(
                    clientId,
                    JSONObject().apply {
                        put("type", "WELCOME")
                        put("playerId", clientId)
                        put("playerName", uniqueName)
                    }
                )
                broadcastCurrentState()
            }

            "ADD_LOCAL_PLAYER" -> {
                val rawName = msg.optString("name", "").trim()
                val appearance = RoomJsonCodec.decodeAppearance(msg.optJSONObject("appearance"))
                if (rawName.isNotEmpty()) {
                    handleHostAddLocalPlayer(clientId, rawName, appearance)
                }
            }

            "REMOVE_LOCAL_PLAYER" -> {
                val targetId = msg.optString("playerId", "").trim()
                val target = _state.value.players.firstOrNull { it.id == targetId }
                if (target != null && target.deviceId == clientId && !target.isDevicePrimary) {
                    removePlayerOnHost(targetId)
                }
            }

            "UPDATE_APPEARANCE" -> {
                val targetId = msg.optString("playerId", "").ifBlank { clientId }
                val appearance = RoomJsonCodec.decodeAppearance(msg.optJSONObject("appearance"))
                _state.update { st ->
                    st.copy(
                        players = st.players.map { p ->
                            if (p.id == targetId && p.deviceId == clientId) {
                                p.copy(diceAppearance = appearance)
                            } else p
                        }
                    )
                }
                broadcastCurrentState()
            }

            "ROLL_REQUEST" -> {
                performAuthoritativeDiceRoll(clientId)
            }

            "GW_SUBMIT_PROMPT" -> {
                val targetId = msg.optString("playerId", "").ifBlank { clientId }
                handleHostGuessWhoSubmit(clientId, targetId, msg.optString("prompt", ""))
            }

            "GW_TOGGLE_READY" -> {
                val targetId = msg.optString("playerId", "").ifBlank { clientId }
                handleHostGuessWhoReady(clientId, targetId, msg.optBoolean("ready", false))
            }

            "GW_REVEAL_TURN" -> {
                handleHostGuessWhoReveal(clientId)
            }

            "GW_FINISH_TURN" -> {
                handleHostGuessWhoFinishTurn(clientId, msg.optBoolean("guessed", false))
            }

            "GW_NEXT_TURN" -> {
                handleHostGuessWhoNextTurn(clientId)
            }
        }
    }

    private fun handleHostAddLocalPlayer(
        deviceId: String,
        rawName: String,
        appearance: DiceAppearanceState
    ) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val existingNames = cur.players.map { it.name.lowercase() }.toSet()
        var uniqueName = rawName.trim().ifBlank { "Jugador" }
        var suffix = 2
        while (uniqueName.lowercase() in existingNames) {
            uniqueName = "${rawName.trim()} $suffix"
            suffix += 1
        }
        val newPlayer = RoomPlayer(
            id = "$deviceId-p${UUID.randomUUID().toString().take(4)}",
            name = uniqueName,
            isOwner = false,
            diceAppearance = appearance,
            deviceId = deviceId
        )
        _state.update { st ->
            st.copy(players = st.players + newPlayer)
        }
        broadcastCurrentState()
    }

    private fun normalizeGwKey(value: String): String =
        value.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun sendGwSubmitError(deviceId: String, message: String) {
        val cur = _state.value
        if (deviceId == cur.localPlayerId) {
            _state.update { st ->
                st.copy(guessWhoState = st.guessWhoState.copy(localSubmitError = message))
            }
        } else {
            activeTransport?.sendToClient(
                deviceId,
                JSONObject().apply {
                    put("type", "GW_SUBMIT_ERROR")
                    put("message", message)
                }
            )
        }
    }

    private fun handleHostGuessWhoSubmit(requesterDeviceId: String, playerId: String, rawPrompt: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        if (gw.phase != RoomGuessWhoPhase.SUBMIT_AND_READY) return
        val targetPlayer = cur.players.firstOrNull { it.id == playerId } ?: return
        if (targetPlayer.deviceId != requesterDeviceId) return

        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) {
            sendGwSubmitError(requesterDeviceId, "Escribe una palabra o personaje antes de enviar.")
            return
        }

        val key = normalizeGwKey(trimmed)
        if (!gw.config.allowDuplicates) {
            val dupByOther = hostGwSubmissions.any { (otherId, otherPrompt) ->
                otherId != playerId && normalizeGwKey(otherPrompt) == key
            }
            if (dupByOther) {
                if (cur.players.size > 3) {
                    hostGwBlocked.getOrPut(playerId) { mutableSetOf() }.add(key)
                }
                sendGwSubmitError(requesterDeviceId, "Esa opción ya fue escrita por otro jugador. Elige otra.")
                return
            }
        }

        hostGwSubmissions[playerId] = trimmed
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    submittedPlayerIds = st.guessWhoState.submittedPlayerIds + playerId,
                    readyPlayerIds = st.guessWhoState.readyPlayerIds - playerId,
                    localSubmitError = if (requesterDeviceId == st.localPlayerId) null else st.guessWhoState.localSubmitError
                )
            )
        }
        broadcastCurrentState()
    }

    private fun handleHostGuessWhoReady(requesterDeviceId: String, playerId: String, ready: Boolean) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        if (gw.phase != RoomGuessWhoPhase.SUBMIT_AND_READY) return
        val targetPlayer = cur.players.firstOrNull { it.id == playerId } ?: return
        if (targetPlayer.deviceId != requesterDeviceId) return
        if (ready && playerId !in gw.submittedPlayerIds) return

        _state.update { st ->
            val nextReady = if (ready) {
                st.guessWhoState.readyPlayerIds + playerId
            } else {
                st.guessWhoState.readyPlayerIds - playerId
            }
            st.copy(guessWhoState = st.guessWhoState.copy(readyPlayerIds = nextReady))
        }
        broadcastCurrentState()
    }

    private fun runAuthoritativeGuessWhoShuffle(allowSelfOverride: Boolean) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return

        val entries = cur.players.mapNotNull { p ->
            val prompt = hostGwSubmissions[p.id]?.trim().orEmpty()
            if (prompt.isNotEmpty()) Triple(p.id, p.name, prompt) else null
        }
        val n = entries.size
        if (n < 2) return

        val authoredByPlayer = HashMap<String, MutableSet<String>>()
        for ((pid, _, prompt) in entries) {
            authoredByPlayer.getOrPut(pid) { HashSet() }.add(normalizeGwKey(prompt))
        }

        fun forbiddenFor(pid: String): Set<String> =
            authoredByPlayer[pid].orEmpty() + hostGwBlocked[pid].orEmpty()

        val indices = (0 until n).toList()
        val chosen = IntArray(n) { -1 }

        fun backtrack(pos: Int, used: BooleanArray, order: List<Int>): Boolean {
            if (pos == n) return true
            val receiverIdx = order[pos]
            val receiverId = entries[receiverIdx].first
            val forbidden = forbiddenFor(receiverId)
            for (candIdx in indices.shuffled()) {
                if (used[candIdx]) continue
                if (normalizeGwKey(entries[candIdx].third) in forbidden) continue
                used[candIdx] = true
                chosen[receiverIdx] = candIdx
                if (backtrack(pos + 1, used, order)) return true
                used[candIdx] = false
                chosen[receiverIdx] = -1
            }
            return false
        }

        val solved = backtrack(0, BooleanArray(n), indices.shuffled())
        val assignments: List<RoomGuessWhoAssignment>? = if (solved) {
            indices.shuffled().map { receiverIdx ->
                val card = entries[chosen[receiverIdx]]
                RoomGuessWhoAssignment(
                    playerId = entries[receiverIdx].first,
                    playerName = entries[receiverIdx].second,
                    assignedPrompt = card.third,
                    writtenByName = card.second
                )
            }
        } else if (allowSelfOverride) {
            val shuffledCards = entries.shuffled()
            entries.shuffled().mapIndexed { i, receiver ->
                val card = shuffledCards[i]
                RoomGuessWhoAssignment(
                    playerId = receiver.first,
                    playerName = receiver.second,
                    assignedPrompt = card.third,
                    writtenByName = card.second
                )
            }
        } else {
            null
        }

        if (assignments == null) {
            _state.update { st ->
                st.copy(
                    guessWhoState = st.guessWhoState.copy(
                        phase = RoomGuessWhoPhase.IMPOSSIBLE,
                        assignments = emptyList()
                    )
                )
            }
            broadcastCurrentState()
            return
        }

        val nextNonce = cur.guessWhoState.shuffleNonce + 1
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    phase = RoomGuessWhoPhase.SHUFFLING,
                    assignments = assignments,
                    currentTurnIndex = 0,
                    pendingOutcomeGuessed = null,
                    pendingOutcomeText = null,
                    pendingOutcomePrompt = "",
                    shuffleNonce = nextNonce,
                    localSubmitError = null
                )
            )
        }
        broadcastCurrentState()

        hostShuffleJob?.cancel()
        hostShuffleJob = ioScope.launch {
            delay(1650L)
            val latest = _state.value
            if (latest.isActive && latest.isOwner &&
                latest.guessWhoState.phase == RoomGuessWhoPhase.SHUFFLING &&
                latest.guessWhoState.shuffleNonce == nextNonce
            ) {
                _state.update { st ->
                    st.copy(
                        guessWhoState = st.guessWhoState.copy(
                            phase = RoomGuessWhoPhase.TURN_READY
                        )
                    )
                }
                broadcastCurrentState()
            }
        }
    }

    private fun handleHostGuessWhoReveal(requesterDeviceId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        if (gw.phase != RoomGuessWhoPhase.TURN_READY) return
        val active = gw.activeAssignment ?: return
        val activeDeviceId = cur.players.firstOrNull { it.id == active.playerId }?.deviceId ?: active.playerId
        if (requesterDeviceId != cur.localPlayerId && requesterDeviceId != activeDeviceId) return

        hostGwTurnStartMs = SystemClock.elapsedRealtime()
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    phase = RoomGuessWhoPhase.TURN_ACTIVE,
                    turnStartedElapsedMs = System.currentTimeMillis()
                )
            )
        }
        broadcastCurrentState()
    }

    private fun handleHostGuessWhoFinishTurn(requesterDeviceId: String, guessed: Boolean) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        if (gw.phase != RoomGuessWhoPhase.TURN_ACTIVE && gw.phase != RoomGuessWhoPhase.TURN_READY) return
        val active = gw.activeAssignment ?: return
        val activeDeviceId = cur.players.firstOrNull { it.id == active.playerId }?.deviceId ?: active.playerId
        if (requesterDeviceId != cur.localPlayerId && requesterDeviceId != activeDeviceId) return

        val elapsed = if (hostGwTurnStartMs > 0L) {
            (SystemClock.elapsedRealtime() - hostGwTurnStartMs).coerceAtLeast(0L)
        } else null

        val pool = if (guessed) {
            if (gw.config.useRewards) gw.config.rewards else emptyList()
        } else {
            if (gw.config.usePenalties) gw.config.penalties else emptyList()
        }.map { it.trim() }.filter { it.isNotEmpty() }

        val outcomeText = if (pool.isNotEmpty()) pool[Random.nextInt(pool.size)] else null

        val updatedAssignments = gw.assignments.mapIndexed { idx, item ->
            if (idx == gw.currentTurnIndex) {
                item.copy(
                    guessed = guessed,
                    elapsedMs = if (guessed) elapsed else null,
                    rewardOrPenalty = outcomeText
                )
            } else item
        }

        val nextGw = if (outcomeText == null) {
            val nextIdx = gw.currentTurnIndex + 1
            if (nextIdx < updatedAssignments.size) {
                gw.copy(
                    phase = RoomGuessWhoPhase.TURN_READY,
                    assignments = updatedAssignments,
                    currentTurnIndex = nextIdx,
                    pendingOutcomeGuessed = null,
                    pendingOutcomeText = null,
                    pendingOutcomePrompt = ""
                )
            } else {
                gw.copy(
                    phase = RoomGuessWhoPhase.SUMMARY,
                    assignments = updatedAssignments,
                    pendingOutcomeGuessed = null,
                    pendingOutcomeText = null,
                    pendingOutcomePrompt = ""
                )
            }
        } else {
            gw.copy(
                phase = RoomGuessWhoPhase.OUTCOME,
                assignments = updatedAssignments,
                pendingOutcomeGuessed = guessed,
                pendingOutcomeText = outcomeText,
                pendingOutcomePrompt = active.assignedPrompt
            )
        }

        _state.update { st -> st.copy(guessWhoState = nextGw) }
        broadcastCurrentState()
    }

    private fun handleHostGuessWhoNextTurn(requesterDeviceId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val gw = cur.guessWhoState
        if (gw.phase != RoomGuessWhoPhase.OUTCOME) return
        val active = gw.activeAssignment
        val activeDeviceId = active?.let { a -> cur.players.firstOrNull { it.id == a.playerId }?.deviceId ?: a.playerId }
        if (requesterDeviceId != cur.localPlayerId && requesterDeviceId != activeDeviceId) return

        val nextIdx = gw.currentTurnIndex + 1
        _state.update { st ->
            st.copy(
                guessWhoState = st.guessWhoState.copy(
                    phase = if (nextIdx < gw.assignments.size) RoomGuessWhoPhase.TURN_READY else RoomGuessWhoPhase.SUMMARY,
                    currentTurnIndex = if (nextIdx < gw.assignments.size) nextIdx else gw.currentTurnIndex,
                    pendingOutcomeGuessed = null,
                    pendingOutcomeText = null,
                    pendingOutcomePrompt = ""
                )
            )
        }
        broadcastCurrentState()
    }

    private fun handleClientLeft(clientId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val removedIds = cur.players.filter { it.deviceId == clientId }.map { it.id }.toSet()
        removedIds.forEach { pid ->
            hostGwSubmissions.remove(pid)
            hostGwBlocked.remove(pid)
        }
        val remaining = cur.players.filterNot { it.deviceId == clientId }
        val nextTurn = if (remaining.isEmpty()) 0 else cur.diceState.turnIndex.mod(remaining.size)
        _state.update { st ->
            st.copy(
                players = remaining,
                diceState = st.diceState.copy(turnIndex = nextTurn),
                guessWhoState = st.guessWhoState.copy(
                    submittedPlayerIds = st.guessWhoState.submittedPlayerIds - removedIds,
                    readyPlayerIds = st.guessWhoState.readyPlayerIds - removedIds
                )
            )
        }
        broadcastCurrentState()
    }

    private fun performAuthoritativeDiceRoll(requesterDeviceId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner || cur.players.isEmpty()) return
        val turnPlayer = cur.currentTurnPlayer ?: return
        if (turnPlayer.deviceId != requesterDeviceId) return // Bloqueo estricto fuera de turno

        val d = cur.diceState
        val diceType = d.diceType
        val effectiveCount = if (diceType.isPercentilePair) 2 else d.diceCount
        val finalValues = if (diceType.isPercentilePair) {
            listOf(Random.nextInt(0, 10), Random.nextInt(0, 10), 0)
        } else {
            List(3) { Random.nextInt(1, diceType.sides + 1) }
        }

        val finalEval = if (diceType.isPercentilePair) {
            val t = finalValues[0].coerceIn(0, 9)
            val u = finalValues[1].coerceIn(0, 9)
            listOf(if (t == 0 && u == 0) 100 else t * 10 + u)
        } else {
            finalValues.take(effectiveCount)
        }

        val uniqueFaces = finalEval.toSet()
        val matchedRules: List<CustomDiceRule> = if (!d.rulesState.enabled) {
            emptyList()
        } else if (d.rulesState.randomSingleRule) {
            uniqueFaces.sorted().mapNotNull { face ->
                val candidates = d.rulesState.rules.filter { it.face == face }
                if (candidates.isEmpty()) null else candidates[Random.nextInt(candidates.size)]
            }
        } else {
            d.rulesState.rules.filter { it.face in uniqueFaces }
        }

        val nextTurnIndex = (d.turnIndex + 1) % cur.players.size

        _state.update { st ->
            st.copy(
                diceState = st.diceState.copy(
                    turnIndex = nextTurnIndex,
                    showRosterFirst = false,
                    lastRollId = st.diceState.lastRollId + 1,
                    lastRollerId = turnPlayer.id,
                    lastRollerName = turnPlayer.name,
                    lastRollerAppearance = turnPlayer.diceAppearance,
                    lastValues = finalValues,
                    lastMatchedRules = matchedRules
                )
            )
        }
        broadcastCurrentState()
    }

    private fun broadcastCurrentState() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        activeTransport?.broadcast(RoomJsonCodec.encodeRoomSnapshot(cur))
    }

    // --- Lógica interna del Cliente ---

    private fun handleClientIncomingMessage(msg: JSONObject) {
        when (msg.optString("type")) {
            "WELCOME" -> {
                val assignedId = msg.optString("playerId", "")
                val assignedName = msg.optString("playerName", _state.value.localPlayerName)
                _state.update {
                    it.copy(
                        localPlayerId = assignedId,
                        localPlayerName = assignedName,
                        statusMessage = "Conectado a la sala"
                    )
                }
            }

            "STATE" -> {
                _state.update { cur -> RoomJsonCodec.applySnapshotToState(cur, msg) }
            }

            "GW_SUBMIT_ERROR" -> {
                val err = msg.optString("message", "No se pudo enviar tu palabra.")
                _state.update { cur ->
                    cur.copy(guessWhoState = cur.guessWhoState.copy(localSubmitError = err))
                }
            }

            "KICK" -> {
                val reason = msg.optString("reason", "Fuiste desconectado de la sala.")
                closeActiveTransport()
                _state.value = RoomState(errorMessage = reason)
            }
        }
    }
}
