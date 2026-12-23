package com.previa.app.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CrisisAlert
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsBar
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.WineBar
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

data class DiceRuleColor(
    val id: String,
    val name: String,
    val color: Color
)

data class DiceRuleIcon(
    val id: String,
    val label: String,
    val vector: ImageVector
)

data class CustomDiceRule(
    val id: Long,
    val face: Int,
    val title: String,
    val description: String,
    val colorHex: String,
    val iconId: String,
    val linkedGame: String? = null
)

data class DiceRuleProfile(
    val id: Long,
    val name: String,
    val rules: List<CustomDiceRule>
)

data class DiceRulesState(
    val enabled: Boolean = false,
    val randomSingleRule: Boolean = false,
    val activeProfileId: Long = 1L,
    val profiles: List<DiceRuleProfile> = listOf(
        DiceRuleProfile(id = 1L, name = "Previa Clásica", rules = emptyList())
    )
) {
    val activeProfile: DiceRuleProfile
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()

    val rules: List<CustomDiceRule>
        get() = activeProfile.rules

    fun updateActiveRules(newRules: List<CustomDiceRule>): DiceRulesState {
        val targetId = activeProfile.id
        return copy(
            profiles = profiles.map { p ->
                if (p.id == targetId) p.copy(rules = newRules) else p
            }
        )
    }
}

data class SharedRulesPayload(
    val profileName: String,
    val sides: Int,
    val rules: List<CustomDiceRule>
)

object DiceRulesRepository {
    private const val PREFS_NAME = "previa_prefs"
    private const val KEY_DICE_TYPE = "dice_party_type"
    private const val KEY_SIDES = "dice_party_sides"
    private const val KEY_COUNT = "dice_party_count"
    private const val KEY_SOUND = "dice_party_sound"
    private const val KEY_IS_3D = "dice_party_3d_mode"
    private const val KEY_RULES_JSON = "dice_party_custom_rules_v1"

    val RULE_COLORS: List<DiceRuleColor> = listOf(
        DiceRuleColor("rose", "Rojo", Color(0xFFF43F5E)),
        DiceRuleColor("amber", "Ámbar", Color(0xFFF59E0B)),
        DiceRuleColor("emerald", "Esmeralda", Color(0xFF10B981)),
        DiceRuleColor("cyan", "Cian", Color(0xFF06B6D4)),
        DiceRuleColor("violet", "Violeta", Color(0xFF8B5CF6)),
        DiceRuleColor("fuchsia", "Fucsia", Color(0xFFD946EF))
    )

    val RULE_ICONS: List<DiceRuleIcon> = listOf(
        DiceRuleIcon("beer", "Cerveza", Icons.Rounded.SportsBar),
        DiceRuleIcon("bar", "Cóctel", Icons.Rounded.LocalBar),
        DiceRuleIcon("wine", "Copa", Icons.Rounded.WineBar),
        DiceRuleIcon("flame", "Fuego", Icons.Rounded.LocalFireDepartment),
        DiceRuleIcon("skull", "Peligro", Icons.Rounded.GppMaybe),
        DiceRuleIcon("crown", "Corona", Icons.Rounded.WorkspacePremium),
        DiceRuleIcon("zap", "Rayo", Icons.Rounded.Bolt),
        DiceRuleIcon("users", "Grupo", Icons.Rounded.Groups),
        DiceRuleIcon("sparkles", "Destello", Icons.Rounded.AutoAwesome),
        DiceRuleIcon("trophy", "Trofeo", Icons.Rounded.EmojiEvents),
        DiceRuleIcon("warning", "Alerta", Icons.Rounded.Warning),
        DiceRuleIcon("heart", "Corazón", Icons.Rounded.Favorite),
        DiceRuleIcon("laugh", "Risa", Icons.Rounded.SentimentVerySatisfied),
        DiceRuleIcon("refresh", "Giro", Icons.Rounded.Refresh),
        DiceRuleIcon("shield", "Escudo", Icons.Rounded.Shield),
        DiceRuleIcon("target", "Diana", Icons.Rounded.TrackChanges),
        DiceRuleIcon("star", "Estrella", Icons.Rounded.Star),
        DiceRuleIcon("dice", "Dado", Icons.Rounded.Casino),
        DiceRuleIcon("party", "Fiesta", Icons.Rounded.Celebration),
        DiceRuleIcon("music", "Música", Icons.Rounded.MusicNote),
        DiceRuleIcon("nightlife", "Club", Icons.Rounded.Nightlife),
        DiceRuleIcon("thumb", "Reto", Icons.Rounded.ThumbUp),
        // Nuevos iconos solicitados
        DiceRuleIcon("front_hand", "Alto", Icons.Rounded.FrontHand),
        DiceRuleIcon("waving_hand", "Saludo", Icons.Rounded.WavingHand),
        DiceRuleIcon("gesture", "Gesto", Icons.Rounded.Gesture),
        DiceRuleIcon("swipe_up", "Subir", Icons.Rounded.SwipeUp),
        DiceRuleIcon("crisis_alert", "Emergencia", Icons.Rounded.CrisisAlert),
        DiceRuleIcon("podcasts", "Podcast", Icons.Rounded.Podcasts),
        DiceRuleIcon("hourglass_empty", "Tiempo", Icons.Rounded.HourglassEmpty),
        DiceRuleIcon("record_voice_over", "Hablar", Icons.Rounded.RecordVoiceOver)
    )

