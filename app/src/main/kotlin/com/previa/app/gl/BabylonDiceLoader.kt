package com.previa.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import com.previa.app.data.DiceSurfaceStyle
import com.previa.app.data.DiceType
import com.previa.app.data.MarblePattern
import com.previa.app.data.ResolvedDieAppearance
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sqrt

data class LoadedDieMesh(
    val vertexData: FloatArray, // x,y,z, nx,ny,nz, tx,ty,tz,tw, u,v (12 floats per vertex)
    val vertexCount: Int,
    val faceNormalsByValue: Map<Int, FloatArray>
)

object BabylonDiceLoader {

    private var cachedSmoothJson: JSONObject? = null
    private var cachedPipJson: JSONObject? = null
    private val meshCache = HashMap<String, LoadedDieMesh>()
    private val marbleSwatchCache = HashMap<MarblePattern, Bitmap>()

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

    /**
     * Genera textura difusa nítida a 1024x1024 (sólida o marmolada en escala de grises tintada),
     * con relieve/sombra interior para números y puntos, más normal map y máscara specular.
     */
    fun loadTexturePack(
        context: Context,
        type: DiceType,
        appearance: ResolvedDieAppearance
    ): Triple<Bitmap, Bitmap, Bitmap> {
        val texSize = 1024
        val diffuse = Bitmap.createBitmap(texSize, texSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(diffuse)

        val bodyR = Color.red(appearance.bodyColorArgb)
        val bodyG = Color.green(appearance.bodyColorArgb)
        val bodyB = Color.blue(appearance.bodyColorArgb)

        if (appearance.surfaceStyle == DiceSurfaceStyle.SOLID) {
            canvas.drawColor(appearance.bodyColorArgb)
        } else {
            val swatch = getGrayscaleMarbleSwatch(context, appearance.marblePattern)
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(swatch, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                colorFilter = PorterDuffColorFilter(
                    Color.rgb(bodyR, bodyG, bodyB),
                    PorterDuff.Mode.MULTIPLY
                )
            }
            canvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), tintPaint)
        }

        // Cargar overlay nítido (1024x1024 para números, 512->1024 para puntos)
        val rawOverlay = context.assets.open(
            if (type == DiceType.D6_PIPS) "dice/pip_diffuse_light.png" else "dice/smooth_diffuse_light.png"
        ).use { BitmapFactory.decodeStream(it) }

        val overlay = if (rawOverlay.width != texSize || rawOverlay.height != texSize) {
            Bitmap.createScaledBitmap(rawOverlay, texSize, texSize, true).also { rawOverlay.recycle() }
        } else {
            rawOverlay
        }

        // 1) Halo/cavidad oscura suave para que el número/punto se vea profundamente hundido
        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.argb(145, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            maskFilter = BlurMaskFilter(3.2f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(overlay, 1.5f, 2.0f, cavityPaint)

        // 2) Tinta nítida elegida por el usuario encima
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(appearance.inkColorArgb, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(overlay, 0f, 0f, inkPaint)

        // 3) Máscara especular: brillante en el cuerpo/mármol, mate dentro de los números/puntos hundidos
        val spec = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val specCanvas = Canvas(spec)
        specCanvas.drawColor(Color.rgb(210, 210, 210))
        val scaledMask = Bitmap.createScaledBitmap(overlay, 512, 512, true)
        val matePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.rgb(35, 35, 35), PorterDuff.Mode.SRC_IN)
        }
        specCanvas.drawBitmap(scaledMask, 0f, 0f, matePaint)
        scaledMask.recycle()
        overlay.recycle()

        val normal = context.assets.open(
            if (type == DiceType.D6_PIPS) "dice/pip_normal.png" else "dice/smooth_normal.png"
        ).use { BitmapFactory.decodeStream(it) }

        return Triple(diffuse, normal, spec)
    }

