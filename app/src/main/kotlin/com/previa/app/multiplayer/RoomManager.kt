package com.previa.app.multiplayer

import android.content.Context
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceType
import com.previa.app.data.PreviaScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var hostStartJob: Job? = null
    private var wifiTransport: WifiRoomTransport? = null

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

            wifiTransport = transport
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
        wifiTransport = transport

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
        wifiTransport?.destroy()
        wifiTransport = null
        _state.value = RoomState()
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

        wifiTransport?.sendToClient(
            playerId,
            JSONObject().apply {
                put("type", "KICK")
                put("reason", "El anfitrión te expulsó de la sala.")
            }
        )
        wifiTransport?.disconnectClient(playerId)
        handleClientLeft(playerId)
    }

    fun launchGame(screen: PreviaScreen) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return

        val updatedDice = if (screen == PreviaScreen.Dice) {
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

        _state.update {
            it.copy(
                activeScreen = screen,
                diceState = updatedDice
            )
        }
        broadcastCurrentState()
    }

    fun returnToLobby() {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        _state.update { it.copy(activeScreen = PreviaScreen.MultiplayerLobby) }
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

    fun updateMyDiceAppearance(appearance: DiceAppearanceState) {
        val cur = _state.value
        if (!cur.isActive) return

        if (cur.isOwner) {
            _state.update { st ->
                st.copy(
                    players = st.players.map { p ->
                        if (p.id == st.localPlayerId) p.copy(diceAppearance = appearance) else p
                    }
                )
            }
            broadcastCurrentState()
        } else {
            wifiTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "UPDATE_APPEARANCE")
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
            wifiTransport?.sendToHost(
                JSONObject().apply {
                    put("type", "ROLL_REQUEST")
                }
            )
        }
    }

    // --- Lógica interna del Host ---

    private fun handleHostIncomingMessage(clientId: String, msg: JSONObject) {
        when (msg.optString("type")) {
            "JOIN" -> {
                val cur = _state.value
                val sentCode = msg.optString("roomCode", "").trim().uppercase()
                if (sentCode.isNotEmpty() && sentCode != cur.roomCode) {
                    wifiTransport?.sendToClient(
                        clientId,
                        JSONObject().apply {
                            put("type", "KICK")
                            put("reason", "Código de sala incorrecto.")
                        }
                    )
                    wifiTransport?.disconnectClient(clientId)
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
                wifiTransport?.sendToClient(
                    clientId,
                    JSONObject().apply {
                        put("type", "WELCOME")
                        put("playerId", clientId)
                        put("playerName", uniqueName)
                    }
                )
                broadcastCurrentState()
            }

            "UPDATE_APPEARANCE" -> {
                val appearance = RoomJsonCodec.decodeAppearance(msg.optJSONObject("appearance"))
                _state.update { st ->
                    st.copy(
                        players = st.players.map { p ->
                            if (p.id == clientId) p.copy(diceAppearance = appearance) else p
                        }
                    )
                }
                broadcastCurrentState()
            }

            "ROLL_REQUEST" -> {
                performAuthoritativeDiceRoll(clientId)
            }
        }
    }

    private fun handleClientLeft(clientId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner) return
        val remaining = cur.players.filterNot { it.id == clientId }
        val nextTurn = if (remaining.isEmpty()) 0 else cur.diceState.turnIndex.mod(remaining.size)
        _state.update { st ->
            st.copy(
                players = remaining,
                diceState = st.diceState.copy(turnIndex = nextTurn)
            )
        }
        broadcastCurrentState()
    }

    private fun performAuthoritativeDiceRoll(requesterId: String) {
        val cur = _state.value
        if (!cur.isActive || !cur.isOwner || cur.players.isEmpty()) return
        val turnPlayer = cur.currentTurnPlayer ?: return
        if (turnPlayer.id != requesterId) return // Bloqueo estricto fuera de turno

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
        wifiTransport?.broadcast(RoomJsonCodec.encodeRoomSnapshot(cur))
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

            "KICK" -> {
                val reason = msg.optString("reason", "Fuiste desconectado de la sala.")
                wifiTransport?.destroy()
                wifiTransport = null
                _state.value = RoomState(errorMessage = reason)
            }
        }
    }
}
