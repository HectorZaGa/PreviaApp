package com.previa.app.gl

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class DiceMesh(
    val vertexData: FloatArray, // interleaved: x, y, z, nx, ny, nz, u, v (8 floats per vertex)
    val vertexCount: Int,
    val faceNormals: List<FloatArray>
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
        return floatArrayOf(
            c.toFloat() / cols + padU,
            r.toFloat() / rows + padV,
            (c + 1).toFloat() / cols - padU,
            (r + 1).toFloat() / rows - padV
        )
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

    private fun dot(a: FloatArray, b: FloatArray): Float =
        a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    private fun sub(a: FloatArray, b: FloatArray): FloatArray =
        floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])

    private fun faceNormal(a: FloatArray, b: FloatArray, c: FloatArray): FloatArray =
        norm(cross(sub(b, a), sub(c, a)))

    /**
     * Proyecta los vértices de cualquier cara plana en un sistema ortonormal (right, up) sobre la cara
     * para garantizar que el número en la textura quede siempre centrado y derecho.
     */
    private fun projectPolygonFace(
        out: MutableList<Float>,
        pts: List<FloatArray>,
        n: FloatArray,
        uvBounds: FloatArray,
        scaleFill: Float = 0.44f
    ) {
        val cx = pts.fold(0f) { acc, p -> acc + p[0] } / pts.size
        val cy = pts.fold(0f) { acc, p -> acc + p[1] } / pts.size
        val cz = pts.fold(0f) { acc, p -> acc + p[2] } / pts.size
        val center = floatArrayOf(cx, cy, cz)

        // Base ortonormal estable sobre la cara
        val refUp = if (abs(n[1]) > 0.92f) floatArrayOf(0f, 0f, -1f) else floatArrayOf(0f, 1f, 0f)
        val right = norm(cross(refUp, n))
        val up = norm(cross(n, right))

        var maxExtent = 0.001f
        val localCoords = pts.map { p ->
            val d = sub(p, center)
            val lx = dot(d, right)
            val ly = dot(d, up)
            maxExtent = maxOf(maxExtent, abs(lx), abs(ly))
            lx to ly
        }

        val u0 = uvBounds[0]; val v0 = uvBounds[1]; val u1 = uvBounds[2]; val v1 = uvBounds[3]
        val uMid = (u0 + u1) * 0.5f
        val vMid = (v0 + v1) * 0.5f
        val uSpan = (u1 - u0) * scaleFill / maxExtent
        val vSpan = (v1 - v0) * scaleFill / maxExtent

        val uvs = localCoords.map { (lx, ly) ->
            (uMid + lx * uSpan) to (vMid - ly * vSpan)
        }

        // Triangular en abanico desde el centro hacia afuera respetando winding CCW
        val uvCenter = uMid to vMid
        for (i in pts.indices) {
            val next = (i + 1) % pts.size
            val triN = faceNormal(center, pts[i], pts[next])
            if (dot(triN, n) >= 0f) {
                addTri(out, center, pts[i], pts[next], n, n, n, uvCenter, uvs[i], uvs[next])
            } else {
                addTri(out, center, pts[next], pts[i], n, n, n, uvCenter, uvs[next], uvs[i])
            }
        }
    }

    private fun buildRoundedCube(): DiceMesh {
        val out = ArrayList<Float>(1800)
        val normals = ArrayList<FloatArray>(6)
        val inner = 0.78f
        val outer = 1.0f

        data class CubeFaceDef(
            val valueIdx: Int,
            val n: FloatArray,
            val right: FloatArray,
            val up: FloatArray
        )

        val defs = listOf(
            CubeFaceDef(0, floatArrayOf(0f, 0f, 1f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f)),
            CubeFaceDef(1, floatArrayOf(0f, 1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f)),
            CubeFaceDef(2, floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f), floatArrayOf(0f, 1f, 0f)),
            CubeFaceDef(3, floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 1f, 0f)),
            CubeFaceDef(4, floatArrayOf(0f, -1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, 1f)),
            CubeFaceDef(5, floatArrayOf(0f, 0f, -1f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f))
        )

        fun pt(n: FloatArray, r: FloatArray, u: FloatArray, rx: Float, uy: Float, nz: Float): FloatArray =
            floatArrayOf(
                n[0] * nz + r[0] * rx + u[0] * uy,
                n[1] * nz + r[1] * rx + u[1] * uy,
                n[2] * nz + r[2] * rx + u[2] * uy
            )

        // Esquina limpia de celda 0 para biseles (sin tocar ningún pip ni número)
        val bevelCell = atlasCell(0, 3, 2)
        val blankUv = (bevelCell[0] + 0.01f) to (bevelCell[1] + 0.01f)

        for (def in defs) {
            normals.add(def.n)
            val uv = atlasCell(def.valueIdx, 3, 2)
            val u0 = uv[0]; val v0 = uv[1]; val u1 = uv[2]; val v1 = uv[3]

            val tl = pt(def.n, def.right, def.up, -inner, inner, outer)
            val tr = pt(def.n, def.right, def.up, inner, inner, outer)
            val br = pt(def.n, def.right, def.up, inner, -inner, outer)
            val bl = pt(def.n, def.right, def.up, -inner, -inner, outer)

            addTri(out, tl, bl, br, def.n, def.n, def.n, u0 to v0, u0 to v1, u1 to v1)
            addTri(out, tl, br, tr, def.n, def.n, def.n, u0 to v0, u1 to v1, u1 to v0)

            val mid = (inner + outer) * 0.5f
            val nzMid = (outer + inner) * 0.5f
            val btl = pt(def.n, def.right, def.up, -mid, mid, nzMid)
            val btr = pt(def.n, def.right, def.up, mid, mid, nzMid)
            val bbr = pt(def.n, def.right, def.up, mid, -mid, nzMid)
            val bbl = pt(def.n, def.right, def.up, -mid, -mid, nzMid)

            val ntl = norm(btl); val ntr = norm(btr); val nbr = norm(bbr); val nbl = norm(bbl)

            addTri(out, btl, tl, tr, ntl, def.n, def.n, blankUv, blankUv, blankUv)
            addTri(out, btl, tr, btr, ntl, def.n, ntr, blankUv, blankUv, blankUv)
            addTri(out, tr, br, bbr, def.n, def.n, nbr, blankUv, blankUv, blankUv)
            addTri(out, tr, bbr, btr, def.n, nbr, ntr, blankUv, blankUv, blankUv)
            addTri(out, bl, bbl, bbr, def.n, nbl, nbr, blankUv, blankUv, blankUv)
            addTri(out, bl, bbr, br, def.n, nbr, def.n, blankUv, blankUv, blankUv)
            addTri(out, btl, bbl, bl, ntl, nbl, def.n, blankUv, blankUv, blankUv)
            addTri(out, btl, bl, tl, ntl, def.n, def.n, blankUv, blankUv, blankUv)
        }

        val edgePairs = listOf(
            intArrayOf(1, 1, 1), intArrayOf(-1, 1, 1), intArrayOf(-1, -1, 1), intArrayOf(1, -1, 1),
            intArrayOf(1, 1, -1), intArrayOf(-1, 1, -1), intArrayOf(-1, -1, -1), intArrayOf(1, -1, -1)
        )
        for (c in edgePairs) {
            val sx = c[0].toFloat(); val sy = c[1].toFloat(); val sz = c[2].toFloat()
            val px = floatArrayOf(sx * outer, sy * inner, sz * inner)
            val py = floatArrayOf(sx * inner, sy * outer, sz * inner)
            val pz = floatArrayOf(sx * inner, sy * inner, sz * outer)
            if (sx * sy * sz > 0) {
                addTri(out, px, py, pz, norm(px), norm(py), norm(pz), blankUv, blankUv, blankUv)
            } else {
                addTri(out, px, pz, py, norm(px), norm(pz), norm(py), blankUv, blankUv, blankUv)
            }
        }

        fun addEdgeStrip(a1: FloatArray, a2: FloatArray, b1: FloatArray, b2: FloatArray) {
            addTri(out, a1, a2, b2, norm(a1), norm(a2), norm(b2), blankUv, blankUv, blankUv)
            addTri(out, a1, b2, b1, norm(a1), norm(b2), norm(b1), blankUv, blankUv, blankUv)
        }
        for (s1 in listOf(-1f, 1f)) {
            for (s2 in listOf(-1f, 1f)) {
                val xA1 = floatArrayOf(-inner, s1 * outer, s2 * inner)
                val xA2 = floatArrayOf(inner, s1 * outer, s2 * inner)
                val xB1 = floatArrayOf(-inner, s1 * inner, s2 * outer)
                val xB2 = floatArrayOf(inner, s1 * inner, s2 * outer)
                if (s1 * s2 > 0) addEdgeStrip(xA1, xA2, xB1, xB2) else addEdgeStrip(xB1, xB2, xA1, xA2)

                val yA1 = floatArrayOf(s1 * outer, -inner, s2 * inner)
                val yA2 = floatArrayOf(s1 * outer, inner, s2 * inner)
                val yB1 = floatArrayOf(s1 * inner, -inner, s2 * outer)
                val yB2 = floatArrayOf(s1 * inner, inner, s2 * outer)
                if (s1 * s2 < 0) addEdgeStrip(yA1, yA2, yB1, yB2) else addEdgeStrip(yB1, yB2, yA1, yA2)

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
            val pts = listOf(v[f[0]], v[f[1]], v[f[2]])
            val n = faceNormal(pts[0], pts[1], pts[2])
            normals.add(n)
            projectPolygonFace(out, pts, n, atlasCell(i, 2, 2), scaleFill = 0.36f)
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
            val pts = listOf(v[f[0]], v[f[1]], v[f[2]])
            val n = faceNormal(pts[0], pts[1], pts[2])
            normals.add(n)
            projectPolygonFace(out, pts, n, atlasCell(i, 4, 2), scaleFill = 0.38f)
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }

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
            val pPrev = ring[(i + 9) % 10]
            val pCurr = ring[i]
            val pNext = ring[(i + 1) % 10]
            val pts = if (i % 2 == 0) {
                listOf(top, pNext, pCurr, pPrev)
            } else {
                listOf(bot, pPrev, pCurr, pNext)
            }
            val n = faceNormal(pts[0], pts[1], pts[2])
            normals.add(n)
            projectPolygonFace(out, pts, n, atlasCell(i, 5, 2), scaleFill = 0.40f)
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
            val pts = f.map { raw[it] }
            val c = floatArrayOf(
                pts.fold(0f) { a, p -> a + p[0] } / 5f,
                pts.fold(0f) { a, p -> a + p[1] } / 5f,
                pts.fold(0f) { a, p -> a + p[2] } / 5f
            )
            val n = norm(c)
            normals.add(n)
            projectPolygonFace(out, pts, n, atlasCell(i, 4, 3), scaleFill = 0.42f)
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
            val pts = listOf(v[f[0]], v[f[1]], v[f[2]])
            val n = faceNormal(pts[0], pts[1], pts[2])
            normals.add(n)
            projectPolygonFace(out, pts, n, atlasCell(i, 5, 4), scaleFill = 0.38f)
        }
        return DiceMesh(out.toFloatArray(), out.size / 8, normals)
    }
}