    /**
     * Extrae de dor_diffuse.jpg (diceOfRolling) el patrón marmoleado de cada dado en escala de grises
     * limpia (borrando los números originales de 512px) para que pueda tintarse con cualquier color.
     */
    @Synchronized
    private fun getGrayscaleMarbleSwatch(context: Context, pattern: MarblePattern): Bitmap {
        val resolved = if (pattern == MarblePattern.AUTO) MarblePattern.D20 else pattern
        marbleSwatchCache[resolved]?.let { return it }

        val src = context.assets.open("dice/dor_diffuse.jpg").use {
            BitmapFactory.decodeStream(it)
        }

        // Regiones en dor_diffuse.jpg (512x512) para cada tipo de mármol
        val (rx, ry, rw, rh, stripLightInk) = when (resolved) {
            MarblePattern.D4 -> CropSpec(110, 48, 96, 86, stripWhite = true)
            MarblePattern.D6 -> CropSpec(12, 345, 160, 155, stripWhite = true)
            MarblePattern.D8 -> CropSpec(265, 220, 140, 120, stripWhite = true)
            MarblePattern.D10 -> CropSpec(12, 145, 155, 80, stripWhite = true)
            MarblePattern.D12 -> CropSpec(345, 10, 155, 165, stripWhite = false)
            MarblePattern.D20 -> CropSpec(105, 225, 140, 120, stripWhite = true)
            MarblePattern.D100, MarblePattern.AUTO -> CropSpec(185, 130, 160, 86, stripWhite = false)
        }

        val w = rw.coerceAtMost(src.width - rx)
        val h = rh.coerceAtMost(src.height - ry)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, rx, ry, w, h)
        src.recycle()

