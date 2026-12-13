package com.previa.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    customLabelText: String? = null
) {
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
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f)),
                start = Offset.Zero,
                end = Offset(w, h)
            )
            val borderStroke = Stroke(width = w * 0.03f, join = StrokeJoin.Round)
            val facetStroke = Stroke(width = w * 0.016f, join = StrokeJoin.Round)
            val borderColor = Color.White.copy(alpha = 0.50f)
            val facetColor = Color.White.copy(alpha = 0.22f)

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
                                color = Color.White.copy(alpha = 0.25f),
                                radius = w * 0.115f,
                                center = center
                            )
                            drawCircle(
                                color = Color.White,
                                radius = w * 0.085f,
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
                    drawPath(outer, color = Color.White.copy(alpha = 0.55f), style = borderStroke)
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
            val valueSize = when {
                size <= 104.dp && displayText.length >= 3 -> 24.sp
                size <= 104.dp -> 30.sp
                displayText.length >= 3 -> 30.sp
                else -> 38.sp
            }
            val topPadding = if (sides == 4) 18.dp else 0.dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = topPadding)
            ) {
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = valueSize,
                        fontWeight = FontWeight.Black,
                        lineHeight = valueSize
                    ),
                    color = Color.White
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = Color(0xFFF0ABFC).copy(alpha = 0.88f)
                )
            }
        }
    }
}

/**
 * Icono compacto de dado con su silueta poliédrica y solo el número de caras en el centro.
 */
@Composable
fun PolyhedralDieIconBadge(
    sides: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    showPips: Boolean = false
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val strokeColor = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
            val fillColor = if (selected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f)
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
                        val pipColor = if (selected) Color.White else Color.White.copy(alpha = 0.92f)
                        val iconPips6 = listOf(
                            0.35f to 0.31f, 0.65f to 0.31f,
                            0.35f to 0.50f, 0.65f to 0.50f,
                            0.35f to 0.69f, 0.65f to 0.69f
                        )
                        iconPips6.forEach { (px, py) ->
                            drawCircle(
                                color = pipColor,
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
                color = if (selected) Color.White else Color.White.copy(alpha = 0.90f),
                modifier = Modifier.padding(top = if (sides == 4) 6.dp else 0.dp)
            )
        }
    }
}
