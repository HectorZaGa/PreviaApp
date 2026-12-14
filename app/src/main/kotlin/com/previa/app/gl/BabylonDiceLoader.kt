package com.previa.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import com.previa.app.data.DiceType
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.sqrt

data class LoadedDieMesh(
    val vertexData: FloatArray, // x,y,z, nx,ny,nz, tx,ty,tz, u,v (11 floats per vertex)
    val vertexCount: Int,
    val faceNormalsByValue: Map<Int, FloatArray> // valor real (ej. 1..6, 0..9, 0..90) -> normal en espacio OpenGL
)

object BabylonDiceLoader {

    private var cachedSmoothJson: JSONObject? = null
    private var cachedPipJson: JSONObject? = null
    private val meshCache = HashMap<String, LoadedDieMesh>()

    private fun loadJson(context: Context, assetName: String): JSONObject {
        val text = context.assets.open("dice/$assetName").bufferedReader().use { it.readText() }
        return JSONObject(text)
    }

    @Synchronized
    fun getMesh(context: Context, type: DiceType, dieIndex: Int = 0): LoadedDieMesh {
        val meshKey = when (type) {
            DiceType.D6_PIPS -> "pip"
            DiceType.D4 -> "d4"
            DiceType.D6_NUM -> "d6"
            DiceType.D8 -> "d8"
            DiceType.D10 -> "d10"
            DiceType.D12 -> "d12"
            DiceType.D20 -> "d20"
            DiceType.D100 -> if (dieIndex == 0) "d100" else "d10"
        }

        meshCache[meshKey]?.let { return it }

        val root = if (meshKey == "pip") {
            cachedPipJson ?: loadJson(context, "smooth_pip.json").also { cachedPipJson = it }
        } else {
            cachedSmoothJson ?: loadJson(context, "smoothDice.json").also { cachedSmoothJson = it }
        }

        val meshesArr = root.getJSONArray("meshes")
        val visualObj = findMeshByName(meshesArr, meshKey)
            ?: error("Mesh '$meshKey' no encontrado en assets/dice")
        val colliderObj = findMeshByName(meshesArr, "${meshKey}_collider")
            ?: error("Collider '${meshKey}_collider' no encontrado en assets/dice")

        val faceMapRoot = root.getJSONObject("colliderFaceMap")
        val faceMapObj = faceMapRoot.getJSONObject(meshKey)

        val loaded = buildLoadedMesh(visualObj, colliderObj, faceMapObj)
        meshCache[meshKey] = loaded
        return loaded
    }

    fun loadTexturePack(context: Context, type: DiceType): Triple<Bitmap, Bitmap, Bitmap?> {
        return if (type == DiceType.D6_PIPS) {
            // Estilo smooth-pip sobre marfil/blanco luminoso (con puntos oscuros grabados)
            val overlay = context.assets.open("dice/pip_diffuse_dark.png").use {
                BitmapFactory.decodeStream(it)
            }
            val diffuse = Bitmap.createBitmap(overlay.width, overlay.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(diffuse)
            canvas.drawColor(Color.parseColor("#F5F1E8"))
            canvas.drawBitmap(overlay, 0f, 0f, null)
            overlay.recycle()

            val normal = context.assets.open("dice/pip_normal.png").use {
                BitmapFactory.decodeStream(it)
            }
            Triple(diffuse, normal, null)
        } else {
            // Estilo Dice of Rolling (textura mármol + normal map + specular map)
            val diffuse = context.assets.open("dice/dor_diffuse.jpg").use {
                BitmapFactory.decodeStream(it)
            }
            val normal = context.assets.open("dice/dor_normal.png").use {
                BitmapFactory.decodeStream(it)
            }
            val specular = context.assets.open("dice/dor_specular.jpg").use {
                BitmapFactory.decodeStream(it)
            }
            Triple(diffuse, normal, specular)
        }
    }

    private fun findMeshByName(arr: JSONArray, name: String): JSONObject? {
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name") == name) return obj
        }
        return null
    }

