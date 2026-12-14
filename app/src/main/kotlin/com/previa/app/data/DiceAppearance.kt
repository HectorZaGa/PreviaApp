package com.previa.app.data

import android.content.Context
import android.graphics.Color as AndroidColor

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
    D4("d4", "Mármol 1"),
    D6("d6", "Mármol 2"),
    D8("d8", "Mármol 3"),
    D10("d10", "Mármol 4"),
    D12("d12", "Mármol 5"),
    D20("d20", "Mármol 6"),
    D100("d100", "Mármol 7");

    companion object {
        fun fromId(id: String?): MarblePattern =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class DiceAppearanceState(
    val useDefaultPerDie: Boolean = true,
    val surfaceStyle: DiceSurfaceStyle = DiceSurfaceStyle.MARBLED,
    val marblePattern: MarblePattern = MarblePattern.AUTO,
    val bodyColorHex: String = "#1D4ED8",
    val inkColorHex: String = "#FFFFFF"
)

data class ResolvedDieAppearance(
    val surfaceStyle: DiceSurfaceStyle,
    val marblePattern: MarblePattern,
    val bodyColorArgb: Int,
    val inkColorArgb: Int
)

object DiceAppearanceRepository {
    private const val PREFS_NAME = "previa_prefs"
    private const val KEY_USE_DEFAULT = "dice_app_use_default"
    private const val KEY_SURFACE_STYLE = "dice_app_surface_style"
    private const val KEY_MARBLE_PATTERN = "dice_app_marble_pattern"
    private const val KEY_BODY_COLOR = "dice_app_body_hex"
    private const val KEY_INK_COLOR = "dice_app_ink_hex"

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
        return DiceAppearanceState(
            useDefaultPerDie = prefs.getBoolean(KEY_USE_DEFAULT, true),
            surfaceStyle = DiceSurfaceStyle.fromId(prefs.getString(KEY_SURFACE_STYLE, DiceSurfaceStyle.MARBLED.id)),
            marblePattern = MarblePattern.fromId(prefs.getString(KEY_MARBLE_PATTERN, MarblePattern.AUTO.id)),
            bodyColorHex = prefs.getString(KEY_BODY_COLOR, "#1D4ED8") ?: "#1D4ED8",
            inkColorHex = prefs.getString(KEY_INK_COLOR, "#FFFFFF") ?: "#FFFFFF"
        )
    }

    fun save(context: Context, state: DiceAppearanceState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_USE_DEFAULT, state.useDefaultPerDie)
            .putString(KEY_SURFACE_STYLE, state.surfaceStyle.id)
            .putString(KEY_MARBLE_PATTERN, state.marblePattern.id)
            .putString(KEY_BODY_COLOR, state.bodyColorHex)
            .putString(KEY_INK_COLOR, state.inkColorHex)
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
                    inkColorArgb = AndroidColor.WHITE
                )
                DiceType.D6_NUM -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D6,
                    bodyColorArgb = AndroidColor.parseColor("#B91C1C"),
                    inkColorArgb = AndroidColor.WHITE
                )
                DiceType.D8 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D8,
                    bodyColorArgb = AndroidColor.parseColor("#2A2A32"),
                    inkColorArgb = AndroidColor.WHITE
                )
                DiceType.D10 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D10,
                    bodyColorArgb = AndroidColor.parseColor("#0F766E"),
                    inkColorArgb = AndroidColor.WHITE
                )
                DiceType.D12 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D12,
                    bodyColorArgb = AndroidColor.parseColor("#EAEAEA"),
                    inkColorArgb = AndroidColor.parseColor("#18181B")
                )
                DiceType.D20 -> ResolvedDieAppearance(
                    surfaceStyle = DiceSurfaceStyle.MARBLED,
                    marblePattern = MarblePattern.D20,
                    bodyColorArgb = AndroidColor.parseColor("#1D4ED8"),
                    inkColorArgb = AndroidColor.WHITE
                )
                DiceType.D100 -> if (dieIndex == 0) {
                    ResolvedDieAppearance(
                        surfaceStyle = DiceSurfaceStyle.MARBLED,
                        marblePattern = MarblePattern.D100,
                        bodyColorArgb = AndroidColor.parseColor("#E5A93B"),
                        inkColorArgb = AndroidColor.parseColor("#18181B")
                    )
                } else {
                    ResolvedDieAppearance(
                        surfaceStyle = DiceSurfaceStyle.MARBLED,
                        marblePattern = MarblePattern.D10,
                        bodyColorArgb = AndroidColor.parseColor("#0F766E"),
                        inkColorArgb = AndroidColor.WHITE
                    )
                }
            }
        }

        val effectivePattern = if (state.marblePattern == MarblePattern.AUTO) {
            when (diceType) {
                DiceType.D4 -> MarblePattern.D4
                DiceType.D6_PIPS, DiceType.D6_NUM -> MarblePattern.D6
                DiceType.D8 -> MarblePattern.D8
                DiceType.D10 -> MarblePattern.D10
                DiceType.D12 -> MarblePattern.D12
                DiceType.D20 -> MarblePattern.D20
                DiceType.D100 -> if (dieIndex == 0) MarblePattern.D100 else MarblePattern.D10
            }
        } else {
            state.marblePattern
        }

        return ResolvedDieAppearance(
            surfaceStyle = state.surfaceStyle,
            marblePattern = effectivePattern,
            bodyColorArgb = safeParseColor(state.bodyColorHex, AndroidColor.parseColor("#1D4ED8")),
            inkColorArgb = safeParseColor(state.inkColorHex, AndroidColor.WHITE)
        )
    }

    private fun safeParseColor(hex: String, fallback: Int): Int = try {
        val cleaned = if (hex.startsWith("#")) hex else "#$hex"
        AndroidColor.parseColor(cleaned)
    } catch (_: Exception) {
        fallback
    }
}
