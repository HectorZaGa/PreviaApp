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

    /**
     * Elige un color de acento cromático (nunca blanco/negro plano) que mantenga
     * la mejor legibilidad y contraste posible contra TODAS las paradas interpoladas
     * del degradado y contra la superficie de las tarjetas.
     */
    fun resolveGradientSafeAccent(
        gradientColors: List<Color>,
        darkTheme: Boolean,
        surfaceColor: Color,
        fallbackAccent: Color,
        minContrast: Float = 2.6f
    ): Color {
        val sampledStops = if (gradientColors.size >= 2) {
            expandGradientToStops(gradientColors, 5)
        } else {
            gradientColors
        }

        // Extraer matices saturados del degradado para favorecer buena separación cromática
        val gradientHues = sampledStops.mapNotNull { stop ->
            val (h, s, _) = rgbToHsl(stop.red, stop.green, stop.blue)
            if (s >= 0.18f) h else null
        }

        val candidates = buildList {
            // 12 matices alrededor del círculo cromático en 3 niveles de luminosidad (profundo, medio, luminoso)
            val lightnessTiers = listOf(0.32f, 0.44f, 0.56f)
            for (step in 0 until 12) {
                val hue = step * 30f
                for (l in lightnessTiers) {
                    val sat = if (l <= 0.36f) 0.86f else 0.82f
                    add(hslToColor(hue, sat, l))
                }
            }
            // Complementarios y análogos contrastantes de los matices dominantes del degradado
            gradientHues.forEach { gh ->
                for (offset in listOf(180f, 150f, 210f, 120f, 240f)) {
                    val compHue = (gh + offset) % 360f
                    add(hslToColor(compHue, 0.88f, 0.34f))
                    add(hslToColor(compHue, 0.85f, 0.45f))
                    add(hslToColor(compHue, 0.82f, 0.56f))
                }
            }
            // También probar el fallback ajustado si es cromático
            val (_, fbS, _) = rgbToHsl(fallbackAccent.red, fallbackAccent.green, fallbackAccent.blue)
            if (fbS >= 0.25f) {
                add(fallbackAccent)
            }
        }

        fun hueDistanceDeg(h1: Float, h2: Float): Float {
            val d = abs(h1 - h2)
            return min(d, 360f - d)
        }

        var bestColor = Color(0xFF0D9488)
        var bestScore = Float.NEGATIVE_INFINITY

        for (cand in candidates) {
            val surfContrast = contrastRatio(cand, surfaceColor)
            val gradMinContrast = if (sampledStops.isEmpty()) {
                surfContrast
            } else {
                sampledStops.minOf { stop -> contrastRatio(cand, stop) }
            }
            val gradAvgContrast = if (sampledStops.isEmpty()) {
                surfContrast
            } else {
                sampledStops.map { stop -> min(contrastRatio(cand, stop), 6.0f) }.average().toFloat()
            }

            // Capar contrastes individuales a 5.5f para que un contraste enorme en una superficie
            // (ej. blanco sobre oscuro = 18:1) nunca oculte un contraste pésimo (1.0:1) en el degradado.
            val cappedSurf = min(surfContrast, 5.5f)
            val cappedGradMin = min(gradMinContrast, 5.5f)
            val worst = min(cappedGradMin, cappedSurf)

            val (candH, _, _) = rgbToHsl(cand.red, cand.green, cand.blue)
            val minHueDist = if (gradientHues.isEmpty()) {
                90f
            } else {
                gradientHues.minOf { gh -> hueDistanceDeg(candH, gh) }
            }
            val hueBonus = (minHueDist / 180f) * 1.4f

            // Penalización extra si el contraste con la tarjeta o con el degradado es demasiado bajo
            val penalty = (if (surfContrast < minContrast) -2.5f else 0f) +
                (if (gradMinContrast < 1.8f) -2.0f else 0f)

            val score = worst * 4.0f + cappedGradMin * 2.2f + gradAvgContrast * 0.6f + cappedSurf * 0.6f + hueBonus + penalty
            if (score > bestScore) {
                bestScore = score
                bestColor = cand
            }
        }

        return bestColor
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
