package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.CrosshairStyle
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SystemTelemetrySnapshot
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlayEngineScreen(
    config: OverlayHudConfig,
    telemetry: SystemTelemetrySnapshot,
    hasOverlayPermission: Boolean,
    isOverlayRunning: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onUpdateConfig: ((OverlayHudConfig) -> OverlayHudConfig) -> Unit,
    onApplyPreset: (ControlLayoutPreset) -> Unit,
    onMoveControl: (String, Float, Float) -> Unit,
    onResizeControl: (String, Float) -> Unit,
    onUpdateControlOpacity: (String, Float) -> Unit,
    onToggleControlVisibility: (String) -> Unit,
    onResetLayout: () -> Unit,
    onOptimizeCache: () -> Unit,
    onOpenChunkAddonTab: () -> Unit
) {
    var selectedControlId by remember { mutableStateOf(config.controlElements.firstOrNull()?.id) }
    var showTouchGuideDialog by remember { mutableStateOf(false) }
    var showFpsGuideDialog by remember { mutableStateOf(false) }
    var testGestureMode by remember { mutableStateOf(false) }

    // Interactive HUD gesture feedback state inside the in-app circular controls preview
    var sneakLatched by remember { mutableStateOf(false) }
    var sprintLatched by remember { mutableStateOf(false) }
    var gestureBanner by remember { mutableStateOf("Tap any circular button in Test mode for tap / double-tap / hold feedback.") }
    val pressedState = remember { mutableStateMapOf<String, Boolean>() }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT PANE: Floating HUD Master, Quick Joined Toggles, Eco-Friendly Mode & Target FPS Profiles, Crosshair
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Layers, contentDescription = null, tint = CyanAccent)
                Column {
                    Text(
                        text = "HUD Overlay, Eco & Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Eco Mode • Target FPS • Circular Controls • Bedrock 1.26.66",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Floating HUD Master Card (No "Open Minecraft" button)
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.2.dp,
                    if (isOverlayRunning) EmeraldPrimary else CyanAccent.copy(alpha = 0.55f)
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isOverlayRunning -> EmeraldGlow
                                            hasOverlayPermission -> CyanAccent
                                            else -> GoldAccent
                                        }
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isOverlayRunning -> "FLOATING HUD ACTIVE"
                                    hasOverlayPermission -> "HUD READY"
                                    else -> "OVERLAY PERMISSION NEEDED"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    isOverlayRunning -> EmeraldGlow
                                    hasOverlayPermission -> CyanAccent
                                    else -> GoldAccent
                                }
                            )
                        }
                        Text(
                            text = "${telemetry.measuredFps} FPS • ${telemetry.displayMaxHz}Hz",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!hasOverlayPermission) {
                            Button(
                                onClick = onRequestOverlayPermission,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("grant_overlay_permission_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black)
                            ) {
                                Text("Grant Overlay Permission", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        } else if (!isOverlayRunning) {
                            Button(
                                onClick = onStartOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_overlay_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color(0xFF041A0B))
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start Floating HUD", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onStopOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stop_overlay_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White)
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop HUD", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenChunkAddonTab,
                            modifier = Modifier.testTag("open_chunk_addon_from_hud")
                        ) {
                            Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chunk / Add-on", maxLines = 1)
                        }
                    }

                    // Joined HUD Quick Toggles
                    OverlayToggleRow(
                        label = "Chunk Border (16×16) ON/OFF",
                        subtitle = "Synced with floating 'BC' HUD overlay menu",
                        checked = config.showChunkBorders,
                        tag = "hud_chunk_border_toggle"
                    ) { onUpdateConfig { c -> c.copy(showChunkBorders = it) } }

                    OverlayToggleRow(
                        label = "Custom Controls ON/OFF",
                        subtitle = "Toggle 12 circular buttons in the HUD overlay",
                        checked = config.customControlsEnabled,
                        tag = "hud_custom_controls_toggle"
                    ) { onUpdateConfig { c -> c.copy(customControlsEnabled = it) } }

                    OverlayToggleRow(
                        label = "Replace Default Buttons",
                        subtitle = "High-contrast circular HUD replacement mode",
                        checked = config.replaceDefaultButtons,
                        tag = "hud_replace_default_buttons_toggle"
                    ) { enabled ->
                        onUpdateConfig { c ->
                            c.copy(
                                replaceDefaultButtons = enabled,
                                customControlsEnabled = if (enabled) true else c.customControlsEnabled
                            )
                        }
                    }

                    OverlayToggleRow(
                        label = "Auto-Start HUD on Launch",
                        subtitle = "Opens floating BC pill with your session",
                        checked = config.autoStartOnLaunch,
                        tag = "hud_autostart_toggle"
                    ) { onUpdateConfig { c -> c.copy(autoStartOnLaunch = it) } }
                }
            }

            // 2. Eco-Friendly Mode & Target FPS Profile Manager (Replaces old FPS & thermal cards)
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (config.ecoFriendlyMode) EmeraldPrimary else MaterialTheme.colorScheme.outline
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Eco, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Eco-Friendly Mode & Target FPS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = { showFpsGuideDialog = true },
                            modifier = Modifier.testTag("eco_fps_guide_button")
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Guide", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    OverlayToggleRow(
                        label = "Eco-Friendly Mode",
                        subtitle = "Reduces overlay polling & background overhead for low-end phones, busy servers, resource packs & YouTube recording",
                        checked = config.ecoFriendlyMode,
                        tag = "eco_mode_toggle"
                    ) { onUpdateConfig { c -> c.copy(ecoFriendlyMode = it) } }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Target FPS Profile: ${config.targetFps} FPS",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CyanAccent
                            )
                        }
                        Text(
                            text = "Baseline 60 • Floor 70–80+",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OverlayHudConfig.FPS_PRESETS.forEach { fps ->
                            val isSelected = config.targetFps == fps
                            FilterChip(
                                selected = isSelected,
                                onClick = { onUpdateConfig { it.copy(targetFps = fps) } },
                                label = {
                                    Text(
                                        text = if (fps == 80) "80★" else "$fps",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("target_fps_chip_$fps")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "Honest Note: This device reports a ${telemetry.displayMaxHz} Hz display panel (live app Choreographer: ${telemetry.measuredFps} FPS). An external Android app cannot force 100–300 real FPS inside official Minecraft Bedrock if your display Hz, GPU/CPU, server load, or resource packs cap output.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("HUD Opacity ${(config.hudOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = onOptimizeCache) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Trim App Cache", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Slider(
                        value = config.hudOpacity,
                        onValueChange = { v -> onUpdateConfig { it.copy(hudOpacity = v) } },
                        valueRange = 0.35f..1.0f
                    )
                }
            }

            // 3. Center Crosshair Customization
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Center Crosshair", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OverlayToggleRow(
                        label = "Show Center Crosshair",
                        subtitle = "Displayed centered in the floating HUD overlay",
                        checked = config.showCrosshair,
                        tag = "crosshair_toggle"
                    ) { onUpdateConfig { c -> c.copy(showCrosshair = it) } }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CrosshairStyle.entries.forEach { style ->
                            FilterChip(
                                selected = config.crosshairStyle == style,
                                onClick = { onUpdateConfig { it.copy(crosshairStyle = style) } },
                                label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Text("Crosshair Size: ${config.crosshairSizeDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = config.crosshairSizeDp,
                        onValueChange = { v -> onUpdateConfig { it.copy(crosshairSizeDp = v) } },
                        valueRange = 10f..40f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OverlayHudConfig.BORDER_COLOR_SWATCHES.forEach { (name, hex) ->
                            val selected = config.crosshairColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateConfig { it.copy(crosshairColorHex = hex) } }
                            )
                        }
                    }
                }
            }
        }

        // RIGHT PANE: Circular Custom Controls (গোল গোল বাটন) Layout Presets, Drag Editor & Gesture Tester
        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Gamepad, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Circular Custom Controls (গোল গোল বাটন)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "12 Bedrock touch buttons • Single combined Crouch / Sneak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row {
                            TextButton(onClick = { showTouchGuideDialog = true }) {
                                Text("Touch Guide", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                onClick = onResetLayout,
                                modifier = Modifier.testTag("reset_control_layout_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // 4 Control Layout Presets
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ControlLayoutPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = config.controlPreset == preset,
                                onClick = { onApplyPreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("layout_preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    // Mode chips: Edit / Move Layout vs Live Gesture Test
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !testGestureMode,
                            onClick = {
                                testGestureMode = false
                                onUpdateConfig { it.copy(editLayoutMode = true, interactiveGestureHud = false) }
                            },
                            leadingIcon = { Icon(Icons.Filled.OpenWith, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Edit / Move Layout", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("edit_move_layout_chip")
                        )
                        FilterChip(
                            selected = testGestureMode,
                            onClick = {
                                testGestureMode = true
                                onUpdateConfig { it.copy(editLayoutMode = false) }
                            },
                            leadingIcon = { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Test Tap / Hold / 2×Tap", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("test_gesture_mode_chip")
                        )
                    }

                    // Live gesture state readout
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0E1B2A),
                        border = BorderStroke(
                            1.dp,
                            if (config.replaceDefaultButtons) EmeraldPrimary.copy(alpha = 0.7f) else CyanAccent.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (testGestureMode) gestureBanner else "Mode: Drag circular buttons freely on the 16:9 canvas below.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldGlow,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (sneakLatched || sprintLatched) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        if (sneakLatched) append("[SNEAK] ")
                                        if (sprintLatched) append("[SPRINT]")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GoldAccent
                                )
                            }
                        }
                    }

                    // Interactive 16:9 Landscape Circular Controls Canvas
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A121C))
                            .border(1.2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .testTag("circular_controls_canvas")
                    ) {
                        val canvasW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val canvasH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                        // Subtle alignment grid + preview crosshair
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = Color.White.copy(alpha = 0.06f)
                            for (i in 1..7) {
                                val x = size.width * i / 8f
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                            }
                            for (j in 1..3) {
                                val y = size.height * j / 4f
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                            }
                            if (config.showCrosshair) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val arm = config.crosshairSizeDp * 0.65f
                                val chColor = Color(config.crosshairColorHex)
                                when (config.crosshairStyle) {
                                    CrosshairStyle.PLUS -> {
                                        drawLine(chColor, Offset(cx - arm, cy), Offset(cx + arm, cy), 2.5f)
                                        drawLine(chColor, Offset(cx, cy - arm), Offset(cx, cy + arm), 2.5f)
                                    }
                                    CrosshairStyle.DOT -> drawCircle(chColor, radius = 4f, center = Offset(cx, cy))
                                    CrosshairStyle.CIRCLE -> {
                                        drawCircle(chColor, radius = arm, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f))
                                        drawCircle(chColor, radius = 2.5f, center = Offset(cx, cy))
                                    }
                                    CrosshairStyle.PVP_CROSS -> {
                                        val g = arm * 0.35f
                                        drawLine(chColor, Offset(cx - arm, cy), Offset(cx - g, cy), 2.5f)
                                        drawLine(chColor, Offset(cx + g, cy), Offset(cx + arm, cy), 2.5f)
                                        drawLine(chColor, Offset(cx, cy + g), Offset(cx, cy + arm), 2.5f)
                                        drawCircle(chColor, radius = 2.2f, center = Offset(cx, cy))
                                    }
                                }
                            }
                        }

                        config.controlElements.forEach { el ->
                            val scaledDp = (el.sizeDp * 0.66f).dp
                            val sizePx = with(density) { scaledDp.toPx() }
                            val isSelected = selectedControlId == el.id
                            val isPressed = pressedState[el.id] == true
                            val isLatched = (el.id == "crouch_sneak" && sneakLatched) || (el.id == "sprint" && sprintLatched)

                            val bgColor = when {
                                isPressed -> EmeraldPrimary
                                isLatched -> GoldAccent
                                !el.visible -> Color(0xFF1F2937).copy(alpha = 0.35f)
                                config.replaceDefaultButtons -> Color(0xFF122334).copy(alpha = 0.92f)
                                else -> Color(0xFF172738).copy(alpha = 0.72f)
                            }
                            val ringColor = when {
                                isSelected && !testGestureMode -> VioletAccent
                                isLatched -> GoldAccent
                                config.replaceDefaultButtons -> EmeraldPrimary
                                else -> CyanAccent
                            }

                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (el.xFraction * canvasW - sizePx / 2f).roundToInt(),
                                            (el.yFraction * canvasH - sizePx / 2f).roundToInt()
                                        )
                                    }
                                    .size(scaledDp)
                                    .alpha(if (el.visible) el.opacity else 0.30f)
                                    .clip(CircleShape)
                                    .background(bgColor)
                                    .border(if (isSelected || isLatched) 2.dp else 1.2.dp, ringColor, CircleShape)
                                    .pointerInput(el.id, testGestureMode, canvasW, canvasH) {
                                        if (!testGestureMode) {
                                            detectDragGestures(
                                                onDragStart = { selectedControlId = el.id },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val nx = (el.xFraction + dragAmount.x / canvasW).coerceIn(0.04f, 0.96f)
                                                    val ny = (el.yFraction + dragAmount.y / canvasH).coerceIn(0.06f, 0.94f)
                                                    onMoveControl(el.id, nx, ny)
                                                }
                                            )
                                        } else {
                                            detectTapGestures(
                                                onPress = {
                                                    val downAt = SystemClock.uptimeMillis()
                                                    pressedState[el.id] = true
                                                    selectedControlId = el.id
                                                    gestureBanner = "HOLD: ${el.label} (${el.subLabel}) — HUD feedback"
                                                    tryAwaitRelease()
                                                    val heldMs = SystemClock.uptimeMillis() - downAt
                                                    pressedState[el.id] = false
                                                    if (el.id == "crouch_sneak") {
                                                        sneakLatched = if (heldMs < 300L) !sneakLatched else false
                                                        gestureBanner = if (sneakLatched) {
                                                            "CROUCH / SNEAK: Single-Tap Latched ON (HUD)"
                                                        } else {
                                                            "CROUCH / SNEAK: Released (held ${heldMs}ms)"
                                                        }
                                                    } else if (el.id == "sprint") {
                                                        sprintLatched = !sprintLatched
                                                        gestureBanner = "SPRINT: ${if (sprintLatched) "Latched ON" else "OFF"} (HUD)"
                                                    } else if (heldMs >= 300L) {
                                                        gestureBanner = "${el.label}: Hold released (${heldMs}ms)"
                                                    }
                                                },
                                                onDoubleTap = {
                                                    if (el.supportsDoubleTap) {
                                                        gestureBanner = when (el.id) {
                                                            "jump" -> "2× TAP JUMP: Flight / Ascend HUD feedback"
                                                            "forward" -> {
                                                                sprintLatched = true
                                                                "2× TAP FWD: Sprint Latched HUD feedback"
                                                            }
                                                            "crouch_sneak" -> "2× TAP CROUCH: Descend HUD feedback"
                                                            else -> "2× TAP ${el.label}"
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    .clickable(enabled = !testGestureMode) { selectedControlId = el.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = el.label,
                                        fontSize = 8.sp,
                                        lineHeight = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isPressed || isLatched) Color(0xFF041A0B) else Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                    if (el.subLabel.isNotBlank() && el.sizeDp >= 40f) {
                                        Text(
                                            text = el.subLabel,
                                            fontSize = 6.5.sp,
                                            lineHeight = 7.sp,
                                            color = if (isPressed || isLatched) Color(0xFF062912) else Color(0xFFCBD5E1),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Per-button customization bar (Size, Opacity, Visibility)
                    val selected = config.controlElements.firstOrNull { it.id == selectedControlId }
                        ?: config.controlElements.firstOrNull()
                    if (selected != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Selected: ${selected.label} (${selected.subLabel})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(onClick = { onToggleControlVisibility(selected.id) }) {
                                        Icon(
                                            if (selected.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (selected.visible) "Visible" else "Hidden", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text("Button Size: ${selected.sizeDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = selected.sizeDp,
                                    onValueChange = { onResizeControl(selected.id, it) },
                                    valueRange = 30f..96f
                                )
                                Text("Button Opacity: ${(selected.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = selected.opacity,
                                    onValueChange = { onUpdateControlOpacity(selected.id, it) },
                                    valueRange = 0.25f..1.0f
                                )
                            }
                        }
                    }

                    // Honest technical limitation box for Replace Default Buttons
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GoldAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Technical Limitation (Honest Note): A standard Android overlay cannot directly hide Minecraft Bedrock 1.26.66's built-in touch buttons or inject attack/movement/jump actions into Minecraft's engine. 'Replace Default Buttons' and circular controls work genuinely inside the app UI & HUD overlay (staying non-touch-blocking in-game unless Edit/Test is active). Use Minecraft Settings → Touch to adjust the game's own buttons.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }
            }
        }
    }

    if (showTouchGuideDialog) {
        AlertDialog(
            onDismissRequest = { showTouchGuideDialog = false },
            title = { Text("Minecraft 1.26.66 Touch Pairing Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Because Android protects Minecraft from external touch injection, pair your HUD overlay with Minecraft's built-in settings:", style = MaterialTheme.typography.bodySmall)
                    Text("1. Inside Minecraft Bedrock 1.26.66, open Settings → Touch.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("2. Choose D-Pad & tap to interact (or Joystick & aim crosshair).", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("3. Lower in-game Button Opacity and use Customize Controls to line up with your saved BlockCraft circular layout.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("4. Keep 'Edit / Move Layout' and 'Test Gesture HUD' OFF during gameplay so touches pass straight through to Minecraft.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(onClick = { showTouchGuideDialog = false }) { Text("Got It") }
            }
        )
    }

    if (showFpsGuideDialog) {
        AlertDialog(
            onDismissRequest = { showFpsGuideDialog = false },
            title = { Text("Eco Mode & Smooth FPS Guide (1.26.66)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recommended settings for low-end Android phones, busy multiplayer servers, resource packs & YouTube recording:", style = MaterialTheme.typography.bodySmall)
                    Text("• Keep Eco-Friendly Mode ON inside BlockCraft to lower overlay overhead.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("• Set Target FPS to 75 or 80 for a smooth consistent floor (or match your ${telemetry.displayMaxHz} Hz screen).", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("• In Minecraft → Video: Render Distance 6–8 chunks, Simulation Distance 4.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("• Turn OFF: Fancy Graphics, Beautiful Skies, Smooth Lighting, Fancy Leaves.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("• Set Max Framerate to Unlimited and Anti-Aliasing to 1.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(onClick = { showFpsGuideDialog = false }) { Text("Got It") }
            }
        )
    }
}

@Composable
private fun OverlayToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
