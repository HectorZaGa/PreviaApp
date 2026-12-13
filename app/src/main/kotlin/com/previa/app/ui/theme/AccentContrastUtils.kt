package com.previa.app.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Utilidades de contraste WCAG 2.1 y conversión RGB/HSL portadas de nfc-bridge-android.
 */
object AccentContrastUtils {

    fun relativeLuminance(color: Color): Float {
        fun linearize(c: Float): Float =
            if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

        return 0.2126f * linearize(color.red) +
            0.7152f * linearize(color.green) +
            0.0722f * linearize(color.blue)
    }

    fun contrastRatio(first: Color, second: Color): Float {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    fun pickContrastingOnColor(background: Color): Color {
        val perceptualLuma = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
        return if (perceptualLuma > 0.55f) Color(0xFF101211) else Color.White
    }

    fun resolveAccessibleAccent(
        rawAccent: Color,
        darkTheme: Boolean,
        surfaceColor: Color,
        minContrast: Float = 2.0f,
        targetContrast: Float = 4.2f
    ): Color {
        if (contrastRatio(rawAccent, surfaceColor) >= minContrast) {
            return rawAccent
        }
        val (h, s, origL) = rgbToHsl(rawAccent.red, rawAccent.green, rawAccent.blue)
        return solveLightnessForContrast(h, s, origL, darkTheme, surfaceColor, targetContrast)
    }

    fun resolveReadableAccentContent(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color
    ): Color {
        if (contrastRatio(accent, surfaceColor) >= 3.2f) return accent
        val (h, s, origL) = rgbToHsl(accent.red, accent.green, accent.blue)
        val adjustedS = when {
            s <= 0.05f -> 0f
            !darkTheme && origL > 0.70f -> (s * 0.48f).coerceIn(0.16f, 0.44f)
            darkTheme && origL < 0.28f -> (s * 0.48f).coerceIn(0.16f, 0.48f)
            else -> s
        }
        return solveLightnessForContrast(h, adjustedS, origL, darkTheme, surfaceColor, 3.65f)
    }

    fun toHexRgb(color: Color): String {
        val r = (color.red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    private fun solveLightnessForContrast(
        h: Float,
        s: Float,
        origL: Float,
        darkTheme: Boolean,
        surfaceColor: Color,
        targetContrast: Float
    ): Color {
        val effectiveTarget = targetContrast.coerceIn(1.5f, 12.0f)
        return if (!darkTheme) {
            var low = 0.0f
            var high = origL.coerceIn(0.0f, 1.0f)
            var best = hslToColor(h, s, low)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) return best
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    low = mid
                } else {
                    high = mid
                }
            }
            best
        } else {
            var low = origL.coerceIn(0.0f, 1.0f)
            var high = 1.0f
            var best = hslToColor(h, s, high)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) return best
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    high = mid
                } else {
                    low = mid
                }
            }
            best
        }
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) * 0.5f
        if (maxC == minC) return Triple(0f, 0f, l)
        val d = maxC - minC
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val h = when (maxC) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        return Triple(h, s, l)
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        if (s == 0f) return Color(l, l, l)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c * 0.5f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f)
        )
    }
}
