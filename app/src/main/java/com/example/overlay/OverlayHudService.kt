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
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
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
import com.example.domain.model.BlockSelectionState
import com.example.domain.model.ControlElementLayout
import com.example.domain.model.CrosshairStyle
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SystemTelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

object OverlayStateBus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _config = MutableStateFlow(OverlayHudConfig())
    val config: StateFlow<OverlayHudConfig> = _config.asStateFlow()

    private val _selection = MutableStateFlow(BlockSelectionState())
    val selection: StateFlow<BlockSelectionState> = _selection.asStateFlow()

    private val _telemetry = MutableStateFlow(SystemTelemetrySnapshot())
    val telemetry: StateFlow<SystemTelemetrySnapshot> = _telemetry.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun updateConfig(newConfig: OverlayHudConfig) {
        _config.value = newConfig
    }

    fun updateSelection(newSelection: BlockSelectionState) {
        _selection.value = newSelection
    }

    fun updateTelemetry(snapshot: SystemTelemetrySnapshot) {
        _telemetry.value = snapshot
    }
}

class OverlayHudService : Service() {

    companion object {
        private const val CHANNEL_ID = "blockcraft_overlay_hud"
        private const val NOTIFICATION_ID = 2666
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"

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
    private var visualParams: WindowManager.LayoutParams? = null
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
            if (fpsWindowStartNs == 0L) fpsWindowStartNs = frameTimeNanos
            frameCount++
            val elapsedNs = frameTimeNanos - fpsWindowStartNs
            val windowNs = if (OverlayStateBus.config.value.ecoFriendlyMode) 1_000_000_000L else 600_000_000L
            if (elapsedNs >= windowNs) {
                val fps = (frameCount * 1_000_000_000.0 / elapsedNs).roundToInt().coerceIn(1, 360)
                currentMeasuredFps = fps
                frameCount = 0
                fpsWindowStartNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val cfg = OverlayStateBus.config.value
            val snap = telemetryManager.captureSnapshot(
                measuredFps = currentMeasuredFps,
                displayMaxHz = deviceMaxHz,
                thermalGuardEnabled = cfg.ecoFriendlyMode
            )
            OverlayStateBus.updateTelemetry(snap)
            refreshHudViews(cfg, OverlayStateBus.selection.value, snap)
            // Eco Mode doubles polling interval to save battery & reduce overhead during servers/recording
            mainHandler.postDelayed(this, if (cfg.ecoFriendlyMode) 2200L else 1000L)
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
        mainHandler.post(ticker)
        OverlayStateBus.setRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        refreshHudViews(
            OverlayStateBus.config.value,
            OverlayStateBus.selection.value,
            OverlayStateBus.telemetry.value
        )
        return START_STICKY
    }

    override fun onDestroy() {
        choreographerRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        mainHandler.removeCallbacks(ticker)
        visualCanvasView?.let { runCatching { windowManager.removeView(it) } }
        hudContainer?.let { runCatching { windowManager.removeView(it) } }
        visualCanvasView = null
        hudContainer = null
        OverlayStateBus.setRunning(false)
        super.onDestroy()
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun detectMaxDisplayHz(): Int = runCatching {
        @Suppress("DEPRECATION")
        val display = windowManager.defaultDisplay
        val max = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
        max.roundToInt().coerceAtLeast(60)
    }.getOrDefault(60)

    private fun attachVisualCanvasOverlay() {
        val canvasView = OverlayVisualCanvasView(this) { id, nx, ny ->
            val current = OverlayStateBus.config.value
            val updated = current.copy(
                controlElements = current.controlElements.map { el ->
                    if (el.id == id) el.copy(xFraction = nx.coerceIn(0.04f, 0.96f), yFraction = ny.coerceIn(0.06f, 0.94f))
                    else el
                }
            )
            OverlayStateBus.updateConfig(updated)
        }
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
            visualParams = params
        }
    }

    private fun updateCanvasTouchability(cfg: OverlayHudConfig) {
        val view = visualCanvasView ?: return
        val params = visualParams ?: return
        val wantsTouch = cfg.customControlsEnabled && (cfg.editLayoutMode || cfg.interactiveGestureHud)
        val newFlags = if (wantsTouch) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        if (params.flags != newFlags) {
            params.flags = newFlags
            runCatching { windowManager.updateViewLayout(view, params) }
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
                setColor(Color.argb(225, 12, 20, 30))
                cornerRadius = dp(999).toFloat()
                setStroke(dp(1.5f), Color.rgb(0, 230, 118))
            }
        }
        pillTextView = pill

        val menuContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.argb(238, 12, 18, 28))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1f), Color.argb(180, 0, 229, 255))
            }
        }
        menuButtonsContainer = menuContent

        val scroll = ScrollView(this).apply {
            visibility = View.GONE
            addView(menuContent)
        }
        menuScrollView = scroll

        root.addView(pill)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(dp(236), dp(290)).apply {
                topMargin = dp(6)
            }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(18)
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false

        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).roundToInt()
                    val dy = (event.rawY - touchY).roundToInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        dragging = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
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
            hudParams = params
        }
    }

    private fun refreshHudViews(
        cfg: OverlayHudConfig,
        selection: BlockSelectionState,
        snap: SystemTelemetrySnapshot
    ) {
        pillTextView?.apply {
            alpha = cfg.hudOpacity.coerceIn(0.35f, 1f)
            val parts = mutableListOf("BC")
            if (cfg.showFpsBadge) parts.add("${snap.measuredFps} FPS (T:${cfg.targetFps})")
            if (cfg.ecoFriendlyMode) parts.add("ECO")
            if (cfg.showChunkBorders) parts.add("16×16")
            if (cfg.customControlsEnabled) parts.add(if (cfg.replaceDefaultButtons) "HUD:REPL" else "CTRL")
            text = parts.joinToString(" • ")
            (background as? GradientDrawable)?.setStroke(
                dp(1.5f),
                if (cfg.ecoFriendlyMode) Color.rgb(174, 234, 0) else Color.rgb(0, 230, 118)
            )
        }

        updateCanvasTouchability(cfg)
        visualCanvasView?.updateState(cfg, selection)

        if (isMenuExpanded) {
            rebuildMenuButtons(cfg, snap)
        }
    }

    private fun rebuildMenuButtons(cfg: OverlayHudConfig, snap: SystemTelemetrySnapshot) {
        val box = menuButtonsContainer ?: return
        box.removeAllViews()

        fun addHeader(title: String) {
            val tv = TextView(this).apply {
                text = title
                setTextColor(Color.rgb(0, 229, 255))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(2), dp(5), dp(2), dp(2))
            }
            box.addView(tv)
        }

        fun addToggle(label: String, enabled: Boolean, activeColor: Int = Color.rgb(0, 230, 118), onClick: () -> Unit) {
            val btn = Button(this).apply {
                text = "$label: ${if (enabled) "ON" else "OFF"}"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(if (enabled) Color.rgb(6, 20, 12) else Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(if (enabled) activeColor else Color.argb(215, 28, 38, 52))
                    cornerRadius = dp(9).toFloat()
                }
                minHeight = 0
                minimumHeight = 0
                setPadding(dp(10), dp(7), dp(10), dp(7))
                setOnClickListener {
                    onClick()
                    val next = OverlayStateBus.config.value
                    refreshHudViews(next, OverlayStateBus.selection.value, snap)
                }
            }
            box.addView(
                btn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            )
        }

        addHeader("BLOCKCRAFT HUD • ${snap.displayMaxHz}Hz PANEL")

        // Chunk Border section
        addToggle("Chunk Border (16×16)", cfg.showChunkBorders, cfg.chunkBorderColorHex) {
            OverlayStateBus.updateConfig(cfg.copy(showChunkBorders = !cfg.showChunkBorders))
        }
        addToggle("64×64 Region Grid", cfg.showRegionGrid64, cfg.regionBorderColorHex) {
            OverlayStateBus.updateConfig(cfg.copy(showRegionGrid64 = !cfg.showRegionGrid64))
        }
        addToggle("1×1 Block Grid", cfg.showBlockGrid1x1, cfg.blockGridColorHex) {
            OverlayStateBus.updateConfig(cfg.copy(showBlockGrid1x1 = !cfg.showBlockGrid1x1))
        }

        addHeader("CIRCULAR CUSTOM CONTROLS")
        addToggle("Custom Controls", cfg.customControlsEnabled) {
            OverlayStateBus.updateConfig(cfg.copy(customControlsEnabled = !cfg.customControlsEnabled))
        }
        addToggle("Replace Default Buttons", cfg.replaceDefaultButtons, Color.rgb(255, 193, 7)) {
            val nextReplace = !cfg.replaceDefaultButtons
            OverlayStateBus.updateConfig(
                cfg.copy(
                    replaceDefaultButtons = nextReplace,
                    customControlsEnabled = if (nextReplace) true else cfg.customControlsEnabled
                )
            )
        }
        addToggle("Edit / Move Layout", cfg.editLayoutMode, Color.rgb(179, 136, 255)) {
            OverlayStateBus.updateConfig(
                cfg.copy(
                    editLayoutMode = !cfg.editLayoutMode,
                    interactiveGestureHud = false,
                    customControlsEnabled = true
                )
            )
        }
        addToggle("Test Gesture HUD", cfg.interactiveGestureHud, Color.rgb(0, 229, 255)) {
            OverlayStateBus.updateConfig(
                cfg.copy(
                    interactiveGestureHud = !cfg.interactiveGestureHud,
                    editLayoutMode = false,
                    customControlsEnabled = true
                )
            )
        }
        addToggle("Center Crosshair", cfg.showCrosshair, Color.rgb(255, 255, 255)) {
            OverlayStateBus.updateConfig(cfg.copy(showCrosshair = !cfg.showCrosshair))
        }

        addHeader("ECO MODE & TARGET FPS")
        addToggle("Eco-Friendly Mode", cfg.ecoFriendlyMode, Color.rgb(174, 234, 0)) {
            OverlayStateBus.updateConfig(cfg.copy(ecoFriendlyMode = !cfg.ecoFriendlyMode))
        }

        val fpsBtn = Button(this).apply {
            text = "Target FPS: ${cfg.targetFps} (Tap to cycle)"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.argb(225, 36, 52, 74))
                cornerRadius = dp(9).toFloat()
                setStroke(dp(1f), Color.rgb(0, 229, 255))
            }
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setOnClickListener {
                val list = OverlayHudConfig.FPS_PRESETS
                val idx = list.indexOf(cfg.targetFps).let { if (it < 0) 0 else (it + 1) % list.size }
                OverlayStateBus.updateConfig(cfg.copy(targetFps = list[idx]))
                refreshHudViews(OverlayStateBus.config.value, OverlayStateBus.selection.value, snap)
            }
        }
        box.addView(
            fpsBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        )

        addToggle("Coords & Block Count", cfg.showCoordinatesHud) {
            OverlayStateBus.updateConfig(cfg.copy(showCoordinatesHud = !cfg.showCoordinatesHud))
        }

        val note = TextView(this).apply {
            text = "Note: HUD controls overlay Minecraft visually; hide/adjust built-in buttons inside Minecraft Settings → Touch."
            setTextColor(Color.argb(190, 200, 214, 230))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setPadding(dp(2), dp(6), dp(2), dp(2))
        }
        box.addView(note)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val appBtn = Button(this).apply {
            text = "Client UI"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(42, 62, 88))
                cornerRadius = dp(8).toFloat()
            }
            minHeight = 0; minimumHeight = 0
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener {
                val i = Intent(this@OverlayHudService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(i)
                isMenuExpanded = false
                menuScrollView?.visibility = View.GONE
            }
        }
        val stopBtn = Button(this).apply {
            text = "Close HUD"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(168, 42, 62))
                cornerRadius = dp(8).toFloat()
            }
            minHeight = 0; minimumHeight = 0
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { stopSelf() }
        }
        row.addView(appBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        row.addView(stopBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BlockCraft Floating HUD",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active floating chunk guide, crosshair, and circular controls overlay."
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayHudService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("BlockCraft HUD Active")
            .setContentText("Tap the floating 'BC' pill to toggle Chunk Borders, Eco Mode & Controls.")
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(0, "Close HUD", stopIntent)
            .build()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).roundToInt()
}

