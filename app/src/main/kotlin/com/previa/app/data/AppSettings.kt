package com.previa.app.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.json.JSONArray

enum class AppThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

data class AppSettingsState(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val pureBlackBackground: Boolean = false,
    val dynamicColors: Boolean = false,
    val accentFromBackground: Boolean = false,
    val accentHex: String = "#D946EF",
    val adaptiveContrast: Boolean = true,
    val backgroundThemeId: String = "neon",
    val customBackgroundColors: List<String> = listOf("#3B0764", "#1E1B4B"),
    val language: String = "system",
    val recentCustomColors: List<String> = emptyList()
)

object AppSettingsRepository {
    private const val PREFS_NAME = "previa_prefs"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_PURE_BLACK = "pure_black_bg"
    private const val KEY_DYNAMIC_COLORS = "dynamic_colors"
    private const val KEY_ACCENT_FROM_BG = "accent_from_bg"
    private const val KEY_ACCENT_HEX = "accent_hex"
    private const val KEY_ADAPTIVE_CONTRAST = "adaptive_contrast"
    private const val KEY_BG_THEME = "previa_theme"
    private const val KEY_CUSTOM_BG_COLORS = "custom_bg_colors_json"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_RECENT_COLORS = "recent_custom_colors_json"

    val DEFAULT_CUSTOM_BG_COLORS = listOf("#3B0764", "#1E1B4B")
    const val CUSTOM_BG_THEME_ID = "custom"

    val ACCENT_PRESETS: List<Pair<Color, String>> = listOf(
        Color(0xFFD946EF) to "#D946EF", // Fucsia (default)
        Color(0xFF3B82F6) to "#3B82F6", // Azul eléctrico
        Color(0xFFEF4444) to "#EF4444", // Rojo coral
        Color(0xFF10B981) to "#10B981", // Esmeralda
        Color(0xFF8B5CF6) to "#8B5CF6", // Violeta
        Color(0xFFF59E0B) to "#F59E0B", // Ámbar
        Color(0xFF06B6D4) to "#06B6D4"  // Cian
    )

    fun load(context: Context): AppSettingsState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val recentRaw = prefs.getString(KEY_RECENT_COLORS, null)
        val recents = if (recentRaw != null) {
            try {
                val arr = JSONArray(recentRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val hex = arr.optString(i, "")
                        if (hex.isNotBlank()) add(hex)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val customBgRaw = prefs.getString(KEY_CUSTOM_BG_COLORS, null)
        val customBg = if (customBgRaw != null) {
            try {
                val arr = JSONArray(customBgRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val hex = arr.optString(i, "")
                        if (hex.isNotBlank()) add(hex)
                    }
                }.take(5).ifEmpty { DEFAULT_CUSTOM_BG_COLORS }
            } catch (_: Exception) {
                DEFAULT_CUSTOM_BG_COLORS
            }
        } else {
            DEFAULT_CUSTOM_BG_COLORS
        }

        return AppSettingsState(
            themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.id)),
            pureBlackBackground = prefs.getBoolean(KEY_PURE_BLACK, false),
            dynamicColors = prefs.getBoolean(KEY_DYNAMIC_COLORS, false),
            accentFromBackground = prefs.getBoolean(KEY_ACCENT_FROM_BG, false),
            accentHex = prefs.getString(KEY_ACCENT_HEX, "#D946EF") ?: "#D946EF",
            adaptiveContrast = prefs.getBoolean(KEY_ADAPTIVE_CONTRAST, true),
            backgroundThemeId = prefs.getString(KEY_BG_THEME, "neon") ?: "neon",
            customBackgroundColors = customBg,
            language = prefs.getString(KEY_LANGUAGE, "system") ?: "system",
            recentCustomColors = recents
        )
    }

    fun save(context: Context, state: AppSettingsState) {
        val arr = JSONArray().apply {
            state.recentCustomColors.take(6).forEach { put(it) }
        }
        val customBgArr = JSONArray().apply {
            state.customBackgroundColors.take(5).forEach { put(it) }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_THEME_MODE, state.themeMode.id)
            .putBoolean(KEY_PURE_BLACK, state.pureBlackBackground)
            .putBoolean(KEY_DYNAMIC_COLORS, state.dynamicColors)
            .putBoolean(KEY_ACCENT_FROM_BG, state.accentFromBackground)
            .putString(KEY_ACCENT_HEX, state.accentHex)
            .putBoolean(KEY_ADAPTIVE_CONTRAST, state.adaptiveContrast)
            .putString(KEY_BG_THEME, state.backgroundThemeId)
            .putString(KEY_CUSTOM_BG_COLORS, customBgArr.toString())
            .putString(KEY_LANGUAGE, state.language)
            .putString(KEY_RECENT_COLORS, arr.toString())
            .apply()
    }

    fun addRecentColor(existing: List<String>, hex: String): List<String> {
        val normalized = hex.uppercase()
        return (listOf(normalized) + existing.filterNot { it.equals(normalized, ignoreCase = true) })
            .take(6)
    }
}
