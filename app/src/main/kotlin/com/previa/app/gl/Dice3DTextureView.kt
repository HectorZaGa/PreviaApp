package com.previa.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Vista 3D en OpenGL ES 2.0 sobre TextureView transparente usando los modelos biselados
 * y mapas de normales/relieve reales CC0 de 3d-dice/dice-themes con personalización de color y mármol.
 */
@Composable
fun Dice3DStage(
    diceType: DiceType,
    diceCount: Int,
    appearance: DiceAppearanceState,
    targetValues: List<Int>,
    rollTrigger: Int,
    onDieTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnTap by rememberUpdatedState(onDieTap)
    val controller = remember { Dice3DController() }

    AndroidView(
        factory = { ctx ->
            Dice3DTextureView(ctx, controller).apply {
                setOnClickListener { latestOnTap() }
            }
        },
        update = {
            controller.updateState(
                diceType = diceType,
                diceCount = diceCount,
                appearance = appearance,
                targetValues = targetValues,
                rollTrigger = rollTrigger
            )
        },
        modifier = modifier
    )

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }
}

private class Dice3DController {
    @Volatile var diceType: DiceType = DiceType.D6_PIPS
    @Volatile var diceCount: Int = 1
    @Volatile var appearance: DiceAppearanceState = DiceAppearanceState()
    @Volatile var targetValues: List<Int> = listOf(6, 6, 6)
    @Volatile var lastRollTrigger: Int = 0
    @Volatile var rollStartTimeMs: Long = 0L
    @Volatile var dirtyConfig: Boolean = true
    @Volatile var dirtyTextures: Boolean = true
    @Volatile var onWakeRender: (() -> Unit)? = null

    fun updateState(
        diceType: DiceType,
        diceCount: Int,
        appearance: DiceAppearanceState,
        targetValues: List<Int>,
        rollTrigger: Int
    ) {
        if (this.diceType != diceType) {
            this.diceType = diceType
            dirtyConfig = true
            dirtyTextures = true
        }
        if (this.diceCount != diceCount) {
            this.diceCount = diceCount
            dirtyTextures = true
        }
        if (this.appearance != appearance) {
            this.appearance = appearance
            dirtyTextures = true
        }
        this.targetValues = targetValues
        if (rollTrigger != lastRollTrigger) {
            lastRollTrigger = rollTrigger
            rollStartTimeMs = SystemClock.uptimeMillis()
        }
        onWakeRender?.invoke()
    }

    fun release() {
        onWakeRender = null
    }
}

