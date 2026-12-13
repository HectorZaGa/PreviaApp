package com.previa.app.gl

import android.content.Context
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
import androidx.compose.ui.graphics.toArgb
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
 * Vista 3D en OpenGL ES 2.0 sobre TextureView transparente.
 * Permite renderizar dados 3D físicos reales (con textura por cara, iluminación Blinn-Phong,
 * bordes redondeados en d6, formas poliédricas reales y sombra sobre la mesa) sin tapar overlays de Compose.
 */
@Composable
fun Dice3DStage(
    diceType: DiceType,
    diceCount: Int,
    targetValues: List<Int>, // 0-based face indices (0..sides-1, o 0..9 para d100)
    rollTrigger: Int,
    accentColor: Color,
    onDieTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnTap by rememberUpdatedState(onDieTap)
    val accentArgb = accentColor.toArgb()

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
                rollTrigger = rollTrigger,
                accentArgb = accentArgb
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
    @Volatile var targetValues: List<Int> = listOf(5, 5, 5)
    @Volatile var accentArgb: Int = android.graphics.Color.parseColor("#D946EF")
    @Volatile var lastRollTrigger: Int = 0
    @Volatile var rollStartTimeMs: Long = 0L
    @Volatile var dirtyConfig: Boolean = true
    @Volatile var dirtyTextures: Boolean = true
    @Volatile var onWakeRender: (() -> Unit)? = null

    fun updateState(
        diceType: DiceType,
        diceCount: Int,
        targetValues: List<Int>,
        rollTrigger: Int,
        accentArgb: Int
    ) {
        if (this.diceType != diceType) {
            this.diceType = diceType
            dirtyConfig = true
            dirtyTextures = true
        }
        if (this.accentArgb != accentArgb) {
            this.accentArgb = accentArgb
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
        renderThread = GLRenderThread(surface, width, height, controller).apply {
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
            EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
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

        val renderer = DiceGLRenderer()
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
                renderer.rebuildTextures(controller.diceType, controller.accentArgb)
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
                progress = progress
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

private class DiceGLRenderer {
    private var dieProgram = 0
    private var shadowProgram = 0

    private var vertexBuffer: FloatBuffer? = null
    private var vertexCount = 0
    private var currentMesh: DiceMesh = DiceMeshBuilder.build(6)

    private var shadowBuffer: FloatBuffer? = null
    private val texIds = IntArray(2)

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
        GLES20.glGenTextures(2, texIds, 0)

        // Quad de sombra unitario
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
            0f, -1.65f, 8.8f, // Cámara equilibrada para que el dado no se corte al lanzar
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
        currentMesh = DiceMeshBuilder.build(type.sides)
        vertexCount = currentMesh.vertexCount
        vertexBuffer = ByteBuffer.allocateDirect(currentMesh.vertexData.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(currentMesh.vertexData).apply { position(0) }
    }

    fun rebuildTextures(type: DiceType, accentArgb: Int) {
        val count = if (type.isPercentilePair) 2 else 1
        for (i in 0 until count) {
            val variant = DiceTextureAtlas.variantFor(type, i)
            val bmp = DiceTextureAtlas.createAtlasBitmap(variant, accentArgb)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[i])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
        }
    }

    fun drawFrame(
        diceType: DiceType,
        diceCount: Int,
        targetValues: List<Int>,
        progress: Float
    ) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val vb = vertexBuffer ?: return
        val sb = shadowBuffer ?: return

        val effectiveCount = if (diceType.isPercentilePair) 2 else diceCount.coerceIn(1, 3)
        val dieScale = when (effectiveCount) {
            1 -> 0.80f
            2 -> 0.66f
            else -> 0.54f
        }
        val spacing = when (effectiveCount) {
            1 -> 0f
            2 -> 1.85f
            else -> 1.55f
        }

        // Física de lanzamiento desde abajo hacia el centro con arco parabólico y rebote
        val easeOut = 1f - (1f - progress) * (1f - progress) * (1f - progress)
        val startY = -3.1f
        val posY = startY * (1f - easeOut)

        // Altura sobre la mesa (Z+) con doble rebote sutil al caer (sin acercarse demasiado a la cámara)
        val zLift = when {
            progress >= 1f -> 0f
            progress < 0.72f -> {
                val u = progress / 0.72f
                sin(u * PI).toFloat() * 1.15f
            }
            else -> {
                val u = (progress - 0.72f) / 0.28f
                sin(u * PI).toFloat() * 0.28f
            }
        }

        // 1) Dibujar sombras sobre el plano de la mesa (Z = -1.18)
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
            val shadowScale = dieScale * (1.42f - 0.28f * (zLift / 1.85f))
            val shadowAlpha = (0.58f - 0.30f * (zLift / 1.85f)).coerceIn(0.18f, 0.62f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX + 0.10f, posY - 0.16f, -1.18f)
            Matrix.scaleM(modelMatrix, 0, shadowScale, shadowScale * 0.85f, 1f)
            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            GLES20.glUniformMatrix4fv(sMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(sAlphaLoc, shadowAlpha)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }

        // 2) Dibujar cada dado 3D
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(dieProgram)

        val dPosLoc = GLES20.glGetAttribLocation(dieProgram, "aPosition")
        val dNormLoc = GLES20.glGetAttribLocation(dieProgram, "aNormal")
        val dUvLoc = GLES20.glGetAttribLocation(dieProgram, "aUv")
        val dMvpLoc = GLES20.glGetUniformLocation(dieProgram, "uMvpMatrix")
        val dMvLoc = GLES20.glGetUniformLocation(dieProgram, "uMvMatrix")
        val dTexLoc = GLES20.glGetUniformLocation(dieProgram, "uTexture")

        val stride = 8 * 4
        vb.position(0)
        GLES20.glEnableVertexAttribArray(dPosLoc)
        GLES20.glVertexAttribPointer(dPosLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
        vb.position(3)
        GLES20.glEnableVertexAttribArray(dNormLoc)
        GLES20.glVertexAttribPointer(dNormLoc, 3, GLES20.GL_FLOAT, false, stride, vb)
        vb.position(6)
        GLES20.glEnableVertexAttribArray(dUvLoc)
        GLES20.glVertexAttribPointer(dUvLoc, 2, GLES20.GL_FLOAT, false, stride, vb)

        for (i in 0 until effectiveCount) {
            val restX = (i - (effectiveCount - 1) * 0.5f) * spacing
            val spreadX = restX * (0.55f + 0.45f * easeOut)
            val faceIdx = (targetValues.getOrNull(i) ?: 0).coerceIn(0, currentMesh.faceNormals.lastIndex)

            // Rotación exacta para que la cara ganadora quede mirando hacia la cámara (con ligera inclinación 3D)
            computeTargetRotationMatrix(currentMesh.faceNormals[faceIdx], rotMatrix)

            val spinRemaining = (1f - easeOut) * 720f
            val dir = if (i % 2 == 0) 1f else -1f

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, spreadX, posY, zLift)
            if (spinRemaining > 0.1f) {
                Matrix.rotateM(modelMatrix, 0, spinRemaining * dir, 0.72f, 0.58f * dir, 0.38f)
            }
            // Inclinación 3D en reposo para ver siempre aristas, relieve y caras laterales
            Matrix.rotateM(modelMatrix, 0, 22f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, -26f * dir, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 8f * dir, 0f, 0f, 1f)

            val aligned = FloatArray(16)
            Matrix.multiplyMM(aligned, 0, modelMatrix, 0, rotMatrix, 0)
            Matrix.scaleM(aligned, 0, dieScale, dieScale, dieScale)

            Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, aligned, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

            val texIndex = if (diceType.isPercentilePair) i.coerceIn(0, 1) else 0
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[texIndex])
            GLES20.glUniform1i(dTexLoc, 0)

            GLES20.glUniformMatrix4fv(dMvLoc, 1, false, mvMatrix, 0)
            GLES20.glUniformMatrix4fv(dMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }

    /**
     * Calcula la matriz de rotación que alinea [faceNormal] con el eje +Z (hacia la cámara).
     */
    private fun computeTargetRotationMatrix(faceNormal: FloatArray, outMatrix: FloatArray) {
        val nx = faceNormal[0]
        val ny = faceNormal[1]
        val nz = faceNormal[2]
        // Queremos rotar n -> (0, 0, 1)
        val dot = nz.coerceIn(-1f, 1f)
        if (dot > 0.9999f) {
            Matrix.setIdentityM(outMatrix, 0)
            return
        }
        if (dot < -0.9999f) {
            Matrix.setRotateM(outMatrix, 0, 180f, 0f, 1f, 0f)
            return
        }
        // Eje = n x (0, 0, 1) = (ny, -nx, 0)
        var ax = ny
        var ay = -nx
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
        GLES20.glDeleteTextures(2, texIds, 0)
    }

    companion object {
        private const val DIE_VERT_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uMvMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec3 vNormal;
            varying vec3 vViewPos;
            varying vec2 vUv;
            void main() {
                vec4 viewPos = uMvMatrix * aPosition;
                vViewPos = viewPos.xyz;
                vNormal = normalize(mat3(uMvMatrix) * aNormal);
                vUv = aUv;
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val DIE_FRAG_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec3 vNormal;
            varying vec3 vViewPos;
            varying vec2 vUv;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(vec3(-0.35, 0.65, 0.75));
                vec3 V = normalize(-vViewPos);
                vec3 H = normalize(L + V);

                float diff = max(dot(N, L), 0.0);
                float spec = pow(max(dot(N, H), 0.0), 48.0) * 0.42;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.5) * 0.16;

                vec4 texColor = texture2D(uTexture, vUv);
                vec3 lit = texColor.rgb * (0.42 + 0.68 * diff) + vec3(spec + rim);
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
