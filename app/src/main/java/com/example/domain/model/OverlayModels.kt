package com.example.domain.model

enum class ControlLayoutPreset(val label: String, val subtitle: String) {
    DEFAULT_BEDROCK("Default Bedrock", "Standard MCPE 1.26.66 touch layout"),
    PVP_COMBAT("PvP / Combat", "Fast reach for attack, sprint & crits"),
    BUILDER("Builder", "Comfortable place, sneak & fly access"),
    COMPACT("Compact", "Minimal footprint for smaller screens")
}

enum class CrosshairStyle(val label: String) {
    PLUS("Plus (+)"),
    DOT("Center Dot (•)"),
    CIRCLE("Circle (○)"),
    PVP_CROSS("PvP T-Cross")
}

data class ControlElementLayout(
    val id: String,
    val label: String,
    val subLabel: String = "",
    val xFraction: Float,
    val yFraction: Float,
    val sizeDp: Float,
    val visible: Boolean = true,
    val opacity: Float = 0.88f,
    val isToggleable: Boolean = false,
    val supportsDoubleTap: Boolean = false
)

data class OverlayHudConfig(
    val autoStartOnLaunch: Boolean = true,
    // Eco-Friendly Mode & Target FPS Profile System (replaces old FPS & thermal settings)
    val ecoFriendlyMode: Boolean = false,
    val targetFps: Int = 80,
    val showFpsBadge: Boolean = true,
    // Full World Chunk Border Visualization (16x16 True Chunks + Optional 64x64 Region + 1x1 Block Grid)
    val showChunkBorders: Boolean = false,
    val showChunkEdgeX: Boolean = true,
    val showChunkEdgeZ: Boolean = true,
    val showChunkHeightY: Boolean = true,
    val show3DChunkGrid: Boolean = true,
    val realTimeChunkUpdates: Boolean = true,
    val chunkYMin: Int = -64,
    val chunkYMax: Int = 319,
    val showRegionGrid64: Boolean = false,
    val showBlockGrid1x1: Boolean = false,
    val chunkBorderColorHex: Int = 0xFF00E676.toInt(),      // X Edge default: Neon Green
    val chunkEdgeZColorHex: Int = 0xFFFF1744.toInt(),       // Z Edge default: Bright Red
    val chunkEdgeYColorHex: Int = 0xFFFFEA00.toInt(),       // Y Height default: Yellow
    val regionBorderColorHex: Int = 0xFFFFC107.toInt(),
    val blockGridColorHex: Int = 0xFF00E5FF.toInt(),
    val borderThicknessDp: Float = 2.0f,
    val showCoordinatesHud: Boolean = true,
    val showBlockCountHud: Boolean = true,
    // Circular Custom Controls, "Replace Default Buttons" & Crosshair
    val customControlsEnabled: Boolean = false,
    val replaceDefaultButtons: Boolean = false,
    val editLayoutMode: Boolean = false,
    val interactiveGestureHud: Boolean = false,
    val showCrosshair: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.PLUS,
    val crosshairSizeDp: Float = 18f,
    val crosshairColorHex: Int = 0xFFFFFFFF.toInt(),
    // General HUD Appearance
    val hudOpacity: Float = 0.85f,
    val hudScale: Float = 1.0f,
    val controlPreset: ControlLayoutPreset = ControlLayoutPreset.DEFAULT_BEDROCK,
    val controlElements: List<ControlElementLayout> = defaultControlsForPreset(ControlLayoutPreset.DEFAULT_BEDROCK)
) {
    companion object {
        val FPS_PRESETS: List<Int> = listOf(60, 64, 75, 80, 90, 100, 110, 120, 150, 160, 250, 300)

        const val FPS_BASELINE = 60
        const val FPS_RECOMMENDED_FLOOR_MIN = 70
        const val FPS_RECOMMENDED_FLOOR_MAX = 80

        val BORDER_COLOR_SWATCHES: List<Pair<String, Int>> = listOf(
            "Neon Green" to 0xFF00E676.toInt(),
            "Bright Red" to 0xFFFF1744.toInt(),
            "Yellow" to 0xFFFFEA00.toInt(),
            "Cyan" to 0xFF00E5FF.toInt(),
            "Gold" to 0xFFFFC107.toInt(),
            "Violet" to 0xFFB388FF.toInt(),
            "White" to 0xFFFFFFFF.toInt(),
            "Orange" to 0xFFFF9100.toInt()
        )

        /**
         * 12 authentic circular Minecraft Bedrock touch controls including the SINGLE combined
         * "Crouch / Sneak" button and dual English/Bangla hints.
         */
        fun defaultControlsForPreset(preset: ControlLayoutPreset): List<ControlElementLayout> = when (preset) {
            ControlLayoutPreset.DEFAULT_BEDROCK -> listOf(
                ControlElementLayout("forward", "FWD", "সামনে", 0.14f, 0.54f, 52f, supportsDoubleTap = true),
                ControlElementLayout("backward", "BACK", "পিছনে", 0.14f, 0.82f, 52f),
                ControlElementLayout("left", "LEFT", "বাম", 0.07f, 0.68f, 52f),
                ControlElementLayout("right", "RIGHT", "ডান", 0.21f, 0.68f, 52f),
                ControlElementLayout("crouch_sneak", "CROUCH", "Sneak", 0.14f, 0.68f, 44f, isToggleable = true, supportsDoubleTap = true),
                ControlElementLayout("sprint", "SPRINT", "স্প্রিন্ট", 0.14f, 0.37f, 44f, isToggleable = true),
                ControlElementLayout("jump", "JUMP", "জাম্প", 0.86f, 0.72f, 58f, supportsDoubleTap = true),
                ControlElementLayout("attack", "ATK", "অ্যাটাক", 0.86f, 0.48f, 56f),
                ControlElementLayout("use_place", "USE", "ব্যবহার", 0.76f, 0.58f, 52f),
                ControlElementLayout("inventory", "INV", "ইনভেন্টরি", 0.68f, 0.84f, 42f),
                ControlElementLayout("drop", "DROP", "ড্রপ", 0.32f, 0.84f, 42f),
                ControlElementLayout("pause", "MENU", "মেনু", 0.50f, 0.11f, 40f)
            )
            ControlLayoutPreset.PVP_COMBAT -> listOf(
                ControlElementLayout("forward", "FWD", "সামনে", 0.14f, 0.54f, 52f, supportsDoubleTap = true),
                ControlElementLayout("backward", "BACK", "পিছনে", 0.14f, 0.82f, 48f),
                ControlElementLayout("left", "LEFT", "বাম", 0.07f, 0.68f, 52f),
                ControlElementLayout("right", "RIGHT", "ডান", 0.21f, 0.68f, 52f),
                ControlElementLayout("crouch_sneak", "CROUCH", "Sneak", 0.76f, 0.76f, 48f, isToggleable = true, supportsDoubleTap = true),
                ControlElementLayout("sprint", "SPRINT", "স্প্রিন্ট", 0.24f, 0.45f, 48f, isToggleable = true),
                ControlElementLayout("jump", "JUMP", "জাম্প", 0.88f, 0.74f, 58f, supportsDoubleTap = true),
                ControlElementLayout("attack", "ATK", "অ্যাটাক", 0.85f, 0.44f, 66f),
                ControlElementLayout("use_place", "USE", "ব্যবহার", 0.74f, 0.50f, 52f),
                ControlElementLayout("inventory", "INV", "ইনভেন্টরি", 0.66f, 0.86f, 40f),
                ControlElementLayout("drop", "DROP", "ড্রপ", 0.31f, 0.86f, 38f),
                ControlElementLayout("pause", "MENU", "মেনু", 0.50f, 0.10f, 38f)
            )
            ControlLayoutPreset.BUILDER -> listOf(
                ControlElementLayout("forward", "FWD", "সামনে", 0.14f, 0.52f, 50f, supportsDoubleTap = true),
                ControlElementLayout("backward", "BACK", "পিছনে", 0.14f, 0.80f, 50f),
                ControlElementLayout("left", "LEFT", "বাম", 0.07f, 0.66f, 50f),
                ControlElementLayout("right", "RIGHT", "ডান", 0.21f, 0.66f, 50f),
                ControlElementLayout("crouch_sneak", "CROUCH", "Sneak", 0.88f, 0.80f, 54f, isToggleable = true, supportsDoubleTap = true),
                ControlElementLayout("sprint", "SPRINT", "স্প্রিন্ট", 0.14f, 0.35f, 44f, isToggleable = true),
                ControlElementLayout("jump", "JUMP", "জাম্প", 0.88f, 0.58f, 58f, supportsDoubleTap = true),
                ControlElementLayout("attack", "ATK", "অ্যাটাক", 0.77f, 0.66f, 48f),
                ControlElementLayout("use_place", "USE", "ব্যবহার", 0.77f, 0.44f, 60f),
                ControlElementLayout("inventory", "INV", "ইনভেন্টরি", 0.66f, 0.83f, 48f),
                ControlElementLayout("drop", "DROP", "ড্রপ", 0.30f, 0.83f, 42f),
                ControlElementLayout("pause", "MENU", "মেনু", 0.50f, 0.10f, 40f)
            )
            ControlLayoutPreset.COMPACT -> listOf(
                ControlElementLayout("forward", "FWD", "সামনে", 0.12f, 0.58f, 42f, supportsDoubleTap = true),
                ControlElementLayout("backward", "BACK", "পিছনে", 0.12f, 0.82f, 42f),
                ControlElementLayout("left", "LEFT", "বাম", 0.06f, 0.70f, 42f),
                ControlElementLayout("right", "RIGHT", "ডান", 0.18f, 0.70f, 42f),
                ControlElementLayout("crouch_sneak", "CROUCH", "Sneak", 0.12f, 0.70f, 36f, isToggleable = true, supportsDoubleTap = true),
                ControlElementLayout("sprint", "SPRINT", "স্প্রিন্ট", 0.12f, 0.44f, 36f, isToggleable = true),
                ControlElementLayout("jump", "JUMP", "জাম্প", 0.90f, 0.76f, 46f, supportsDoubleTap = true),
                ControlElementLayout("attack", "ATK", "অ্যাটাক", 0.90f, 0.55f, 46f),
                ControlElementLayout("use_place", "USE", "ব্যবহার", 0.81f, 0.66f, 42f),
                ControlElementLayout("inventory", "INV", "ইনভেন্টরি", 0.72f, 0.86f, 36f),
                ControlElementLayout("drop", "DROP", "ড্রপ", 0.28f, 0.86f, 36f),
                ControlElementLayout("pause", "MENU", "মেনু", 0.50f, 0.09f, 34f)
            )
        }
    }
}

enum class ThermalLevel(val label: String, val shouldThrottle: Boolean) {
    COOL("Cool", false),
    LIGHT("Warm", false),
    MODERATE("Moderate", true),
    SEVERE("Hot", true),
    CRITICAL("Critical", true)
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
