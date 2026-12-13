package com.previa.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CUBE_VERTICES = arrayOf(
    floatArrayOf(-1f, -1f, 1f),  // 0: front-top-left
    floatArrayOf(1f, -1f, 1f),   // 1: front-top-right
    floatArrayOf(1f, 1f, 1f),    // 2: front-bottom-right
    floatArrayOf(-1f, 1f, 1f),   // 3: front-bottom-left
    floatArrayOf(-1f, -1f, -1f), // 4: back-top-left
    floatArrayOf(1f, -1f, -1f),  // 5: back-top-right
    floatArrayOf(1f, 1f, -1f),   // 6: back-bottom-right
    floatArrayOf(-1f, 1f, -1f)   // 7: back-bottom-left
)

// Cada cara en sentido horario mirando desde afuera
private val CUBE_FACES = arrayOf(
    intArrayOf(0, 1, 2, 3), // 0: Front (resultado actual)
    intArrayOf(5, 4, 7, 6), // 1: Back
    intArrayOf(4, 5, 1, 0), // 2: Top
    intArrayOf(3, 2, 6, 7), // 3: Bottom
    intArrayOf(4, 0, 3, 7), // 4: Left
    intArrayOf(1, 5, 6, 2)  // 5: Right
)

private val D6_UV_PIPS: Map<Int, List<Pair<Float, Float>>> = mapOf(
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

/**
 * Dado 3D optimizado en Jetpack Compose:
 * - Para d6: cubo 3D proyectado con iluminación direccional por cara, caras laterales y puntos proyectados.
 * - Para d4..d100: poliedro 3D con extrusión/bisel de profundidad y perspectiva real en graphicsLayer.
 * - Sombra dinámica sobre la "mesa" que se encoge/suaviza cuando el dado está en el aire y se asienta al caer.
 */
@Composable
fun Die3DView(
    value: Int,
    sides: Int,
    size: Dp,
    rotXDeg: Float,
    rotYDeg: Float,
    rotZDeg: Float,
    throwOffsetX: Float,
    throwOffsetY: Float,
    scale: Float,
    liftFactor: Float,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density

    Box(
        modifier = modifier.size(size + 28.dp),
        contentAlignment = Alignment.Center
    ) {
        // 1) Sombra proyectada sobre la mesa (debajo del dado)
        val shadowScale = (1f - liftFactor * 0.38f).coerceIn(0.45f, 1.1f)
        val shadowAlpha = (0.58f - liftFactor * 0.34f).coerceIn(0.15f, 0.65f)
        Canvas(
            modifier = Modifier
                .size(width = size * 0.96f, height = size * 0.34f)
                .offset {
                    IntOffset(
                        x = (throwOffsetX * 0.85f).toInt(),
                        y = (with(this) { (size * 0.44f).toPx() } + throwOffsetY * 0.25f).toInt()
                    )
                }
                .graphicsLayer {
                    scaleX = shadowScale
                    scaleY = shadowScale
                }
        ) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = shadowAlpha),
                        Color.Black.copy(alpha = shadowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    radius = this.size.width * 0.52f
                )
            )
        }

        // 2) Cuerpo del dado 3D
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationX = throwOffsetX
                    translationY = throwOffsetY
                    scaleX = scale
                    scaleY = scale
                    if (sides != 6) {
                        rotationX = rotXDeg
                        rotationY = rotYDeg
                        rotationZ = rotZDeg
                        cameraDistance = 14f * density
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (sides == 6) {
                Projected3DCubeCanvas(
                    frontValue = value.coerceIn(1, 6),
                    rotXDeg = rotXDeg,
                    rotYDeg = rotYDeg,
                    rotZDeg = rotZDeg,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ExtrudedPolyhedron3DCanvas(
                    sides = sides,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )

                val valueSize = when {
                    size <= 104.dp && value >= 100 -> 24.sp
                    size <= 104.dp -> 30.sp
                    value >= 100 -> 30.sp
                    else -> 38.sp
                }
                val topPadding = if (sides == 4) 18.dp else 0.dp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = topPadding)
                ) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = valueSize,
                            fontWeight = FontWeight.Black,
                            lineHeight = valueSize
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "d$sides",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun Projected3DCubeCanvas(
    frontValue: Int,
    rotXDeg: Float,
    rotYDeg: Float,
    rotZDeg: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    // Asignar valores reales de dado a las 6 caras (caras opuestas suman 7)
    val faceValues = remember(frontValue) {
        val back = 7 - frontValue
        val others = (1..6).filter { it != frontValue && it != back }
        intArrayOf(frontValue, back, others[0], others[3], others[1], others[2])
    }

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val half = size.minDimension * 0.34f
        val focal = 4.4f

        val rx = rotXDeg * (PI.toFloat() / 180f)
        val ry = rotYDeg * (PI.toFloat() / 180f)
        val rz = rotZDeg * (PI.toFloat() / 180f)

        val cosX = cos(rx)
        val sinX = sin(rx)
        val cosY = cos(ry)
        val sinY = sin(ry)
        val cosZ = cos(rz)
        val sinZ = sin(rz)

        val rotated3D = Array(8) { FloatArray(3) }
        val projected2D = Array(8) { Offset.Zero }

        for (i in 0 until 8) {
            val vx = CUBE_VERTICES[i][0]
            val vy = CUBE_VERTICES[i][1]
            val vz = CUBE_VERTICES[i][2]

            // Rotar X
            val y1 = vy * cosX - vz * sinX
            val z1 = vy * sinX + vz * cosX
            // Rotar Y
            val x2 = vx * cosY + z1 * sinY
            val z2 = -vx * sinY + z1 * cosY
            // Rotar Z
            val x3 = x2 * cosZ - y1 * sinZ
            val y3 = x2 * sinZ + y1 * cosZ

            rotated3D[i][0] = x3
            rotated3D[i][1] = y3
            rotated3D[i][2] = z2

            val persp = focal / (focal - z2)
            projected2D[i] = Offset(cx + x3 * half * persp, cy + y3 * half * persp)
        }

        // Filtrar caras visibles (normal Z > 0) y ordenar de atrás hacia adelante
        val visibleFaces = ArrayList<Pair<Int, Float>>(3)
        for (f in 0 until 6) {
            val idx = CUBE_FACES[f]
            val p0 = projected2D[idx[0]]
            val p1 = projected2D[idx[1]]
            val p2 = projected2D[idx[2]]
            // Producto cruzado en 2D para culling
            val cross = (p1.x - p0.x) * (p2.y - p0.y) - (p1.y - p0.y) * (p2.x - p0.x)
            if (cross > 0f) {
                val avgZ = (rotated3D[idx[0]][2] + rotated3D[idx[1]][2] +
                    rotated3D[idx[2]][2] + rotated3D[idx[3]][2]) * 0.25f
                visibleFaces.add(f to avgZ)
            }
        }
        visibleFaces.sortBy { it.second }

        val path = Path()
        val lightX = -0.35f
        val lightY = -0.55f
        val lightZ = 0.75f

        for ((faceIdx, _) in visibleFaces) {
            val idx = CUBE_FACES[faceIdx]
            val p0 = projected2D[idx[0]]
            val p1 = projected2D[idx[1]]
            val p2 = projected2D[idx[2]]
            val p3 = projected2D[idx[3]]

            // Normal 3D de la cara para iluminación
            val ax = rotated3D[idx[1]][0] - rotated3D[idx[0]][0]
            val ay = rotated3D[idx[1]][1] - rotated3D[idx[0]][1]
            val az = rotated3D[idx[1]][2] - rotated3D[idx[0]][2]
            val bx = rotated3D[idx[2]][0] - rotated3D[idx[0]][0]
            val by = rotated3D[idx[2]][1] - rotated3D[idx[0]][1]
            val bz = rotated3D[idx[2]][2] - rotated3D[idx[0]][2]

            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
            nx /= len; ny /= len; nz /= len

            val lightDot = ((nx * lightX + ny * lightY + nz * lightZ) * 0.5f + 0.5f).coerceIn(0.15f, 1f)

            path.reset()
            path.moveTo(p0.x, p0.y)
            path.lineTo(p1.x, p1.y)
            path.lineTo(p2.x, p2.y)
            path.lineTo(p3.x, p3.y)
            path.close()

            val faceColor = Color(
                red = (0.14f + 0.24f * lightDot + accentColor.red * 0.08f).coerceIn(0f, 1f),
                green = (0.14f + 0.24f * lightDot + accentColor.green * 0.08f).coerceIn(0f, 1f),
                blue = (0.18f + 0.26f * lightDot + accentColor.blue * 0.10f).coerceIn(0f, 1f),
                alpha = 0.96f
            )

            drawPath(path, color = faceColor)
            drawPath(
                path,
                color = Color.White.copy(alpha = 0.28f + 0.30f * lightDot),
                style = Stroke(width = size.minDimension * 0.022f, join = StrokeJoin.Round)
            )

            // Proyectar puntos (pips) sobre la cara usando interpolación bilineal
            val pips = D6_UV_PIPS[faceValues[faceIdx]].orEmpty()
            val pipRadius = (size.minDimension * 0.048f * (0.65f + 0.35f * nz)).coerceAtLeast(2f)
            for ((u, v) in pips) {
                val topX = p0.x + (p1.x - p0.x) * u
                val topY = p0.y + (p1.y - p0.y) * u
                val botX = p3.x + (p2.x - p3.x) * u
                val botY = p3.y + (p2.y - p3.y) * u
                val pipPos = Offset(
                    topX + (botX - topX) * v,
                    topY + (botY - topY) * v
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f * lightDot),
                    radius = pipRadius * 1.35f,
                    center = pipPos
                )
                drawCircle(
                    color = Color.White.copy(alpha = (0.65f + 0.35f * lightDot).coerceIn(0f, 1f)),
                    radius = pipRadius,
                    center = pipPos
                )
            }
        }
    }
}

