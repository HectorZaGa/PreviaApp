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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val CUBE_VERTICES = arrayOf(
    floatArrayOf(-1f, -1f, 1f),
    floatArrayOf(1f, -1f, 1f),
    floatArrayOf(1f, 1f, 1f),
    floatArrayOf(-1f, 1f, 1f),
    floatArrayOf(-1f, -1f, -1f),
    floatArrayOf(1f, -1f, -1f),
    floatArrayOf(1f, 1f, -1f),
    floatArrayOf(-1f, 1f, -1f)
)

private val CUBE_FACES = arrayOf(
    intArrayOf(0, 1, 2, 3), // Front
    intArrayOf(5, 4, 7, 6), // Back
    intArrayOf(4, 5, 1, 0), // Top
    intArrayOf(3, 2, 6, 7), // Bottom
    intArrayOf(4, 0, 3, 7), // Left
    intArrayOf(1, 5, 6, 2)  // Right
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

private class PolyMesh3D(
    val vertices: Array<FloatArray>,
    val faces: Array<IntArray>
)

private fun normalizeVertex(x: Float, y: Float, z: Float): FloatArray {
    val len = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
    return floatArrayOf(x / len * 1.28f, y / len * 1.28f, z / len * 1.28f)
}

private val MESH_D4: PolyMesh3D by lazy {
    val v = arrayOf(
        normalizeVertex(1f, 1f, 1f),
        normalizeVertex(-1f, -1f, 1f),
        normalizeVertex(-1f, 1f, -1f),
        normalizeVertex(1f, -1f, -1f)
    )
    // Caras orientadas hacia afuera
    val f = arrayOf(
        intArrayOf(0, 2, 1),
        intArrayOf(0, 1, 3),
        intArrayOf(0, 3, 2),
        intArrayOf(1, 2, 3)
    )
    PolyMesh3D(v, f)
}

private val MESH_D8: PolyMesh3D by lazy {
    val v = arrayOf(
        floatArrayOf(0f, -1.32f, 0f), // 0 top
        floatArrayOf(0f, 1.32f, 0f),  // 1 bottom
        floatArrayOf(1.22f, 0f, 0f),  // 2 right
        floatArrayOf(0f, 0f, 1.22f),  // 3 front
        floatArrayOf(-1.22f, 0f, 0f), // 4 left
        floatArrayOf(0f, 0f, -1.22f)  // 5 back
    )
    val f = arrayOf(
        intArrayOf(0, 2, 3),
        intArrayOf(0, 3, 4),
        intArrayOf(0, 4, 5),
        intArrayOf(0, 5, 2),
        intArrayOf(1, 3, 2),
        intArrayOf(1, 4, 3),
        intArrayOf(1, 5, 4),
        intArrayOf(1, 2, 5)
    )
    PolyMesh3D(v, f)
}

private fun buildBipyramidMesh(sidesCount: Int): PolyMesh3D {
    val verts = Array(sidesCount + 2) { FloatArray(3) }
    verts[0] = floatArrayOf(0f, -1.30f, 0f) // Top pole
    verts[1] = floatArrayOf(0f, 1.30f, 0f)  // Bottom pole
    for (i in 0 until sidesCount) {
        val angle = (2.0 * PI * i / sidesCount).toFloat()
        verts[i + 2] = floatArrayOf(cos(angle) * 1.20f, 0f, sin(angle) * 1.20f)
    }
    val faces = Array(sidesCount * 2) { IntArray(3) }
    for (i in 0 until sidesCount) {
        val curr = i + 2
        val next = ((i + 1) % sidesCount) + 2
        faces[i * 2] = intArrayOf(0, next, curr)
        faces[i * 2 + 1] = intArrayOf(1, curr, next)
    }
    return PolyMesh3D(verts, faces)
}

private val MESH_D10: PolyMesh3D by lazy { buildBipyramidMesh(5) }
private val MESH_D12: PolyMesh3D by lazy { buildBipyramidMesh(6) }
private val MESH_D100: PolyMesh3D by lazy { buildBipyramidMesh(8) }

private val MESH_D20: PolyMesh3D by lazy {
    val phi = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
    val v = arrayOf(
        normalizeVertex(-1f, phi, 0f), normalizeVertex(1f, phi, 0f),
        normalizeVertex(-1f, -phi, 0f), normalizeVertex(1f, -phi, 0f),
        normalizeVertex(0f, -1f, phi), normalizeVertex(0f, 1f, phi),
        normalizeVertex(0f, -1f, -phi), normalizeVertex(0f, 1f, -phi),
        normalizeVertex(phi, 0f, -1f), normalizeVertex(phi, 0f, 1f),
        normalizeVertex(-phi, 0f, -1f), normalizeVertex(-phi, 0f, 1f)
    )
    val f = arrayOf(
        intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
        intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
        intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
        intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
    )
    PolyMesh3D(v, f)
}

private fun meshForSides(sides: Int): PolyMesh3D = when (sides) {
    4 -> MESH_D4
    8 -> MESH_D8
    10 -> MESH_D10
    12 -> MESH_D12
    20 -> MESH_D20
    else -> MESH_D100
}

/**
 * Dado 3D realista en Jetpack Compose:
 * - Proyección 3D real con todas las caras visibles, culling, Z-sorting e iluminación direccional.
 * - d6: cubo 3D biselado con todas sus caras, puntos hundidos con brillo y profundidad.
 * - d4..d100: mallas poliédricas 3D reales (tetraedro, octaedro, bipirámides, icosaedro).
 * - Sombra dinámica sobre la "mesa" debajo del dado.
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
    Box(
        modifier = modifier.size(size + 30.dp),
        contentAlignment = Alignment.Center
    ) {
        // 1) Sombra realista proyectada sobre la mesa
        val shadowScale = (1f - liftFactor * 0.42f).coerceIn(0.42f, 1.12f)
        val shadowAlpha = (0.64f - liftFactor * 0.38f).coerceIn(0.14f, 0.68f)
        Canvas(
            modifier = Modifier
                .size(width = size * 1.02f, height = size * 0.36f)
                .offset {
                    IntOffset(
                        x = (throwOffsetX * 0.85f).toInt(),
                        y = (with(this) { (size * 0.45f).toPx() } + throwOffsetY * 0.25f).toInt()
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
                        Color.Black.copy(alpha = shadowAlpha * 0.48f),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    radius = this.size.width * 0.52f
                )
            )
        }

        // 2) Cuerpo 3D proyectado
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationX = throwOffsetX
                    translationY = throwOffsetY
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
                Projected3DPolyhedronCanvas(
                    mesh = meshForSides(sides),
                    rotXDeg = rotXDeg,
                    rotYDeg = rotYDeg,
                    rotZDeg = rotZDeg,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )

                val valueSize = when {
                    size <= 104.dp && value >= 100 -> 22.sp
                    size <= 104.dp -> 28.sp
                    value >= 100 -> 28.sp
                    else -> 36.sp
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                        color = Color.White.copy(alpha = 0.88f)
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
    val faceValues = remember(frontValue) {
        val back = 7 - frontValue
        val others = (1..6).filter { it != frontValue && it != back }
        intArrayOf(frontValue, back, others[0], others[3], others[1], others[2])
    }

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val half = size.minDimension * 0.33f
        val focal = 4.3f

        val rx = rotXDeg * (PI.toFloat() / 180f)
        val ry = rotYDeg * (PI.toFloat() / 180f)
        val rz = rotZDeg * (PI.toFloat() / 180f)

        val cosX = cos(rx); val sinX = sin(rx)
        val cosY = cos(ry); val sinY = sin(ry)
        val cosZ = cos(rz); val sinZ = sin(rz)

        val rotated3D = Array(8) { FloatArray(3) }
        val projected2D = Array(8) { Offset.Zero }

        for (i in 0 until 8) {
            val vx = CUBE_VERTICES[i][0]
            val vy = CUBE_VERTICES[i][1]
            val vz = CUBE_VERTICES[i][2]

            val y1 = vy * cosX - vz * sinX
            val z1 = vy * sinX + vz * cosX
            val x2 = vx * cosY + z1 * sinY
            val z2 = -vx * sinY + z1 * cosY
            val x3 = x2 * cosZ - y1 * sinZ
            val y3 = x2 * sinZ + y1 * cosZ

            rotated3D[i][0] = x3
            rotated3D[i][1] = y3
            rotated3D[i][2] = z2

            val persp = focal / (focal - z2)
            projected2D[i] = Offset(cx + x3 * half * persp, cy + y3 * half * persp)
        }

        val visibleFaces = ArrayList<Pair<Int, Float>>(3)
        for (f in 0 until 6) {
            val idx = CUBE_FACES[f]
            val p0 = projected2D[idx[0]]
            val p1 = projected2D[idx[1]]
            val p2 = projected2D[idx[2]]
            val cross = (p1.x - p0.x) * (p2.y - p0.y) - (p1.y - p0.y) * (p2.x - p0.x)
            if (cross > 0f) {
                val avgZ = (rotated3D[idx[0]][2] + rotated3D[idx[1]][2] +
                    rotated3D[idx[2]][2] + rotated3D[idx[3]][2]) * 0.25f
                visibleFaces.add(f to avgZ)
            }
        }
        visibleFaces.sortBy { it.second }

        val path = Path()
        val innerPath = Path()
        val lightX = -0.38f
        val lightY = -0.58f
        val lightZ = 0.72f

        for ((faceIdx, _) in visibleFaces) {
            val idx = CUBE_FACES[faceIdx]
            val p0 = projected2D[idx[0]]
            val p1 = projected2D[idx[1]]
            val p2 = projected2D[idx[2]]
            val p3 = projected2D[idx[3]]

            val ax = rotated3D[idx[1]][0] - rotated3D[idx[0]][0]
            val ay = rotated3D[idx[1]][1] - rotated3D[idx[0]][1]
            val az = rotated3D[idx[1]][2] - rotated3D[idx[0]][2]
            val bx = rotated3D[idx[2]][0] - rotated3D[idx[0]][0]
            val by = rotated3D[idx[2]][1] - rotated3D[idx[0]][1]
            val bz = rotated3D[idx[2]][2] - rotated3D[idx[0]][2]

            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
            nx /= len; ny /= len; nz /= len

            val lightDot = ((nx * lightX + ny * lightY + nz * lightZ) * 0.5f + 0.5f).coerceIn(0.14f, 1f)

            path.reset()
            path.moveTo(p0.x, p0.y)
            path.lineTo(p1.x, p1.y)
            path.lineTo(p2.x, p2.y)
            path.lineTo(p3.x, p3.y)
            path.close()

            val faceColor = Color(
                red = (0.12f + 0.28f * lightDot + accentColor.red * 0.10f).coerceIn(0f, 1f),
                green = (0.12f + 0.28f * lightDot + accentColor.green * 0.10f).coerceIn(0f, 1f),
                blue = (0.16f + 0.30f * lightDot + accentColor.blue * 0.12f).coerceIn(0f, 1f),
                alpha = 0.98f
            )
            drawPath(path, color = faceColor)

            // Bisel interno sutil para simular bordes redondeados de dado físico
            val faceCenter = Offset((p0.x + p1.x + p2.x + p3.x) * 0.25f, (p0.y + p1.y + p2.y + p3.y) * 0.25f)
            val inset = 0.88f
            fun insetPt(p: Offset) = Offset(
                faceCenter.x + (p.x - faceCenter.x) * inset,
                faceCenter.y + (p.y - faceCenter.y) * inset
            )
            val ip0 = insetPt(p0); val ip1 = insetPt(p1); val ip2 = insetPt(p2); val ip3 = insetPt(p3)
            innerPath.reset()
            innerPath.moveTo(ip0.x, ip0.y)
            innerPath.lineTo(ip1.x, ip1.y)
            innerPath.lineTo(ip2.x, ip2.y)
            innerPath.lineTo(ip3.x, ip3.y)
            innerPath.close()

            drawPath(
                innerPath,
                color = Color.White.copy(alpha = 0.06f * lightDot)
            )
            drawPath(
                path,
                color = Color.White.copy(alpha = 0.26f + 0.34f * lightDot),
                style = Stroke(width = size.minDimension * 0.022f, join = StrokeJoin.Round)
            )

            // Pips con efecto hundido 3D (sombra oscura superior + brillo blanco inferior)
            val pips = D6_UV_PIPS[faceValues[faceIdx]].orEmpty()
            val pipRadius = (size.minDimension * 0.050f * (0.65f + 0.35f * nz)).coerceAtLeast(2f)
            for ((u, v) in pips) {
                val topX = p0.x + (p1.x - p0.x) * u
                val topY = p0.y + (p1.y - p0.y) * u
                val botX = p3.x + (p2.x - p3.x) * u
                val botY = p3.y + (p2.y - p3.y) * u
                val pipPos = Offset(topX + (botX - topX) * v, topY + (botY - topY) * v)

                // Cavidad oscura
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = pipRadius * 1.18f,
                    center = Offset(pipPos.x - 0.8f, pipPos.y - 0.8f)
                )
                // Punto blanco brillante
                drawCircle(
                    color = Color.White.copy(alpha = (0.72f + 0.28f * lightDot).coerceIn(0f, 1f)),
                    radius = pipRadius * 0.92f,
                    center = pipPos
                )
            }
        }
    }
}

@Composable
private fun Projected3DPolyhedronCanvas(
    mesh: PolyMesh3D,
    rotXDeg: Float,
    rotYDeg: Float,
    rotZDeg: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val half = size.minDimension * 0.32f
        val focal = 4.6f

        val rx = rotXDeg * (PI.toFloat() / 180f)
        val ry = rotYDeg * (PI.toFloat() / 180f)
        val rz = rotZDeg * (PI.toFloat() / 180f)

        val cosX = cos(rx); val sinX = sin(rx)
        val cosY = cos(ry); val sinY = sin(ry)
        val cosZ = cos(rz); val sinZ = sin(rz)

        val vCount = mesh.vertices.size
        val rotated3D = Array(vCount) { FloatArray(3) }
        val projected2D = Array(vCount) { Offset.Zero }

        for (i in 0 until vCount) {
            val vx = mesh.vertices[i][0]
            val vy = mesh.vertices[i][1]
            val vz = mesh.vertices[i][2]

            val y1 = vy * cosX - vz * sinX
            val z1 = vy * sinX + vz * cosX
            val x2 = vx * cosY + z1 * sinY
            val z2 = -vx * sinY + z1 * cosY
            val x3 = x2 * cosZ - y1 * sinZ
            val y3 = x2 * sinZ + y1 * cosZ

            rotated3D[i][0] = x3
            rotated3D[i][1] = y3
            rotated3D[i][2] = z2

            val persp = focal / (focal - z2)
            projected2D[i] = Offset(cx + x3 * half * persp, cy + y3 * half * persp)
        }

        val visibleFaces = ArrayList<Pair<Int, Float>>(mesh.faces.size)
        for (f in mesh.faces.indices) {
            val idx = mesh.faces[f]
            val p0 = projected2D[idx[0]]
            val p1 = projected2D[idx[1]]
            val p2 = projected2D[idx[2]]
            val cross = (p1.x - p0.x) * (p2.y - p0.y) - (p1.y - p0.y) * (p2.x - p0.x)
            if (cross > 0f) {
                var sumZ = 0f
                for (vi in idx) sumZ += rotated3D[vi][2]
                visibleFaces.add(f to (sumZ / idx.size))
            }
        }
        visibleFaces.sortBy { it.second }

        val path = Path()
        val lightX = -0.38f
        val lightY = -0.58f
        val lightZ = 0.72f

        for ((faceIdx, _) in visibleFaces) {
            val idx = mesh.faces[faceIdx]
            val ax = rotated3D[idx[1]][0] - rotated3D[idx[0]][0]
            val ay = rotated3D[idx[1]][1] - rotated3D[idx[0]][1]
            val az = rotated3D[idx[1]][2] - rotated3D[idx[0]][2]
            val bx = rotated3D[idx[2]][0] - rotated3D[idx[0]][0]
            val by = rotated3D[idx[2]][1] - rotated3D[idx[0]][1]
            val bz = rotated3D[idx[2]][2] - rotated3D[idx[0]][2]

            var nx = ay * bz - az * by
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
            nx /= len; ny /= len; nz /= len

            val lightDot = ((nx * lightX + ny * lightY + nz * lightZ) * 0.5f + 0.5f).coerceIn(0.14f, 1f)

            path.reset()
            idx.forEachIndexed { k, vi ->
                val pt = projected2D[vi]
                if (k == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()

            val faceColor = Color(
                red = (0.11f + 0.28f * lightDot + accentColor.red * 0.14f).coerceIn(0f, 1f),
                green = (0.11f + 0.28f * lightDot + accentColor.green * 0.14f).coerceIn(0f, 1f),
                blue = (0.15f + 0.30f * lightDot + accentColor.blue * 0.16f).coerceIn(0f, 1f),
                alpha = 0.96f
            )

            drawPath(path, color = faceColor)
            drawPath(
                path,
                color = Color.White.copy(alpha = 0.22f + 0.36f * lightDot),
                style = Stroke(width = size.minDimension * 0.018f, join = StrokeJoin.Round)
            )
        }
    }
}
