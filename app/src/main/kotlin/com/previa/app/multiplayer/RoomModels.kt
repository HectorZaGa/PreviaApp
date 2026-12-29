package com.previa.app.multiplayer

import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceFontFamily
import com.previa.app.data.DiceRuleProfile
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceSurfaceStyle
import com.previa.app.data.DiceType
import com.previa.app.data.DieSlotAppearance
import com.previa.app.data.MarblePattern
import com.previa.app.data.PreviaScreen
import org.json.JSONArray
import org.json.JSONObject

enum class RoomTransportType(val id: String, val label: String) {
    WIFI_QR("wifi_qr", "Wi-Fi + QR"),
    ONLINE("online", "Online (4G/5G)"),
    NEARBY("nearby", "Google Nearby"),
    BLUETOOTH_CLASSIC("bluetooth", "Bluetooth clásico");

    companion object {
        fun fromId(id: String?): RoomTransportType =
            entries.firstOrNull { it.id == id } ?: WIFI_QR
    }
}

enum class RoomGuessWhoPhase {
    SETUP,
    SUBMIT_AND_READY,
    SHUFFLING,
    TURN_READY,
    TURN_ACTIVE,
    OUTCOME,
    IMPOSSIBLE,
    SUMMARY;

    companion object {
        fun fromNameOrDefault(name: String?): RoomGuessWhoPhase =
            entries.firstOrNull { it.name == name } ?: SETUP
    }
}

data class RoomGuessWhoConfig(
    val useCategory: Boolean = false,
    val categoryText: String = "Famosos",
    val useTimer: Boolean = true,
    val timerSeconds: Int = 60,
    val allowDuplicates: Boolean = false,
    val allowSelfOnConflict: Boolean = false,
    val usePenalties: Boolean = true,
    val penalties: List<String> = emptyList(),
    val useRewards: Boolean = false,
    val rewards: List<String> = emptyList()
)

data class RoomGuessWhoAssignment(
    val playerId: String,
    val playerName: String,
    val assignedPrompt: String,
    val writtenByName: String,
    val guessed: Boolean? = null,
    val elapsedMs: Long? = null,
    val rewardOrPenalty: String? = null
)

data class RoomGuessWhoState(
    val phase: RoomGuessWhoPhase = RoomGuessWhoPhase.SETUP,
    val config: RoomGuessWhoConfig = RoomGuessWhoConfig(),
    val submittedPlayerIds: Set<String> = emptySet(),
    val readyPlayerIds: Set<String> = emptySet(),
    val assignments: List<RoomGuessWhoAssignment> = emptyList(),
    val currentTurnIndex: Int = 0,
    val turnStartedElapsedMs: Long = 0L,
    val pendingOutcomeGuessed: Boolean? = null,
    val pendingOutcomeText: String? = null,
    val pendingOutcomePrompt: String = "",
    val shuffleNonce: Int = 0,
    val localSubmitError: String? = null
) {
    val activeAssignment: RoomGuessWhoAssignment?
        get() = assignments.getOrNull(currentTurnIndex)
}

data class RoomPlayer(
    val id: String,
    val name: String,
    val isOwner: Boolean,
    val diceAppearance: DiceAppearanceState = DiceAppearanceState(),
    val deviceId: String = id
) {
    val isDevicePrimary: Boolean
        get() = id == deviceId
}

data class RoomDiceState(
    val diceType: DiceType = DiceType.D6_PIPS,
    val diceCount: Int = 1,
    val rulesState: DiceRulesState = DiceRulesState(),
    val turnIndex: Int = 0,
    val showRosterFirst: Boolean = true,
    val lastRollId: Int = 0,
    val lastRollerId: String? = null,
    val lastRollerName: String? = null,
    val lastRollerAppearance: DiceAppearanceState? = null,
    val lastValues: List<Int> = listOf(6, 6, 6),
    val lastMatchedRules: List<CustomDiceRule> = emptyList()
)