@Composable
private fun ExtrudedPolyhedron3DCanvas(
    sides: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        fun polygon(points: List<Pair<Float, Float>>): Path = Path().apply {
            points.forEachIndexed { index, (px, py) ->
                if (index == 0) moveTo(px * w, py * h) else lineTo(px * w, py * h)
            }
            close()
        }

        val outerPath = when (sides) {
            4 -> polygon(listOf(0.50f to 0.08f, 0.94f to 0.86f, 0.06f to 0.86f))
            8 -> polygon(listOf(0.50f to 0.05f, 0.92f to 0.50f, 0.50f to 0.95f, 0.08f to 0.50f))
            10 -> polygon(listOf(0.50f to 0.05f, 0.91f to 0.38f, 0.76f to 0.84f, 0.50f to 0.95f, 0.24f to 0.84f, 0.09f to 0.38f))
            12 -> polygon(listOf(0.50f to 0.05f, 0.93f to 0.36f, 0.77f to 0.88f, 0.23f to 0.88f, 0.07f to 0.36f))
            20 -> polygon(listOf(0.50f to 0.05f, 0.90f to 0.28f, 0.90f to 0.72f, 0.50f to 0.95f, 0.10f to 0.72f, 0.10f to 0.28f))
            else -> polygon(listOf(0.50f to 0.05f, 0.76f to 0.13f, 0.92f to 0.35f, 0.92f to 0.65f, 0.76f to 0.87f, 0.50f to 0.95f, 0.24f to 0.87f, 0.08f to 0.65f, 0.08f to 0.35f, 0.24f to 0.13f))
        }

        // Capa de profundidad/extrusión 3D desplazada hacia abajo-derecha
        val depthOffset = w * 0.055f
        translate(left = depthOffset * 0.55f, top = depthOffset) {
            drawPath(
                outerPath,
                color = Color(0xFF0A0A10).copy(alpha = 0.88f)
            )
            drawPath(
                outerPath,
                color = accentColor.copy(alpha = 0.35f),
                style = Stroke(width = w * 0.025f, join = StrokeJoin.Round)
            )
        }

        // Cara principal con sombreado direccional 3D
        val faceBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                accentColor.copy(alpha = 0.16f),
                Color.Black.copy(alpha = 0.35f)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
        drawPath(outerPath, brush = faceBrush)
        drawPath(
            outerPath,
            color = Color.White.copy(alpha = 0.58f),
            style = Stroke(width = w * 0.03f, join = StrokeJoin.Round)
        )

        // Facetas internas
        val facetStroke = Stroke(width = w * 0.016f, join = StrokeJoin.Round)
        val facetColor = Color.White.copy(alpha = 0.24f)
        when (sides) {
            4 -> {
                drawLine(facetColor, Offset(0.50f * w, 0.08f * h), Offset(0.50f * w, 0.62f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.50f * w, 0.62f * h), Offset(0.94f * w, 0.86f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.50f * w, 0.62f * h), Offset(0.06f * w, 0.86f * h), facetStroke.width)
            }
            8 -> {
                val inner = polygon(listOf(0.50f to 0.05f, 0.76f to 0.50f, 0.50f to 0.95f, 0.24f to 0.50f))
                drawPath(inner, color = facetColor, style = facetStroke)
            }
            10 -> {
                drawLine(facetColor, Offset(0.09f * w, 0.38f * h), Offset(0.50f * w, 0.66f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.50f * w, 0.66f * h), Offset(0.91f * w, 0.38f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.50f * w, 0.66f * h), Offset(0.50f * w, 0.95f * h), facetStroke.width)
            }
            12 -> {
                val inner = polygon(listOf(0.50f to 0.23f, 0.75f to 0.41f, 0.65f to 0.71f, 0.35f to 0.71f, 0.25f to 0.41f))
                drawPath(inner, color = facetColor, style = facetStroke)
            }
            20 -> {
                val inner = polygon(listOf(0.50f to 0.21f, 0.78f to 0.68f, 0.22f to 0.68f))
                drawPath(inner, color = facetColor, style = facetStroke)
                drawLine(facetColor, Offset(0.50f * w, 0.05f * h), Offset(0.50f * w, 0.21f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.90f * w, 0.72f * h), Offset(0.78f * w, 0.68f * h), facetStroke.width)
                drawLine(facetColor, Offset(0.10f * w, 0.72f * h), Offset(0.22f * w, 0.68f * h), facetStroke.width)
            }
            else -> {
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
}
