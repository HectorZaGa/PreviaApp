package com.previa.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.previa.app.data.AppSettingsRepository
import com.previa.app.data.AppSettingsState
import com.previa.app.data.AppThemeMode
import com.previa.app.data.DiceRulesRepository
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@Immutable
data class PartyThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val dotColor: Color,
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color
)

val PartyThemes: List<PartyThemePreset> = listOf(
    PartyThemePreset(
        id = "neon",
        name = "Neón Club",
        description = "Morado eléctrico y cian nocturno",
        dotColor = Color(0xFFD946EF),
        gradientStart = Color(0xFF3B0764),
        gradientMid = Color(0xFF09090B),
        gradientEnd = Color(0xFF1E1B4B)
    ),
    PartyThemePreset(
        id = "casino",
        name = "Verde Casino VIP",
        description = "Esmeralda profundo estilo mesa de juego",
        dotColor = Color(0xFF10B981),
        gradientStart = Color(0xFF064E3B),
        gradientMid = Color(0xFF022C22),
        gradientEnd = Color(0xFF09090B)
    ),
    PartyThemePreset(
        id = "sunset",
        name = "Atardecer Tropical",
        description = "Naranjas cálidos y magenta vibrante",
        dotColor = Color(0xFFF97316),
        gradientStart = Color(0xFF4C0519),
        gradientMid = Color(0xFF7C2D12),
        gradientEnd = Color(0xFF1E1B4B)
    ),
    PartyThemePreset(
        id = "fire",
        name = "Fuego & Fiesta",
        description = "Rojo carmesí intenso de alta energía",
        dotColor = Color(0xFFEF4444),
        gradientStart = Color(0xFF7F1D1D),
        gradientMid = Color(0xFF18181B),
        gradientEnd = Color(0xFF450A0A)
    ),
    PartyThemePreset(
        id = "ocean",
        name = "Azul Medianoche",
        description = "Azul abisal y destellos oceánicos",
        dotColor = Color(0xFF0EA5E9),
        gradientStart = Color(0xFF0C4A6E),
        gradientMid = Color(0xFF0F172A),
        gradientEnd = Color(0xFF020617)
    ),
    PartyThemePreset(
        id = "galaxy",
        name = "Galaxia Cósmica",
        description = "Índigo profundo con nebulosa violeta",
        dotColor = Color(0xFF8B5CF6),
        gradientStart = Color(0xFF4C1D95),
        gradientMid = Color(0xFF1E1B4B),
        gradientEnd = Color(0xFF030712)
    ),
    PartyThemePreset(
        id = "minimal",
        name = "Noche Minimalista",
        description = "Oscuro elegante de alto contraste",
        dotColor = Color(0xFFA1A1AA),
        gradientStart = Color(0xFF18181B),
        gradientMid = Color(0xFF0F0F12),
        gradientEnd = Color(0xFF09090B)
    )
)

fun findPartyTheme(id: String?): PartyThemePreset =
    PartyThemes.firstOrNull { it.id == id } ?: PartyThemes.first()

/**
 * Calcula un color de acento vibrante a partir de un degradado custom (1..5 colores),
 * siguiendo la relación HSV usada en Neón Club, Verde Casino VIP, Azul Medianoche, etc.:
 * selecciona la parada cromáticamente dominante, promedia matices cercanos (<45°)
 * y proyecta S -> [0.68..0.94] y V -> [0.76..0.96] para contraste neón limpio.
 */
