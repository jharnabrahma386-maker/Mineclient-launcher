package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SystemTelemetryManager
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SystemTelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

object OverlayStateBus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _config = MutableStateFlow(OverlayHudConfig())
    val config: StateFlow<OverlayHudConfig> = _config.asStateFlow()

    private val _telemetry = MutableStateFlow(SystemTelemetrySnapshot())
    val telemetry: StateFlow<SystemTelemetrySnapshot> = _telemetry.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun updateConfig(newConfig: OverlayHudConfig) {
        _config.value = newConfig
    }

    fun updateTelemetry(snapshot: SystemTelemetrySnapshot) {
        _telemetry.value = snapshot
    }
}

class OverlayHudService : Service() {

    companion object {
        private const val CHANNEL_ID = "blockcraft_overlay_hud"
        private const val NOTIFICATION_ID = 2670
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        const val ACTION_REFRESH = "com.example.overlay.ACTION_REFRESH"

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, OverlayHudService::class.java)
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, OverlayHudService::class.java))
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var telemetryManager: SystemTelemetryManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var visualCanvasView: OverlayVisualCanvasView? = null
    private var hudContainer: LinearLayout? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var pillTextView: TextView? = null
    private var menuScrollView: ScrollView? = null
    private var menuButtonsContainer: LinearLayout? = null
    private var isMenuExpanded = false

    private var frameCount = 0
    private var fpsWindowStartNs = 0L
    private var currentMeasuredFps = 60
    private var deviceMaxHz = 60
    private var choreographerRunning = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerRunning) return
            if (fpsWindowStartNs == 0L) {
                fpsWindowStartNs = frameTimeNanos
            }
            frameCount++
            val elapsedNs = frameTimeNanos - fpsWindowStartNs
            if (elapsedNs >= 500_000_000L) {
                val fps = (frameCount * 1_000_000_000.0 / elapsedNs).roundToInt().coerceIn(1, 360)
                currentMeasuredFps = fps
                frameCount = 0
                fpsWindowStartNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val telemetryTicker = object : Runnable {
        override fun run() {
            val cfg = OverlayStateBus.config.value
            val snapshot = telemetryManager.captureSnapshot(
                measuredFps = currentMeasuredFps,
                displayMaxHz = deviceMaxHz,
                thermalGuardEnabled = cfg.thermalGuardEnabled
            )
            OverlayStateBus.updateTelemetry(snapshot)
            refreshHudViews(cfg, snapshot)
            mainHandler.postDelayed(this, if (snapshot.thermalThrottleEngaged) 1500L else 850L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        telemetryManager = SystemTelemetryManager(applicationContext)
        deviceMaxHz = detectMaxDisplayHz()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        attachVisualCanvasOverlay()
        attachFloatingHudPill()

        choreographerRunning = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
        mainHandler.post(telemetryTicker)
        OverlayStateBus.setRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val cfg = OverlayStateBus.config.value
        refreshHudViews(cfg, OverlayStateBus.telemetry.value)
        return START_STICKY
    }

    override fun onDestroy() {
        choreographerRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(telemetryTicker)
        visualCanvasView?.let { runCatching { windowManager.removeView(it) } }
        hudContainer?.let { runCatching { windowManager.removeView(it) } }
        visualCanvasView = null
        hudContainer = null
        OverlayStateBus.setRunning(false)
        super.onDestroy()
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun detectMaxDisplayHz(): Int {
        return runCatching {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay
            val max = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
            max.roundToInt().coerceAtLeast(60)
        }.getOrDefault(60)
    }

    private fun attachVisualCanvasOverlay() {
        val canvasView = OverlayVisualCanvasView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        runCatching {
            windowManager.addView(canvasView, params)
            visualCanvasView = canvasView
        }
    }

    private fun attachFloatingHudPill() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }

        val pill = TextView(this).apply {
            text = "BC • 60 FPS"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.argb(220, 14, 22, 32))
                cornerRadius = dp(999).toFloat()
                setStroke(dp(1.5f), Color.rgb(34, 211, 138))
            }
        }
        pillTextView = pill

        val buttonsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.argb(236, 12, 18, 28))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1.2f), Color.rgb(34, 211, 238))
            }
        }
        menuButtonsContainer = buttonsCol

        val scroll = ScrollView(this).apply {
            visibility = View.GONE
            addView(buttonsCol)
        }
        menuScrollView = scroll

        root.addView(pill)
        val scrollLp = LinearLayout.LayoutParams(dp(230), dp(250)).apply {
            topMargin = dp(6)
        }
        root.addView(scroll, scrollLp)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(16)
        }
        hudParams = params

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).roundToInt()
                    val dy = (event.rawY - touchStartY).roundToInt()
                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        isDragging = true
                        params.x = (startX + dx).coerceAtLeast(0)
                        params.y = (startY + dy).coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        isMenuExpanded = !isMenuExpanded
                        scroll.visibility = if (isMenuExpanded) View.VISIBLE else View.GONE
                        if (isMenuExpanded) {
                            rebuildMenuButtons(OverlayStateBus.config.value, OverlayStateBus.telemetry.value)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(root, params)
            hudContainer = root
        }
    }

    private fun refreshHudViews(cfg: OverlayHudConfig, snap: SystemTelemetrySnapshot) {
        val parts = mutableListOf("BC")
        if (cfg.showFpsMonitor) {
            parts.add("${snap.measuredFps} FPS")
        }
        if (cfg.showMemoryMonitor && snap.totalRamMb > 0) {
            val pct = (snap.ramUsageFraction * 100f).roundToInt()
            parts.add("RAM ${pct}%")
        }
        if (cfg.showThermalMonitor && snap.batteryTempC > 0f) {
            val tempStr = String.format("%.1f°C", snap.batteryTempC)
            parts.add(if (snap.thermalThrottleEngaged) "HOT $tempStr" else tempStr)
        }
        if (cfg.dynamicZoomEnabled) {
            parts.add("${cfg.zoomMultiplier}x")
        }

        pillTextView?.apply {
            text = parts.joinToString(" • ")
            alpha = cfg.hudOpacity.coerceIn(0.35f, 1f)
            val borderCol = when {
                snap.thermalThrottleEngaged -> Color.rgb(245, 158, 11)
                cfg.dynamicZoomEnabled -> Color.rgb(34, 211, 238)
                else -> Color.rgb(34, 211, 138)
            }
            (background as? GradientDrawable)?.setStroke(dp(1.5f), borderCol)
        }

        visualCanvasView?.apply {
            updateState(cfg)
            invalidate()
        }

        if (isMenuExpanded) {
            rebuildMenuButtons(cfg, snap)
        }
    }

    private fun rebuildMenuButtons(cfg: OverlayHudConfig, snap: SystemTelemetrySnapshot) {
        val col = menuButtonsContainer ?: return
        col.removeAllViews()

        val header = TextView(this).apply {
            text = "BLOCKCRAFT HUD • ${cfg.targetFps} FPS Target (${snap.displayMaxHz}Hz Max)"
            setTextColor(Color.rgb(34, 211, 238))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), 0, dp(4), dp(6))
        }
        col.addView(header)

        if (snap.totalRamMb > 0) {
            val ramInfo = TextView(this).apply {
                text = "RAM: ${snap.usedRamMb}/${snap.totalRamMb} MB • Temp: ${String.format("%.1f°C", snap.batteryTempC)} (${snap.thermalLevel.label})"
                setTextColor(if (snap.thermalThrottleEngaged) Color.rgb(251, 191, 36) else Color.LTGRAY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                setPadding(dp(4), 0, dp(4), dp(6))
            }
            col.addView(ramInfo)
        }

        fun addToggle(label: String, active: Boolean, onClick: () -> Unit) {
            val btn = Button(this).apply {
                text = if (active) "● $label: ON" else "○ $label: OFF"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(if (active) Color.rgb(6, 28, 14) else Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(if (active) Color.rgb(34, 211, 138) else Color.rgb(30, 41, 59))
                    cornerRadius = dp(9).toFloat()
                }
                minimumHeight = 0
                minHeight = dp(34)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener {
                    onClick()
                    refreshHudViews(OverlayStateBus.config.value, OverlayStateBus.telemetry.value)
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
            col.addView(btn, lp)
        }

        addToggle("FPS Monitor", cfg.showFpsMonitor) {
            OverlayStateBus.updateConfig(cfg.copy(showFpsMonitor = !cfg.showFpsMonitor))
        }
        addToggle("Memory Monitor", cfg.showMemoryMonitor) {
            OverlayStateBus.updateConfig(cfg.copy(showMemoryMonitor = !cfg.showMemoryMonitor))
        }
        addToggle("Chunk Borders Guide", cfg.showChunkBorders) {
            OverlayStateBus.updateConfig(cfg.copy(showChunkBorders = !cfg.showChunkBorders))
        }
        addToggle("Zoom Scope (${cfg.zoomMultiplier}x)", cfg.dynamicZoomEnabled) {
            OverlayStateBus.updateConfig(cfg.copy(dynamicZoomEnabled = !cfg.dynamicZoomEnabled))
        }
        addToggle("PvP Crosshair", cfg.showCrosshair) {
            OverlayStateBus.updateConfig(cfg.copy(showCrosshair = !cfg.showCrosshair))
        }
        addToggle("Control Layout (${cfg.controlPreset.label})", cfg.showControlLayout) {
            OverlayStateBus.updateConfig(cfg.copy(showControlLayout = !cfg.showControlLayout))
        }
        addToggle("Thermal Guard", cfg.thermalGuardEnabled) {
            OverlayStateBus.updateConfig(cfg.copy(thermalGuardEnabled = !cfg.thermalGuardEnabled))
        }

        // Cycle zoom multiplier button
        val zoomCycle = Button(this).apply {
            text = "Cycle Zoom: ${cfg.zoomMultiplier}x →"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.rgb(34, 211, 238))
            background = GradientDrawable().apply {
                setColor(Color.rgb(22, 34, 52))
                cornerRadius = dp(9).toFloat()
            }
            minHeight = dp(32)
            setOnClickListener {
                val next = when {
                    cfg.zoomMultiplier < 1.8f -> 2.0f
                    cfg.zoomMultiplier < 2.8f -> 3.0f
                    cfg.zoomMultiplier < 3.8f -> 4.0f
                    else -> 1.5f
                }
                OverlayStateBus.updateConfig(cfg.copy(dynamicZoomEnabled = true, zoomMultiplier = next))
                refreshHudViews(OverlayStateBus.config.value, OverlayStateBus.telemetry.value)
            }
        }
        col.addView(
            zoomCycle,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
        )

        val openAppBtn = Button(this).apply {
            text = "Open BlockCraft Studio"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(67, 56, 202))
                cornerRadius = dp(9).toFloat()
            }
            minHeight = dp(32)
            setOnClickListener {
                isMenuExpanded = false
                menuScrollView?.visibility = View.GONE
                val launch = Intent(this@OverlayHudService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            }
        }
        col.addView(
            openAppBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
        )

        val closeBtn = Button(this).apply {
            text = "Close Overlay"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(185, 28, 28))
                cornerRadius = dp(9).toFloat()
            }
            minHeight = dp(32)
            setOnClickListener { stopSelf() }
        }
        col.addView(
            closeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BlockCraft In-Game HUD Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active floating FPS, RAM, thermal & chunk guide overlay."
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, OverlayHudService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("BlockCraft HUD Overlay Active")
            .setContentText("Tap floating BC pill over Minecraft to open modular menu.")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop Overlay", stopPending)
            .build()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()
}

