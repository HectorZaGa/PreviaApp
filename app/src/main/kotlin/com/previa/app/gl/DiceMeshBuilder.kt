package com.previa.app.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DiceMesh(
    val vertexData: FloatArray, // interleaved: x, y, z, nx, ny, nz, u, v (8 floats per vertex)
    val vertexCount: Int,
    val faceNormals: List<FloatArray> // normal unitaria por cada cara (0..sides-1) -> valor (1..sides)
)

object DiceMeshBuilder {

    fun build(sides: Int): DiceMesh = when (sides) {
        4 -> buildTetrahedron()
        6 -> buildRoundedCube()
        8 -> buildOctahedron()
        10, 100 -> buildPentagonalTrapezohedron()
        12 -> buildDodecahedron()
        20 -> buildIcosahedron()
        else -> buildRoundedCube()
    }

    private fun atlasCell(index: Int, cols: Int, rows: Int): FloatArray {
        val c = index % cols
        val r = index / cols
        val padU = 0.02f / cols
        val padV = 0.02f / rows
        val u0 = c.toFloat() / cols + padU
        val u1 = (c + 1).toFloat() / cols - padU
        val v0 = r.toFloat() / rows + padV
        val v1 = (r + 1).toFloat() / rows - padV
        return floatArrayOf(u0, v0, u1, v1)
    }

    private fun addTri(
        out: MutableList<Float>,
        a: FloatArray, b: FloatArray, c: FloatArray,
        na: FloatArray, nb: FloatArray, nc: FloatArray,
        uva: Pair<Float, Float>, uvb: Pair<Float, Float>, uvc: Pair<Float, Float>
    ) {
        out.add(a[0]); out.add(a[1]); out.add(a[2]); out.add(na[0]); out.add(na[1]); out.add(na[2]); out.add(uva.first); out.add(uva.second)
        out.add(b[0]); out.add(b[1]); out.add(b[2]); out.add(nb[0]); out.add(nb[1]); out.add(nb[2]); out.add(uvb.first); out.add(uvb.second)
        out.add(c[0]); out.add(c[1]); out.add(c[2]); out.add(nc[0]); out.add(nc[1]); out.add(nc[2]); out.add(uvc.first); out.add(uvc.second)
    }