fun computeAccentFromGradient(colors: List<Color>): Color {
    if (colors.isEmpty()) return PreviaColors.Fuchsia
    val hsvList = colors.map { c ->
        FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
    }

    var bestIdx = 0
    var bestWeight = -1f
    var maxSat = 0f
    hsvList.forEachIndexed { idx, hsv ->
        val s = hsv[1]
        val v = hsv[2]
        if (s > maxSat) maxSat = s
        val posBoost = if (idx == 0) 1.25f else 1.0f
        val weight = s.pow(1.5f) * (0.35f + 0.65f * v) * posBoost
        if (weight > bestWeight) {
            bestWeight = weight
            bestIdx = idx
        }
    }

    val dom = hsvList[bestIdx]
    if (maxSat < 0.16f) {
        val neutralS = (maxSat * 0.6f).coerceIn(0f, 0.12f)
        val neutralV = (0.62f + 0.25f * dom[2]).coerceIn(0.62f, 0.85f)
        return Color.hsv(dom[0], neutralS, neutralV)
    }

    var sinAcc = 0.0
    var cosAcc = 0.0
    var wAcc = 0f
    hsvList.forEachIndexed { idx, hsv ->
        val rawDiff = abs(hsv[0] - dom[0])
        val hueDist = minOf(rawDiff, 360f - rawDiff)
        if (hsv[1] >= 0.16f && hueDist <= 45f) {
            val posBoost = if (idx == 0) 1.25f else 1.0f
            val w = hsv[1].pow(1.5f) * (0.35f + 0.65f * hsv[2]) * posBoost
            val rad = hsv[0] * PI / 180.0
            sinAcc += sin(rad) * w
            cosAcc += cos(rad) * w
            wAcc += w
        }
    }

    val targetHue = if (wAcc > 0f) {
        ((atan2(sinAcc, cosAcc) * 180.0 / PI).toFloat() + 360f) % 360f
    } else {
        dom[0]
    }
    val targetSat = (0.68f + 0.26f * dom[1]).coerceIn(0.68f, 0.94f)
    val targetVal = if (dom[2] <= 0.65f) {
        0.86f + 0.12f * (dom[2] / 0.65f)
    } else {
        0.96f - 0.16f * ((dom[2] - 0.65f) / 0.35f)
    }.coerceIn(0.76f, 0.96f)

    return Color.hsv(targetHue, targetSat, targetVal)
}

fun resolveCustomGradientColors(settings: AppSettingsState): List<Color> {
    val parsed = settings.customBackgroundColors.take(5).map { DiceRulesRepository.parseColor(it) }
    return when {
        parsed.isEmpty() -> listOf(Color(0xFF3B0764), Color(0xFF1E1B4B))
        parsed.size == 1 -> listOf(parsed[0], parsed[0])
        else -> parsed
    }
}

fun resolveActivePartyTheme(settings: AppSettingsState): PartyThemePreset {
    if (settings.backgroundThemeId != AppSettingsRepository.CUSTOM_BG_THEME_ID) {
        return findPartyTheme(settings.backgroundThemeId)
    }
    val stops = resolveCustomGradientColors(settings)
    val mid = stops[stops.size / 2]
    return PartyThemePreset(
        id = AppSettingsRepository.CUSTOM_BG_THEME_ID,
        name = "Custom",
        description = "Degradado personalizado",
        dotColor = computeAccentFromGradient(stops),
        gradientStart = stops.first(),
        gradientMid = mid,
        gradientEnd = stops.last()
    )
}

fun expandGradientToStops(colors: List<Color>, count: Int = 5): List<Color> {
    if (colors.isEmpty()) return List(count) { Color.Black }
    if (colors.size == 1 || count <= 1) return List(count) { colors.first() }
    return List(count) { i ->
        val t = i.toFloat() / (count - 1).toFloat()
        val scaled = t * (colors.size - 1).toFloat()
        val idx0 = scaled.toInt().coerceIn(0, colors.size - 2)
        val frac = (scaled - idx0).coerceIn(0f, 1f)
        lerp(colors[idx0], colors[idx0 + 1], frac)
    }
}