private class OverlayVisualCanvasView(context: Context) : View(context) {

    private var config: OverlayHudConfig = OverlayHudConfig()

    private val chunkMajorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 250, 204, 21)
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    private val chunkSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(64, 34, 211, 238)
        strokeWidth = 1.2f
        style = Paint.Style.STROKE
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 250, 204, 21)
        textSize = 26f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val zoomRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 34, 211, 238)
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }
    private val zoomShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 6, 12, 22)
        style = Paint.Style.STROKE
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 74, 222, 128)
        strokeWidth = 3f
    }
    private val ctrlFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(60, 15, 23, 42)
        style = Paint.Style.FILL
    }
    private val ctrlStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(175, 56, 189, 248)
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }
    private val ctrlTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 241, 245, 249)
        textSize = 24f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    fun updateState(newConfig: OverlayHudConfig) {
        config = newConfig
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val alphaScale = config.hudOpacity.coerceIn(0.3f, 1f)

        // 1. Toggleable Chunk Borders Visual Guide (16x16 grid overlay)
        if (config.showChunkBorders) {
            chunkMajorPaint.alpha = (150 * alphaScale).roundToInt()
            chunkSubPaint.alpha = (70 * alphaScale).roundToInt()
            val cols = 16
            val rows = 8
            val cellW = w / cols
            val cellH = h / rows
            for (i in 1 until cols) {
                val x = i * cellW
                canvas.drawLine(x, 0f, x, h, if (i % 4 == 0) chunkMajorPaint else chunkSubPaint)
            }
            for (j in 1 until rows) {
                val y = j * cellH
                canvas.drawLine(0f, y, w, y, if (j % 4 == 0) chunkMajorPaint else chunkSubPaint)
            }
            canvas.drawText("CHUNK BORDER GUIDE (16×16)", 24f, h - 24f, labelPaint)
        }

        val cx = w / 2f
        val cy = h / 2f

        // 2. Dynamic Zoom Scope / Reticle HUD
        if (config.dynamicZoomEnabled) {
            val baseRadius = min(w, h) * (0.40f / (config.zoomMultiplier * 0.55f)).coerceIn(0.14f, 0.36f)
            zoomShadePaint.strokeWidth = min(w, h) * 0.16f
            canvas.drawCircle(cx, cy, baseRadius + zoomShadePaint.strokeWidth * 0.5f, zoomShadePaint)
            canvas.drawCircle(cx, cy, baseRadius, zoomRingPaint)
            canvas.drawLine(cx - baseRadius, cy, cx - 18f, cy, zoomRingPaint)
            canvas.drawLine(cx + 18f, cy, cx + baseRadius, cy, zoomRingPaint)
            canvas.drawLine(cx, cy - baseRadius, cx, cy - 18f, zoomRingPaint)
            canvas.drawLine(cx, cy + 18f, cx, cy + baseRadius, zoomRingPaint)
            labelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("OPTICAL ZOOM ${config.zoomMultiplier}×", cx, cy + baseRadius + 36f, labelPaint)
            labelPaint.textAlign = Paint.Align.LEFT
        }

        // 3. Center PvP Crosshair
        if (config.showCrosshair || config.dynamicZoomEnabled) {
            val len = 14f * config.hudScale
            canvas.drawLine(cx - len, cy, cx - 4f, cy, crosshairPaint)
            canvas.drawLine(cx + 4f, cy, cx + len, cy, crosshairPaint)
            canvas.drawLine(cx, cy - len, cx, cy - 4f, crosshairPaint)
            canvas.drawLine(cx, cy + 4f, cx, cy + len, crosshairPaint)
        }

        // 4. Customizable Control Layout Overlay Guides
        if (config.showControlLayout) {
            val density = resources.displayMetrics.density
            ctrlFillPaint.alpha = (75 * alphaScale).roundToInt()
            ctrlStrokePaint.alpha = (185 * alphaScale).roundToInt()
            config.controlElements.forEach { el ->
                val ex = (el.xFraction * w).coerceIn(0f, w)
                val ey = (el.yFraction * h).coerceIn(0f, h)
                val radius = (el.sizeDp * density * 0.5f * config.hudScale).coerceAtLeast(24f)
                canvas.drawCircle(ex, ey, radius, ctrlFillPaint)
                canvas.drawCircle(ex, ey, radius, ctrlStrokePaint)
                ctrlTextPaint.textSize = (11f * density * config.hudScale).coerceIn(18f, 38f)
                val textY = ey - (ctrlTextPaint.descent() + ctrlTextPaint.ascent()) / 2f
                canvas.drawText(el.label, ex, textY, ctrlTextPaint)
            }
        }
    }
}