    private fun norm(v: FloatArray): FloatArray {
        val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-5f)
        return floatArrayOf(v[0] / len, v[1] / len, v[2] / len)
    }

    private fun cross(a: FloatArray, b: FloatArray): FloatArray = floatArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0]
    )

    private fun sub(a: FloatArray, b: FloatArray): FloatArray =
        floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])

    private fun faceNormal(a: FloatArray, b: FloatArray, c: FloatArray): FloatArray =
        norm(cross(sub(b, a), sub(c, a)))

    /**
     * Cubo d6 con bordes biselados/redondeados reales (estilo dado marfil de referencia).
     * 6 caras (atlas 3x2) + 12 biseles de arista + 8 esquinas.
     */
    private fun buildRoundedCube(): DiceMesh {
        val out = ArrayList<Float>(1600)
        val normals = ArrayList<FloatArray>(6)
        val inner = 0.78f
        val outer = 1.0f

        // 6 direcciones: Front(+Z), Back(-Z), Top(+Y), Bottom(-Y), Right(+X), Left(-X)
        // Valores opuestos suman 7: 1(+Z), 6(-Z), 2(+Y), 5(-Y), 3(+X), 4(-X)
        // Ordenado en faceNormals para que índice 0..5 corresponda a valores 1..6:
        data class CubeFaceDef(
            val valueIdx: Int,
            val n: FloatArray,
            val right: FloatArray,
            val up: FloatArray
        )

        val defs = listOf(
            CubeFaceDef(0, floatArrayOf(0f, 0f, 1f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f)),   // 1
            CubeFaceDef(1, floatArrayOf(0f, 1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f)),  // 2
            CubeFaceDef(2, floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f), floatArrayOf(0f, 1f, 0f)),  // 3
            CubeFaceDef(3, floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 1f, 0f)),  // 4
            CubeFaceDef(4, floatArrayOf(0f, -1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, 1f)),  // 5
            CubeFaceDef(5, floatArrayOf(0f, 0f, -1f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f))  // 6
        )

        fun pt(n: FloatArray, r: FloatArray, u: FloatArray, rx: Float, uy: Float, nz: Float): FloatArray =
            floatArrayOf(
                n[0] * nz + r[0] * rx + u[0] * uy,
                n[1] * nz + r[1] * rx + u[1] * uy,
                n[2] * nz + r[2] * rx + u[2] * uy
            )

        // Caras principales + biseles hacia afuera
        val bevelUv = atlasCell(0, 3, 2)
        val blankUv = bevelUv[0] + 0.02f to bevelUv[1] + 0.02f

        for (def in defs) {
            normals.add(def.n)
            val uv = atlasCell(def.valueIdx, 3, 2)
            val u0 = uv[0]; val v0 = uv[1]; val u1 = uv[2]; val v1 = uv[3]

            val tl = pt(def.n, def.right, def.up, -inner, inner, outer)
            val tr = pt(def.n, def.right, def.up, inner, inner, outer)
            val br = pt(def.n, def.right, def.up, inner, -inner, outer)
            val bl = pt(def.n, def.right, def.up, -inner, -inner, outer)

            // Cara plana principal
            addTri(out, tl, bl, br, def.n, def.n, def.n, u0 to v0, u0 to v1, u1 to v1)
            addTri(out, tl, br, tr, def.n, def.n, def.n, u0 to v0, u1 to v1, u1 to v0)

            // 4 tiras de bisel alrededor de la cara hacia las aristas redondeadas
            val mid = (inner + outer) * 0.5f
            val btl = pt(def.n, def.right, def.up, -mid, mid, (outer + inner) * 0.5f)
            val btr = pt(def.n, def.right, def.up, mid, mid, (outer + inner) * 0.5f)
            val bbr = pt(def.n, def.right, def.up, mid, -mid, (outer + inner) * 0.5f)
            val bbl = pt(def.n, def.right, def.up, -mid, -mid, (outer + inner) * 0.5f)

            val ntl = norm(btl); val ntr = norm(btr); val nbr = norm(bbr); val nbl = norm(bbl)

            // Top bevel
            addTri(out, btl, tl, tr, ntl, def.n, def.n, blankUv, blankUv, blankUv)
            addTri(out, btl, tr, btr, ntl, def.n, ntr, blankUv, blankUv, blankUv)
            // Right bevel
            addTri(out, tr, br, bbr, def.n, def.n, nbr, blankUv, blankUv, blankUv)
            addTri(out, tr, bbr, btr, def.n, nbr, ntr, blankUv, blankUv, blankUv)
            // Bottom bevel
            addTri(out, bl, bbl, bbr, def.n, nbl, nbr, blankUv, blankUv, blankUv)
            addTri(out, bl, bbr, br, def.n, nbr, def.n, blankUv, blankUv, blankUv)
            // Left bevel
            addTri(out, btl, bbl, bl, ntl, nbl, def.n, blankUv, blankUv, blankUv)
            addTri(out, btl, bl, tl, ntl, def.n, def.n, blankUv, blankUv, blankUv)
        }

        // 12 puentes de arista entre caras adyacentes + 8 esquinas
        val edgePairs = listOf(
            intArrayOf(1, 1, 1), intArrayOf(-1, 1, 1), intArrayOf(-1, -1, 1), intArrayOf(1, -1, 1),
            intArrayOf(1, 1, -1), intArrayOf(-1, 1, -1), intArrayOf(-1, -1, -1), intArrayOf(1, -1, -1)
        )
        // Triángulos de esquina suaves
        for (c in edgePairs) {
            val sx = c[0].toFloat(); val sy = c[1].toFloat(); val sz = c[2].toFloat()
            val px = floatArrayOf(sx * outer, sy * inner, sz * inner)
            val py = floatArrayOf(sx * inner, sy * outer, sz * inner)
            val pz = floatArrayOf(sx * inner, sy * inner, sz * outer)
            val n = norm(floatArrayOf(sx, sy, sz))
            val sign = sx * sy * sz
            if (sign > 0) {
                addTri(out, px, py, pz, norm(px), norm(py), norm(pz), blankUv, blankUv, blankUv)
            } else {
                addTri(out, px, pz, py, norm(px), norm(pz), norm(py), blankUv, blankUv, blankUv)
            }
        }

        // Puentes de arista (12 aristas)
        fun addEdgeStrip(a1: FloatArray, a2: FloatArray, b1: FloatArray, b2: FloatArray) {
            addTri(out, a1, a2, b2, norm(a1), norm(a2), norm(b2), blankUv, blankUv, blankUv)
            addTri(out, a1, b2, b1, norm(a1), norm(b2), norm(b1), blankUv, blankUv, blankUv)
        }
        for (s1 in listOf(-1f, 1f)) {
            for (s2 in listOf(-1f, 1f)) {
                // Aristas paralelas a X
                val xA1 = floatArrayOf(-inner, s1 * outer, s2 * inner)
                val xA2 = floatArrayOf(inner, s1 * outer, s2 * inner)
                val xB1 = floatArrayOf(-inner, s1 * inner, s2 * outer)
                val xB2 = floatArrayOf(inner, s1 * inner, s2 * outer)
                if (s1 * s2 > 0) addEdgeStrip(xA1, xA2, xB1, xB2) else addEdgeStrip(xB1, xB2, xA1, xA2)

                // Aristas paralelas a Y
                val yA1 = floatArrayOf(s1 * outer, -inner, s2 * inner)
                val yA2 = floatArrayOf(s1 * outer, inner, s2 * inner)
                val yB1 = floatArrayOf(s1 * inner, -inner, s2 * outer)
                val yB2 = floatArrayOf(s1 * inner, inner, s2 * outer)
                if (s1 * s2 < 0) addEdgeStrip(yA1, yA2, yB1, yB2) else addEdgeStrip(yB1, yB2, yA1, yA2)

                // Aristas paralelas a Z
                val zA1 = floatArrayOf(s1 * outer, s2 * inner, -inner)
                val zA2 = floatArrayOf(s1 * outer, s2 * inner, inner)
                val zB1 = floatArrayOf(s1 * inner, s2 * outer, -inner)
                val zB2 = floatArrayOf(s1 * inner, s2 * outer, inner)
                if (s1 * s2 > 0) addEdgeStrip(zA1, zA2, zB1, zB2) else addEdgeStrip(zB1, zB2, zA1, zA2)
            }
        }

        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

    private fun buildTetrahedron(): DiceMesh {
        val v = arrayOf(
            norm(floatArrayOf(1f, 1f, 1f)),
            norm(floatArrayOf(-1f, -1f, 1f)),
            norm(floatArrayOf(-1f, 1f, -1f)),
            norm(floatArrayOf(1f, -1f, -1f))
        ).map { floatArrayOf(it[0] * 1.25f, it[1] * 1.25f, it[2] * 1.25f) }.toTypedArray()

        val faces = arrayOf(
            intArrayOf(0, 2, 1),
            intArrayOf(0, 1, 3),
            intArrayOf(0, 3, 2),
            intArrayOf(1, 2, 3)
        )
        val out = ArrayList<Float>()
        val normals = ArrayList<FloatArray>(4)
        for (i in faces.indices) {
            val f = faces[i]
            val n = faceNormal(v[f[0]], v[f[1]], v[f[2]])
            normals.add(n)
            val uv = atlasCell(i, 2, 2)
            val cx = (uv[0] + uv[2]) * 0.5f
            addTri(out, v[f[0]], v[f[1]], v[f[2]], n, n, n, cx to uv[1], uv[0] to uv[3], uv[2] to uv[3])
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

    private fun buildOctahedron(): DiceMesh {
        val v = arrayOf(
            floatArrayOf(0f, 1.28f, 0f),
            floatArrayOf(0f, -1.28f, 0f),
            floatArrayOf(1.18f, 0f, 0f),
            floatArrayOf(0f, 0f, 1.18f),
            floatArrayOf(-1.18f, 0f, 0f),
            floatArrayOf(0f, 0f, -1.18f)
        )
        val faces = arrayOf(
            intArrayOf(0, 3, 2), intArrayOf(0, 4, 3), intArrayOf(0, 5, 4), intArrayOf(0, 2, 5),
            intArrayOf(1, 2, 3), intArrayOf(1, 3, 4), intArrayOf(1, 4, 5), intArrayOf(1, 5, 2)
        )
        val out = ArrayList<Float>()
        val normals = ArrayList<FloatArray>(8)
        for (i in faces.indices) {
            val f = faces[i]
            val n = faceNormal(v[f[0]], v[f[1]], v[f[2]])
            normals.add(n)
            val uv = atlasCell(i, 4, 2)
            val cx = (uv[0] + uv[2]) * 0.5f
            addTri(out, v[f[0]], v[f[1]], v[f[2]], n, n, n, cx to uv[1], uv[0] to uv[3], uv[2] to uv[3])
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

    /**
     * Trapezoedro pentagonal real (10 caras en forma de cometa, igual que d10 y d100 físicos).
     */
    private fun buildPentagonalTrapezohedron(): DiceMesh {
        val top = floatArrayOf(0f, 1.24f, 0f)
        val bot = floatArrayOf(0f, -1.24f, 0f)
        val r = 1.15f
        val h = 0.22f
        val ring = Array(10) { i ->
            val a = (2.0 * PI * i / 10.0).toFloat()
            val y = if (i % 2 == 0) h else -h
            floatArrayOf(cos(a) * r, y, sin(a) * r)
        }

        val out = ArrayList<Float>()
        val normals = ArrayList<FloatArray>(10)
        for (i in 0 until 10) {
            val uv = atlasCell(i, 5, 2)
            val uMid = (uv[0] + uv[2]) * 0.5f
            val vMid = (uv[1] + uv[3]) * 0.5f

            if (i % 2 == 0) {
                val pPrev = ring[(i + 9) % 10]
                val pCurr = ring[i]
                val pNext = ring[(i + 1) % 10]
                val n = faceNormal(top, pNext, pCurr)
                normals.add(n)
                addTri(out, top, pNext, pCurr, n, n, n, uMid to uv[1], uv[0] to vMid, uMid to uv[3])
                addTri(out, top, pCurr, pPrev, n, n, n, uMid to uv[1], uMid to uv[3], uv[2] to vMid)
            } else {
                val pPrev = ring[(i + 9) % 10]
                val pCurr = ring[i]
                val pNext = ring[(i + 1) % 10]
                val n = faceNormal(bot, pCurr, pNext)
                normals.add(n)
                addTri(out, bot, pCurr, pNext, n, n, n, uMid to uv[1], uMid to uv[3], uv[2] to vMid)
                addTri(out, bot, pPrev, pCurr, n, n, n, uMid to uv[1], uv[0] to vMid, uMid to uv[3])
            }
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

    private fun buildDodecahedron(): DiceMesh {
        val phi = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
        val invPhi = 1f / phi
        val raw = arrayOf(
            floatArrayOf(-1f, -1f, -1f), floatArrayOf(1f, -1f, -1f),
            floatArrayOf(1f, 1f, -1f), floatArrayOf(-1f, 1f, -1f),
            floatArrayOf(-1f, -1f, 1f), floatArrayOf(1f, -1f, 1f),
            floatArrayOf(1f, 1f, 1f), floatArrayOf(-1f, 1f, 1f),
            floatArrayOf(0f, -invPhi, -phi), floatArrayOf(0f, invPhi, -phi),
            floatArrayOf(0f, -invPhi, phi), floatArrayOf(0f, invPhi, phi),
            floatArrayOf(-invPhi, -phi, 0f), floatArrayOf(invPhi, -phi, 0f),
            floatArrayOf(invPhi, phi, 0f), floatArrayOf(-invPhi, phi, 0f),
            floatArrayOf(-phi, 0f, -invPhi), floatArrayOf(-phi, 0f, invPhi),
            floatArrayOf(phi, 0f, -invPhi), floatArrayOf(phi, 0f, invPhi)
        ).map { norm(it) }.map { floatArrayOf(it[0] * 1.18f, it[1] * 1.18f, it[2] * 1.18f) }.toTypedArray()

        val pentFaces = arrayOf(
            intArrayOf(4, 10, 11, 7, 17),
            intArrayOf(5, 19, 6, 11, 10),
            intArrayOf(7, 11, 6, 14, 15),
            intArrayOf(4, 17, 16, 0, 12),
            intArrayOf(4, 12, 13, 5, 10),
            intArrayOf(5, 13, 1, 18, 19),
            intArrayOf(6, 19, 18, 2, 14),
            intArrayOf(7, 15, 3, 16, 17),
            intArrayOf(0, 8, 9, 3, 16),
            intArrayOf(1, 13, 12, 0, 8),
            intArrayOf(2, 18, 1, 8, 9),
            intArrayOf(3, 9, 2, 14, 15)
        )

        val out = ArrayList<Float>()
        val normals = ArrayList<FloatArray>(12)
        for (i in pentFaces.indices) {
            val f = pentFaces[i]
            val c = floatArrayOf(
                (raw[f[0]][0] + raw[f[1]][0] + raw[f[2]][0] + raw[f[3]][0] + raw[f[4]][0]) / 5f,
                (raw[f[0]][1] + raw[f[1]][1] + raw[f[2]][1] + raw[f[3]][1] + raw[f[4]][1]) / 5f,
                (raw[f[0]][2] + raw[f[1]][2] + raw[f[2]][2] + raw[f[3]][2] + raw[f[4]][2]) / 5f
            )
            val n = norm(c)
            normals.add(n)
            val uv = atlasCell(i, 4, 3)
            val uC = (uv[0] + uv[2]) * 0.5f
            val vC = (uv[1] + uv[3]) * 0.5f
            val rx = (uv[2] - uv[0]) * 0.45f
            val ry = (uv[3] - uv[1]) * 0.45f

            for (k in 0 until 5) {
                val p1 = raw[f[k]]
                val p2 = raw[f[(k + 1) % 5]]
                val a1 = (2.0 * PI * k / 5.0 - PI / 2.0).toFloat()
                val a2 = (2.0 * PI * ((k + 1) % 5) / 5.0 - PI / 2.0).toFloat()
                val uv1 = (uC + cos(a1) * rx) to (vC + sin(a1) * ry)
                val uv2 = (uC + cos(a2) * rx) to (vC + sin(a2) * ry)
                val triN = faceNormal(c, p1, p2)
                val dot = triN[0] * n[0] + triN[1] * n[1] + triN[2] * n[2]
                if (dot >= 0f) {
                    addTri(out, c, p1, p2, n, n, n, uC to vC, uv1, uv2)
                } else {
                    addTri(out, c, p2, p1, n, n, n, uC to vC, uv2, uv1)
                }
            }
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

    private fun buildIcosahedron(): DiceMesh {
        val phi = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
        val v = arrayOf(
            floatArrayOf(-1f, phi, 0f), floatArrayOf(1f, phi, 0f),
            floatArrayOf(-1f, -phi, 0f), floatArrayOf(1f, -phi, 0f),
            floatArrayOf(0f, -1f, phi), floatArrayOf(0f, 1f, phi),
            floatArrayOf(0f, -1f, -phi), floatArrayOf(0f, 1f, -phi),
            floatArrayOf(phi, 0f, -1f), floatArrayOf(phi, 0f, 1f),
            floatArrayOf(-phi, 0f, -1f), floatArrayOf(-phi, 0f, 1f)
        ).map { norm(it) }.map { floatArrayOf(it[0] * 1.22f, it[1] * 1.22f, it[2] * 1.22f) }.toTypedArray()

        val faces = arrayOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
        )

        val out = ArrayList<Float>()
        val normals = ArrayList<FloatArray>(20)
        for (i in faces.indices) {
            val f = faces[i]
            val n = faceNormal(v[f[0]], v[f[1]], v[f[2]])
            normals.add(n)
            val uv = atlasCell(i, 5, 4)
            val cx = (uv[0] + uv[2]) * 0.5f
            addTri(out, v[f[0]], v[f[1]], v[f[2]], n, n, n, cx to uv[1], uv[0] to uv[3], uv[2] to uv[3])
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }
}
