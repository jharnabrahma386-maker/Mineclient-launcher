package com.example.domain.model

enum class ControlLayoutPreset(val label: String) {
    CLASSIC_THUMB("Classic Thumb"),
    FOUR_FINGER_CLAW("4-Finger Claw"),
    PRO_PVP("Pro PvP"),
    MINIMALIST("Minimalist")
}

data class ControlElementLayout(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val sizeDp: Float
)

data class OverlayHudConfig(
    val autoStartOnLaunch: Boolean = true,
    val targetFps: Int = 120,
    val showFpsMonitor: Boolean = true,
    val showMemoryMonitor: Boolean = true,
    val showThermalMonitor: Boolean = true,
    val showChunkBorders: Boolean = false,
    val dynamicZoomEnabled: Boolean = false,
    val zoomMultiplier: Float = 2.0f,
    val showCrosshair: Boolean = false,
    val showControlLayout: Boolean = false,
    val hudOpacity: Float = 0.85f,
    val hudScale: Float = 1.0f,
    val thermalGuardEnabled: Boolean = true,
    val memoryAutoTrimEnabled: Boolean = true,
    val controlPreset: ControlLayoutPreset = ControlLayoutPreset.CLASSIC_THUMB,
    val controlElements: List<ControlElementLayout> = defaultControlsForPreset(ControlLayoutPreset.CLASSIC_THUMB)
) {
    companion object {
        val FPS_PRESETS = listOf(60, 90, 120, 144, 240, 300)

        fun defaultControlsForPreset(preset: ControlLayoutPreset): List<ControlElementLayout> = when (preset) {
            ControlLayoutPreset.CLASSIC_THUMB -> listOf(
                ControlElementLayout("dpad", "MOVE", 0.13f, 0.72f, 88f),
                ControlElementLayout("jump", "JMP", 0.86f, 0.74f, 58f),
                ControlElementLayout("crouch", "SNK", 0.77f, 0.80f, 46f),
                ControlElementLayout("sprint", "SPR", 0.13f, 0.48f, 44f),
                ControlElementLayout("attack", "ATK", 0.87f, 0.52f, 54f),
                ControlElementLayout("zoom_btn", "ZOM", 0.78f, 0.42f, 42f)
            )
            ControlLayoutPreset.FOUR_FINGER_CLAW -> listOf(
                ControlElementLayout("dpad", "MOVE", 0.13f, 0.74f, 82f),
                ControlElementLayout("attack", "ATK", 0.14f, 0.24f, 58f),
                ControlElementLayout("jump", "JMP", 0.86f, 0.24f, 58f),
                ControlElementLayout("crouch", "SNK", 0.77f, 0.28f, 46f),
                ControlElementLayout("sprint", "SPR", 0.24f, 0.28f, 46f),
                ControlElementLayout("zoom_btn", "ZOM", 0.86f, 0.56f, 44f)
            )
            ControlLayoutPreset.PRO_PVP -> listOf(
                ControlElementLayout("dpad", "MOVE", 0.12f, 0.72f, 76f),
                ControlElementLayout("sprint", "W-TAP", 0.23f, 0.72f, 48f),
                ControlElementLayout("attack", "HIT", 0.86f, 0.54f, 64f),
                ControlElementLayout("jump", "CRIT", 0.86f, 0.77f, 58f),
                ControlElementLayout("crouch", "SHLD", 0.75f, 0.74f, 48f),
                ControlElementLayout("zoom_btn", "OPT", 0.76f, 0.30f, 42f)
            )
            ControlLayoutPreset.MINIMALIST -> listOf(
                ControlElementLayout("dpad", "MOVE", 0.11f, 0.76f, 70f),
                ControlElementLayout("jump", "JMP", 0.88f, 0.76f, 52f),
                ControlElementLayout("zoom_btn", "ZOM", 0.88f, 0.55f, 40f)
            )
        }
    }
}

enum class ThermalLevel(val label: String, val shouldThrottle: Boolean) {
    COOL("Cool", false),
    LIGHT("Warm", false),
    MODERATE("Moderate — Guard Active", true),
    SEVERE("Hot — Throttling", true),
    CRITICAL("Critical — Cooling Down", true)
}

data class SystemTelemetrySnapshot(
    val measuredFps: Int = 60,
    val displayMaxHz: Int = 60,
    val usedRamMb: Long = 0,
    val availableRamMb: Long = 0,
    val totalRamMb: Long = 0,
    val appHeapUsedMb: Long = 0,
    val isLowMemory: Boolean = false,
    val batteryTempC: Float = 0f,
    val batteryPercent: Int = 100,
    val thermalLevel: ThermalLevel = ThermalLevel.COOL,
    val thermalThrottleEngaged: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val ramUsageFraction: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f
}
