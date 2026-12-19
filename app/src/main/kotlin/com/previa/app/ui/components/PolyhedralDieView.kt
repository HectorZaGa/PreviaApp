package com.previa.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceFontFamily
import com.previa.app.data.ResolvedDieAppearance
import com.previa.app.ui.theme.PreviaTheme

private val D6_PIP_COORDS: Map<Int, List<Pair<Float, Float>>> = mapOf(
    1 to listOf(0.50f to 0.50f),
    2 to listOf(0.72f to 0.28f, 0.28f to 0.72f),
    3 to listOf(0.72f to 0.28f, 0.50f to 0.50f, 0.28f to 0.72f),
    4 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f),
    5 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.50f to 0.50f, 0.28f to 0.72f, 0.72f to 0.72f),
    6 to listOf(
        0.28f to 0.25f, 0.72f to 0.25f,
        0.28f to 0.50f, 0.72f to 0.50f,
        0.28f to 0.75f, 0.72f to 0.75f
    )
)

fun DiceFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    DiceFontFamily.SANS -> FontFamily.SansSerif
    DiceFontFamily.CONDENSED -> FontFamily.SansSerif
    DiceFontFamily.SERIF -> FontFamily.Serif
    DiceFontFamily.MONO -> FontFamily.Monospace
}

private fun isLightSurfaceColor(color: Color): Boolean {
    val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return lum > 0.62f
}

