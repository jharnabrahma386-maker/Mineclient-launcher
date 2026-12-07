package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InstalledMinecraftInfo
import com.example.domain.model.MinecraftVersionInfo
import com.example.domain.model.MinecraftVersionTrack
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.SavedSkin
import com.example.domain.model.SkinModelType
import com.example.domain.model.SystemTelemetrySnapshot
import com.example.ui.components.Skin3DPreview
import com.example.ui.components.SkinHeadAvatar
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    activeSkin: SavedSkin?,
    activePixels: IntArray,
    installedInfo: InstalledMinecraftInfo,
    selectedVersion: MinecraftVersionInfo,
    performanceProfile: PerformanceProfile,
    overlayConfig: OverlayHudConfig,
    telemetry: SystemTelemetrySnapshot,
    hasOverlayPermission: Boolean,
    isOverlayRunning: Boolean,
    gamerEmail: String,
    gamerTag: String,
    isProfileConnected: Boolean,
    isAnyModalOpen: Boolean = false,
    cacheStatusText: String? = null,
    onOpenProfile: () -> Unit,
    onLaunchMinecraft: () -> Unit,
    onOpenVersionPicker: () -> Unit,
    onOpenOverlayEngine: () -> Unit,
    onOpenAddonHub: () -> Unit,
    addonStatusLabel: String,
    onToggleOverlayQuick: () -> Unit,
    onUpdateOverlayConfig: ((OverlayHudConfig) -> OverlayHudConfig) -> Unit,
    onImportActiveSkin: () -> Unit,
    onRandomizeQuickSkin: () -> Unit,
    onOpenCharacterStudio: () -> Unit
) {
    var showFpsGuideDialog by remember { mutableStateOf(false) }

    val launcherBorder = Brush.linearGradient(
        colors = listOf(EmeraldPrimary, CyanAccent, VioletAccent)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Compact Forced-Landscape Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Top-Left YouTube / Bedrock Circular Profile DP
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenProfile)
                    .padding(end = 10.dp, top = 2.dp, bottom = 2.dp)
                    .testTag("top_left_profile_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (isProfileConnected) {
                                        listOf(EmeraldDark, EmeraldPrimary.copy(alpha = 0.4f))
                                    } else {
                                        listOf(CyanAccent.copy(alpha = 0.25f), VioletAccent.copy(alpha = 0.25f))
                                    }
                                )
                            )
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    if (isProfileConnected) listOf(EmeraldGlow, CyanAccent)
                                    else listOf(CyanAccent, VioletAccent)
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isProfileConnected) {
                            SkinHeadAvatar(
                                pixels = activePixels,
                                contentDescription = "User Profile Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Sign In Profile Avatar",
                                tint = CyanAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (isProfileConnected) EmeraldGlow else GoldAccent)
                    )
                }

                Column {
                    Text(
                        text = if (isProfileConnected) gamerTag.ifBlank { gamerEmail } else "Sign In",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isProfileConnected) gamerEmail else "Xbox / Saved Email",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isProfileConnected) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right telemetry + MCPE status chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!cacheStatusText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CyanAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("home_cache_status_chip")
                    ) {
                        Text(
                            text = cacheStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (overlayConfig.ecoFriendlyMode) EmeraldPrimary else CyanAccent.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenOverlayEngine)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${telemetry.measuredFps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldGlow
                        )
                        Text("•", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "T:${overlayConfig.targetFps} (${telemetry.displayMaxHz}Hz)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CyanAccent
                        )
                        if (overlayConfig.ecoFriendlyMode) {
                            Text("•", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "ECO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmeraldGlow
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (installedInfo.isAnyInstalled) EmeraldPrimary.copy(alpha = 0.16f) else GoldAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (installedInfo.isAnyInstalled) EmeraldPrimary else GoldAccent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onLaunchMinecraft)
                        .testTag("mcpe_status_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (installedInfo.isAnyInstalled) EmeraldGlow else GoldAccent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                installedInfo.isOfficialInstalled -> "MCPE v${installedInfo.officialVersionName}"
                                installedInfo.isBetaInstalled -> "Beta ${installedInfo.betaVersionName}"
                                else -> stringResource(R.string.status_mcpe_missing)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (installedInfo.isAnyInstalled) EmeraldGlow else GoldAccent
                        )
                    }
                }
            }
        }

        // 2. Dual-Pane Forced-Landscape Launch Deck (Old Bedrock tools hub removed)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT PANE: 3D Character Stage
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, launcherBorder),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_voxel_studio_backdrop),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.38f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE CHARACTER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeSkin?.name ?: "Custom Character",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = VioletAccent.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(onClick = onRandomizeQuickSkin)
                                    .testTag("home_randomize_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Randomize", tint = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remix", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Skin3DPreview(
                            pixels = activePixels,
                            modelType = activeSkin?.modelType ?: SkinModelType.CLASSIC,
                            autoAnimate = performanceProfile != PerformanceProfile.LOW_END_LITE &&
                                !telemetry.thermalThrottleEngaged &&
                                !isAnyModalOpen &&
                                !showFpsGuideDialog,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenCharacterStudio,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EmeraldPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("home_customize_character_button")
                            ) {
                                Icon(Icons.Filled.Brush, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Customize", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = EmeraldGlow, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onImportActiveSkin,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CyanAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("home_import_skin_button")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Export .mcpack", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CyanAccent, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // RIGHT PANE: Overlay HUD Quick Control + Thermal Guard + Version Picker + Launch Sequence
            Column(
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Floating Overlay Engine Quick Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isOverlayRunning) EmeraldPrimary else CyanAccent.copy(alpha = 0.45f)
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
                                Icon(Icons.Filled.Layers, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "In-Game Floating Overlay HUD",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isOverlayRunning) "Active over screen • Target ${overlayConfig.targetFps} FPS"
                                        else if (hasOverlayPermission) "Ready • Auto-starts on Launch (${overlayConfig.targetFps} FPS)"
                                        else "Tap to grant overlay permission",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOverlayRunning) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onToggleOverlayQuick,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isOverlayRunning) RoseAccent else EmeraldPrimary),
                                    modifier = Modifier.testTag("home_toggle_overlay_button")
                                ) {
                                    Text(
                                        text = if (isOverlayRunning) "Stop" else "Start HUD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOverlayRunning) RoseAccent else EmeraldGlow
                                    )
                                }
                                TextButton(
                                    onClick = onOpenOverlayEngine,
                                    modifier = Modifier.testTag("home_open_overlay_engine_button")
                                ) {
                                    Text("Configure", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = overlayConfig.showChunkBorders,
                                onClick = { onUpdateOverlayConfig { it.copy(showChunkBorders = !it.showChunkBorders) } },
                                leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("16×16 Chunks", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f).testTag("home_chunk_border_chip")
                            )
                            FilterChip(
                                selected = overlayConfig.customControlsEnabled,
                                onClick = { onUpdateOverlayConfig { it.copy(customControlsEnabled = !it.customControlsEnabled) } },
                                leadingIcon = { Icon(Icons.Filled.Gamepad, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("Controls", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f).testTag("home_custom_controls_chip")
                            )
                            FilterChip(
                                selected = overlayConfig.replaceDefaultButtons,
                                onClick = {
                                    onUpdateOverlayConfig {
                                        val next = !it.replaceDefaultButtons
                                        it.copy(replaceDefaultButtons = next, customControlsEnabled = if (next) true else it.customControlsEnabled)
                                    }
                                },
                                label = { Text("Replace HUD", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f).testTag("home_replace_buttons_chip")
                            )
                        }
                    }
                }

                // Eco-Friendly Mode, Target FPS & Bedrock 1.26.66 Add-on Card (Replaces old Thermal/RAM card)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (overlayConfig.ecoFriendlyMode) EmeraldPrimary else MaterialTheme.colorScheme.outline
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Eco,
                                    contentDescription = null,
                                    tint = if (overlayConfig.ecoFriendlyMode) EmeraldGlow else CyanAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = if (overlayConfig.ecoFriendlyMode) "Eco-Friendly Mode ON • ${overlayConfig.targetFps} FPS" else "Target ${overlayConfig.targetFps} FPS • Bedrock 1.26.66",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Add-on: $addonStatusLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = overlayConfig.ecoFriendlyMode,
                                    onClick = { onUpdateOverlayConfig { it.copy(ecoFriendlyMode = !it.ecoFriendlyMode) } },
                                    label = { Text("Eco", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("home_eco_mode_chip")
                                )
                                TextButton(
                                    onClick = { showFpsGuideDialog = true },
                                    modifier = Modifier.testTag("fps_guide_button")
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Tips", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenAddonHub,
                                modifier = Modifier.weight(1f).testTag("home_open_addon_hub_button")
                            ) {
                                Icon(Icons.Filled.Extension, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add-on, Chunks & 3D Selection", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // Bedrock Version Selector Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenVersionPicker)
                        .testTag("version_selector_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val badgeColor = if (selectedVersion.track == MinecraftVersionTrack.BETA) GoldAccent else EmeraldPrimary
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = selectedVersion.track.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Bedrock ${selectedVersion.versionName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = selectedVersion.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Select Minecraft Version")
                    }
                }

                // Glowing Seamless Java/Bedrock LAUNCH MINECRAFT Sequence Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(EmeraldDark, EmeraldPrimary, EmeraldGlow)
                            )
                        )
                        .clickable(onClick = onLaunchMinecraft)
                        .testTag("launch_minecraft_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = if (installedInfo.isAnyInstalled) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = Color(0xFF041A0B),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "LAUNCH MINECRAFT",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF041A0B),
                                maxLines = 1
                            )
                            Text(
                                text = buildString {
                                    append(selectedVersion.versionName)
                                    if (overlayConfig.autoStartOnLaunch && hasOverlayPermission) {
                                        append(" • Auto-HUD (${overlayConfig.targetFps} FPS)")
                                    }
                                    if (isProfileConnected) {
                                        append(" • ${gamerTag.ifBlank { gamerEmail }}")
                                    }
                                    if (activeSkin != null) {
                                        append(" • ${activeSkin.name}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF062912),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFpsGuideDialog) {
        AlertDialog(
            onDismissRequest = { showFpsGuideDialog = false },
            title = { Text("Eco Mode & Smooth FPS Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your panel reports ${telemetry.displayMaxHz} Hz max. External Android apps cannot force FPS above hardware or game limits. For smooth multiplayer servers, resource packs, and YouTube recording on Minecraft Bedrock 1.26.66:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("• Enable Eco-Friendly Mode inside BlockCraft", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Render Distance: 6 – 8 chunks (Simulation: 4)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Max Framerate: Unlimited (Profile ${overlayConfig.targetFps} FPS)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Fancy Graphics & Beautiful Skies: OFF", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Smooth Lighting & Fancy Leaves: OFF", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("• Anti-Aliasing: 1 (minimum)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFpsGuideDialog = false }) { Text("Got It") }
            }
        )
    }
}