object PreviaColors {
    val CardSurface = Color(0xA618181B)
    val CardBorder = Color(0x1FFFFFFF)
    val ButtonSurface = Color(0x14FFFFFF)
    val ButtonBorder = Color(0x24FFFFFF)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF94A3B8)

    val Fuchsia = Color(0xFFD946EF)
    val Purple = Color(0xFF9333EA)
    val Indigo = Color(0xFF4F46E5)
    val Cyan = Color(0xFF06B6D4)
    val Blue = Color(0xFF2563EB)
    val Amber = Color(0xFFF59E0B)
    val Orange = Color(0xFFEA580C)
    val Emerald = Color(0xFF10B981)
    val Teal = Color(0xFF0D9488)
    val Rose = Color(0xFFF43F5E)
    val Red = Color(0xFFDC2626)
}

@Immutable
data class PreviaCustomColors(
    val isDarkTheme: Boolean,
    val isPureBlack: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentContent: Color,
    val accentSoft: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val headerSurface: Color,
    val buttonSurface: Color,
    val buttonBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onBackgroundText: Color,
    val onBackgroundMuted: Color,
    val sheetBackground: Color
)

private val LocalPreviaColors = staticCompositionLocalOf {
    PreviaCustomColors(
        isDarkTheme = true,
        isPureBlack = false,
        accent = PreviaColors.Fuchsia,
        onAccent = Color.White,
        accentContent = PreviaColors.Fuchsia,
        accentSoft = PreviaColors.Fuchsia.copy(alpha = 0.22f),
        cardSurface = PreviaColors.CardSurface,
        cardBorder = PreviaColors.CardBorder,
        headerSurface = Color(0x9909090B),
        buttonSurface = PreviaColors.ButtonSurface,
        buttonBorder = PreviaColors.ButtonBorder,
        textPrimary = PreviaColors.TextPrimary,
        textSecondary = PreviaColors.TextSecondary,
        textMuted = PreviaColors.TextMuted,
        onBackgroundText = PreviaColors.TextPrimary,
        onBackgroundMuted = PreviaColors.TextSecondary,
        sheetBackground = Color(0xFF141418)
    )
}

object PreviaTheme {
    val colors: PreviaCustomColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPreviaColors.current
}

private val PreviaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    )
)