data class RoomState(
    val isActive: Boolean = false,
    val isConnecting: Boolean = false,
    val isOwner: Boolean = false,
    val transportType: RoomTransportType = RoomTransportType.WIFI_QR,
    val roomCode: String = "",
    val hostIp: String = "",
    val hostCandidateIps: List<String> = emptyList(),
    val hostPort: Int = WifiRoomTransport.DEFAULT_PORT,
    val localPlayerId: String = "",
    val localPlayerName: String = "",
    val players: List<RoomPlayer> = emptyList(),
    val activeScreen: PreviaScreen = PreviaScreen.MultiplayerLobby,
    val returnStack: List<PreviaScreen> = emptyList(),
    val diceState: RoomDiceState = RoomDiceState(),
    val guessWhoState: RoomGuessWhoState = RoomGuessWhoState(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val currentTurnPlayer: RoomPlayer?
        get() = if (players.isEmpty()) null else players[diceState.turnIndex.mod(players.size)]

    val localPlayers: List<RoomPlayer>
        get() = if (localPlayerId.isBlank()) emptyList() else players.filter { it.deviceId == localPlayerId }

    val localPlayerIds: Set<String>
        get() = localPlayers.map { it.id }.toSet()

    fun isPlayerOnThisDevice(playerId: String): Boolean =
        localPlayerId.isNotBlank() && players.any { it.id == playerId && it.deviceId == localPlayerId }

    val isLocalPlayersTurn: Boolean
        get() = isActive && localPlayerId.isNotBlank() && currentTurnPlayer?.deviceId == localPlayerId

    val localPlayer: RoomPlayer?
        get() = players.firstOrNull { it.id == localPlayerId }

    val returnTarget: PreviaScreen?
        get() = returnStack.lastOrNull()
}

data class QrJoinPayload(
    val transportType: RoomTransportType = RoomTransportType.WIFI_QR,
    val ip: String = "",
    val port: Int = WifiRoomTransport.DEFAULT_PORT,
    val code: String = "",
    val candidateIps: List<String> = emptyList(),
    val btDeviceName: String = ""
)

data class DiscoveredEndpoint(
    val id: String,
    val name: String,
    val roomCode: String = "",
    val subtitle: String = "",
    val transportType: RoomTransportType
)

object RoomJsonCodec {
    fun encodeAppearance(a: DiceAppearanceState): JSONObject = JSONObject().apply {
        put("useDefault", a.useDefaultPerDie)
        put("perDieEnabled", a.customizePerDie)
        put("surface", a.surfaceStyle.id)
        put("pattern", a.marblePattern.id)
        put("body", a.bodyColorHex)
        put("ink", a.inkColorHex)
        put("fontFamily", a.fontFamily.id)
        put("fontWeight", a.fontWeight)
        put("fontScale", a.fontScale.toDouble())
        put("floorDot", a.showFloorDot)
        put("floorBar", a.showFloorBar)
        put("contrastMode", a.contrastMode)
        put("slots", JSONArray().apply {
            List(3) { i -> a.slotAt(i) }.forEach { slot ->
                put(JSONObject().apply {
                    put("surface", slot.surfaceStyle.id)
                    put("pattern", slot.marblePattern.id)
                    put("body", slot.bodyColorHex)
                    put("ink", slot.inkColorHex)
                })
            }
        })
    }

    fun decodeAppearance(obj: JSONObject?): DiceAppearanceState {
        if (obj == null) return DiceAppearanceState()
        val slotsArr = obj.optJSONArray("slots")
        val slots = List(3) { i ->
            val s = slotsArr?.optJSONObject(i)
            if (s != null) {
                DieSlotAppearance(
                    surfaceStyle = DiceSurfaceStyle.fromId(s.optString("surface")),
                    marblePattern = MarblePattern.fromId(s.optString("pattern")),
                    bodyColorHex = s.optString("body", "#1D4ED8"),
                    inkColorHex = s.optString("ink", "#FFFFFF")
                )
            } else {
                DiceAppearanceState.defaultPerDieSlots()[i]
            }
        }
        return DiceAppearanceState(
            useDefaultPerDie = obj.optBoolean("useDefault", true),
            customizePerDie = obj.optBoolean("perDieEnabled", false),
            surfaceStyle = DiceSurfaceStyle.fromId(obj.optString("surface")),
            marblePattern = MarblePattern.fromId(obj.optString("pattern")),
            bodyColorHex = obj.optString("body", "#1D4ED8"),
            inkColorHex = obj.optString("ink", "#FFFFFF"),
            perDie = slots,
            fontFamily = DiceFontFamily.fromId(obj.optString("fontFamily")),
            fontWeight = obj.optInt("fontWeight", 700).coerceIn(200, 900),
            fontScale = obj.optDouble("fontScale", 1.0).toFloat().coerceIn(0.65f, 1.35f),
            showFloorDot = obj.optBoolean("floorDot", true),
            showFloorBar = obj.optBoolean("floorBar", false),
            contrastMode = obj.optBoolean("contrastMode", false)
        )
    }

    fun encodeRule(r: CustomDiceRule): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("face", r.face)
        put("title", r.title)
        put("desc", r.description)
        put("color", r.colorHex)
        put("icon", r.iconId)
        if (!r.linkedGame.isNullOrBlank()) {
            put("linkedGame", r.linkedGame)
        }
    }

    fun decodeRule(obj: JSONObject): CustomDiceRule = CustomDiceRule(
        id = obj.optLong("id", 0L),
        face = obj.optInt("face", 1),
        title = obj.optString("title", ""),
        description = obj.optString("desc", ""),
        colorHex = obj.optString("color", "#D946EF"),
        iconId = obj.optString("icon", "casino"),
        linkedGame = obj.optString("linkedGame", "").ifBlank { null }
    )

    fun encodeRulesState(rs: DiceRulesState): JSONObject = JSONObject().apply {
        put("enabled", rs.enabled)
        put("randomSingle", rs.randomSingleRule)
        put("profileName", rs.activeProfile.name)
        put("rules", JSONArray().apply {
            rs.activeProfile.rules.forEach { put(encodeRule(it)) }
        })
    }

    fun decodeRulesState(obj: JSONObject?): DiceRulesState {
        if (obj == null) return DiceRulesState()
        val arr = obj.optJSONArray("rules")
        val rules = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeRule(it)) }
                }
            }
        }
        return DiceRulesState(
            enabled = obj.optBoolean("enabled", false),
            randomSingleRule = obj.optBoolean("randomSingle", false),
            activeProfileId = 1L,
            profiles = listOf(
                DiceRuleProfile(
                    id = 1L,
                    name = obj.optString("profileName", "Sala"),
                    rules = rules
                )
            )
        )
    }

    fun encodeGuessWhoConfig(cfg: RoomGuessWhoConfig): JSONObject = JSONObject().apply {
        put("useCategory", cfg.useCategory)
        put("categoryText", cfg.categoryText)
        put("useTimer", cfg.useTimer)
        put("timerSeconds", cfg.timerSeconds)
        put("allowDuplicates", cfg.allowDuplicates)
        put("allowSelfOnConflict", cfg.allowSelfOnConflict)
        put("usePenalties", cfg.usePenalties)
        put("penalties", JSONArray().apply { cfg.penalties.forEach { put(it) } })
        put("useRewards", cfg.useRewards)
        put("rewards", JSONArray().apply { cfg.rewards.forEach { put(it) } })
    }

    fun decodeGuessWhoConfig(obj: JSONObject?): RoomGuessWhoConfig {
        if (obj == null) return RoomGuessWhoConfig()
        val penArr = obj.optJSONArray("penalties")
        val penalties = buildList {
            if (penArr != null) {
                for (i in 0 until penArr.length()) {
                    val s = penArr.optString(i, "")
                    if (s.isNotBlank()) add(s)
                }
            }
        }
        val rewArr = obj.optJSONArray("rewards")
        val rewards = buildList {
            if (rewArr != null) {
                for (i in 0 until rewArr.length()) {
                    val s = rewArr.optString(i, "")
                    if (s.isNotBlank()) add(s)
                }
            }
        }
        return RoomGuessWhoConfig(
            useCategory = obj.optBoolean("useCategory", false),
            categoryText = obj.optString("categoryText", "Famosos"),
            useTimer = obj.optBoolean("useTimer", true),
            timerSeconds = obj.optInt("timerSeconds", 60).coerceIn(10, 600),
            allowDuplicates = obj.optBoolean("allowDuplicates", false),
            allowSelfOnConflict = obj.optBoolean("allowSelfOnConflict", false),
            usePenalties = obj.optBoolean("usePenalties", true),
            penalties = penalties,
            useRewards = obj.optBoolean("useRewards", false),
            rewards = rewards
        )
    }

    private fun encodeGuessWhoState(gw: RoomGuessWhoState): JSONObject = JSONObject().apply {
        put("phase", gw.phase.name)
        put("config", encodeGuessWhoConfig(gw.config))
        put("submittedIds", JSONArray().apply { gw.submittedPlayerIds.forEach { put(it) } })
        put("readyIds", JSONArray().apply { gw.readyPlayerIds.forEach { put(it) } })
        put("assignments", JSONArray().apply {
            gw.assignments.forEach { a ->
                put(JSONObject().apply {
                    put("playerId", a.playerId)
                    put("playerName", a.playerName)
                    put("assignedPrompt", a.assignedPrompt)
                    put("writtenByName", a.writtenByName)
                    if (a.guessed != null) put("guessed", a.guessed)
                    if (a.elapsedMs != null) put("elapsedMs", a.elapsedMs)
                    if (a.rewardOrPenalty != null) put("rewardOrPenalty", a.rewardOrPenalty)
                })
            }
        })
        put("currentTurnIndex", gw.currentTurnIndex)
        put("turnStartedElapsedMs", gw.turnStartedElapsedMs)
        if (gw.pendingOutcomeGuessed != null) put("pendingOutcomeGuessed", gw.pendingOutcomeGuessed)
        if (gw.pendingOutcomeText != null) put("pendingOutcomeText", gw.pendingOutcomeText)
        put("pendingOutcomePrompt", gw.pendingOutcomePrompt)
        put("shuffleNonce", gw.shuffleNonce)
    }

    private fun decodeGuessWhoState(obj: JSONObject?, previousLocalError: String?): RoomGuessWhoState {
        if (obj == null) return RoomGuessWhoState()
        val subArr = obj.optJSONArray("submittedIds")
        val submittedIds = buildSet {
            if (subArr != null) {
                for (i in 0 until subArr.length()) {
                    val id = subArr.optString(i, "")
                    if (id.isNotBlank()) add(id)
                }
            }
        }
        val readyArr = obj.optJSONArray("readyIds")
        val readyIds = buildSet {
            if (readyArr != null) {
                for (i in 0 until readyArr.length()) {
                    val id = readyArr.optString(i, "")
                    if (id.isNotBlank()) add(id)
                }
            }
        }
        val asgArr = obj.optJSONArray("assignments")
        val assignments = buildList {
            if (asgArr != null) {
                for (i in 0 until asgArr.length()) {
                    val a = asgArr.optJSONObject(i) ?: continue
                    add(
                        RoomGuessWhoAssignment(
                            playerId = a.optString("playerId", ""),
                            playerName = a.optString("playerName", ""),
                            assignedPrompt = a.optString("assignedPrompt", ""),
                            writtenByName = a.optString("writtenByName", ""),
                            guessed = if (a.has("guessed") && !a.isNull("guessed")) a.optBoolean("guessed") else null,
                            elapsedMs = if (a.has("elapsedMs") && !a.isNull("elapsedMs")) a.optLong("elapsedMs") else null,
                            rewardOrPenalty = if (a.has("rewardOrPenalty") && !a.isNull("rewardOrPenalty")) {
                                a.optString("rewardOrPenalty").ifBlank { null }
                            } else null
                        )
                    )
                }
            }
        }
        val phase = RoomGuessWhoPhase.fromNameOrDefault(obj.optString("phase"))
        return RoomGuessWhoState(
            phase = phase,
            config = decodeGuessWhoConfig(obj.optJSONObject("config")),
            submittedPlayerIds = submittedIds,
            readyPlayerIds = readyIds,
            assignments = assignments,
            currentTurnIndex = obj.optInt("currentTurnIndex", 0),
            turnStartedElapsedMs = obj.optLong("turnStartedElapsedMs", 0L),
            pendingOutcomeGuessed = if (obj.has("pendingOutcomeGuessed") && !obj.isNull("pendingOutcomeGuessed")) {
                obj.optBoolean("pendingOutcomeGuessed")
            } else null,
            pendingOutcomeText = if (obj.has("pendingOutcomeText") && !obj.isNull("pendingOutcomeText")) {
                obj.optString("pendingOutcomeText").ifBlank { null }
            } else null,
            pendingOutcomePrompt = obj.optString("pendingOutcomePrompt", ""),
            shuffleNonce = obj.optInt("shuffleNonce", 0),
            localSubmitError = if (phase == RoomGuessWhoPhase.SUBMIT_AND_READY) previousLocalError else null
        )
    }

    fun encodePlayer(p: RoomPlayer): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("isOwner", p.isOwner)
        put("deviceId", p.deviceId)
        put("appearance", encodeAppearance(p.diceAppearance))
    }

    fun decodePlayer(obj: JSONObject): RoomPlayer {
        val id = obj.optString("id", "")
        val deviceId = obj.optString("deviceId", "").ifBlank { id }
        return RoomPlayer(
            id = id,
            name = obj.optString("name", "Jugador"),
            isOwner = obj.optBoolean("isOwner", false),
            diceAppearance = decodeAppearance(obj.optJSONObject("appearance")),
            deviceId = deviceId
        )
    }

    fun encodeRoomSnapshot(state: RoomState): JSONObject = JSONObject().apply {
        put("type", "STATE")
        put("roomCode", state.roomCode)
        put("activeScreen", state.activeScreen.name)
        put("returnStack", JSONArray().apply {
            state.returnStack.forEach { put(it.name) }
        })
        put("players", JSONArray().apply {
            state.players.forEach { put(encodePlayer(it)) }
        })
        put("dice", JSONObject().apply {
            val d = state.diceState
            put("diceType", d.diceType.id)
            put("diceCount", d.diceCount)
            put("rulesState", encodeRulesState(d.rulesState))
            put("turnIndex", d.turnIndex)
            put("showRosterFirst", d.showRosterFirst)
            put("lastRollId", d.lastRollId)
            put("lastRollerId", d.lastRollerId ?: JSONObject.NULL)
            put("lastRollerName", d.lastRollerName ?: JSONObject.NULL)
            if (d.lastRollerAppearance != null) {
                put("lastRollerAppearance", encodeAppearance(d.lastRollerAppearance))
            }
            put("lastValues", JSONArray().apply {
                d.lastValues.forEach { put(it) }
            })
            put("lastMatchedRules", JSONArray().apply {
                d.lastMatchedRules.forEach { put(encodeRule(it)) }
            })
        })
        put("guessWho", encodeGuessWhoState(state.guessWhoState))
    }

    fun applySnapshotToState(current: RoomState, obj: JSONObject): RoomState {
        val playersArr = obj.optJSONArray("players")
        val players = buildList {
            if (playersArr != null) {
                for (i in 0 until playersArr.length()) {
                    playersArr.optJSONObject(i)?.let { add(decodePlayer(it)) }
                }
            }
        }
        val screenName = obj.optString("activeScreen", PreviaScreen.MultiplayerLobby.name)
        val screen = runCatching { PreviaScreen.valueOf(screenName) }
            .getOrDefault(PreviaScreen.MultiplayerLobby)

        val retArr = obj.optJSONArray("returnStack")
        val returnStack = buildList {
            if (retArr != null) {
                for (i in 0 until retArr.length()) {
                    PreviaScreen.fromNameOrNull(retArr.optString(i, ""))?.let { add(it) }
                }
            }
        }

        val dObj = obj.optJSONObject("dice")
        val diceState = if (dObj != null) {
            val valsArr = dObj.optJSONArray("lastValues")
            val vals = buildList {
                if (valsArr != null) {
                    for (i in 0 until valsArr.length()) add(valsArr.optInt(i, 1))
                }
            }.ifEmpty { listOf(6, 6, 6) }

            val matchedArr = dObj.optJSONArray("lastMatchedRules")
            val matched = buildList {
                if (matchedArr != null) {
                    for (i in 0 until matchedArr.length()) {
                        matchedArr.optJSONObject(i)?.let { add(decodeRule(it)) }
                    }
                }
            }
            RoomDiceState(
                diceType = DiceType.fromId(dObj.optString("diceType")),
                diceCount = dObj.optInt("diceCount", 1).coerceIn(1, 3),
                rulesState = decodeRulesState(dObj.optJSONObject("rulesState")),
                turnIndex = dObj.optInt("turnIndex", 0),
                showRosterFirst = dObj.optBoolean("showRosterFirst", true),
                lastRollId = dObj.optInt("lastRollId", 0),
                lastRollerId = dObj.optString("lastRollerId", "").ifBlank { null },
                lastRollerName = dObj.optString("lastRollerName", "").ifBlank { null },
                lastRollerAppearance = if (dObj.has("lastRollerAppearance")) {
                    decodeAppearance(dObj.optJSONObject("lastRollerAppearance"))
                } else null,
                lastValues = vals,
                lastMatchedRules = matched
            )
        } else {
            current.diceState
        }

        val gwState = decodeGuessWhoState(
            obj = obj.optJSONObject("guessWho"),
            previousLocalError = current.guessWhoState.localSubmitError
        )

        return current.copy(
            isActive = true,
            isConnecting = false,
            roomCode = obj.optString("roomCode", current.roomCode),
            players = players,
            activeScreen = screen,
            returnStack = returnStack,
            diceState = diceState,
            guessWhoState = gwState,
            errorMessage = null
        )
    }
}