private class Dice3DTextureView(
    context: Context,
    private val controller: Dice3DController
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: GLRenderThread? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread = GLRenderThread(context.applicationContext, surface, width, height, controller).apply {
            controller.onWakeRender = { requestWake() }
            start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.updateViewport(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        controller.onWakeRender = null
        renderThread?.requestExit()
        renderThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

private class GLRenderThread(
    private val appContext: Context,
    private val surfaceTexture: SurfaceTexture,
    @Volatile private var width: Int,
    @Volatile private var height: Int,
    private val controller: Dice3DController
) : Thread("PreviaDice3DThread") {

    @Volatile private var running = true
    @Volatile private var viewportDirty = true
    @Volatile private var wakePending = false
    private val wakeLock = Object()

    fun updateViewport(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        viewportDirty = true
        requestWake()
    }

    fun requestWake() {
        synchronized(wakeLock) {
            wakePending = true
            wakeLock.notifyAll()
        }
    }

    fun requestExit() {
        running = false
        requestWake()
    }

    override fun run() {
        val egl = EGLContext.getEGL() as EGL10
        val display: EGLDisplay = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        egl.eglInitialize(display, IntArray(2))

        val configSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4,
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        egl.eglChooseConfig(display, configSpec, configs, 1, numConfig)
        val config = configs[0] ?: return

        val ctxAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE)
        val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, ctxAttribs)
        val eglSurface: EGLSurface = egl.eglCreateWindowSurface(display, config, surfaceTexture, null)
        if (!egl.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) return

        val renderer = DiceGLRenderer(appContext)
        renderer.init()

        val rollDurationMs = 820L

        while (running) {
            if (viewportDirty) {
                viewportDirty = false
                renderer.resize(width, height)
            }
            var didRebuild = false
            if (controller.dirtyConfig) {
                controller.dirtyConfig = false
                renderer.rebuildMesh(controller.diceType)
                didRebuild = true
            }
            if (controller.dirtyTextures) {
                controller.dirtyTextures = false
                renderer.rebuildTextures(controller.diceType, controller.appearance, controller.diceCount)
                didRebuild = true
            }

            var now = SystemClock.uptimeMillis()
            if (didRebuild && controller.rollStartTimeMs > 0L && (now - controller.rollStartTimeMs) > 40L) {
                controller.rollStartTimeMs = now
            }
            val elapsed = now - controller.rollStartTimeMs
            val isAnimating = controller.rollStartTimeMs > 0L && elapsed < rollDurationMs
            val progress = if (controller.rollStartTimeMs == 0L) 1f
            else (elapsed.toFloat() / rollDurationMs.toFloat()).coerceIn(0f, 1f)

            renderer.drawFrame(
                diceType = controller.diceType,
                diceCount = controller.diceCount,
                appearance = controller.appearance,
                targetValues = controller.targetValues,
                progress = progress,
                rollSeed = controller.lastRollTrigger
            )
            egl.eglSwapBuffers(display, eglSurface)

            if (!isAnimating) {
                synchronized(wakeLock) {
                    if (running && !wakePending) {
                        try {
                            wakeLock.wait(250L)
                        } catch (_: InterruptedException) {
                        }
                    }
                    wakePending = false
                }
            } else {
                try {
                    sleep(14L)
                } catch (_: InterruptedException) {
                }
            }
        }

        renderer.release()
        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, eglSurface)
        egl.eglDestroyContext(display, eglContext)
        egl.eglTerminate(display)
    }
}

private class DiceGLRenderer(private val context: Context) {
    private var dieProgram = 0
    private var shadowProgram = 0

    private val vertexBuffers = arrayOfNulls<FloatBuffer>(2)
    private val loadedMeshes = arrayOfNulls<LoadedDieMesh>(2)

    private var shadowBuffer: FloatBuffer? = null
    // Hasta 3 juegos de texturas (slots 0, 1, 2 para personalización por dado o d100):
    private val texIds = IntArray(9)
    private val uploadedNormalKeys = arrayOfNulls<String>(3)
    private var normalFlipX = 1.0f
    private var normalFlipY = 1.0f
    private var bumpStrength = 0.90f
    private var isMarbledFlags = floatArrayOf(0f, 0f, 0f)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rotMatrix = FloatArray(16)

    private var viewWidth = 1
    private var viewHeight = 1

    fun init() {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0f, 0f, 0f, 0f)

        dieProgram = createProgram(DIE_VERT_SHADER, DIE_FRAG_SHADER)
        shadowProgram = createProgram(SHADOW_VERT_SHADER, SHADOW_FRAG_SHADER)
        GLES20.glGenTextures(9, texIds, 0)