private class OverlayVisualCanvasView(
    context: Context,
    private val onMoveControl: (String, Float, Float) -> Unit
) : View(context) {

    private var config: OverlayHudConfig = OverlayHudConfig()
    private var selection: BlockSelectionState = BlockSelectionState()

    private val pressedIds = mutableSetOf<String>()
    private var sneakLatched = false
    private var sprintLatched = false
    private var flightStatusText = ""
    private var draggingId: String? = null
    private val lastTapTimeMs = mutableMapOf<String, Long>()
    private val downTimeMs = mutableMapOf<String, Long>()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 210, 228, 240)
        textAlign = Paint.Align.CENTER
    }

    fun updateState(cfg: OverlayHudConfig, sel: BlockSelectionState) {
        config = cfg
        selection = sel
        invalidate()
    }

    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!config.customControlsEnabled) return false
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)

        if (config.editLayoutMode) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val hit = findHitControl(event.x, event.y, w, h)
                    draggingId = hit?.id
                    invalidate()
                    return hit != null
                }
                MotionEvent.ACTION_MOVE -> {
                    val id = draggingId ?: return false
                    onMoveControl(id, (event.x / w).coerceIn(0.04f, 0.96f), (event.y / h).coerceIn(0.06f, 0.94f))
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    draggingId = null
                    invalidate()
                    return true
                }
            }
            return false
        }

        if (config.interactiveGestureHud) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val hit = findHitControl(event.x, event.y, w, h) ?: return false
                    val now = SystemClock.uptimeMillis()
                    pressedIds.add(hit.id)
                    downTimeMs[hit.id] = now

                    if (hit.supportsDoubleTap) {
                        val prev = lastTapTimeMs[hit.id] ?: 0L
                        if (now - prev in 40..320) {
                            flightStatusText = when (hit.id) {
                                "jump" -> "DOUBLE-TAP JUMP: Fly / Ascend HUD Feedback"
                                "forward" -> "DOUBLE-TAP FWD: Sprint Burst HUD Feedback"
                                "crouch_sneak" -> "DOUBLE-TAP CROUCH: Descend HUD Feedback"
                                else -> ""
                            }
                            if (hit.id == "forward") sprintLatched = true
                        }
                        lastTapTimeMs[hit.id] = now
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val now = SystemClock.uptimeMillis()
                    pressedIds.toList().forEach { id ->
                        val heldMs = now - (downTimeMs[id] ?: now)
                        if (id == "crouch_sneak") {
                            // Single combined Crouch/Sneak: short tap toggles latch; hold >300ms releases on finger up
                            sneakLatched = if (heldMs < 300L) !sneakLatched else false
                            flightStatusText = if (sneakLatched) "CROUCH / SNEAK: Latched (Tap)" else "CROUCH / SNEAK: Released"
                        } else if (id == "sprint" && heldMs < 350L) {
                            sprintLatched = !sprintLatched
                            flightStatusText = if (sprintLatched) "SPRINT: Latched" else "SPRINT: Off"
                        }
                    }
                    pressedIds.clear()
                    invalidate()
                    return true
                }
            }
        }
        return false
    }

    private fun findHitControl(tx: Float, ty: Float, w: Float, h: Float): ControlElementLayout? {
        return config.controlElements.asReversed().firstOrNull { el ->
            if (!el.visible) return@firstOrNull false
            val cx = el.xFraction * w
            val cy = el.yFraction * h
            val r = dpF(el.sizeDp * config.hudScale) * 0.5f
            hypot(tx - cx, ty - cy) <= r * 1.15f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val opacityAlpha = (config.hudOpacity * 255f).roundToInt().coerceIn(45, 255)

        // 1. True Full-Scale Chunk Borders (16x16), Optional 64x64 (4x4 Chunk) Region Grid, & 1x1 Block Grid
        if (config.showChunkBorders || config.showRegionGrid64 || config.showBlockGrid1x1) {
            drawAlignedChunkGuides(canvas, w, h, opacityAlpha)
        }

        // 2. Coordinates & Selection Block Count HUD Strip
        if (config.showCoordinatesHud) {
            drawCoordsStrip(canvas, w, opacityAlpha)
        }

        // 3. Center Crosshair
        if (config.showCrosshair) {
            drawCrosshair(canvas, w / 2f, h / 2f, opacityAlpha)
        }

        // 4. Circular Custom Controls (গোল গোল বাটন)
        if (config.customControlsEnabled) {
            drawCircularControls(canvas, w, h)
        }
    }

    private fun drawAlignedChunkGuides(canvas: Canvas, w: Float, h: Float, opacityAlpha: Int) {
        // Properly sized, aligned full-screen guide centered on active 16x16 chunk inside a 4x4 chunk (64x64) region
        val regionSizePx = min(w * 0.86f, h * 0.86f)
        val chunkSizePx = regionSizePx / 4f
        val blockSizePx = chunkSizePx / 16f
        val left = (w - regionSizePx) / 2f
        val top = (h - regionSizePx) / 2f
        val baseStroke = dpF(config.borderThicknessDp)

        val activeChunkLeft = left + chunkSizePx * selection.playerPos.regionLocalChunkX
        val activeChunkTop = top + chunkSizePx * selection.playerPos.regionLocalChunkZ

        // 1x1 Block grid inside the active 16x16 chunk
        if (config.showBlockGrid1x1) {
            strokePaint.color = withAlpha(config.blockGridColorHex, (opacityAlpha * 0.45f).roundToInt())
            strokePaint.strokeWidth = dpF(0.75f)
            strokePaint.pathEffect = null
            for (i in 1 until 16) {
                val x = activeChunkLeft + i * blockSizePx
                val y = activeChunkTop + i * blockSizePx
                canvas.drawLine(x, activeChunkTop, x, activeChunkTop + chunkSizePx, strokePaint)
                canvas.drawLine(activeChunkLeft, y, activeChunkLeft + chunkSizePx, y, strokePaint)
            }
        }

        // True 16x16 Chunk borders across neighboring chunks + vertical column corner ticks (Y -64..319)
        if (config.showChunkBorders) {
            strokePaint.color = withAlpha(config.chunkBorderColorHex, (opacityAlpha * 0.65f).roundToInt())
            strokePaint.strokeWidth = baseStroke
            strokePaint.pathEffect = DashPathEffect(floatArrayOf(dpF(6f), dpF(4f)), 0f)
            for (i in 0..4) {
                val x = left + i * chunkSizePx
                val y = top + i * chunkSizePx
                canvas.drawLine(x, top, x, top + regionSizePx, strokePaint)
                canvas.drawLine(left, y, left + regionSizePx, y, strokePaint)
            }
            // Active chunk solid highlight
            strokePaint.pathEffect = null
            strokePaint.color = withAlpha(config.chunkBorderColorHex, opacityAlpha)
            strokePaint.strokeWidth = baseStroke * 1.35f
            canvas.drawRect(
                activeChunkLeft,
                activeChunkTop,
                activeChunkLeft + chunkSizePx,
                activeChunkTop + chunkSizePx,
                strokePaint
            )
            // Vertical column corner markers (full height Y -64..319 indicator)
            fillPaint.color = withAlpha(config.chunkBorderColorHex, opacityAlpha)
            val cornerR = dpF(3.5f)
            canvas.drawCircle(activeChunkLeft, activeChunkTop, cornerR, fillPaint)
            canvas.drawCircle(activeChunkLeft + chunkSizePx, activeChunkTop, cornerR, fillPaint)
            canvas.drawCircle(activeChunkLeft, activeChunkTop + chunkSizePx, cornerR, fillPaint)
            canvas.drawCircle(activeChunkLeft + chunkSizePx, activeChunkTop + chunkSizePx, cornerR, fillPaint)
        }

        // Optional 64x64 (4x4 Chunk) Region macro border
        if (config.showRegionGrid64) {
            strokePaint.pathEffect = null
            strokePaint.color = withAlpha(config.regionBorderColorHex, opacityAlpha)
            strokePaint.strokeWidth = baseStroke * 1.8f
            canvas.drawRect(left, top, left + regionSizePx, top + regionSizePx, strokePaint)
        }
    }

    private fun drawCoordsStrip(canvas: Canvas, w: Float, opacityAlpha: Int) {
        val p = selection.playerPos
        val m = if (config.showBlockCountHud && selection.isVisible) selection.measurement else null
        val label = buildString {
            append("XYZ ${p.x},${p.y},${p.z} | Ch ${p.chunkX},${p.chunkZ} (${p.localX},${p.localZ}) | Reg ${p.regionX},${p.regionZ}")
            if (m != null) append(" | Sel ${m.widthX}×${m.lengthZ}×${m.heightY} (${m.totalSelectedBlocks})")
        }
        textPaint.textSize = dpF(10f)
        val tw = textPaint.measureText(label) + dpF(18f)
        val rect = RectF((w - tw) / 2f, dpF(8f), (w + tw) / 2f, dpF(28f))
        fillPaint.color = Color.argb((opacityAlpha * 0.78f).roundToInt(), 10, 16, 26)
        canvas.drawRoundRect(rect, dpF(10f), dpF(10f), fillPaint)
        textPaint.color = Color.WHITE
        canvas.drawText(label, w / 2f, dpF(21.5f), textPaint)
    }

    private fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float, opacityAlpha: Int) {
        val arm = dpF(config.crosshairSizeDp * 0.5f)
        val color = withAlpha(config.crosshairColorHex, opacityAlpha)
        strokePaint.pathEffect = null
        strokePaint.color = color
        strokePaint.strokeWidth = dpF(2f)
        fillPaint.color = color

        when (config.crosshairStyle) {
            CrosshairStyle.PLUS -> {
                canvas.drawLine(cx - arm, cy, cx + arm, cy, strokePaint)
                canvas.drawLine(cx, cy - arm, cx, cy + arm, strokePaint)
            }
            CrosshairStyle.DOT -> {
                canvas.drawCircle(cx, cy, dpF(3f).coerceAtLeast(arm * 0.25f), fillPaint)
            }
            CrosshairStyle.CIRCLE -> {
                canvas.drawCircle(cx, cy, arm * 0.85f, strokePaint)
                canvas.drawCircle(cx, cy, dpF(1.8f), fillPaint)
            }
            CrosshairStyle.PVP_CROSS -> {
                val gap = arm * 0.35f
                canvas.drawLine(cx - arm, cy, cx - gap, cy, strokePaint)
                canvas.drawLine(cx + gap, cy, cx + arm, cy, strokePaint)
                canvas.drawLine(cx, cy + gap, cx, cy + arm, strokePaint)
                canvas.drawCircle(cx, cy, dpF(1.6f), fillPaint)
            }
        }
    }

    private fun drawCircularControls(canvas: Canvas, w: Float, h: Float) {
        if (config.editLayoutMode || (config.interactiveGestureHud && flightStatusText.isNotEmpty())) {
            val banner = if (config.editLayoutMode) {
                "EDIT LAYOUT MODE — Drag any circular button to reposition"
            } else {
                flightStatusText
            }
            textPaint.textSize = dpF(10.5f)
            val bw = textPaint.measureText(banner) + dpF(22f)
            val rect = RectF((w - bw) / 2f, dpF(34f), (w + bw) / 2f, dpF(54f))
            fillPaint.color = Color.argb(215, 16, 28, 42)
            canvas.drawRoundRect(rect, dpF(10f), dpF(10f), fillPaint)
            textPaint.color = Color.rgb(0, 230, 118)
            canvas.drawText(banner, w / 2f, dpF(47.5f), textPaint)
        }

        config.controlElements.forEach { el ->
            if (!el.visible) return@forEach
            val cx = el.xFraction * w
            val cy = el.yFraction * h
            val r = dpF(el.sizeDp * config.hudScale) * 0.5f
            val isPressed = pressedIds.contains(el.id) || draggingId == el.id
            val isLatched = (el.id == "crouch_sneak" && sneakLatched) || (el.id == "sprint" && sprintLatched)
            val btnAlpha = (el.opacity * config.hudOpacity * 255f).roundToInt().coerceIn(50, 245)

            fillPaint.color = when {
                isPressed -> Color.argb(btnAlpha, 0, 230, 118)
                isLatched -> Color.argb(btnAlpha, 255, 193, 7)
                config.replaceDefaultButtons -> Color.argb((btnAlpha * 0.82f).roundToInt(), 14, 22, 34)
                else -> Color.argb((btnAlpha * 0.55f).roundToInt(), 18, 28, 40)
            }
            canvas.drawCircle(cx, cy, r, fillPaint)

            strokePaint.pathEffect = null
            strokePaint.strokeWidth = dpF(if (isPressed || isLatched) 2.5f else 1.5f)
            strokePaint.color = when {
                draggingId == el.id -> Color.rgb(179, 136, 255)
                isLatched -> Color.rgb(255, 224, 130)
                config.replaceDefaultButtons -> Color.argb(btnAlpha, 0, 230, 118)
                else -> Color.argb(btnAlpha, 0, 229, 255)
            }
            canvas.drawCircle(cx, cy, r, strokePaint)

            textPaint.color = if (isPressed || isLatched) Color.rgb(8, 20, 12) else Color.WHITE
            textPaint.textSize = (r * 0.42f).coerceIn(dpF(7.5f), dpF(12.5f))
            val hasSub = el.subLabel.isNotBlank() && r >= dpF(19f)
            canvas.drawText(el.label, cx, cy + if (hasSub) -dpF(1f) else textPaint.textSize * 0.35f, textPaint)
            if (hasSub) {
                subTextPaint.color = if (isPressed || isLatched) Color.rgb(12, 34, 18) else Color.argb(215, 200, 225, 240)
                subTextPaint.textSize = (r * 0.30f).coerceIn(dpF(6.5f), dpF(9.5f))
                canvas.drawText(el.subLabel, cx, cy + subTextPaint.textSize + dpF(2.5f), subTextPaint)
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
