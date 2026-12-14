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
    private var cachedDorClean: CleanDorSheets? = null
    private val marbleSwatchCache = HashMap<MarblePattern, Pair<Bitmap, Bitmap>>()

    private data class CleanDorSheets(
        val diffuseColor: Bitmap, // 512x512 original colors without baked numbers
        val diffuseGray: Bitmap,  // 512x512 normalized neutral marble veins without numbers
        val specular: Bitmap      // 512x512 healed dor_specular.jpg
    )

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
     * Genera textura difusa nítida a 1024x1024 (colores reales diceOfRolling, mármol tintado o sólido),
     * con cavidad hundida para números y puntos, más normal map y especular marmoleado real.
     */
    fun loadTexturePack(
        context: Context,
        type: DiceType,
        appearance: ResolvedDieAppearance
    ): Triple<Bitmap, Bitmap, Bitmap> {
        val texSize = 1024
        val diffuse = Bitmap.createBitmap(texSize, texSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(diffuse)
        val spec = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val specCanvas = Canvas(spec)

        val bodyR = Color.red(appearance.bodyColorArgb)
        val bodyG = Color.green(appearance.bodyColorArgb)
        val bodyB = Color.blue(appearance.bodyColorArgb)

        val sheets = if (appearance.useOriginalDorTextures || appearance.surfaceStyle == DiceSurfaceStyle.MARBLED) {
            ensureCleanDorSheets(context)
        } else null

        if (appearance.useOriginalDorTextures && sheets != null) {
            val copyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(
                sheets.diffuseColor,
                android.graphics.Rect(0, 0, 512, 512),
                android.graphics.Rect(0, 0, texSize, texSize),
                copyPaint
            )
            specCanvas.drawBitmap(sheets.specular, 0f, 0f, copyPaint)
        } else if (appearance.surfaceStyle == DiceSurfaceStyle.SOLID) {
            canvas.drawColor(appearance.bodyColorArgb)
            specCanvas.drawColor(Color.rgb(212, 212, 212))
        } else if (sheets != null) {
            if (appearance.marblePattern == MarblePattern.AUTO && type != DiceType.D6_PIPS) {
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(
                        Color.rgb(bodyR, bodyG, bodyB),
                        PorterDuff.Mode.MULTIPLY
                    )
                }
                canvas.drawBitmap(
                    sheets.diffuseGray,
                    android.graphics.Rect(0, 0, 512, 512),
                    android.graphics.Rect(0, 0, texSize, texSize),
                    tintPaint
                )
                specCanvas.drawBitmap(sheets.specular, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                val (diffSwatch, specSwatch) = getCleanMarbleAndSpecSwatches(context, appearance.marblePattern)
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    shader = BitmapShader(diffSwatch, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                    colorFilter = PorterDuffColorFilter(
                        Color.rgb(bodyR, bodyG, bodyB),
                        PorterDuff.Mode.MULTIPLY
                    )
                }
                canvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), tintPaint)

                val specShaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    shader = BitmapShader(specSwatch, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                }
                specCanvas.drawRect(0f, 0f, 512f, 512f, specShaderPaint)
            }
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

        // 1) Cavidad oscura suave para profundidad hundida
        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.argb(155, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            maskFilter = BlurMaskFilter(3.5f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(overlay, 1.5f, 2.2f, cavityPaint)

        // 2) Tinta nítida elegida encima
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(appearance.inkColorArgb, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(overlay, 0f, 0f, inkPaint)

        // 3) Interior de números/puntos mate en el mapa especular
        val scaledMask = Bitmap.createScaledBitmap(overlay, 512, 512, true)
        val matePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.rgb(26, 26, 26), PorterDuff.Mode.SRC_IN)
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
     * Limpia el 100% de los números antiguos horneados en dor_diffuse.jpg y dor_specular.jpg
     * usando la máscara UV exacta de smooth_diffuse_light.png dilatada 4 px para borrar halos JPEG.
     */
    @Synchronized
    private fun ensureCleanDorSheets(context: Context): CleanDorSheets {
        cachedDorClean?.let { return it }

        val size = 512
        val total = size * size
        val rawDiff = context.assets.open("dice/dor_diffuse.jpg").use { BitmapFactory.decodeStream(it) }
        val rawSpec = context.assets.open("dice/dor_specular.jpg").use { BitmapFactory.decodeStream(it) }
        val rawOverlay = context.assets.open("dice/smooth_diffuse_light.png").use { BitmapFactory.decodeStream(it) }
        val scaledOverlay = Bitmap.createScaledBitmap(rawOverlay, size, size, true)
        rawOverlay.recycle()

        val diffPx = IntArray(total)
        val specPx = IntArray(total)
        val maskPx = IntArray(total)
        rawDiff.getPixels(diffPx, 0, size, 0, 0, size, size)
        rawSpec.getPixels(specPx, 0, size, 0, 0, size, size)
        scaledOverlay.getPixels(maskPx, 0, size, 0, 0, size, size)
        rawDiff.recycle()
        rawSpec.recycle()
        scaledOverlay.recycle()

        val baseMask = BooleanArray(total) { Color.alpha(maskPx[it]) > 16 }
        val isGlyph = BooleanArray(total)
        // Dilatación radio 4 px (cubre contorno anti-aliased y compresión JPEG)
        for (y in 0 until size) {
            for (x in 0 until size) {
                var hit = false
                var dy = -4
                while (dy <= 4 && !hit) {
                    val ny = y + dy
                    if (ny in 0 until size) {
                        var dx = -4
                        while (dx <= 4) {
                            val nx = x + dx
                            if (nx in 0 until size && baseMask[ny * size + nx]) {
                                hit = true
                                break
                            }
                            dx++
                        }
                    }
                    dy++
                }
                isGlyph[y * size + x] = hit
            }
        }

        // Fondo oscuro exterior entre islas UV
        val isBg = BooleanArray(total) { i ->
            if (isGlyph[i]) false
            else {
                val c = diffPx[i]
                val s = Color.red(specPx[i])
                s < 8 &&
                    abs(Color.red(c) - 38) <= 8 &&
                    abs(Color.green(c) - 38) <= 8 &&
                    abs(Color.blue(c) - 38) <= 8
            }
        }

        // Rellenado progresivo hacia adentro desde mármol válido vecino
        val filled = BooleanArray(total) { !isGlyph[it] }
        val workDiff = diffPx.copyOf()
        val workSpec = specPx.copyOf()

        repeat(8) {
            val nextDiff = workDiff.copyOf()
            val nextSpec = workSpec.copyOf()
            val nextFilled = filled.copyOf()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val idx = y * size + x
                    if (filled[idx]) continue
                    var rAcc = 0; var gAcc = 0; var bAcc = 0; var sAcc = 0; var n = 0
                    for (dy in -2..2) {
                        val ny = y + dy
                        if (ny !in 0 until size) continue
                        for (dx in -2..2) {
                            val nx = x + dx
                            if (nx !in 0 until size) continue
                            val nIdx = ny * size + nx
                            if (filled[nIdx] && !isBg[nIdx]) {
                                val dc = workDiff[nIdx]
                                rAcc += Color.red(dc)
                                gAcc += Color.green(dc)
                                bAcc += Color.blue(dc)
                                sAcc += Color.red(workSpec[nIdx])
                                n++
                            }
                        }
                    }
                    if (n > 0) {
                        nextDiff[idx] = Color.rgb(rAcc / n, gAcc / n, bAcc / n)
                        val sv = (sAcc / n).coerceIn(0, 255)
                        nextSpec[idx] = Color.rgb(sv, sv, sv)
                        nextFilled[idx] = true
                    }
                }
            }
            nextDiff.copyInto(workDiff)
            nextSpec.copyInto(workSpec)
            nextFilled.copyInto(filled)
        }

        // Suavizado ligero dentro de la máscara rellenada para eliminar costuras
        repeat(2) {
            val smDiff = workDiff.copyOf()
            val smSpec = workSpec.copyOf()
            for (y in 1 until size - 1) {
                for (x in 1 until size - 1) {
                    val idx = y * size + x
                    if (!isGlyph[idx]) continue
                    var rAcc = 0; var gAcc = 0; var bAcc = 0; var sAcc = 0; var n = 0
                    for (dy in -1..1) {
                        for (dx in -1..1) {
                            val nIdx = (y + dy) * size + (x + dx)
                            if (!isBg[nIdx]) {
                                val dc = workDiff[nIdx]
                                rAcc += Color.red(dc); gAcc += Color.green(dc); bAcc += Color.blue(dc)
                                sAcc += Color.red(workSpec[nIdx])
                                n++
                            }
                        }
                    }
                    if (n > 0) {
                        smDiff[idx] = Color.rgb(rAcc / n, gAcc / n, bAcc / n)
                        val sv = (sAcc / n).coerceIn(0, 255)
                        smSpec[idx] = Color.rgb(sv, sv, sv)
                    }
                }
            }
            smDiff.copyInto(workDiff)
            smSpec.copyInto(workSpec)
        }

        val cleanDiffBmp = Bitmap.createBitmap(workDiff, size, size, Bitmap.Config.ARGB_8888)
        val cleanSpecBmp = Bitmap.createBitmap(workSpec, size, size, Bitmap.Config.ARGB_8888)

        // Extraer mapa marmoleado en escala de grises normalizado localmente (imagen integral)
        // para que todas las islas (oscuras como d8 o claras como d12) tinten con la misma fuerza y vetas nítidas.
        val lumas = FloatArray(total) { i ->
            val c = workDiff[i]
            (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
        }
        val integralL = DoubleArray((size + 1) * (size + 1))
        val integralW = IntArray((size + 1) * (size + 1))
        val stride = size + 1
        for (y in 0 until size) {
            var rowL = 0.0
            var rowW = 0
            for (x in 0 until size) {
                val i = y * size + x
                if (!isBg[i]) {
                    rowL += lumas[i]
                    rowW += 1
                }
                integralL[(y + 1) * stride + (x + 1)] = integralL[y * stride + (x + 1)] + rowL
                integralW[(y + 1) * stride + (x + 1)] = integralW[y * stride + (x + 1)] + rowW
            }
        }

        val rad = 32
        val grayPx = IntArray(total)
        for (y in 0 until size) {
            val y0 = (y - rad).coerceAtLeast(0)
            val y1 = (y + rad + 1).coerceAtMost(size)
            for (x in 0 until size) {
                val x0 = (x - rad).coerceAtLeast(0)
                val x1 = (x + rad + 1).coerceAtMost(size)
                val cnt = integralW[y1 * stride + x1] - integralW[y0 * stride + x1] -
                    integralW[y1 * stride + x0] + integralW[y0 * stride + x0]
                val sum = integralL[y1 * stride + x1] - integralL[y0 * stride + x1] -
                    integralL[y1 * stride + x0] + integralL[y0 * stride + x0]
                val idx = y * size + x
                val localMean = if (cnt > 0) (sum / cnt).toFloat() else 0.5f
                val shade = (0.76f + 1.85f * (lumas[idx] - localMean)).coerceIn(0.46f, 1.0f)
                val b = (shade * 255f).toInt().coerceIn(0, 255)
                grayPx[idx] = Color.rgb(b, b, b)
            }
        }
        val cleanGrayBmp = Bitmap.createBitmap(grayPx, size, size, Bitmap.Config.ARGB_8888)

        return CleanDorSheets(cleanDiffBmp, cleanGrayBmp, cleanSpecBmp).also { cachedDorClean = it }
    }

    @Synchronized
    private fun getCleanMarbleAndSpecSwatches(context: Context, pattern: MarblePattern): Pair<Bitmap, Bitmap> {
        val resolved = if (pattern == MarblePattern.AUTO) MarblePattern.D20 else pattern
        marbleSwatchCache[resolved]?.let { return it }

        val sheets = ensureCleanDorSheets(context)
        val (rx, ry, rw, rh) = when (resolved) {
            MarblePattern.D4 -> CropSpec(145, 72, 95, 72)
            MarblePattern.D6 -> CropSpec(8, 360, 215, 145)
            MarblePattern.D8 -> CropSpec(285, 240, 110, 95)
            MarblePattern.D10 -> CropSpec(16, 148, 138, 70)
            MarblePattern.D12 -> CropSpec(365, 78, 115, 100)
            MarblePattern.D20, MarblePattern.AUTO -> CropSpec(85, 238, 145, 95)
            MarblePattern.D100 -> CropSpec(198, 144, 134, 68)
        }

        val rawGrayCrop = Bitmap.createBitmap(sheets.diffuseGray, rx, ry, rw, rh)
        val scaledGray = Bitmap.createScaledBitmap(rawGrayCrop, 384, 384, true)
        rawGrayCrop.recycle()

        val rawSpecCrop = Bitmap.createBitmap(sheets.specular, rx, ry, rw, rh)
        val scaledSpec = Bitmap.createScaledBitmap(rawSpecCrop, 256, 256, true)
        rawSpecCrop.recycle()

        return Pair(scaledGray, scaledSpec).also { marbleSwatchCache[resolved] = it }
    }

    private data class CropSpec(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int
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