@Composable
fun PolyhedralDieView(
    value: Int,
    sides: Int,
    size: Dp,
    rotationZ: Float,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    usePipsForD6: Boolean = true,
    customDisplayText: String? = null,
    customLabelText: String? = null,
    appearance: ResolvedDieAppearance? = null
) {
    val isDarkTheme = PreviaTheme.colors.isDarkTheme
    val bodyColor = appearance?.let { Color(it.bodyColorArgb) }
        ?: if (isDarkTheme) Color(0xFF272732) else Color(0xFF1E293B)
    val inkColor = appearance?.let { Color(it.inkColorArgb) } ?: Color.White
    val bodyIsLight = isLightSurfaceColor(bodyColor)

    val topFill = lerp(bodyColor, Color.White, if (bodyIsLight) 0.18f else 0.22f)
    val bottomFill = lerp(bodyColor, Color.Black, if (bodyIsLight) 0.12f else 0.28f)
    val borderColor = when {
        !isDarkTheme && bodyIsLight -> Color(0xFF0F172A).copy(alpha = 0.28f)
        bodyIsLight -> Color.White.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.34f)
    }
    val facetColor = if (bodyIsLight) {
        Color(0xFF0F172A).copy(alpha = 0.14f)
    } else {
        Color.White.copy(alpha = 0.20f)
    }

    val fontFamily = (appearance?.fontFamily ?: DiceFontFamily.SANS).toComposeFontFamily()
    val rawFontWeight = (appearance?.fontWeight ?: 700).coerceIn(200, 900)
    val fontWeight = FontWeight(rawFontWeight)
    val fontScale = (appearance?.fontScale ?: 1.0f).coerceIn(0.65f, 1.35f)
    val isCondensed = appearance?.fontFamily == DiceFontFamily.CONDENSED
    val showFloorDot = appearance?.showFloorDot ?: true
    val showFloorBar = appearance?.showFloorBar ?: false

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                this.rotationZ = rotationZ
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val fillBrush = Brush.linearGradient(
                colors = listOf(topFill, bodyColor, bottomFill),
                start = Offset.Zero,
                end = Offset(w, h)
            )
            val borderStroke = Stroke(width = w * 0.032f, join = StrokeJoin.Round)
            val facetStroke = Stroke(width = w * 0.016f, join = StrokeJoin.Round)

            fun polygon(points: List<Pair<Float, Float>>): Path = Path().apply {
                points.forEachIndexed { index, (px, py) ->
                    if (index == 0) moveTo(px * w, py * h) else lineTo(px * w, py * h)
                }
                close()
            }

            when (sides) {
                6 -> {
                    val pad = w * 0.06f
                    val rectSize = w - pad * 2f
                    val radius = w * 0.20f
                    drawRoundRect(
                        brush = fillBrush,
                        topLeft = Offset(pad, pad),
                        size = Size(rectSize, rectSize),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(pad, pad),
                        size = Size(rectSize, rectSize),
                        cornerRadius = CornerRadius(radius, radius),
                        style = borderStroke
                    )
                    if (usePipsForD6) {
                        D6_PIP_COORDS[value.coerceIn(1, 6)].orEmpty().forEach { (px, py) ->
                            val center = Offset(px * w, py * h)
                            drawCircle(
                                color = inkColor.copy(alpha = 0.22f),
                                radius = w * 0.112f,
                                center = center
                            )
                            drawCircle(
                                color = inkColor,
                                radius = w * 0.084f,
                                center = center
                            )
                        }
                    }
                }
                4 -> {
                    val outer = polygon(listOf(0.50f to 0.08f, 0.94f to 0.86f, 0.06f to 0.86f))
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawLine(facetColor, Offset(0.50f * w, 0.08f * h), Offset(0.50f * w, 0.62f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.50f * w, 0.62f * h), Offset(0.94f * w, 0.86f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.50f * w, 0.62f * h), Offset(0.06f * w, 0.86f * h), facetStroke.width)
                }
                8 -> {
                    val outer = polygon(listOf(0.50f to 0.05f, 0.92f to 0.50f, 0.50f to 0.95f, 0.08f to 0.50f))
                    val inner = polygon(listOf(0.50f to 0.05f, 0.76f to 0.50f, 0.50f to 0.95f, 0.24f to 0.50f))
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawPath(inner, color = facetColor, style = facetStroke)
                }
                10 -> {
                    val outer = polygon(
                        listOf(
                            0.50f to 0.05f, 0.91f to 0.38f, 0.76f to 0.84f,
                            0.50f to 0.95f, 0.24f to 0.84f, 0.09f to 0.38f
                        )
                    )
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawLine(facetColor, Offset(0.09f * w, 0.38f * h), Offset(0.50f * w, 0.66f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.50f * w, 0.66f * h), Offset(0.91f * w, 0.38f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.50f * w, 0.66f * h), Offset(0.50f * w, 0.95f * h), facetStroke.width)
                }
                12 -> {
                    val outer = polygon(
                        listOf(
                            0.50f to 0.05f, 0.93f to 0.36f, 0.77f to 0.88f,
                            0.23f to 0.88f, 0.07f to 0.36f
                        )
                    )
                    val inner = polygon(
                        listOf(
                            0.50f to 0.23f, 0.75f to 0.41f, 0.65f to 0.71f,
                            0.35f to 0.71f, 0.25f to 0.41f
                        )
                    )
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawPath(inner, color = facetColor, style = facetStroke)
                }
                20 -> {
                    val outer = polygon(
                        listOf(
                            0.50f to 0.05f, 0.90f to 0.28f, 0.90f to 0.72f,
                            0.50f to 0.95f, 0.10f to 0.72f, 0.10f to 0.28f
                        )
                    )
                    val inner = polygon(listOf(0.50f to 0.21f, 0.78f to 0.68f, 0.22f to 0.68f))
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawPath(inner, color = facetColor, style = facetStroke)
                    drawLine(facetColor, Offset(0.50f * w, 0.05f * h), Offset(0.50f * w, 0.21f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.90f * w, 0.72f * h), Offset(0.78f * w, 0.68f * h), facetStroke.width)
                    drawLine(facetColor, Offset(0.10f * w, 0.72f * h), Offset(0.22f * w, 0.68f * h), facetStroke.width)
                }
                else -> {
                    val outer = polygon(
                        listOf(
                            0.50f to 0.05f, 0.76f to 0.13f, 0.92f to 0.35f,
                            0.92f to 0.65f, 0.76f to 0.87f, 0.50f to 0.95f,
                            0.24f to 0.87f, 0.08f to 0.65f, 0.08f to 0.35f,
                            0.24f to 0.13f
                        )
                    )
                    drawPath(outer, brush = fillBrush)
                    drawPath(outer, color = borderColor, style = borderStroke)
                    drawCircle(
                        color = facetColor,
                        radius = w * 0.33f,
                        style = Stroke(
                            width = facetStroke.width,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    )
                }
            }
        }

        if (sides != 6 || !usePipsForD6) {
            val displayText = customDisplayText ?: value.toString()
            val labelText = customLabelText ?: "d$sides"
            val isSixOrNine = displayText == "6" || displayText == "9"
            val baseValueSp = when {
                size <= 104.dp && displayText.length >= 3 -> 24f
                size <= 104.dp -> 30f
                displayText.length >= 3 -> 30f
                else -> 38f
            }
            val valueSize = (baseValueSp * fontScale).coerceIn(14f, 54f).sp
            val strokePx = when {
                rawFontWeight >= 900 -> baseValueSp * fontScale * 0.17f
                rawFontWeight >= 800 -> baseValueSp * fontScale * 0.085f
                else -> 0f
            }
            val topPadding = if (sides == 4) 18.dp else 0.dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = topPadding)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.graphicsLayer {
                        if (isCondensed) scaleX = 0.82f
                    }
                ) {
                    val numberStyle = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = fontFamily,
                        fontSize = valueSize,
                        fontWeight = fontWeight,
                        lineHeight = valueSize
                    )
                    Box(contentAlignment = Alignment.Center) {
                        if (strokePx > 0f) {
                            Text(
                                text = displayText,
                                style = numberStyle.copy(
                                    drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round)
                                ),
                                color = inkColor
                            )
                        }
                        Text(
                            text = displayText,
                            style = numberStyle,
                            color = inkColor
                        )
                    }
                    if (isSixOrNine && showFloorDot) {
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp, bottom = 5.dp)
                                .size(((if (size <= 104.dp) 4f else 5f) * fontScale).coerceIn(3f, 7f).dp)
                                .background(inkColor, RoundedCornerShape(50))
                        )
                    }
                }
                if (isSixOrNine && showFloorBar) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Box(
                        modifier = Modifier
                            .width(((if (size <= 104.dp) 18f else 22f) * fontScale).coerceIn(12f, 32f).dp)
                            .height((2.5f + if (rawFontWeight >= 800) 0.8f else 0f).dp)
                            .background(inkColor, RoundedCornerShape(50))
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = inkColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

/**
 * Icono compacto de dado con su silueta poliédrica y solo el número de caras en el centro.
 * Adapta automáticamente sus colores al tema claro y oscuro.
 */
@Composable
fun PolyhedralDieIconBadge(
    sides: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    showPips: Boolean = false
) {
    val themeColors = PreviaTheme.colors
    val baseColor = if (selected) themeColors.onAccent else themeColors.textPrimary
    val strokeColor = if (selected) {
        baseColor
    } else {
        baseColor.copy(alpha = if (themeColors.isDarkTheme) 0.72f else 0.76f)
    }
    val fillColor = if (selected) {
        baseColor.copy(alpha = 0.22f)
    } else {
        baseColor.copy(alpha = if (themeColors.isDarkTheme) 0.08f else 0.06f)
    }
    val contentColor = if (selected) baseColor else baseColor.copy(alpha = 0.90f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.065f, join = StrokeJoin.Round)

            fun polygon(points: List<Pair<Float, Float>>): Path = Path().apply {
                points.forEachIndexed { index, (px, py) ->
                    if (index == 0) moveTo(px * w, py * h) else lineTo(px * w, py * h)
                }
                close()
            }

            when (sides) {
                6 -> {
                    val pad = w * 0.12f
                    val s = w - pad * 2f
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(pad, pad),
                        size = Size(s, s),
                        cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(pad, pad),
                        size = Size(s, s),
                        cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
                        style = stroke
                    )
                    if (showPips) {
                        val iconPips6 = listOf(
                            0.35f to 0.31f, 0.65f to 0.31f,
                            0.35f to 0.50f, 0.65f to 0.50f,
                            0.35f to 0.69f, 0.65f to 0.69f
                        )
                        iconPips6.forEach { (px, py) ->
                            drawCircle(
                                color = contentColor,
                                radius = w * 0.052f,
                                center = Offset(px * w, py * h)
                            )
                        }
                    }
                }
                4 -> {
                    val p = polygon(listOf(0.50f to 0.10f, 0.92f to 0.86f, 0.08f to 0.86f))
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
                8 -> {
                    val p = polygon(listOf(0.50f to 0.08f, 0.90f to 0.50f, 0.50f to 0.92f, 0.10f to 0.50f))
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
                10 -> {
                    val p = polygon(
                        listOf(
                            0.50f to 0.08f, 0.89f to 0.38f, 0.74f to 0.84f,
                            0.50f to 0.93f, 0.26f to 0.84f, 0.11f to 0.38f
                        )
                    )
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
                12 -> {
                    val p = polygon(
                        listOf(
                            0.50f to 0.08f, 0.91f to 0.38f, 0.75f to 0.88f,
                            0.25f to 0.88f, 0.09f to 0.38f
                        )
                    )
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
                20 -> {
                    val p = polygon(
                        listOf(
                            0.50f to 0.07f, 0.88f to 0.28f, 0.88f to 0.72f,
                            0.50f to 0.93f, 0.12f to 0.72f, 0.12f to 0.28f
                        )
                    )
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
                else -> {
                    val p = polygon(
                        listOf(
                            0.50f to 0.07f, 0.75f to 0.15f, 0.91f to 0.36f,
                            0.91f to 0.64f, 0.75f to 0.85f, 0.50f to 0.93f,
                            0.25f to 0.85f, 0.09f to 0.64f, 0.09f to 0.36f,
                            0.25f to 0.15f
                        )
                    )
                    drawPath(p, color = fillColor)
                    drawPath(p, color = strokeColor, style = stroke)
                }
            }
        }

        if (!(sides == 6 && showPips)) {
            Text(
                text = sides.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (sides >= 100) 10.sp else 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.sp
                ),
                color = contentColor,
                modifier = Modifier.padding(top = if (sides == 4) 6.dp else 0.dp)
            )
        }
    }
}