    private fun buildLoadedMesh(
        visual: JSONObject,
        collider: JSONObject,
        faceMap: JSONObject
    ): LoadedDieMesh {
        val posArr = visual.getJSONArray("positions")
        val normArr = visual.getJSONArray("normals")
        val uvArr = visual.getJSONArray("uvs")
        val idxArr = visual.getJSONArray("indices")

        val vertCountRaw = posArr.length() / 3
        val px = FloatArray(vertCountRaw)
        val py = FloatArray(vertCountRaw)
        val pz = FloatArray(vertCountRaw)
        val nx = FloatArray(vertCountRaw)
        val ny = FloatArray(vertCountRaw)
        val nz = FloatArray(vertCountRaw)
        val uu = FloatArray(vertCountRaw)
        val vv = FloatArray(vertCountRaw)

        var maxRadius = 0.0001f
        for (i in 0 until vertCountRaw) {
            val x = posArr.getDouble(i * 3).toFloat()
            val y = posArr.getDouble(i * 3 + 1).toFloat()
            // Negamos Z para convertir sistema left-handed (BabylonJS) -> right-handed (OpenGL ES)
            val z = -posArr.getDouble(i * 3 + 2).toFloat()
            px[i] = x; py[i] = y; pz[i] = z
            val r = sqrt(x * x + y * y + z * z)
            if (r > maxRadius) maxRadius = r

            nx[i] = normArr.getDouble(i * 3).toFloat()
            ny[i] = normArr.getDouble(i * 3 + 1).toFloat()
            nz[i] = -normArr.getDouble(i * 3 + 2).toFloat()

            uu[i] = uvArr.getDouble(i * 2).toFloat()
            vv[i] = 1.0f - uvArr.getDouble(i * 2 + 1).toFloat()
        }

        // Normalizar tamaño a radio ~1.0f
        val invScale = 1.0f / maxRadius
        for (i in 0 until vertCountRaw) {
            px[i] *= invScale
            py[i] *= invScale
            pz[i] *= invScale
        }

        // Acumular tangentes por vértice para normal mapping preciso
        val tx = FloatArray(vertCountRaw)
        val ty = FloatArray(vertCountRaw)
        val tz = FloatArray(vertCountRaw)

        val triCount = idxArr.length() / 3
        for (t in 0 until triCount) {
            val i0 = idxArr.getInt(t * 3)
            val i1 = idxArr.getInt(t * 3 + 1)
            val i2 = idxArr.getInt(t * 3 + 2)

            val dx1 = px[i1] - px[i0]; val dy1 = py[i1] - py[i0]; val dz1 = pz[i1] - pz[i0]
            val dx2 = px[i2] - px[i0]; val dy2 = py[i2] - py[i0]; val dz2 = pz[i2] - pz[i0]

            val du1 = uu[i1] - uu[i0]; val dv1 = vv[i1] - vv[i0]
            val du2 = uu[i2] - uu[i0]; val dv2 = vv[i2] - vv[i0]

            val det = du1 * dv2 - du2 * dv1
            val invDet = if (kotlin.math.abs(det) > 1e-7f) 1f / det else 0f

            val tanX = (dv2 * dx1 - dv1 * dx2) * invDet
            val tanY = (dv2 * dy1 - dv1 * dy2) * invDet
            val tanZ = (dv2 * dz1 - dv1 * dz2) * invDet

            tx[i0] += tanX; ty[i0] += tanY; tz[i0] += tanZ
            tx[i1] += tanX; ty[i1] += tanY; tz[i1] += tanZ
            tx[i2] += tanX; ty[i2] += tanY; tz[i2] += tanZ
        }

        // Expandir en buffer no-indexado para glDrawArrays (11 floats por vértice)
        val out = FloatArray(idxArr.length() * 11)
        var ptr = 0
        for (k in 0 until idxArr.length()) {
            val idx = idxArr.getInt(k)
            val nLen = sqrt(nx[idx] * nx[idx] + ny[idx] * ny[idx] + nz[idx] * nz[idx]).coerceAtLeast(1e-5f)
            val nnx = nx[idx] / nLen; val nny = ny[idx] / nLen; val nnz = nz[idx] / nLen

            // Ortogonalizar Gram-Schmidt tangente respecto a la normal
            var ttx = tx[idx]; var tty = ty[idx]; var ttz = tz[idx]
            val dotNT = nnx * ttx + nny * tty + nnz * ttz
            ttx -= nnx * dotNT; tty -= nny * dotNT; ttz -= nnz * dotNT
            val tLen = sqrt(ttx * ttx + tty * tty + ttz * ttz)
            if (tLen > 1e-5f) {
                ttx /= tLen; tty /= tLen; ttz /= tLen
            } else {
                // Fallback estable si algún vértice tiene UVs degeneradas
                ttx = 1f; tty = 0f; ttz = 0f
            }

            out[ptr++] = px[idx]
            out[ptr++] = py[idx]
            out[ptr++] = pz[idx]
            out[ptr++] = nnx
            out[ptr++] = nny
            out[ptr++] = nnz
            out[ptr++] = ttx
            out[ptr++] = tty
            out[ptr++] = ttz
            out[ptr++] = uu[idx]
            out[ptr++] = vv[idx]
        }

        // Calcular normal promedio por valor usando el collider + colliderFaceMap
        val colPos = collider.getJSONArray("positions")
        val colIdx = collider.getJSONArray("indices")
        val colTris = colIdx.length() / 3
        val normalAccum = HashMap<Int, FloatArray>()

        for (t in 0 until colTris) {
            val valStr = faceMap.optString(t.toString(), "")
            val faceVal = valStr.toIntOrNull() ?: continue

            val i0 = colIdx.getInt(t * 3)
            val i1 = colIdx.getInt(t * 3 + 1)
            val i2 = colIdx.getInt(t * 3 + 2)

            val p0x = colPos.getDouble(i0 * 3).toFloat()
            val p0y = colPos.getDouble(i0 * 3 + 1).toFloat()
            val p0z = -colPos.getDouble(i0 * 3 + 2).toFloat()

            val p1x = colPos.getDouble(i1 * 3).toFloat()
            val p1y = colPos.getDouble(i1 * 3 + 1).toFloat()
            val p1z = -colPos.getDouble(i1 * 3 + 2).toFloat()

            val p2x = colPos.getDouble(i2 * 3).toFloat()
            val p2y = colPos.getDouble(i2 * 3 + 1).toFloat()
            val p2z = -colPos.getDouble(i2 * 3 + 2).toFloat()

            val ax = p1x - p0x; val ay = p1y - p0y; val az = p1z - p0z
            val bx = p2x - p0x; val by = p2y - p0y; val bz = p2z - p0z

            val fnx = ay * bz - az * by
            val fny = az * bx - ax * bz
            val fnz = ax * by - ay * bx
            val fLen = sqrt(fnx * fnx + fny * fny + fnz * fnz).coerceAtLeast(1e-6f)

            val acc = normalAccum.getOrPut(faceVal) { floatArrayOf(0f, 0f, 0f) }
            acc[0] += fnx / fLen
            acc[1] += fny / fLen
            acc[2] += fnz / fLen
        }

        val normalizedFaces = normalAccum.mapValues { (_, v) ->
            val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-5f)
            floatArrayOf(v[0] / len, v[1] / len, v[2] / len)
        }

        return LoadedDieMesh(
            vertexData = out,
            vertexCount = idxArr.length(),
            faceNormalsByValue = normalizedFaces
        )
    }
}
