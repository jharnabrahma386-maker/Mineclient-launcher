package com.example.ui.components

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinUvMap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

@Composable
fun Skin3DPreview(
    pixels: IntArray,
    modelType: SkinModelType,
    modifier: Modifier = Modifier,
    showOverlay: Boolean = true,
    autoAnimate: Boolean = true,
    initialYaw: Float = 25f
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var surfaceReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(150L)
        surfaceReady = true
    }

    Box(modifier = modifier) {
        if (!surfaceReady) {
            SkinFrontThumbnail(
                pixels = pixels,
                modelType = modelType,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val glView = remember {
                SkinGlSurfaceView(context, initialYaw)
            }
            var lastPixelsRef by remember { mutableStateOf<IntArray?>(null) }

            LaunchedEffect(pixels, modelType, showOverlay, autoAnimate) {
                val pixelsChanged = lastPixelsRef !== pixels
                if (pixelsChanged) {
                    lastPixelsRef = pixels
                    val copy = pixels.copyOf()
                    glView.queueEvent {
                        glView.renderer.updateState(copy, modelType, showOverlay, autoAnimate)
                    }
                } else {
                    glView.queueEvent {
                        glView.renderer.updateFlags(modelType, showOverlay, autoAnimate)
                    }
                }
                val targetMode = if (autoAnimate) {
                    GLSurfaceView.RENDERMODE_CONTINUOUSLY
                } else {
                    GLSurfaceView.RENDERMODE_WHEN_DIRTY
                }
                if (glView.renderMode != targetMode) {
                    glView.renderMode = targetMode
                }
                glView.requestRender()
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> glView.onResume()
                        Lifecycle.Event.ON_PAUSE -> glView.onPause()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    glView.onPause()
                }
            }

            AndroidView(
                factory = { glView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private class SkinGlSurfaceView(context: Context, initialYaw: Float) : GLSurfaceView(context) {
    val renderer = SkinCharacterRenderer(initialYaw)
    private var prevX = 0f
    private var prevY = 0f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                renderer.zoom = (renderer.zoom / detector.scaleFactor).coerceIn(24f, 68f)
                requestRender()
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderMediaOverlay(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        if (!scaleDetector.isInProgress) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    prevX = event.x
                    prevY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - prevX
                    val dy = event.y - prevY
                    renderer.yaw += dx * 0.55f
                    renderer.pitch = (renderer.pitch + dy * 0.45f).coerceIn(-65f, 65f)
                    prevX = event.x
                    prevY = event.y
                    requestRender()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
        }
        return true
    }
}

private class SkinCharacterRenderer(initialYaw: Float) : GLSurfaceView.Renderer {

    @Volatile var yaw: Float = initialYaw
    @Volatile var pitch: Float = 10f
    @Volatile var zoom: Float = 42f

    private var pendingPixels: IntArray? = null
    private var lastUploadedPixels: IntArray? = null
    private var modelType: SkinModelType = SkinModelType.CLASSIC
    private var showOverlay: Boolean = true
    private var autoAnimate: Boolean = true
    private var textureId: Int = 0
    private var programId: Int = 0
    private val startTimeMs = System.currentTimeMillis()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var cachedModelType: SkinModelType? = null
    private val baseMeshes = mutableMapOf<BodyPart, FloatBuffer>()
    private val overlayMeshes = mutableMapOf<BodyPart, FloatBuffer>()

    fun updateState(pixels: IntArray, model: SkinModelType, overlay: Boolean, animate: Boolean) {
        pendingPixels = pixels
        lastUploadedPixels = pixels
        modelType = model
        showOverlay = overlay
        autoAnimate = animate
    }

    fun updateFlags(model: SkinModelType, overlay: Boolean, animate: Boolean) {
        modelType = model
        showOverlay = overlay
        autoAnimate = animate
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        // Restore texture if EGL context was recreated after backgrounding/launching Minecraft
        if (pendingPixels == null && lastUploadedPixels != null) {
            pendingPixels = lastUploadedPixels
        }

        rebuildMeshes(modelType)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.perspectiveM(projMatrix, 0, 38f, ratio, 1f, 200f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        pendingPixels?.let { px ->
            uploadBitmapTexture(px)
            pendingPixels = null
        }
        if (cachedModelType != modelType) {
            rebuildMeshes(modelType)
        }

        val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000f
        val swing = if (autoAnimate) sin(elapsed * 2.1f) * 14f else 0f
        val bob = if (autoAnimate) sin(elapsed * 4.2f) * 0.25f else 0f

        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, zoom, 0f, -1f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(programId)
        val posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        val uvHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
        val mvpHandle = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        val texHandle = GLES20.glGetUniformLocation(programId, "uTexture")

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(texHandle, 0)

        val armOffsetX = if (modelType == SkinModelType.SLIM) 5.5f else 6.0f

        drawPart(BodyPart.HEAD, 0f, 10f + bob, 0f, 0f, posHandle, uvHandle, mvpHandle, false)
        drawPart(BodyPart.BODY, 0f, 0f + bob, 0f, 0f, posHandle, uvHandle, mvpHandle, false)
        drawPart(BodyPart.RIGHT_ARM, -armOffsetX, 0f + bob, 0f, swing, posHandle, uvHandle, mvpHandle, false, pivotTop = true)
        drawPart(BodyPart.LEFT_ARM, armOffsetX, 0f + bob, 0f, -swing, posHandle, uvHandle, mvpHandle, false, pivotTop = true)
        drawPart(BodyPart.RIGHT_LEG, -2f, -12f + bob, 0f, -swing * 0.7f, posHandle, uvHandle, mvpHandle, false, pivotTop = true)
        drawPart(BodyPart.LEFT_LEG, 2f, -12f + bob, 0f, swing * 0.7f, posHandle, uvHandle, mvpHandle, false, pivotTop = true)

        if (showOverlay) {
            drawPart(BodyPart.HEAD, 0f, 10f + bob, 0f, 0f, posHandle, uvHandle, mvpHandle, true)
            drawPart(BodyPart.BODY, 0f, 0f + bob, 0f, 0f, posHandle, uvHandle, mvpHandle, true)
            drawPart(BodyPart.RIGHT_ARM, -armOffsetX, 0f + bob, 0f, swing, posHandle, uvHandle, mvpHandle, true, pivotTop = true)
            drawPart(BodyPart.LEFT_ARM, armOffsetX, 0f + bob, 0f, -swing, posHandle, uvHandle, mvpHandle, true, pivotTop = true)
            drawPart(BodyPart.RIGHT_LEG, -2f, -12f + bob, 0f, -swing * 0.7f, posHandle, uvHandle, mvpHandle, true, pivotTop = true)
            drawPart(BodyPart.LEFT_LEG, 2f, -12f + bob, 0f, swing * 0.7f, posHandle, uvHandle, mvpHandle, true, pivotTop = true)
        }
    }

    private fun drawPart(
        part: BodyPart,
        tx: Float,
        ty: Float,
        tz: Float,
        limbSwingDeg: Float,
        posHandle: Int,
        uvHandle: Int,
        mvpHandle: Int,
        isOverlay: Boolean,
        pivotTop: Boolean = false
    ) {
        val buffer = (if (isOverlay) overlayMeshes[part] else baseMeshes[part]) ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (pivotTop && limbSwingDeg != 0f) {
            Matrix.translateM(modelMatrix, 0, 0f, 6f, 0f)
            Matrix.rotateM(modelMatrix, 0, limbSwingDeg, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, -6f, 0f)
        }
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)

        buffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 20, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, 20, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
    }

    private fun uploadBitmapTexture(pixels: IntArray) {
        val bmp = SkinPixelUtils.pixelsToBitmap(pixels)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
    }

    private fun rebuildMeshes(model: SkinModelType) {
        cachedModelType = model
        baseMeshes.clear()
        overlayMeshes.clear()
        val armW = if (model == SkinModelType.SLIM) 3f else 4f
        val specs = mapOf(
            BodyPart.HEAD to Triple(8f, 8f, 8f),
            BodyPart.BODY to Triple(8f, 12f, 4f),
            BodyPart.RIGHT_ARM to Triple(armW, 12f, 4f),
            BodyPart.LEFT_ARM to Triple(armW, 12f, 4f),
            BodyPart.RIGHT_LEG to Triple(4f, 12f, 4f),
            BodyPart.LEFT_LEG to Triple(4f, 12f, 4f)
        )
        specs.forEach { (part, dims) ->
            val (w, h, d) = dims
            baseMeshes[part] = buildBoxBuffer(part, SkinLayer.BASE, model, w, h, d, inflate = 0f)
            val inflate = if (part == BodyPart.HEAD) 0.55f else 0.35f
            overlayMeshes[part] = buildBoxBuffer(part, SkinLayer.OVERLAY, model, w, h, d, inflate = inflate)
        }
    }

    private fun buildBoxBuffer(
        part: BodyPart,
        layer: SkinLayer,
        model: SkinModelType,
        w: Float,
        h: Float,
        d: Float,
        inflate: Float
    ): FloatBuffer {
        val hw = w / 2f + inflate
        val hh = h / 2f + inflate
        val hd = d / 2f + inflate
        val verts = FloatArray(36 * 5)
        var idx = 0

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            face: CubeFace
        ) {
            val rect = SkinUvMap.getFaceRect(part, face, layer, model)
            val u0 = rect.x / 64f
            val v0 = rect.y / 64f
            val u1 = (rect.x + rect.width) / 64f
            val v1 = (rect.y + rect.height) / 64f

            fun put(x: Float, y: Float, z: Float, u: Float, v: Float) {
                verts[idx++] = x; verts[idx++] = y; verts[idx++] = z
                verts[idx++] = u; verts[idx++] = v
            }
            put(x0, y0, z0, u0, v0)
            put(x1, y1, z1, u0, v1)
            put(x2, y2, z2, u1, v1)
            put(x0, y0, z0, u0, v0)
            put(x2, y2, z2, u1, v1)
            put(x3, y3, z3, u1, v0)
        }

        addQuad(-hw, hh, hd, -hw, -hh, hd, hw, -hh, hd, hw, hh, hd, CubeFace.FRONT)
        addQuad(hw, hh, -hd, hw, -hh, -hd, -hw, -hh, -hd, -hw, hh, -hd, CubeFace.BACK)
        addQuad(-hw, hh, -hd, -hw, -hh, -hd, -hw, -hh, hd, -hw, hh, hd, CubeFace.RIGHT)
        addQuad(hw, hh, hd, hw, -hh, hd, hw, -hh, -hd, hw, hh, -hd, CubeFace.LEFT)
        addQuad(-hw, hh, -hd, -hw, hh, hd, hw, hh, hd, hw, hh, -hd, CubeFace.TOP)
        addQuad(-hw, -hh, hd, -hw, -hh, -hd, hw, -hh, -hd, hw, -hh, hd, CubeFace.BOTTOM)

        return ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(verts)
                position(0)
            }
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = aTexCoord;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            void main() {
                vec4 color = texture2D(uTexture, vTexCoord);
                if (color.a < 0.05) discard;
                gl_FragColor = color;
            }
        """
    }
}