    fun colorToHex(color: Color): String {
        val rgb = color.toArgb() and 0xFFFFFF
        return String.format("#%06X", rgb)
    }

    fun parseColor(value: String): Color {
        RULE_COLORS.firstOrNull { it.id == value }?.let { return it.color }
        return try {
            val cleaned = if (value.startsWith("#")) value else "#$value"
            Color(android.graphics.Color.parseColor(cleaned))
        } catch (_: Exception) {
            RULE_COLORS.first().color
        }
    }

    fun iconFor(id: String): ImageVector =
        RULE_ICONS.firstOrNull { it.id == id }?.vector ?: Icons.Rounded.SportsBar

    fun iconLabelFor(id: String): String =
        RULE_ICONS.firstOrNull { it.id == id }?.label ?: "Icono"

    fun loadDiceType(context: Context): DiceType {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedId = prefs.getString(KEY_DICE_TYPE, null)
        if (savedId != null) return DiceType.fromId(savedId)
        val legacySides = prefs.getInt(KEY_SIDES, 6)
        return DiceType.fromSides(legacySides)
    }

    fun saveDiceType(context: Context, type: DiceType) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DICE_TYPE, type.id)
            .putInt(KEY_SIDES, type.sides)
            .apply()
    }

    fun loadCount(context: Context): Int {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_COUNT, 1)
        return if (raw in 1..3) raw else 1
    }

    fun saveCount(context: Context, count: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_COUNT, count.coerceIn(1, 3)).apply()
    }

    fun loadSoundEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SOUND, true)

    fun saveSoundEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SOUND, enabled).apply()
    }

    fun loadIs3dMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_IS_3D, true)

    fun saveIs3dMode(context: Context, is3d: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_IS_3D, is3d).apply()
    }

    private fun parseRulesArray(arr: JSONArray?): List<CustomDiceRule> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawColor = obj.optString("colorHex", "")
                    .ifBlank { obj.optString("color", colorToHex(RULE_COLORS.first().color)) }
                add(
                    CustomDiceRule(
                        id = obj.optLong("id", System.currentTimeMillis() + i),
                        face = obj.optInt("face", 1).coerceAtLeast(1),
                        title = obj.optString("title", ""),
                        description = obj.optString("desc", ""),
                        colorHex = colorToHex(parseColor(rawColor)),
                        iconId = obj.optString("icon", RULE_ICONS.first().id),
                        linkedGame = obj.optString("linkedGame", "").ifBlank { null }
                    )
                )
            }
        }
    }

    private fun rulesToArray(rules: List<CustomDiceRule>): JSONArray = JSONArray().apply {
        rules.forEach { rule ->
            put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("face", rule.face)
                    put("title", rule.title)
                    put("desc", rule.description)
                    put("colorHex", rule.colorHex)
                    put("icon", rule.iconId)
                    if (!rule.linkedGame.isNullOrBlank()) {
                        put("linkedGame", rule.linkedGame)
                    }
                }
            )
        }
    }

    fun loadRules(context: Context): DiceRulesState {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RULES_JSON, null) ?: return DiceRulesState()

        return try {
            val root = JSONObject(raw)
            val enabled = root.optBoolean("enabled", false)
            val randomSingle = root.optBoolean("randomSingleRule", false)
            val profilesArr = root.optJSONArray("profiles")

            if (profilesArr != null && profilesArr.length() > 0) {
                val profiles = buildList {
                    for (i in 0 until profilesArr.length()) {
                        val pObj = profilesArr.optJSONObject(i) ?: continue
                        add(
                            DiceRuleProfile(
                                id = pObj.optLong("id", (i + 1).toLong()),
                                name = pObj.optString("name", "Perfil ${i + 1}"),
                                rules = parseRulesArray(pObj.optJSONArray("rules"))
                            )
                        )
                    }
                }.ifEmpty { listOf(DiceRuleProfile(1L, "Previa Clásica", emptyList())) }

                val activeId = root.optLong("activeProfileId", profiles.first().id)
                DiceRulesState(
                    enabled = enabled,
                    randomSingleRule = randomSingle,
                    activeProfileId = activeId,
                    profiles = profiles
                )
            } else {
                // Migración limpia desde formato sin perfiles
                val legacyRules = parseRulesArray(root.optJSONArray("rules"))
                DiceRulesState(
                    enabled = enabled,
                    randomSingleRule = randomSingle,
                    activeProfileId = 1L,
                    profiles = listOf(DiceRuleProfile(1L, "Previa Clásica", legacyRules))
                )
            }
        } catch (_: Exception) {
            DiceRulesState()
        }
    }

    fun saveRules(context: Context, state: DiceRulesState) {
        val profilesArr = JSONArray().apply {
            state.profiles.forEach { profile ->
                put(
                    JSONObject().apply {
                        put("id", profile.id)
                        put("name", profile.name)
                        put("rules", rulesToArray(profile.rules))
                    }
                )
            }
        }
        val root = JSONObject().apply {
            put("enabled", state.enabled)
            put("randomSingleRule", state.randomSingleRule)
            put("activeProfileId", state.activeProfileId)
            put("profiles", profilesArr)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_RULES_JSON, root.toString())
            .apply()
    }

    fun encodeShareLink(profile: DiceRuleProfile, sides: Int): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("name", profile.name)
            put("sides", sides)
            put("rules", rulesToArray(profile.rules))
        }.toString()
        val encoded = Base64.encodeToString(
            json.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "previaapp://rules?p=$encoded"
    }

    fun decodeShareLink(uri: Uri?): SharedRulesPayload? {
        if (uri == null) return null
        if (uri.scheme != "previaapp" || uri.host != "rules") return null
        val encoded = uri.getQueryParameter("p") ?: return null
        return decodePayloadToken(encoded)
    }

    /**
     * Acepta cualquier mensaje pegado (WhatsApp/Telegram), URL completa previaapp://rules?p=...
     * o token base64 directo, extrayendo el perfil compartido de forma tolerante.
     */
    fun decodeShareText(raw: String?): SharedRulesPayload? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null

        val regex = Regex("""previaapp://rules\?p=([A-Za-z0-9\-_]+)""")
        val match = regex.find(text)
        if (match != null) {
            return decodePayloadToken(match.groupValues[1])
        }

        val queryRegex = Regex("""[?&]p=([A-Za-z0-9\-_]+)""")
        val queryMatch = queryRegex.find(text)
        if (queryMatch != null) {
            return decodePayloadToken(queryMatch.groupValues[1])
        }

        return decodePayloadToken(text)
    }

    private fun decodePayloadToken(encoded: String): SharedRulesPayload? {
        return try {
            val bytes = Base64.decode(encoded.trim(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val obj = JSONObject(String(bytes, Charsets.UTF_8))
            val name = obj.optString("name", "Perfil compartido").ifBlank { "Perfil compartido" }
            val sides = obj.optInt("sides", 6).let { if (it in GameData.DICE_SIDES) it else 6 }
            val rules = parseRulesArray(obj.optJSONArray("rules")).mapIndexed { idx, r ->
                r.copy(id = System.currentTimeMillis() + idx, face = r.face.coerceIn(1, sides))
            }
            SharedRulesPayload(profileName = name, sides = sides, rules = rules)
        } catch (_: Exception) {
            null
        }
    }
}