@Composable
fun PreviaAppTheme(
    settings: AppSettingsState,
    preset: PartyThemePreset = resolveActivePartyTheme(settings),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val pureBlack = darkTheme && settings.pureBlackBackground
    val useDynamic = settings.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val dynamicScheme = if (useDynamic) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val contrastReferenceSurface = when {
        pureBlack -> Color(0xFF0E0E0E)
        darkTheme -> Color(0xFF18181B)
        else -> Color(0xFFF4F4F8)
    }

    val rawAccent = when {
        dynamicScheme != null -> dynamicScheme.primary
        settings.accentFromBackground -> preset.dotColor
        else -> DiceRulesRepository.parseColor(settings.accentHex)
    }

    val activeAccent = if (dynamicScheme != null) {
        dynamicScheme.primary
    } else if (settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID && settings.accentFromBackground) {
        // En degradados personalizados, elegimos un acento que contraste bien con TODOS los colores del degradado
        val stops = resolveCustomGradientColors(settings)
        AccentContrastUtils.resolveGradientSafeAccent(
            gradientColors = stops,
            darkTheme = darkTheme,
            surfaceColor = contrastReferenceSurface,
            fallbackAccent = rawAccent
        )
    } else if (settings.adaptiveContrast) {
        AccentContrastUtils.resolveAccessibleAccent(
            rawAccent = rawAccent,
            darkTheme = darkTheme,
            surfaceColor = contrastReferenceSurface
        )
    } else {
        rawAccent
    }

    val onAccent = AccentContrastUtils.pickContrastingOnColor(activeAccent)
    val accentContent = if (settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID && settings.accentFromBackground) {
        val stops = resolveCustomGradientColors(settings)
        AccentContrastUtils.resolveGradientSafeAccent(
            gradientColors = stops,
            darkTheme = darkTheme,
            surfaceColor = contrastReferenceSurface,
            fallbackAccent = activeAccent,
            minContrast = 3.2f
        )
    } else {
        AccentContrastUtils.resolveReadableAccentContent(
            accent = activeAccent,
            darkTheme = darkTheme,
            surfaceColor = contrastReferenceSurface
        )
    }

    val activeBgStops = when {
        pureBlack -> List(5) { Color.Black }
        !darkTheme -> List(5) { Color(0xFFF1F5F9) }
        settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID ->
            expandGradientToStops(resolveCustomGradientColors(settings), 5)
        else -> expandGradientToStops(listOf(preset.gradientStart, preset.gradientMid, preset.gradientEnd), 5)
    }
    // Evaluar luminosidad en la zona superior-media del fondo (donde van encabezados fuera de tarjetas)
    val upperMidLum = (
        AccentContrastUtils.relativeLuminance(activeBgStops[1]) +
            AccentContrastUtils.relativeLuminance(activeBgStops[2])
        ) * 0.5f
    val onBgText = if (upperMidLum > 0.34f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val onBgMuted = if (upperMidLum > 0.34f) Color(0xFF1E293B) else Color(0xFFE2E8F0)

    val customColors = if (darkTheme) {
        PreviaCustomColors(
            isDarkTheme = true,
            isPureBlack = pureBlack,
            accent = activeAccent,
            onAccent = onAccent,
            accentContent = accentContent,
            accentSoft = activeAccent.copy(alpha = 0.22f),
            cardSurface = if (pureBlack) Color(0xFF0E0E0E) else PreviaColors.CardSurface,
            cardBorder = if (pureBlack) Color(0xFF222226) else PreviaColors.CardBorder,
            headerSurface = if (pureBlack) Color(0xE6000000) else Color(0x9909090B),
            buttonSurface = PreviaColors.ButtonSurface,
            buttonBorder = PreviaColors.ButtonBorder,
            textPrimary = PreviaColors.TextPrimary,
            textSecondary = PreviaColors.TextSecondary,
            textMuted = PreviaColors.TextMuted,
            onBackgroundText = onBgText,
            onBackgroundMuted = onBgMuted,
            sheetBackground = if (pureBlack) Color(0xFF0B0B0D) else Color(0xFF141418)
        )
    } else {
        PreviaCustomColors(
            isDarkTheme = false,
            isPureBlack = false,
            accent = activeAccent,
            onAccent = onAccent,
            accentContent = accentContent,
            accentSoft = activeAccent.copy(alpha = 0.14f),
            cardSurface = Color(0xD9FFFFFF),
            cardBorder = Color(0x1F0F172A),
            headerSurface = Color(0xE6F8FAFC),
            buttonSurface = Color(0x120F172A),
            buttonBorder = Color(0x1F0F172A),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF64748B),
            onBackgroundText = onBgText,
            onBackgroundMuted = onBgMuted,
            sheetBackground = Color(0xFFF8FAFC)
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = activeAccent,
            secondary = preset.dotColor,
            background = if (pureBlack) Color.Black else preset.gradientMid,
            surface = customColors.sheetBackground,
            surfaceVariant = Color(0xFF27272A),
            onPrimary = onAccent,
            onSecondary = Color.White,
            onBackground = customColors.textPrimary,
            onSurface = customColors.textPrimary,
            onSurfaceVariant = customColors.textSecondary,
            outline = customColors.cardBorder
        )
    } else {
        lightColorScheme(
            primary = activeAccent,
            secondary = preset.dotColor,
            background = Color(0xFFF1F5F9),
            surface = Color.White,
            surfaceVariant = Color(0xFFE2E8F0),
            onPrimary = onAccent,
            onSecondary = Color.White,
            onBackground = customColors.textPrimary,
            onSurface = customColors.textPrimary,
            onSurfaceVariant = customColors.textSecondary,
            outline = customColors.cardBorder
        )
    }

    CompositionLocalProvider(LocalPreviaColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PreviaTypography,
            content = content
        )
    }
}
