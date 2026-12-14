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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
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
 * y mapas de normales/relieve reales CC0 de 3d-dice/dice-themes (smooth-pip y diceOfRolling).
 */
@Composable
fun Dice3DStage(
    diceType: DiceType,
    diceCount: Int,
    targetValues: List<Int>, // Valores reales de resultado (ej. 1..6, 0..9, 0..90)
    rollTrigger: Int,
    accentColor: Color,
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
    @Volatile var targetValues: List<Int> = listOf(6, 6, 6)
    @Volatile var lastRollTrigger: Int = 0
    @Volatile var rollStartTimeMs: Long = 0L
    @Volatile var dirtyConfig: Boolean = true
    @Volatile var dirtyTextures: Boolean = true
    @Volatile var onWakeRender: (() -> Unit)? = null

    fun updateState(
        diceType: DiceType,
        diceCount: Int,
        targetValues: List<Int>,
        rollTrigger: Int
    ) {
        if (this.diceType != diceType) {
            this.diceType = diceType
            dirtyConfig = true
            dirtyTextures = true
        }
        this.diceCount = diceCount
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
    private val wakeLock = Object()

    fun updateViewport(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        viewportDirty = true
        requestWake()
    }

    fun requestWake() {
        synchronized(wakeLock) { wakeLock.notifyAll() }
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
            if (controller.dirtyConfig) {
                controller.dirtyConfig = false
                renderer.rebuildMesh(controller.diceType)
            }
            if (controller.dirtyTextures) {
                controller.dirtyTextures = false
                renderer.rebuildTextures(controller.diceType)
            }

            val now = SystemClock.uptimeMillis()
            val elapsed = now - controller.rollStartTimeMs
            val isAnimating = controller.rollStartTimeMs > 0L && elapsed < rollDurationMs
            val progress = if (controller.rollStartTimeMs == 0L) 1f
            else (elapsed.toFloat() / rollDurationMs.toFloat()).coerceIn(0f, 1f)

            renderer.drawFrame(
                diceType = controller.diceType,
                diceCount = controller.diceCount,
                targetValues = controller.targetValues,
                progress = progress,
                rollSeed = controller.lastRollTrigger
            )
            egl.eglSwapBuffers(display, eglSurface)

            if (!isAnimating) {
                synchronized(wakeLock) {
                    if (running) {
                        try {
                            wakeLock.wait(250L)
                        } catch (_: InterruptedException) {
                        }
                    }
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

    // Hasta 2 mallas por tipo (ej. d100 + d10)
    private val vertexBuffers = arrayOfNulls<FloatBuffer>(2)
    private val loadedMeshes = arrayOfNulls<LoadedDieMesh>(2)

    private var shadowBuffer: FloatBuffer? = null
    // 0: diffuse, 1: normal, 2: specular
    private val texIds = IntArray(3)
    private var hasSpecularTex = false
    private var bumpStrength = 0.75f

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
        GLES20.glGenTextures(3, texIds, 0)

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
            0f, -1.35f, 8.6f,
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

    fun rebuildTextures(type: DiceType) {
        val (diffuse, normal, specular) = BabylonDiceLoader.loadTexturePack(context, type)
        uploadBitmapTexture(texIds[0], diffuse)
        diffuse.recycle()

        uploadBitmapTexture(texIds[1], normal)
        normal.recycle()

        if (specular != null) {
            uploadBitmapTexture(texIds[2], specular)
            specular.recycle()
            hasSpecularTex = true
            bumpStrength = 0.70f
        } else {
            // Textura specular neutra 1x1 para smooth-pip
            val flatSpec = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            flatSpec.setPixel(0, 0, android.graphics.Color.rgb(185, 185, 185))
            uploadBitmapTexture(texIds[2], flatSpec)
            flatSpec.recycle()
            hasSpecularTex = false
            bumpStrength = 0.85f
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
        targetValues: List<Int>,
        progress: Float,
        rollSeed: Int
    ) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val sb = shadowBuffer ?: return
        if (loadedMeshes[0] == null) return

        val effectiveCount = if (diceType.isPercentilePair) 2 else diceCount.coerceIn(1, 3)
        val dieScale = when (effectiveCount) {
            1 -> 0.88f
            2 -> 0.72f
            else -> 0.58f
        }
        val spacing = when (effectiveCount) {
            1 -> 0f
            2 -> 1.85f
            else -> 1.55f
        }

        val easeOut = 1f - (1f - progress) * (1f - progress) * (1f - progress)
        val startY = -3.0f
        val posY = startY * (1f - easeOut)

        val zLift = when {
            progress >= 1f -> 0f
            progress < 0.72f -> {
                val u = progress / 0.72f
                sin(u * PI).toFloat() * 1.15f
            }
            else -> {
                val u = (progress - 0.72f) / 0.28f
                sin(u * PI).toFloat() * 0.25f
            }
        }

        // 1) Sombra suave proyectada sobre la mesa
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
            val shadowScale = dieScale * (1.38f - 0.26f * (zLift / 1.15f))
            val shadowAlpha = (0.62f - 0.30f * (zLift / 1.15f)).coerceIn(0.18f, 0.66f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX + 0.12f, posY - 0.16f, -1.10f)
            Matrix.scaleM(modelMatrix, 0, shadowScale, shadowScale * 0.88f, 1f)
            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(sMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(sAlphaLoc, shadowAlpha)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }

        // 2) Dados 3D reales con Normal Mapping + Specular
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(dieProgram)

        val dPosLoc = GLES20.glGetAttribLocation(dieProgram, "aPosition")
        val dNormLoc = GLES20.glGetAttribLocation(dieProgram, "aNormal")
        val dTanLoc = GLES20.glGetAttribLocation(dieProgram, "aTangent")
        val dUvLoc = GLES20.glGetAttribLocation(dieProgram, "aUv")
        val dMvpLoc = GLES20.glGetUniformLocation(dieProgram, "uMvpMatrix")
        val dMvLoc = GLES20.glGetUniformLocation(dieProgram, "uMvMatrix")
        val dDiffLoc = GLES20.glGetUniformLocation(dieProgram, "uDiffuseTex")
        val dNormTexLoc = GLES20.glGetUniformLocation(dieProgram, "uNormalTex")
        val dSpecTexLoc = GLES20.glGetUniformLocation(dieProgram, "uSpecularTex")
        val dBumpLoc = GLES20.glGetUniformLocation(dieProgram, "uBumpLevel")

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[0])
        GLES20.glUniform1i(dDiffLoc, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[1])
        GLES20.glUniform1i(dNormTexLoc, 1)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[2])
        GLES20.glUniform1i(dSpecTexLoc, 2)
        GLES20.glUniform1f(dBumpLoc, bumpStrength)

        val stride = 11 * 4

        for (i in 0 until effectiveCount) {
            val meshSlot = if (diceType.isPercentilePair) i.coerceIn(0, 1) else 0
            val mesh = loadedMeshes[meshSlot] ?: continue
            val vb = vertexBuffers[meshSlot] ?: continue

            vb.position(0)
            GLES20.glEnableVertexAttribArray(dPosLoc)
            GLES20.glVertexAttribPointer(dPosLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(3)
            GLES20.glEnableVertexAttribArray(dNormLoc)
            GLES20.glVertexAttribPointer(dNormLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(6)
            GLES20.glEnableVertexAttribArray(dTanLoc)
            GLES20.glVertexAttribPointer(dTanLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
            vb.position(9)
            GLES20.glEnableVertexAttribArray(dUvLoc)
            GLES20.glVertexAttribPointer(dUvLoc, 2, GLES20.GL_FLOAT, false, stride, vb)

            val restX = (i - (effectiveCount - 1) * 0.5f) * spacing
            val spreadX = restX * (0.55f + 0.45f * easeOut)
            val targetVal = targetValues.getOrNull(i) ?: 1
            val faceNormal = mesh.faceNormalsByValue[targetVal]
                ?: mesh.faceNormalsByValue.values.first()

            // En d4, el collider indica la cara apoyada sobre la mesa (-Z), en todos los demás apunta hacia arriba (+Z)
            val aimTowardZ = if (diceType == DiceType.D4) -1f else 1f
            computeTargetRotationMatrix(faceNormal, aimTowardZ, rotMatrix)

            val spinRemaining = (1f - easeOut) * 720f
            val dir = if (i % 2 == 0) 1f else -1f
            // Pequeña variación natural de ángulo Z al reposar
            val restYawZ = (((rollSeed * 37 + i * 73) % 25) - 12).toFloat()

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX, posY, zLift)
            if (spinRemaining > 0.1f) {
                Matrix.rotateM(modelMatrix, 0, spinRemaining * dir, 0.72f, 0.58f * dir, 0.38f)
            }
            // Inclinación 3D sutil para lucir bordes biselados y caras laterales
            Matrix.rotateM(modelMatrix, 0, 18f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, -20f * dir, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, restYawZ, 0f, 0f, 1f)

            val aligned = FloatArray(16)
            Matrix.multiplyMM(aligned, 0, modelMatrix, 0, rotMatrix, 0)
            Matrix.scaleM(aligned, 0, dieScale, dieScale, dieScale)

            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, aligned, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(dMvLoc, 1, false, mvMatrix, 0)
            GLES20.glUniformMatrix4fv(dMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }
    }

    private fun computeTargetRotationMatrix(
        faceNormal: FloatArray,
        targetZSign: Float,
        outMatrix: FloatArray
    ) {
        val nx = faceNormal[0]
        val ny = faceNormal[1]
        val nz = faceNormal[2]
        val dot = (nz * targetZSign).coerceIn(-1f, 1f)
        if (dot > 0.9999f) {
            Matrix.setIdentityM(outMatrix, 0)
            return
        }
        if (dot < -0.9999f) {
            Matrix.setRotateM(outMatrix, 0, 180f, 0f, 1f, 0f)
            return
        }
        // Eje = n x (0, 0, targetZSign) = (ny * targetZSign, -nx * targetZSign, 0)
        var ax = ny * targetZSign
        var ay = -nx * targetZSign
        val len = sqrt(ax * ax + ay * ay).coerceAtLeast(1e-5f)
        ax /= len
        ay /= len
        val angleDeg = (acos(dot) * 180.0 / PI).toFloat()
        Matrix.setRotateM(outMatrix, 0, angleDeg, ax, ay, 0f)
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
        GLES20.glDeleteTextures(3, texIds, 0)
    }

    companion object {
        private const val DIE_VERT_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uMvMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aTangent;
            attribute vec2 aUv;
            varying vec3 vNormal;
            varying vec3 vTangent;
            varying vec3 vBitangent;
            varying vec3 vViewPos;
            varying vec2 vUv;
            void main() {
                vec4 viewPos = uMvMatrix * aPosition;
                vViewPos = viewPos.xyz;
                vec3 N = normalize(mat3(uMvMatrix) * aNormal);
                vec3 T = normalize(mat3(uMvMatrix) * aTangent);
                T = normalize(T - dot(T, N) * N);
                vNormal = N;
                vTangent = T;
                vBitangent = cross(N, T);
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
            varying vec3 vNormal;
            varying vec3 vTangent;
            varying vec3 vBitangent;
            varying vec3 vViewPos;
            varying vec2 vUv;
            void main() {
                vec3 mapN = texture2D(uNormalTex, vUv).xyz * 2.0 - 1.0;
                // Mapas DirectX de dice-themes: invertir Y y escalar intensidad de relieve
                mapN.y = -mapN.y;
                mapN.xy *= uBumpLevel;
                mapN = normalize(mapN);

                mat3 TBN = mat3(normalize(vTangent), normalize(vBitangent), normalize(vNormal));
                vec3 N = normalize(TBN * mapN);

                vec3 L1 = normalize(vec3(-0.35, 0.70, 0.72));
                vec3 L2 = normalize(vec3(0.50, -0.30, 0.45));
                vec3 V = normalize(-vViewPos);
                vec3 H1 = normalize(L1 + V);

                float diff1 = max(dot(N, L1), 0.0);
                float diff2 = max(dot(N, L2), 0.0) * 0.28;
                float specMask = texture2D(uSpecularTex, vUv).r;
                float spec = pow(max(dot(N, H1), 0.0), 42.0) * 0.55 * specMask;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.8) * 0.14;

                vec4 texColor = texture2D(uDiffuseTex, vUv);
                vec3 lit = texColor.rgb * (0.44 + 0.64 * diff1 + diff2) + vec3(spec + rim);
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
