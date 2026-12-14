package com.previa.app.data

import android.content.Context
import android.graphics.Color as AndroidColor
import org.json.JSONArray
import org.json.JSONObject

enum class DiceSurfaceStyle(val id: String) {
    SOLID("solid"),
    MARBLED("marbled");

    companion object {
        fun fromId(id: String?): DiceSurfaceStyle =
            entries.firstOrNull { it.id == id } ?: MARBLED
    }
}

enum class MarblePattern(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    D4("d4", "Carrara"),
    D6("d6", "Vórtice"),
    D8("d8", "Magma"),
    D10("d10", "Ágata"),
    D12("d12", "Ónix"),
    D20("d20", "Nácar"),
    D100("d100", "Estelar");

    companion object {
        fun fromId(id: String?): MarblePattern =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class DieSlotAppearance(
    val surfaceStyle: DiceSurfaceStyle = DiceSurfaceStyle.MARBLED,
    val marblePattern: MarblePattern = MarblePattern.AUTO,
    val bodyColorHex: String = "#1D4ED8",
    val inkColorHex: String = "#FFFFFF"
)

data class DiceAppearanceState(
    val useDefaultPerDie: Boolean = true,
    val customizePerDie: Boolean = false,
    val surfaceStyle: DiceSurfaceStyle = DiceSurfaceStyle.MARBLED,
    val marblePattern: MarblePattern = MarblePattern.AUTO,
    val bodyColorHex: String = "#1D4ED8",
    val inkColorHex: String = "#FFFFFF",
    val perDie: List<DieSlotAppearance> = defaultPerDieSlots()
) {
    fun asSharedSlot(): DieSlotAppearance = DieSlotAppearance(
        surfaceStyle = surfaceStyle,
        marblePattern = marblePattern,
        bodyColorHex = bodyColorHex,
        inkColorHex = inkColorHex
    )

    fun slotAt(index: Int): DieSlotAppearance {
        val idx = index.coerceIn(0, 2)
        return perDie.getOrElse(idx) { asSharedSlot() }
    }

    fun withSlotUpdated(index: Int, updated: DieSlotAppearance): DiceAppearanceState {
        val idx = index.coerceIn(0, 2)
        val mutable = List(3) { i -> perDie.getOrElse(i) { asSharedSlot() } }.toMutableList()
        mutable[idx] = updated
        return copy(
            useDefaultPerDie = false,
            customizePerDie = true,
            perDie = mutable
        )
    }

    companion object {
        fun defaultPerDieSlots(): List<DieSlotAppearance> = listOf(
            DieSlotAppearance(DiceSurfaceStyle.MARBLED, MarblePattern.AUTO, "#1D4ED8", "#FFFFFF"),
            DieSlotAppearance(DiceSurfaceStyle.MARBLED, MarblePattern.D10, "#0F766E", "#FFFFFF"),
            DieSlotAppearance(DiceSurfaceStyle.MARBLED, MarblePattern.D6, "#B91C1C", "#FFFFFF")
        )
    }
}

data class ResolvedDieAppearance(
    val surfaceStyle: DiceSurfaceStyle,
    val marblePattern: MarblePattern,
    val bodyColorArgb: Int,
    val inkColorArgb: Int,
    val useOriginalDorTextures: Boolean = false
)

object DiceAppearanceRepository {
    private const val PREFS_NAME = "previa_prefs"
    private const val KEY_USE_DEFAULT = "dice_app_use_default"
    private const val KEY_CUSTOMIZE_PER_DIE = "dice_app_per_die_enabled"
    private const val KEY_SURFACE_STYLE = "dice_app_surface_style"
    private const val KEY_MARBLE_PATTERN = "dice_app_marble_pattern"
    private const val KEY_BODY_COLOR = "dice_app_body_hex"
    private const val KEY_INK_COLOR = "dice_app_ink_hex"
    private const val KEY_PER_DIE_JSON = "dice_app_per_die_json"

    val BODY_COLOR_PRESETS = listOf(
        "#F5F1E8", // Marfil
        "#27272F", // Carbón oscuro
        "#B91C1C", // Rojo
        "#6D28D9", // Morado
        "#1D4ED8", // Azul
        "#0F766E", // Verde
        "#D99B26"  // Dorado
    )

    val INK_COLOR_PRESETS = listOf(
        "#FFFFFF", // Blanco
        "#141418", // Negro
        "#FBBF24", // Dorado
        "#67E8F9", // Cian neón
        "#F472B6"  // Rosa neón
    )

    fun load(context: Context): DiceAppearanceState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = DiceAppearanceState.defaultPerDieSlots()
        val perDieRaw = prefs.getString(KEY_PER_DIE_JSON, null)
        val parsedSlots = if (perDieRaw != null) {
            try {
                val arr = JSONArray(perDieRaw)
                List(3) { i ->
                    val obj = arr.optJSONObject(i)
                    if (obj != null) {
                        DieSlotAppearance(
                            surfaceStyle = DiceSurfaceStyle.fromId(obj.optString("style")),
                            marblePattern = MarblePattern.fromId(obj.optString("pattern")),
                            bodyColorHex = obj.optString("body", defaults[i].bodyColorHex),
                            inkColorHex = obj.optString("ink", defaults[i].inkColorHex)
                        )
                    } else defaults[i]
                }
            } catch (_: Exception) {
                defaults
            }
        } else defaults

        return DiceAppearanceState(
            useDefaultPerDie = prefs.getBoolean(KEY_USE_DEFAULT, true),
            customizePerDie = prefs.getBoolean(KEY_CUSTOMIZE_PER_DIE, false),
            surfaceStyle = DiceSurfaceStyle.fromId(prefs.getString(KEY_SURFACE_STYLE, DiceSurfaceStyle.MARBLED.id)),
            marblePattern = MarblePattern.fromId(prefs.getString(KEY_MARBLE_PATTERN, MarblePattern.AUTO.id)),
            bodyColorHex = prefs.getString(KEY_BODY_COLOR, "#1D4ED8") ?: "#1D4ED8",
            inkColorHex = prefs.getString(KEY_INK_COLOR, "#FFFFFF") ?: "#FFFFFF",
            perDie = parsedSlots
        )
    }

    fun save(context: Context, state: DiceAppearanceState) {
        val arr = JSONArray().apply {
            List(3) { i -> state.slotAt(i) }.forEach { slot ->
                put(
                    JSONObject().apply {
                        put("style", slot.surfaceStyle.id)
                        put("pattern", slot.marblePattern.id)
                        put("body", slot.bodyColorHex)
                        put("ink", slot.inkColorHex)
                    }
                )
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_USE_DEFAULT, state.useDefaultPerDie)
            .putBoolean(KEY_CUSTOMIZE_PER_DIE, state.customizePerDie)
            .putString(KEY_SURFACE_STYLE, state.surfaceStyle.id)
            .putString(KEY_MARBLE_PATTERN, state.marblePattern.id)
            .putString(KEY_BODY_COLOR, state.bodyColorHex)
            .putString(KEY_INK_COLOR, state.inkColorHex)
            .putString(KEY_PER_DIE_JSON, arr.toString())
            .apply()
    }

    fun resolveFor(state: DiceAppearanceState, diceType: DiceType, dieIndex: Int): ResolvedDieAppearance {
        if (state.useDefaultPerDie) {
            return when (diceType) {
                DiceType.D6_PIPS -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.SOLID,
                    marblePattern = MarblePattern.D6,
                    bodyColorArgb = AndroidColor.parseColor("#F5F1E8"),
                    inkColorArgb = AndroidColor.parseColor("#141418")
                )
                DiceType.D4 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D4,
                    bodyColorArgb = AndroidColor.parseColor("#6D28D9"),
                    inkColorArgb = AndroidColor.WHITE,
                    useOriginalDorTextures = true
                )
                DiceType.D6_NUM -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D6,
                    bodyColorArgb = AndroidColor.parseColor("#B91C1C"),
                    inkColorArgb = AndroidColor.WHITE,
                    useOriginalDorTextures = true
                )
                DiceType.D8 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D8,
                    bodyColorArgb = AndroidColor.parseColor("#2A2A32"),
                    inkColorArgb = AndroidColor.WHITE,
                    useOriginalDorTextures = true
                )
                DiceType.D10 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D10,
                    bodyColorArgb = AndroidColor.parseColor("#0F766E"),
                    inkColorArgb = AndroidColor.WHITE,
                    useOriginalDorTextures = true
                )
                DiceType.D12 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D12,
                    bodyColorArgb = AndroidColor.parseColor("#EAEAEA"),
                    inkColorArgb = AndroidColor.parseColor("#18181B"),
                    useOriginalDorTextures = true
                )
                DiceType.D20 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D20,
                    bodyColorArgb = AndroidColor.parseColor("#1D4ED8"),
                    inkColorArgb = AndroidColor.WHITE,
                    useOriginalDorTextures = true
                )
                DiceType.D100 -> if (dieIndex == 0) {
                    ResolvedDieAppearance(
                        surfaceStyle = DiceSurfaceStyle.MARBLED,
                        marblePattern = MarblePattern.D100,
                        bodyColorArgb = AndroidColor.parseColor("#E5A93B"),
                        inkColorArgb = AndroidColor.parseColor("#18181B"),
                        useOriginalDorTextures = true
                    )
                } else {
                    ResolvedDieAppearance(
                        surfaceStyle = DiceSurfaceStyle.MARBLED,
                        marblePattern = MarblePattern.D10,
                        bodyColorArgb = AndroidColor.parseColor("#0F766E"),
                        inkColorArgb = AndroidColor.WHITE,
                        useOriginalDorTextures = true
                    )
                }
            }
        }

        val chosen = if (state.customizePerDie) state.slotAt(dieIndex) else state.asSharedSlot()
        val effectivePattern = if (diceType == DiceType.D6_PIPS && chosen.marblePattern == MarblePattern.AUTO) {
            MarblePattern.D6
        } else {
            chosen.marblePattern
        }

        return ResolvedDieAppearance(
            surfaceStyle = chosen.surfaceStyle,
            marblePattern = effectivePattern,
            bodyColorArgb = safeParseColor(chosen.bodyColorHex, AndroidColor.parseColor("#1D4ED8")),
            inkColorArgb = safeParseColor(chosen.inkColorHex, AndroidColor.WHITE),
            useOriginalDorTextures = false
        )
    }

    private fun safeParseColor(hex: String, fallback: Int): Int = try {
        val cleaned = if (hex.startsWith("#")) hex else "#$hex"
        AndroidColor.parseColor(cleaned)
    } catch (_: Exception) {
        fallback
    }
}