        val shadowVerts = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f,
            1f, -1f, 0f, 1f, 0f,
            1f, 1f, 0f, 1f, 1f,
            -1f, -1f, 0f, 0f, 0f,
            1f, 1f, 0f, 1f, 1f,
            -1f, 1f, 0f, 0f, 1f
        )
        shadowBuffer = ByteBuffer.allocateDirect(shadowVerts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(shadowVerts).apply { position(0) }

        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 6.2f, 5.2f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
    }

    fun resize(w: Int, h: Int) {
        viewWidth = w.coerceAtLeast(1)
        viewHeight = h.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 1f, 30f)
    }

    fun rebuildMesh(type: DiceType) {
        val m0 = BabylonDiceLoader.getMesh(context, type, 0)
        loadedMeshes[0] = m0
        vertexBuffers[0] = toFloatBuffer(m0.vertexData)

        if (type.isPercentilePair) {
            val m1 = BabylonDiceLoader.getMesh(context, type, 1)
            loadedMeshes[1] = m1
            vertexBuffers[1] = toFloatBuffer(m1.vertexData)
        } else {
            loadedMeshes[1] = null
            vertexBuffers[1] = null
        }
    }

    private fun toFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data).apply { position(0) }

    fun rebuildTextures(type: DiceType, appearance: DiceAppearanceState, diceCount: Int) {
        // Desnivel idéntico, sutil y biselado para números y puntos
        normalFlipX = 1.0f
        normalFlipY = 1.0f
        bumpStrength = 0.90f

        val effectiveCount = if (type.isPercentilePair) 2 else diceCount.coerceIn(1, 3)
        val slots = when {
            appearance.useDefaultPerDie -> if (type.isPercentilePair) 2 else 1
            appearance.customizePerDie -> effectiveCount
            else -> if (type.isPercentilePair) 2 else 1
        }
        for (slot in 0 until slots) {
            val resolved = DiceAppearanceRepository.resolveFor(appearance, type, slot)
            isMarbledFlags[slot] = if (resolved.useOriginalDorTextures ||
                resolved.surfaceStyle == com.previa.app.data.DiceSurfaceStyle.MARBLED
            ) 1.0f else 0.0f
            val (diffuse, normal, specular) = BabylonDiceLoader.loadTexturePack(context, type, resolved, slot)
            val baseIdx = slot * 3
            uploadBitmapTexture(texIds[baseIdx], diffuse)
            diffuse.recycle()
            val scalePct = (resolved.fontScale * 100f).toInt()
            val normalKey = "${type.name}_${slot}_${resolved.fontFamily.id}_${resolved.fontWeight}_${scalePct}_${resolved.showFloorDot}_${resolved.showFloorBar}"
            if (uploadedNormalKeys[slot] != normalKey) {
                uploadBitmapTexture(texIds[baseIdx + 1], normal)
                uploadedNormalKeys[slot] = normalKey
            }
            uploadBitmapTexture(texIds[baseIdx + 2], specular)
            specular.recycle()
        }
    }

    private fun uploadBitmapTexture(texId: Int, bmp: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    }

    fun drawFrame(
        diceType: DiceType,
        diceCount: Int,
        appearance: DiceAppearanceState,
        targetValues: List<Int>,
        progress: Float,
        rollSeed: Int
    ) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val sb = shadowBuffer ?: return
        if (loadedMeshes[0] == null) return

        val effectiveCount = if (diceType.isPercentilePair) 2 else diceCount.coerceIn(1, 3)
        val dieScale = when (effectiveCount) {
            1 -> 0.94f
            2 -> 0.74f
            else -> 0.60f
        }
        val spacing = when (effectiveCount) {
            1 -> 0f
            2 -> 1.95f
            else -> 1.62f
        }

        val easeOut = 1f - (1f - progress) * (1f - progress) * (1f - progress)
        val posZ = 2.9f * (1f - easeOut)

        val yLift = when {
            progress >= 1f -> 0f
            progress < 0.70f -> {
                val u = progress / 0.70f
                sin(u * PI).toFloat() * 1.65f
            }
            else -> {
                val u = (progress - 0.70f) / 0.30f
                sin(u * PI).toFloat() * 0.34f
            }
        }

        // 1) Sombras apoyadas horizontalmente sobre el plano de la mesa (XZ)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(shadowProgram)

        val sPosLoc = GLES20.glGetAttribLocation(shadowProgram, "aPosition")
        val sUvLoc = GLES20.glGetAttribLocation(shadowProgram, "aUv")
        val sMvpLoc = GLES20.glGetUniformLocation(shadowProgram, "uMvpMatrix")
        val sAlphaLoc = GLES20.glGetUniformLocation(shadowProgram, "uAlpha")

        sb.position(0)
        GLES20.glEnableVertexAttribArray(sPosLoc)
        GLES20.glVertexAttribPointer(sPosLoc, 3, GLES20.GL_FLOAT, false, 20, sb)
        sb.position(3)
        GLES20.glEnableVertexAttribArray(sUvLoc)
        GLES20.glVertexAttribPointer(sUvLoc, 2, GLES20.GL_FLOAT, false, 20, sb)

        for (i in 0 until effectiveCount) {
            val restX = (i - (effectiveCount - 1) * 0.5f) * spacing
            val spreadX = restX * (0.55f + 0.45f * easeOut)
            val shadowScale = dieScale * (1.32f + 0.18f * (yLift / 1.65f))
            val shadowAlpha = (0.58f - 0.28f * (yLift / 1.65f)).coerceIn(0.18f, 0.62f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX + 0.10f, -0.82f * dieScale, posZ - 0.08f)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, shadowScale, shadowScale, 1f)
            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(sMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(sAlphaLoc, shadowAlpha)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }

        // 2) Dados 3D con relieve hundido y cara ganadora hacia arriba (+Y, o -Y para d4 con punta arriba)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(dieProgram)

        val dPosLoc = GLES20.glGetAttribLocation(dieProgram, "aPosition")
        val dNormLoc = GLES20.glGetAttribLocation(dieProgram, "aNormal")
        val dTanLoc = GLES20.glGetAttribLocation(dieProgram, "aTangent")
        val dUvLoc = GLES20.glGetAttribLocation(dieProgram, "aUv")
        val dMvpLoc = GLES20.glGetUniformLocation(dieProgram, "uMvpMatrix")
        val dMvLoc = GLES20.glGetUniformLocation(dieProgram, "uMvMatrix")
        val dModelLoc = GLES20.glGetUniformLocation(dieProgram, "uModelMatrix")
        val dDiffLoc = GLES20.glGetUniformLocation(dieProgram, "uDiffuseTex")
        val dNormTexLoc = GLES20.glGetUniformLocation(dieProgram, "uNormalTex")
        val dSpecTexLoc = GLES20.glGetUniformLocation(dieProgram, "uSpecularTex")
        val dBumpLoc = GLES20.glGetUniformLocation(dieProgram, "uBumpLevel")
        val dFlipXLoc = GLES20.glGetUniformLocation(dieProgram, "uNormalFlipX")
        val dFlipYLoc = GLES20.glGetUniformLocation(dieProgram, "uNormalFlipY")
        val dMarbleLoc = GLES20.glGetUniformLocation(dieProgram, "uIsMarbled")
        val dContrastLoc = GLES20.glGetUniformLocation(dieProgram, "uContrastMode")

        GLES20.glUniform1f(dBumpLoc, bumpStrength)
        GLES20.glUniform1f(dFlipXLoc, normalFlipX)
        GLES20.glUniform1f(dFlipYLoc, normalFlipY)
        GLES20.glUniform1f(dContrastLoc, if (appearance.contrastMode) 1.0f else 0.0f)

        val stride = 12 * 4

        for (i in 0 until effectiveCount) {
            val meshSlot = if (diceType.isPercentilePair) i.coerceIn(0, 1) else 0
            val mesh = loadedMeshes[meshSlot] ?: continue
            val vb = vertexBuffers[meshSlot] ?: continue

            val texSlot = when {
                appearance.useDefaultPerDie -> if (diceType.isPercentilePair) i.coerceIn(0, 1) else 0
                appearance.customizePerDie -> i.coerceIn(0, 2)
                diceType.isPercentilePair -> i.coerceIn(0, 1)
                else -> 0
            }

            GLES20.glUniform1f(dMarbleLoc, isMarbledFlags[texSlot])

            val texBase = texSlot * 3
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[texBase])
            GLES20.glUniform1i(dDiffLoc, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[texBase + 1])
            GLES20.glUniform1i(dNormTexLoc, 1)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[texBase + 2])
            GLES20.glUniform1i(dSpecTexLoc, 2)

            vb.position(0)
            GLES20.glEnableVertexAttribArray(dPosLoc)
            GLES20.glVertexAttribPointer(dPosLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(3)
            GLES20.glEnableVertexAttribArray(dNormLoc)
            GLES20.glVertexAttribPointer(dNormLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(6)
            GLES20.glEnableVertexAttribArray(dTanLoc)
            GLES20.glVertexAttribPointer(dTanLoc, 4, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(10)
            GLES20.glEnableVertexAttribArray(dUvLoc)
            GLES20.glVertexAttribPointer(dUvLoc, 2, GLES20.GL_FLOAT, false, stride, vb)

            val restX = (i - (effectiveCount - 1) * 0.5f) * spacing
            val spreadX = restX * (0.55f + 0.45f * easeOut)
            val targetVal = targetValues.getOrNull(i) ?: 1
            val faceNormal = mesh.faceNormalsByValue[targetVal]
                ?: mesh.faceNormalsByValue.values.first()

            // d4 descansa con su cara base hacia abajo (-Y) mostrando el numero ganador en la punta superior (+Y);
            // todos los demas dados dejan la cara ganadora apuntando hacia arriba (+Y).
            val targetYSign = if (diceType == DiceType.D4) -1f else 1f
            computeTargetUpMatrix(faceNormal, targetYSign, rotMatrix)

            val spinRemaining = (1f - easeOut) * 720f
            val dir = if (i % 2 == 0) 1f else -1f
            val restYawY = (((rollSeed * 37 + i * 73) % 35) - 17).toFloat()

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX, yLift, posZ)
            if (spinRemaining > 0.1f) {
                Matrix.rotateM(modelMatrix, 0, spinRemaining * dir, 0.72f, 0.58f * dir, 0.38f)
            }
            Matrix.rotateM(modelMatrix, 0, restYawY, 0f, 1f, 0f)

            val aligned = FloatArray(16)
            Matrix.multiplyMM(aligned, 0, modelMatrix, 0, rotMatrix, 0)
            Matrix.scaleM(aligned, 0, dieScale, dieScale, dieScale)

            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, aligned, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(dModelLoc, 1, false, aligned, 0)
            GLES20.glUniformMatrix4fv(dMvLoc, 1, false, mvMatrix, 0)
            GLES20.glUniformMatrix4fv(dMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }
    }

    private fun computeTargetUpMatrix(
        faceNormal: FloatArray,
        targetYSign: Float,
        outMatrix: FloatArray
    ) {
        val nx = faceNormal[0]
        val ny = faceNormal[1]
        val nz = faceNormal[2]
        val dot = (ny * targetYSign).coerceIn(-1f, 1f)
        if (dot > 0.9999f) {
            Matrix.setIdentityM(outMatrix, 0)
            return
        }
        if (dot < -0.9999f) {
            Matrix.setRotateM(outMatrix, 0, 180f, 1f, 0f, 0f)
            return
        }
        var ax = -nz * targetYSign
        var az = nx * targetYSign
        val len = sqrt(ax * ax + az * az).coerceAtLeast(1e-5f)
        ax /= len
        az /= len
        val angleDeg = (acos(dot) * 180.0 / PI).toFloat()
        Matrix.setRotateM(outMatrix, 0, angleDeg, ax, 0f, az)
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    fun release() {
        if (dieProgram != 0) GLES20.glDeleteProgram(dieProgram)
        if (shadowProgram != 0) GLES20.glDeleteProgram(shadowProgram)
        GLES20.glDeleteTextures(9, texIds, 0)
    }

    companion object {
        private const val DIE_VERT_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uMvMatrix;
            uniform mat4 uModelMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aTangent;
            attribute vec2 aUv;
            varying vec3 vNormal;
            varying vec3 vTangent;
            varying vec3 vBitangent;
            varying vec3 vViewPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;
            void main() {
                vec4 viewPos = uMvMatrix * aPosition;
                vViewPos = viewPos.xyz;
                vec3 N = normalize(mat3(uMvMatrix) * aNormal);
                vec3 T = normalize(mat3(uMvMatrix) * aTangent.xyz);
                T = normalize(T - dot(T, N) * N);
                vNormal = N;
                vTangent = T;
                vBitangent = cross(N, T) * aTangent.w;
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vUv = aUv;
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val DIE_FRAG_SHADER = """
            precision mediump float;
            uniform sampler2D uDiffuseTex;
            uniform sampler2D uNormalTex;
            uniform sampler2D uSpecularTex;
            uniform float uBumpLevel;
            uniform float uNormalFlipX;
            uniform float uNormalFlipY;
            uniform float uIsMarbled;
            uniform float uContrastMode;
            varying vec3 vNormal;
            varying vec3 vTangent;
            varying vec3 vBitangent;
            varying vec3 vViewPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;
            void main() {
                vec3 T = normalize(vTangent);
                vec3 B = normalize(vBitangent);
                vec3 N_geom = normalize(vNormal);
                vec3 V = normalize(-vViewPos);

                // Desplazamiento parallax sutil e igual en numeros y puntos (spec.g = altura 1.0..0.0)
                vec3 specSample0 = texture2D(uSpecularTex, vUv).rgb;
                float height0 = specSample0.g;
                vec3 V_ts = normalize(vec3(dot(V, T), dot(V, B), max(dot(V, N_geom), 0.15)));
                vec2 pUv = vUv - V_ts.xy * ((1.0 - height0) * 0.0042 / max(V_ts.z, 0.42));

                vec3 mapN = texture2D(uNormalTex, pUv).xyz * 2.0 - 1.0;
                mapN.x *= uNormalFlipX;
                mapN.y *= uNormalFlipY;
                mapN.xy *= uBumpLevel;
                mapN = normalize(mapN);

                mat3 TBN = mat3(T, B, N_geom);
                vec3 N = normalize(TBN * mapN);

                // Iluminacion estilo dice-box lights.js (DirectionalLight arriba-izquierda + HemisphericLight)
                vec3 L1 = normalize(vec3(-0.32, 0.78, 0.54));
                vec3 L2 = normalize(vec3(0.45, 0.35, -0.35));
                vec3 H1 = normalize(L1 + V);

                float diff1 = max(dot(N, L1), 0.0);
                float diff2 = max(dot(N, L2), 0.0) * 0.24;
                float hemi = 0.5 + 0.5 * vWorldNormal.y;

                vec3 specSample = texture2D(uSpecularTex, pUv).rgb;
                float specMask = specSample.r;
                float height = specSample.g;

                // En marmoleado (diceOfRolling specularPower=1), contraste perlado fuerte entre vetas brillantes y mate
                float pearlSpec = pow(max(dot(N, H1), 0.0), 8.0) * 0.44 * specMask * uIsMarbled;
                float crispSpec = pow(max(dot(N, H1), 0.0), 42.0) * (0.48 - 0.10 * uIsMarbled) * specMask;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.12;

                // Oclusion ambiental sutil e igual en paredes biseladas de cavidad
                float slope = length(mapN.xy);
                float cavityAO = (1.0 - smoothstep(0.14, 0.62, slope) * 0.22) * (1.0 - (1.0 - height) * 0.08);

                vec4 texColor = texture2D(uDiffuseTex, pUv);
                float topFocus = smoothstep(0.62, 0.96, clamp(vWorldNormal.y, 0.0, 1.0));
                vec3 ambientNormal = mix(vec3(0.28), vec3(0.44), hemi);
                vec3 ambientContrast = mix(vec3(0.11), vec3(0.35), hemi);
                vec3 ambientTerm = mix(ambientNormal, ambientContrast, uContrastMode);
                vec3 faceEmphasis = mix(vec3(1.0), mix(vec3(0.54), vec3(1.18), topFocus), uContrastMode);
                float diff1Weight = mix(0.65, 0.78, uContrastMode);
                float diff2Weight = mix(1.0, 0.42, uContrastMode);
                float specScale = mix(1.0, 0.65 + 0.55 * topFocus, uContrastMode);
                vec3 lit = texColor.rgb * cavityAO * faceEmphasis * (ambientTerm + diff1Weight * diff1 + diff2 * diff2Weight) + vec3(pearlSpec + crispSpec + rim) * specScale;
                gl_FragColor = vec4(lit, texColor.a);
            }
        """

        private const val SHADOW_VERT_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec4 aPosition;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val SHADOW_FRAG_SHADER = """
            precision mediump float;
            uniform float uAlpha;
            varying vec2 vUv;
            void main() {
                float d = length((vUv - vec2(0.5)) * 2.0);
                float falloff = smoothstep(1.0, 0.15, d);
                gl_FragColor = vec4(0.0, 0.0, 0.0, falloff * uAlpha);
            }
        """
    }
}
