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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.previa.app.data.AppSettingsState
import com.previa.app.data.AppThemeMode
import com.previa.app.data.DiceRulesRepository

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
    preset: PartyThemePreset = findPartyTheme(settings.backgroundThemeId),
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
    val accentContent = AccentContrastUtils.resolveReadableAccentContent(
        accent = activeAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )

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
