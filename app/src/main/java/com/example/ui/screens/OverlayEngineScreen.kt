package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.model.ControlLayoutPreset
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.SystemTelemetrySnapshot
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldDark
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
    onOptimizeMemory: () -> Unit,
    onLaunchWithOverlay: () -> Unit
) {
    var selectedControlId by remember { mutableStateOf(config.controlElements.firstOrNull()?.id) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT PANE: Master Control, 60-300 FPS Target, Resource & Thermal Guard
        Column(
            modifier = Modifier
                .weight(0.46f)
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
                        text = "Modular Overlay Engine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Floating in-game HUD • 60–300 FPS • Thermal Guard",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Floating Overlay Service Master Card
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
                                    hasOverlayPermission -> "READY TO LAUNCH"
                                    else -> "PERMISSION REQUIRED"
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
                        if (!hasOverlayPermission) {
                            OutlinedButton(
                                onClick = onRequestOverlayPermission,
                                border = BorderStroke(1.dp, GoldAccent),
                                modifier = Modifier.testTag("grant_overlay_permission_button")
                            ) {
                                Text("Grant", color = GoldAccent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!hasOverlayPermission) onRequestOverlayPermission()
                                else if (isOverlayRunning) onStopOverlay()
                                else onStartOverlay()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isOverlayRunning) RoseAccent else EmeraldPrimary,
                                contentColor = if (isOverlayRunning) Color.White else Color(0xFF041A0B)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_overlay_service_button")
                        ) {
                            Icon(
                                imageVector = if (isOverlayRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when {
                                    !hasOverlayPermission -> "Enable Overlay"
                                    isOverlayRunning -> "Stop HUD"
                                    else -> "Start HUD"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onLaunchWithOverlay,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("overlay_launch_mc_button")
                        ) {
                            Text("Launch MC", fontWeight = FontWeight.Bold, color = EmeraldGlow)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-start HUD on Launch",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Attaches draggable 'BC' menu when opening Minecraft",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.autoStartOnLaunch,
                            onCheckedChange = { checked ->
                                onUpdateConfig { it.copy(autoStartOnLaunch = checked) }
                            }
                        )
                    }
                }
            }

            // High Refresh Rate Rendering (60 - 300 FPS)
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh Rate Target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${config.targetFps} FPS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (telemetry.thermalThrottleEngaged) GoldAccent else EmeraldGlow
                        )
                    }
                    Slider(
                        value = config.targetFps.toFloat(),
                        onValueChange = { v ->
                            val snapped = (v / 10f).roundToInt() * 10
                            onUpdateConfig { it.copy(targetFps = snapped.coerceIn(60, 300)) }
                        },
                        valueRange = 60f..300f,
                        modifier = Modifier.testTag("target_fps_slider")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OverlayHudConfig.FPS_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = config.targetFps == preset,
                                onClick = { onUpdateConfig { it.copy(targetFps = preset) } },
                                label = { Text("${preset}", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text(
                        text = "Hardware max display mode: ${telemetry.displayMaxHz} Hz • Live measured: ${telemetry.measuredFps} FPS. Requests highest supported display refresh mode; actual screen output is capped by your device panel.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Advanced Resource Management & Thermal Throttling Protection
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (telemetry.thermalThrottleEngaged) GoldAccent else MaterialTheme.colorScheme.outline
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
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = null,
                                tint = if (telemetry.thermalThrottleEngaged) GoldAccent else EmeraldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Resource & Thermal Guard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = onOptimizeMemory,
                            modifier = Modifier.testTag("overlay_optimize_memory_button")
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Trim RAM", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Live RAM Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "System RAM: ${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "${telemetry.availableRamMb} MB free",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { telemetry.ramUsageFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (telemetry.isLowMemory || telemetry.ramUsageFraction > 0.85f) RoseAccent else CyanAccent
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Thermostat, contentDescription = null, modifier = Modifier.size(15.dp), tint = GoldAccent)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${String.format("%.1f°C", telemetry.batteryTempC)} • ${telemetry.thermalLevel.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (telemetry.thermalThrottleEngaged) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "App Heap: ${telemetry.appHeapUsedMb} MB • Batt ${telemetry.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto Thermal Throttling Guard", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = config.thermalGuardEnabled,
                            onCheckedChange = { checked ->
                                onUpdateConfig { it.copy(thermalGuardEnabled = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Trim Texture Cache on Low RAM", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = config.memoryAutoTrimEnabled,
                            onCheckedChange = { checked ->
                                onUpdateConfig { it.copy(memoryAutoTrimEnabled = checked) }
                            }
                        )
                    }
                }
            }
        }

        // RIGHT PANE: Modular HUD Switches + Interactive Control Layout Customizer
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Modular HUD Toggles
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "IN-GAME HUD MODULES",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyanAccent
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModuleChip("FPS Monitor", Icons.Filled.Speed, config.showFpsMonitor) {
                            onUpdateConfig { it.copy(showFpsMonitor = !it.showFpsMonitor) }
                        }
                        ModuleChip("Memory Usage", Icons.Filled.Memory, config.showMemoryMonitor) {
                            onUpdateConfig { it.copy(showMemoryMonitor = !it.showMemoryMonitor) }
                        }
                        ModuleChip("Thermal Badge", Icons.Filled.Thermostat, config.showThermalMonitor) {
                            onUpdateConfig { it.copy(showThermalMonitor = !it.showThermalMonitor) }
                        }
                        ModuleChip("Chunk Borders (16×16)", Icons.Filled.GridOn, config.showChunkBorders) {
                            onUpdateConfig { it.copy(showChunkBorders = !it.showChunkBorders) }
                        }
                        ModuleChip("Dynamic Zoom (${config.zoomMultiplier}×)", Icons.Filled.ZoomIn, config.dynamicZoomEnabled) {
                            onUpdateConfig { it.copy(dynamicZoomEnabled = !it.dynamicZoomEnabled) }
                        }
                        ModuleChip("PvP Crosshair", Icons.Filled.Layers, config.showCrosshair) {
                            onUpdateConfig { it.copy(showCrosshair = !it.showCrosshair) }
                        }
                        ModuleChip("Control Layout HUD", Icons.Filled.Gamepad, config.showControlLayout) {
                            onUpdateConfig { it.copy(showControlLayout = !it.showControlLayout) }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Zoom Factor: ${String.format("%.1f×", config.zoomMultiplier)}", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = config.zoomMultiplier,
                                onValueChange = { v ->
                                    val r = (v * 2f).roundToInt() / 2f
                                    onUpdateConfig { it.copy(zoomMultiplier = r.coerceIn(1.5f, 4.0f)) }
                                },
                                valueRange = 1.5f..4.0f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HUD Opacity: ${(config.hudOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = config.hudOpacity,
                                onValueChange = { v ->
                                    onUpdateConfig { it.copy(hudOpacity = v.coerceIn(0.35f, 1.0f)) }
                                },
                                valueRange = 0.35f..1.0f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HUD Scale: ${(config.hudScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = config.hudScale,
                                onValueChange = { v ->
                                    onUpdateConfig { it.copy(hudScale = v.coerceIn(0.75f, 1.4f)) }
                                },
                                valueRange = 0.75f..1.4f
                            )
                        }
                    }

                    Text(
                        text = "Companion Overlay Note: Chunk borders and zoom render as transparent Android HUD guides over Minecraft without modifying Minecraft's private game memory.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Customizable Control Layout Editor
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.45f)),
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
                        Column {
                            Text(
                                text = "CUSTOMIZABLE CONTROL LAYOUT",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = VioletAccent
                            )
                            Text(
                                text = "Drag buttons below to customize your live overlay layout",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onApplyPreset(config.controlPreset) }) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ControlLayoutPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = config.controlPreset == preset,
                                onClick = {
                                    onApplyPreset(preset)
                                    selectedControlId = null
                                },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Interactive 16:9 Landscape Drag Canvas
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 8.5f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF172336), Color(0xFF0A101B))
                                )
                            )
                            .border(1.dp, CyanAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .testTag("control_layout_canvas")
                    ) {
                        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                        // Preview HUD Pill inside canvas
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC0E1620),
                            border = BorderStroke(1.dp, EmeraldPrimary),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "BC • ${telemetry.measuredFps} FPS • RAM ${(telemetry.ramUsageFraction * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        config.controlElements.forEach { el ->
                            val isSelected = el.id == selectedControlId
                            val scaledDp = (el.sizeDp * 0.56f * config.hudScale).coerceIn(26f, 64f)
                            val sizePx = with(density) { scaledDp.dp.toPx() }
                            val offsetX = (el.xFraction * canvasW - sizePx / 2f).roundToInt()
                            val offsetY = (el.yFraction * canvasH - sizePx / 2f).roundToInt()

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(offsetX, offsetY) }
                                    .size(scaledDp.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) EmeraldDark.copy(alpha = 0.65f)
                                        else Color(0x551E293B)
                                    )
                                    .border(
                                        width = if (isSelected) 2.dp else 1.2.dp,
                                        color = if (isSelected) EmeraldGlow else CyanAccent.copy(alpha = 0.8f),
                                        shape = CircleShape
                                    )
                                    .clickable { selectedControlId = el.id }
                                    .pointerInput(el.id, canvasW, canvasH) {
                                        detectDragGestures(
                                            onDragStart = { selectedControlId = el.id },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val current = config.controlElements.firstOrNull { it.id == el.id } ?: el
                                                val nx = current.xFraction + dragAmount.x / canvasW
                                                val ny = current.yFraction + dragAmount.y / canvasH
                                                onMoveControl(el.id, nx, ny)
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = el.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }

                    val selectedEl = config.controlElements.firstOrNull { it.id == selectedControlId }
                    if (selectedEl != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Selected: ${selectedEl.label} (${selectedEl.sizeDp.roundToInt()}dp)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGlow
                            )
                            Slider(
                                value = selectedEl.sizeDp,
                                onValueChange = { onResizeControl(selectedEl.id, it) },
                                valueRange = 34f..112f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
    )
}
