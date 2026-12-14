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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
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
    private val engravingCache = HashMap<Boolean, EngravingPack>()
    private val marbleSwatchCache = HashMap<MarblePattern, Pair<Bitmap, Bitmap>>()

    private data class CleanDorSheets(
        val diffuseColor: Bitmap, // 512x512 original colors without baked numbers
        val diffuseGray: Bitmap,  // 512x512 normalized neutral marble veins without numbers
        val specular: Bitmap      // 512x512 healed dor_specular.jpg
    )

    private data class EngravingPack(
        val glyphAlpha: FloatArray,   // 1024x1024
        val heightField: FloatArray,  // 1024x1024 (1.0 = superficie, 0.0 = fondo)
        val shadowFactor: FloatArray, // 1024x1024
        val inkShade: FloatArray,     // 1024x1024
        val normalMap: Bitmap         // 1024x1024 cacheado (no reciclar desde renderer)
    )

    fun warmUp(context: Context, initialType: DiceType) {
        getMesh(context, initialType, 0)
        if (initialType.isPercentilePair) getMesh(context, initialType, 1)
        ensureCleanDorSheets(context)
        getEngravingPack(context, isPips = initialType == DiceType.D6_PIPS)
        getEngravingPack(context, isPips = initialType != DiceType.D6_PIPS)
    }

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
     * Genera textura difusa ultra-nítida a 1024x1024, mapa normal híbrido 1024x1024 (biseles + pared tallada),
     * y mapa especular + altura parallax a 1024x1024 (R=brillo selectivo, G=altura de cavidad para parallax).
     */
    fun loadTexturePack(
        context: Context,
        type: DiceType,
        appearance: ResolvedDieAppearance
    ): Triple<Bitmap, Bitmap, Bitmap> {
        val texSize = 1024
        val total = texSize * texSize
        val diffuse = Bitmap.createBitmap(texSize, texSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(diffuse)
        val spec = Bitmap.createBitmap(texSize, texSize, Bitmap.Config.ARGB_8888)
        val specCanvas = Canvas(spec)

        val bodyR = Color.red(appearance.bodyColorArgb)
        val bodyG = Color.green(appearance.bodyColorArgb)
        val bodyB = Color.blue(appearance.bodyColorArgb)

        val sheets = if (appearance.useOriginalDorTextures ||
            (appearance.surfaceStyle == DiceSurfaceStyle.MARBLED && appearance.marblePattern == MarblePattern.AUTO)
        ) {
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
            specCanvas.drawBitmap(
                sheets.specular,
                android.graphics.Rect(0, 0, 512, 512),
                android.graphics.Rect(0, 0, texSize, texSize),
                copyPaint
            )
        } else if (appearance.surfaceStyle == DiceSurfaceStyle.SOLID) {
            canvas.drawColor(appearance.bodyColorArgb)
            specCanvas.drawColor(Color.rgb(214, 214, 214))
        } else if (appearance.marblePattern == MarblePattern.AUTO && sheets != null) {
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(
                    Color.rgb(bodyR, bodyG, bodyB),
                    PorterDuff.Mode.MULTIPLY
                )
            }
            if (type != DiceType.D6_PIPS) {
                canvas.drawBitmap(
                    sheets.diffuseGray,
                    android.graphics.Rect(0, 0, 512, 512),
                    android.graphics.Rect(0, 0, texSize, texSize),
                    tintPaint
                )
                specCanvas.drawBitmap(
                    sheets.specular,
                    android.graphics.Rect(0, 0, 512, 512),
                    android.graphics.Rect(0, 0, texSize, texSize),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
            } else {
                // AUTO en d6 de puntos: recorte limpio del d6 de diceOfRolling + su especular
                val d6Clean = Bitmap.createBitmap(sheets.diffuseGray, 8, 360, 215, 145)
                val d6Scaled = Bitmap.createScaledBitmap(d6Clean, 384, 384, true)
                d6Clean.recycle()
                val d6Spec = Bitmap.createBitmap(sheets.specular, 8, 360, 215, 145)
                val d6SpecScaled = Bitmap.createScaledBitmap(d6Spec, 384, 384, true)
                d6Spec.recycle()

                tintPaint.shader = BitmapShader(d6Scaled, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                canvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), tintPaint)
                d6Scaled.recycle()

                val specPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    shader = BitmapShader(d6SpecScaled, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                }
                specCanvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), specPaint)
                d6SpecScaled.recycle()
            }
        } else {
            // Mármoles 1..7 originales (procedurales distintos con especular selectivo propio)
            val (procDiff, procSpec) = getProceduralMarblePair(appearance.marblePattern)
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(procDiff, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
                colorFilter = PorterDuffColorFilter(
                    Color.rgb(bodyR, bodyG, bodyB),
                    PorterDuff.Mode.MULTIPLY
                )
            }
            canvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), tintPaint)

            val specPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(procSpec, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            }
            specCanvas.drawRect(0f, 0f, texSize.toFloat(), texSize.toFloat(), specPaint)
        }

        // Reutilizar máscara, campo de altura biselado y mapa normal 1024x1024 cacheados por tipo (pip vs smooth)
        val engraving = getEngravingPack(context, isPips = type == DiceType.D6_PIPS)

        val diffPx = IntArray(total)
        diffuse.getPixels(diffPx, 0, texSize, 0, 0, texSize, texSize)
        val specPx = IntArray(total)
        spec.getPixels(specPx, 0, texSize, 0, 0, texSize, texSize)

        val inkR = (appearance.inkColorArgb ushr 16) and 0xFF
        val inkG = (appearance.inkColorArgb ushr 8) and 0xFF
        val inkB = appearance.inkColorArgb and 0xFF

        val glyphAlpha = engraving.glyphAlpha
        val heightField = engraving.heightField
        val shadowFactor = engraving.shadowFactor
        val inkShade = engraving.inkShade

        for (i in 0 until total) {
            val a = glyphAlpha[i]
            val sf = shadowFactor[i]
            val baseC = diffPx[i]
            val br = (baseC ushr 16) and 0xFF
            val bg = (baseC ushr 8) and 0xFF
            val bb = baseC and 0xFF

            if (a <= 0.002f) {
                if (sf < 0.996f) {
                    val outR = (br * sf).toInt().coerceIn(0, 255)
                    val outG = (bg * sf).toInt().coerceIn(0, 255)
                    val outB = (bb * sf).toInt().coerceIn(0, 255)
                    diffPx[i] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
                }
            } else {
                val isf = inkShade[i]
                val invA = 1f - a
                val outR = (br * sf * invA + inkR * isf * a).toInt().coerceIn(0, 255)
                val outG = (bg * sf * invA + inkG * isf * a).toInt().coerceIn(0, 255)
                val outB = (bb * sf * invA + inkB * isf * a).toInt().coerceIn(0, 255)
                diffPx[i] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
            }

            val sOrig = (specPx[i] ushr 16) and 0xFF
            val sOut = (sOrig * (1f - a) + 28f * a).toInt().coerceIn(0, 255)
            val hOut = (heightField[i] * 255f).toInt().coerceIn(0, 255)
            specPx[i] = (0xFF shl 24) or (sOut shl 16) or (hOut shl 8) or sOut
        }

        diffuse.setPixels(diffPx, 0, texSize, 0, 0, texSize, texSize)
        spec.setPixels(specPx, 0, texSize, 0, 0, texSize, texSize)

        return Triple(diffuse, engraving.normalMap, spec)
    }

    @Synchronized
    private fun getEngravingPack(context: Context, isPips: Boolean): EngravingPack {
        engravingCache[isPips]?.let { return it }

        val texSize = 1024
        val total = texSize * texSize

        val rawOverlay = context.assets.open(
            if (isPips) "dice/pip_diffuse_light.png" else "dice/smooth_diffuse_light.png"
        ).use { BitmapFactory.decodeStream(it) }

        val overlay1024 = if (rawOverlay.width != texSize || rawOverlay.height != texSize) {
            Bitmap.createScaledBitmap(rawOverlay, texSize, texSize, true).also { rawOverlay.recycle() }
        } else {
            rawOverlay
        }

        val ovPx = IntArray(total)
        overlay1024.getPixels(ovPx, 0, texSize, 0, 0, texSize, texSize)
        overlay1024.recycle()

        val glyphAlpha = FloatArray(total)
        if (isPips) {
            // Transición suave anti-pixelado (sin borde abrupto) al reescalar pip_diffuse_light 512->1024
            for (i in 0 until total) {
                val a = ((ovPx[i] ushr 24) and 0xFF) / 255f
                val t = ((a - 0.34f) / 0.32f).coerceIn(0f, 1f)
                glyphAlpha[i] = t * t * (3f - 2f * t)
            }
        } else {
            for (i in 0 until total) {
                glyphAlpha[i] = ((ovPx[i] ushr 24) and 0xFF) / 255f
            }
        }

        // Bisel suave y proporcional: pip usa radio 4 (más amplio y biselado), smooth radio 3
        val heightField = FloatArray(total) { 1f - glyphAlpha[it] }
        val bevelRadius = if (isPips) 4 else 3
        boxBlurSliding(heightField, texSize, bevelRadius)
        boxBlurSliding(heightField, texSize, bevelRadius)

        val shadowFactor = FloatArray(total) { 1f }
        val inkShade = FloatArray(total) { 1f }
        for (y in 0 until texSize) {
            val sy = (y - 2).coerceAtLeast(0)
            val rowOff = y * texSize
            val sRowOff = sy * texSize
            for (x in 0 until texSize) {
                val idx = rowOff + x
                val h = heightField[idx]
                if (h < 0.995f) {
                    val sx = (x - 2).coerceAtLeast(0)
                    val hOffset = heightField[sRowOff + sx]
                    val innerWallShadow = ((hOffset - h).coerceAtLeast(0f) * 0.72f).coerceIn(0f, 0.22f)
                    val rimAO = 1f - (1f - h) * 0.14f
                    shadowFactor[idx] = (rimAO * (1f - innerWallShadow * 0.65f)).coerceIn(0.68f, 1f)
                    inkShade[idx] = (1f - innerWallShadow * 0.35f).coerceIn(0.76f, 1f)
                }
            }
        }

        // Normal Map 1024x1024: conserva bisel suave de aristas del mesh y aplica pendiente biselada idéntica en puntos y números
        val rawNormal = context.assets.open(
            if (isPips) "dice/pip_normal.png" else "dice/smooth_normal.png"
        ).use { BitmapFactory.decodeStream(it) }
        val normal = Bitmap.createScaledBitmap(rawNormal, texSize, texSize, true).also { rawNormal.recycle() }
        val normPx = IntArray(total)
        normal.getPixels(normPx, 0, texSize, 0, 0, texSize, texSize)

        val flipPipX = isPips
        val slopeGain = 1.35f
        for (y in 1 until texSize - 1) {
            val row = y * texSize
            for (x in 1 until texSize - 1) {
                val idx = row + x
                val c = normPx[idx]
                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF
                var bnx = ((cr / 255f) * 2f - 1f) * (if (flipPipX) -1f else 1f)
                var bny = (cg / 255f) * 2f - 1f
                val bnz = (cb / 255f) * 2f - 1f

                val gx = (heightField[idx + 1] - heightField[idx - 1]) * slopeGain
                val gy = (heightField[idx + texSize] - heightField[idx - texSize]) * slopeGain
                val gMag = abs(gx) + abs(gy)

                if (gMag > 0.008f || heightField[idx] < 0.985f) {
                    // En pips mezclamos suave (0.70 analítico + 0.30 curvatura biselada original) y en smooth (0.85 + 0.15)
                    val maxMix = if (isPips) 0.72f else 0.85f
                    val blend = (gMag * 2.2f).coerceIn(0f, maxMix)
                    val anx = (-gx).coerceIn(-0.85f, 0.85f)
                    val any = (-gy).coerceIn(-0.85f, 0.85f)
                    bnx = bnx * (1f - blend) + anx * blend
                    bny = bny * (1f - blend) + any * blend
                }

                val nzClamped = bnz.coerceAtLeast(0.30f)
                val len = sqrt(bnx * bnx + bny * bny + nzClamped * nzClamped).coerceAtLeast(1e-4f)
                val outR = (((bnx / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val outG = (((bny / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val outB = (((nzClamped / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                normPx[idx] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        normal.setPixels(normPx, 0, texSize, 0, 0, texSize, texSize)

        return EngravingPack(
            glyphAlpha = glyphAlpha,
            heightField = heightField,
            shadowFactor = shadowFactor,
            inkShade = inkShade,
            normalMap = normal
        ).also { engravingCache[isPips] = it }
    }

    /**
     * Desenfoque separable O(1) por píxel con ventana deslizante (10x más rápido en 1024x1024).
     */
    private fun boxBlurSliding(data: FloatArray, size: Int, radius: Int) {
        val temp = FloatArray(size * size)
        val win = (radius * 2 + 1).toFloat()

        for (y in 0 until size) {
            val row = y * size
            var sum = data[row] * (radius + 1)
            for (k in 1..radius) sum += data[row + k.coerceAtMost(size - 1)]
            for (x in 0 until size) {
                temp[row + x] = sum / win
                val addIdx = (x + radius + 1).coerceAtMost(size - 1)
                val subIdx = (x - radius).coerceAtLeast(0)
                sum += data[row + addIdx] - data[row + subIdx]
            }
        }

        for (x in 0 until size) {
            var sum = temp[x] * (radius + 1)
            for (k in 1..radius) sum += temp[k.coerceAtMost(size - 1) * size + x]
            for (y in 0 until size) {
                data[y * size + x] = sum / win
                val addRow = (y + radius + 1).coerceAtMost(size - 1)
                val subRow = (y - radius).coerceAtLeast(0)
                sum += temp[addRow * size + x] - temp[subRow * size + x]
            }
        }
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

        // Rellenado BFS rápido hacia adentro desde mármol válido vecino (1 pasada en O(N))
        val filled = BooleanArray(total) { !isGlyph[it] }
        val workDiff = diffPx.copyOf()
        val workSpec = specPx.copyOf()
        val queue = IntArray(total)
        val queued = BooleanArray(total)
        var qHead = 0
        var qTail = 0

        for (y in 0 until size) {
            val row = y * size
            for (x in 0 until size) {
                val idx = row + x
                if (!isGlyph[idx]) continue
                var hasValidNeighbor = false
                for (dy in -1..1) {
                    val ny = y + dy
                    if (ny !in 0 until size) continue
                    for (dx in -1..1) {
                        val nx = x + dx
                        if (nx !in 0 until size) continue
                        val nIdx = ny * size + nx
                        if (filled[nIdx] && !isBg[nIdx]) {
                            hasValidNeighbor = true
                            break
                        }
                    }
                    if (hasValidNeighbor) break
                }
                if (hasValidNeighbor) {
                    queue[qTail++] = idx
                    queued[idx] = true
                }
            }
        }

        while (qHead < qTail) {
            val idx = queue[qHead++]
            val x = idx % size
            val y = idx / size
            var rAcc = 0; var gAcc = 0; var bAcc = 0; var sAcc = 0; var n = 0
            for (dy in -1..1) {
                val ny = y + dy
                if (ny !in 0 until size) continue
                for (dx in -1..1) {
                    val nx = x + dx
                    if (nx !in 0 until size) continue
                    val nIdx = ny * size + nx
                    if (filled[nIdx] && !isBg[nIdx]) {
                        val dc = workDiff[nIdx]
                        rAcc += (dc ushr 16) and 0xFF
                        gAcc += (dc ushr 8) and 0xFF
                        bAcc += dc and 0xFF
                        sAcc += (workSpec[nIdx] ushr 16) and 0xFF
                        n++
                    } else if (!filled[nIdx] && !queued[nIdx]) {
                        queue[qTail++] = nIdx
                        queued[nIdx] = true
                    }
                }
            }
            if (n > 0) {
                val r = rAcc / n
                val g = gAcc / n
                val b = bAcc / n
                val sv = (sAcc / n).coerceIn(0, 255)
                workDiff[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                workSpec[idx] = (0xFF shl 24) or (sv shl 16) or (sv shl 8) or sv
                filled[idx] = true
            }
        }

        // Suavizado único ligero dentro de la máscara rellenada
        val smDiff = workDiff.copyOf()
        val smSpec = workSpec.copyOf()
        for (y in 1 until size - 1) {
            val row = y * size
            for (x in 1 until size - 1) {
                val idx = row + x
                if (!isGlyph[idx]) continue
                var rAcc = 0; var gAcc = 0; var bAcc = 0; var sAcc = 0; var n = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nIdx = (y + dy) * size + (x + dx)
                        if (!isBg[nIdx]) {
                            val dc = workDiff[nIdx]
                            rAcc += (dc ushr 16) and 0xFF
                            gAcc += (dc ushr 8) and 0xFF
                            bAcc += dc and 0xFF
                            sAcc += (workSpec[nIdx] ushr 16) and 0xFF
                            n++
                        }
                    }
                }
                if (n > 0) {
                    val r = rAcc / n; val g = gAcc / n; val b = bAcc / n
                    val sv = (sAcc / n).coerceIn(0, 255)
                    smDiff[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    smSpec[idx] = (0xFF shl 24) or (sv shl 16) or (sv shl 8) or sv
                }
            }
        }
        smDiff.copyInto(workDiff)
        smSpec.copyInto(workSpec)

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

    /**
     * Genera los 7 patrones marmoleados procedurales originales (Carrara, Vórtice, Magma, Ágata, Ónix, Nácar, Estelar),
     * cada uno con textura difusa neutra en escala de grises y su propio mapa especular contrastado
     * (partes muy luminosas vs partes mate) para replicar la respuesta selectiva a la luz.
     */
    @Synchronized
    private fun getProceduralMarblePair(pattern: MarblePattern): Pair<Bitmap, Bitmap> {
        val resolved = if (pattern == MarblePattern.AUTO) MarblePattern.D6 else pattern
        marbleSwatchCache[resolved]?.let { return it }

        val size = 256
        val total = size * size
        val diffPx = IntArray(total)
        val specPx = IntArray(total)

        // Semillas Voronoi para Magma (D8) y Nácar (D20)
        val seedCount = 24
        val vox = FloatArray(seedCount) { i -> ((i * 73 + 19) % 256) / 256f }
        val voy = FloatArray(seedCount) { i -> ((i * 137 + 43) % 256) / 256f }
        val vSpec = FloatArray(seedCount) { i -> 0.15f + (((i * 97 + 11) % 100) / 100f) * 0.85f }

        for (py in 0 until size) {
            val v = py.toFloat() / size.toFloat()
            for (px in 0 until size) {
                val u = px.toFloat() / size.toFloat()
                val idx = py * size + px

                var dVal = 0.75f
                var sVal = 0.5f

                when (resolved) {
                    MarblePattern.D4 -> {
                        // Carrara: vetas finas diagonales ramificadas sobre base clara + brillo intenso en vetas
                        val n = fbm(u * 6f, v * 6f, 11)
                        val wave = abs(sin((u * 4.5f + v * 3.5f + n * 2.1f) * PI.toFloat()))
                        val vein = (1f - wave).let { it * it * it * it }
                        dVal = (0.94f - vein * 0.42f + (n - 0.5f) * 0.10f).coerceIn(0.46f, 1f)
                        sVal = (0.28f + vein * 0.72f).coerceIn(0f, 1f)
                    }
                    MarblePattern.D6, MarblePattern.AUTO -> {
                        // Vórtice: remolinos fluidos con bandas opuestas de brillo nacarado vs mate
                        val qx = fbm(u * 4.5f, v * 4.5f, 23)
                        val qy = fbm(u * 4.5f + 3.2f, v * 4.5f + 1.7f, 29)
                        val swirl = fbm(u * 5f + qx * 2.6f, v * 5f + qy * 2.6f, 37)
                        val bands = 0.5f + 0.5f * cos((swirl * 3.6f + u * 1.5f) * PI.toFloat())
                        dVal = (0.50f + 0.50f * swirl).coerceIn(0.46f, 1f)
                        sVal = (bands * bands).coerceIn(0.06f, 1f)
                    }
                    MarblePattern.D8 -> {
                        // Magma / Grietas: bloques Voronoi satinados con fisuras brillantes que destellan
                        var d1 = 999f
                        var d2 = 999f
                        for (k in 0 until seedCount) {
                            var dx = abs(u - vox[k]); if (dx > 0.5f) dx = 1f - dx
                            var dy = abs(v - voy[k]); if (dy > 0.5f) dy = 1f - dy
                            val dist = sqrt(dx * dx + dy * dy)
                            if (dist < d1) {
                                d2 = d1; d1 = dist
                            } else if (dist < d2) {
                                d2 = dist
                            }
                        }
                        val edge = (1f - ((d2 - d1) / 0.038f).coerceIn(0f, 1f))
                        val interior = fbm(u * 7f, v * 7f, 41)
                        dVal = (0.52f + 0.26f * interior + edge * 0.24f).coerceIn(0.46f, 1f)
                        sVal = (0.14f + edge * 0.86f).coerceIn(0f, 1f)
                    }
                    MarblePattern.D10 -> {
                        // Ágata: anillos concéntricos ondulados de cuarzo con bandas alternas brillantes
                        val warp = fbm(u * 4f, v * 4f, 53) * 0.24f
                        val cx = u - 0.5f; val cy = v - 0.5f
                        val r = sqrt(cx * cx + cy * cy) + warp
                        val rings = 0.5f + 0.5f * sin(r * 34f)
                        val ringsSharp = rings * rings
                        dVal = (0.54f + 0.44f * rings).coerceIn(0.46f, 1f)
                        sVal = (0.10f + 0.90f * ringsSharp).coerceIn(0f, 1f)
                    }
                    MarblePattern.D12 -> {
                        // Ónix: humo ahumado asimétrico de alto contraste con parches perlados
                        val n1 = fbm(u * 3.8f, v * 3.8f, 67)
                        val n2 = fbm(u * 8.5f + 2.1f, v * 8.5f - 1.3f, 71)
                        val ridge = abs(n1 - 0.5f) * 2f
                        dVal = (0.48f + 0.52f * ((n1 * 0.65f + n2 * 0.35f))).coerceIn(0.44f, 1f)
                        sVal = (1f - ridge).let { it * it * 0.92f + 0.06f }.coerceIn(0f, 1f)
                    }
                    MarblePattern.D20 -> {
                        // Nácar: facetas cristalinas tipo ópalo con distinto ángulo de brillo especular por celda
                        var d1 = 999f
                        var nearest = 0
                        val wu = u + fbm(u * 5f, v * 5f, 83) * 0.05f
                        val wv = v + fbm(v * 5f, u * 5f, 89) * 0.05f
                        for (k in 0 until seedCount) {
                            var dx = abs(wu - vox[k]); if (dx > 0.5f) dx = 1f - dx
                            var dy = abs(wv - voy[k]); if (dy > 0.5f) dy = 1f - dy
                            val dist = sqrt(dx * dx + dy * dy)
                            if (dist < d1) {
                                d1 = dist; nearest = k
                            }
                        }
                        val facetSpec = vSpec[nearest]
                        val sheen = 0.5f + 0.5f * sin((u + v) * 14f + facetSpec * 6f)
                        dVal = (0.64f + facetSpec * 0.34f).coerceIn(0.50f, 1f)
                        sVal = (facetSpec * 0.72f + sheen * 0.28f).coerceIn(0.08f, 1f)
                    }
                    MarblePattern.D100 -> {
                        // Estelar: nebulosa suave salpicada de micro-destellos metálicos
                        val neb = fbm(u * 4.8f, v * 4.8f, 101)
                        val h = hash2(px, py, 131)
                        val flake = if (h > 0.945f) 1f else 0f
                        dVal = (0.50f + 0.40f * neb + flake * 0.14f).coerceIn(0.46f, 1f)
                        sVal = (0.14f + neb * 0.32f + flake * 0.85f).coerceIn(0f, 1f)
                    }
                }

                val db = (dVal * 255f).toInt().coerceIn(0, 255)
                val sb = (sVal * 255f).toInt().coerceIn(0, 255)
                diffPx[idx] = Color.rgb(db, db, db)
                specPx[idx] = Color.rgb(sb, sb, sb)
            }
        }

        val diffBmp = Bitmap.createBitmap(diffPx, size, size, Bitmap.Config.ARGB_8888)
        val specBmp = Bitmap.createBitmap(specPx, size, size, Bitmap.Config.ARGB_8888)
        return Pair(diffBmp, specBmp).also { marbleSwatchCache[resolved] = it }
    }

    private fun fbm(x: Float, y: Float, seed: Int): Float {
        var total = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (o in 0 until 4) {
            total += valueNoise(x * freq, y * freq, seed + o * 17) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2.02f
        }
        return total / norm
    }

    private fun valueNoise(x: Float, y: Float, seed: Int): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)

        val a = hash2(ix, iy, seed)
        val b = hash2(ix + 1, iy, seed)
        val c = hash2(ix, iy + 1, seed)
        val d = hash2(ix + 1, iy + 1, seed)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy
    }

    private fun hash2(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7FFFFFFF) / 2147483647f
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