        // Calcular luminancia y detectar píxeles de números antiguos para limpiarlos
        val luma = FloatArray(w * h)
        val isArtifact = BooleanArray(w * h)
        var sumValid = 0f
        var countValid = 0

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c) / 255f
            val g = Color.green(c) / 255f
            val b = Color.blue(c) / 255f
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = y

            // Píxeles de números pintados: muy blancos y desaturados (en dados de color) o muy negros (en d12/d100)
            val outlier = if (stripLightInk) {
                y > 0.68f && sat < 0.26f
            } else {
                y < 0.28f && sat < 0.28f
            }
            isArtifact[i] = outlier
            if (!outlier) {
                sumValid += y
                countValid++
            }
        }

        val meanValid = if (countValid > 0) sumValid / countValid else 0.5f

        // Rellenar artefactos con vecindario válido (2 pasadas)
        val clean = luma.copyOf()
        repeat(3) {
            val next = clean.copyOf()
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val idx = y * w + x
                    if (!isArtifact[idx]) continue
                    var acc = 0f
                    var n = 0
                    for (dy in -3..3) {
                        for (dx in -3..3) {
                            val nx = (x + dx).coerceIn(0, w - 1)
                            val ny = (y + dy).coerceIn(0, h - 1)
                            val nIdx = ny * w + nx
                            if (!isArtifact[nIdx]) {
                                acc += clean[nIdx]
                                n++
                            }
                        }
                    }
                    next[idx] = if (n > 0) acc / n else meanValid
                }
            }
            next.copyInto(clean)
        }

        // Normalizar a rango marmoleado neutro (0.58 .. 1.00) para tintar limpio con cualquier color
        var minL = 1f
        var maxL = 0f
        for (v in clean) {
            if (v < minL) minL = v
            if (v > maxL) maxL = v
        }
        val span = (maxL - minL).coerceAtLeast(0.08f)

        val grayPixels = IntArray(w * h)
        for (i in clean.indices) {
            val norm = ((clean[i] - minL) / span).coerceIn(0f, 1f)
            val shade = (0.56f + 0.44f * norm).coerceIn(0f, 1f)
            val byteVal = (shade * 255f).toInt().coerceIn(0, 255)
            grayPixels[i] = Color.rgb(byteVal, byteVal, byteVal)
        }

        val rawSwatch = Bitmap.createBitmap(grayPixels, w, h, Bitmap.Config.ARGB_8888)
        val scaled = Bitmap.createScaledBitmap(rawSwatch, 256, 256, true)
        rawSwatch.recycle()
        marbleSwatchCache[resolved] = scaled
        return scaled
    }

    private data class CropSpec(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val stripWhite: Boolean
    )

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

        val invScale = 1.0f / maxRadius
        for (i in 0 until vertCountRaw) {
            px[i] *= invScale
            py[i] *= invScale
            pz[i] *= invScale
        }

        val tx = FloatArray(vertCountRaw)
        val ty = FloatArray(vertCountRaw)
        val tz = FloatArray(vertCountRaw)
        val bx = FloatArray(vertCountRaw)
        val by = FloatArray(vertCountRaw)
        val bz = FloatArray(vertCountRaw)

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
            val invDet = if (abs(det) > 1e-7f) 1f / det else 0f

            val tanX = (dv2 * dx1 - dv1 * dx2) * invDet
            val tanY = (dv2 * dy1 - dv1 * dy2) * invDet
            val tanZ = (dv2 * dz1 - dv1 * dz2) * invDet

            val bitX = (-du2 * dx1 + du1 * dx2) * invDet
            val bitY = (-du2 * dy1 + du1 * dy2) * invDet
            val bitZ = (-du2 * dz1 + du1 * dz2) * invDet

            tx[i0] += tanX; ty[i0] += tanY; tz[i0] += tanZ
            tx[i1] += tanX; ty[i1] += tanY; tz[i1] += tanZ
            tx[i2] += tanX; ty[i2] += tanY; tz[i2] += tanZ

            bx[i0] += bitX; by[i0] += bitY; bz[i0] += bitZ
            bx[i1] += bitX; by[i1] += bitY; bz[i1] += bitZ
            bx[i2] += bitX; by[i2] += bitY; bz[i2] += bitZ
        }

        val out = FloatArray(idxArr.length() * 12)
        var ptr = 0
        for (k in 0 until idxArr.length()) {
            val idx = idxArr.getInt(k)
            val nLen = sqrt(nx[idx] * nx[idx] + ny[idx] * ny[idx] + nz[idx] * nz[idx]).coerceAtLeast(1e-5f)
            val nnx = nx[idx] / nLen; val nny = ny[idx] / nLen; val nnz = nz[idx] / nLen

            var ttx = tx[idx]; var tty = ty[idx]; var ttz = tz[idx]
            val dotNT = nnx * ttx + nny * tty + nnz * ttz
            ttx -= nnx * dotNT; tty -= nny * dotNT; ttz -= nnz * dotNT
            val tLen = sqrt(ttx * ttx + tty * tty + ttz * ttz)
            if (tLen > 1e-5f) {
                ttx /= tLen; tty /= tLen; ttz /= tLen
            } else {
                ttx = 1f; tty = 0f; ttz = 0f
            }

            // Handedness del bitangent: dot(cross(N, T), B_avg) < 0 -> -1f else +1f
            val cx = nny * ttz - nnz * tty
            val cy = nnz * ttx - nnx * ttz
            val cz = nnx * tty - nny * ttx
            val wSign = if (cx * bx[idx] + cy * by[idx] + cz * bz[idx] < 0f) -1f else 1f

            out[ptr++] = px[idx]
            out[ptr++] = py[idx]
            out[ptr++] = pz[idx]
            out[ptr++] = nnx
            out[ptr++] = nny
            out[ptr++] = nnz
            out[ptr++] = ttx
            out[ptr++] = tty
            out[ptr++] = ttz
            out[ptr++] = wSign
            out[ptr++] = uu[idx]
            out[ptr++] = vv[idx]
        }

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
            val bxv = p2x - p0x; val byv = p2y - p0y; val bzv = p2z - p0z

            val fnx = ay * bzv - az * byv
            val fny = az * bxv - ax * bzv
            val fnz = ax * byv - ay * bxv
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
