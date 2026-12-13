package com.previa.app.data

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsBar
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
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
    val iconId: String
)

data class DiceRulesState(
    val enabled: Boolean = false,
    val randomSingleRule: Boolean = false,
    val rules: List<CustomDiceRule> = emptyList()
)

object DiceRulesRepository {
    private const val PREFS_NAME = "previa_prefs"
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
        DiceRuleIcon("thumb", "Reto", Icons.Rounded.ThumbUp)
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

    fun loadSides(context: Context): Int {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_SIDES, 6)
        return if (raw in GameData.DICE_SIDES) raw else 6
    }

    fun saveSides(context: Context, sides: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_SIDES, sides).apply()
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

    fun loadRules(context: Context): DiceRulesState {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RULES_JSON, null) ?: return DiceRulesState()

        return try {
            val root = JSONObject(raw)
            val enabled = root.optBoolean("enabled", false)
            val randomSingle = root.optBoolean("randomSingleRule", false)
            val arr = root.optJSONArray("rules") ?: JSONArray()
            val rules = buildList {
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
                            iconId = obj.optString("icon", RULE_ICONS.first().id)
                        )
                    )
                }
            }
            DiceRulesState(
                enabled = enabled,
                randomSingleRule = randomSingle,
                rules = rules
            )
        } catch (_: Exception) {
            DiceRulesState()
        }
    }

    fun saveRules(context: Context, state: DiceRulesState) {
        val arr = JSONArray()
        state.rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("face", rule.face)
                    put("title", rule.title)
                    put("desc", rule.description)
                    put("colorHex", rule.colorHex)
                    put("icon", rule.iconId)
                }
            )
        }
        val root = JSONObject().apply {
            put("enabled", state.enabled)
            put("randomSingleRule", state.randomSingleRule)
            put("rules", arr)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_RULES_JSON, root.toString())
            .apply()
    }
}
