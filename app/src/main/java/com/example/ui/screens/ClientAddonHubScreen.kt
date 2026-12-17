package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AddonValidationReport
import com.example.domain.model.AddonInstallState
import com.example.domain.model.AddonStatusInfo
import com.example.domain.model.AnchorMode
import com.example.domain.model.ApplyTargetKind
import com.example.domain.model.BlockPos
import com.example.domain.model.BlockSelectionState
import com.example.domain.model.BuildingPresetType
import com.example.domain.model.CoordinateEngine
import com.example.domain.model.OverlayHudConfig
import com.example.domain.model.PlacementOrientation
import com.example.domain.model.SavedBuildingArea
import com.example.ui.components.WorldChunkPreviewCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent
import kotlin.math.roundToInt

private enum class AddonHubSubTab(val label: String) {
    ADDON("Add-on 1.26.66"),
    CHUNKS("Chunk Borders"),
    SELECTION("3D Selection"),
    AREAS("Building Areas")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientAddonHubScreen(
    overlayConfig: OverlayHudConfig,
    selection: BlockSelectionState,
    addonStatus: AddonStatusInfo,
    addonValidation: AddonValidationReport?,
    isAddonExporting: Boolean,
    addonNeedsResync: Boolean = false,
    onUpdateOverlayConfig: ((OverlayHudConfig) -> OverlayHudConfig) -> Unit,
    onInstallImportAddon: () -> Unit,
    onSaveAddonManual: () -> Unit,
    onCheckAddonStatus: () -> Unit,
    onConfirmAddonInstalled: (Boolean) -> Unit,
    onStepPlayer: (Int, Int, Int) -> Unit,
    onSetPlayerPos: (Int, Int, Int) -> Unit,
    onSelectPos1: () -> Unit,
    onSelectPos2: () -> Unit,
    onSelect3DArea: () -> Unit,
    onMarkArea: () -> Unit,
    onToggleLock: () -> Unit,
    onReselect: () -> Unit,
    onClearSelection: () -> Unit,
    onUndoSelection: () -> Unit,
    onRedoSelection: () -> Unit,
    onShowSelection: () -> Unit,
    onHideSelection: () -> Unit,
    onResetSelection: () -> Unit,
    onUpdateSelectionColor: (Int) -> Unit,
    onUpdateSelectionTransparency: (Float) -> Unit,
    onApplyPreset: (BuildingPresetType, Int, Int, Int) -> Unit,
    onSaveArea: (String, BuildingPresetType) -> Unit,
    onSavePresetArea: (String, BuildingPresetType, Int, Int, Int) -> Unit,
    onLoadArea: (SavedBuildingArea) -> Unit,
    onApplySavedAtMyPosition: (SavedBuildingArea) -> Unit,
    onSetAnchorMode: (AnchorMode) -> Unit,
    onSetOrientation: (PlacementOrientation) -> Unit,
    onSetSingleChunkMode: (Boolean) -> Unit,
    onSetManualCoords: (BlockPos, BlockPos) -> Unit,
    onDeleteArea: (String) -> Unit,
    onShowCopiedToast: (String) -> Unit,
    onOpenOverlayTab: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AddonHubSubTab.ADDON) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showSaveAreaDialog by remember { mutableStateOf(false) }
    var showLoadAreaDialog by remember { mutableStateOf(false) }
    var saveAreaName by remember { mutableStateOf("") }
    var saveAreaPreset by remember { mutableStateOf(BuildingPresetType.CUSTOM) }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Sub-tabs (NO "Open Minecraft" button)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isPortraitCompact = maxWidth < 520.dp
            if (isPortraitCompact) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Extension, contentDescription = null, tint = EmeraldGlow)
                        Column {
                            Text(
                                text = "Tools → World Tools → Chunk Border & Selection",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanAccent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Bedrock 1.26.66 Add-on & World Tools",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AddonHubSubTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag("addon_subtab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Extension, contentDescription = null, tint = EmeraldGlow)
                        Column {
                            Text(
                                text = "Tools → World Tools → Chunk Border & Selection",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanAccent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Bedrock 1.26.66 Add-on & World Tools",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "3D 16×16 Chunks • 64×64 Region • X/Z/Y Axes • Raycast Selection",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AddonHubSubTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag("addon_subtab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        val renderActivePane: @Composable () -> Unit = {
            when (activeTab) {
                AddonHubSubTab.ADDON -> {
                    AddonInstallerPane(
                        addonStatus = addonStatus,
                        validation = addonValidation,
                        isExporting = isAddonExporting,
                        onInstallImport = onInstallImportAddon,
                        onSaveManual = onSaveAddonManual,
                        onOpenGuide = { showGuideDialog = true },
                        onCheckStatus = onCheckAddonStatus,
                        onConfirmInstalled = onConfirmAddonInstalled,
                        onJumpToChunks = { activeTab = AddonHubSubTab.CHUNKS },
                        onJumpToSelection = { activeTab = AddonHubSubTab.SELECTION },
                        onJumpToAreas = { activeTab = AddonHubSubTab.AREAS },
                        onOpenOverlayTab = onOpenOverlayTab
                    )
                }

                AddonHubSubTab.CHUNKS -> {
                    ChunkBorderSettingsPane(
                        config = overlayConfig,
                        onUpdate = onUpdateOverlayConfig
                    )
                }

                AddonHubSubTab.SELECTION -> {
                    BlockSelectionPane(
                        selection = selection,
                        onSelectPos1 = onSelectPos1,
                        onSelectPos2 = onSelectPos2,
                        onSelect3DArea = onSelect3DArea,
                        onMarkArea = onMarkArea,
                        onToggleLock = onToggleLock,
                        onReselect = onReselect,
                        onClear = onClearSelection,
                        onUndo = onUndoSelection,
                        onRedo = onRedoSelection,
                        onShow = onShowSelection,
                        onHide = onHideSelection,
                        onOpenSave = {
                            saveAreaName = ""
                            showSaveAreaDialog = true
                        },
                        onOpenLoad = { showLoadAreaDialog = true },
                        onCopyCoords = {
                            val text = selection.formatCoordinatesSummary()
                            clipboard.setText(AnnotatedString(text))
                            onShowCopiedToast("Copied coordinates & measurements to clipboard.")
                        },
                        onReset = onResetSelection,
                        onUpdateColor = onUpdateSelectionColor,
                        onUpdateTransparency = onUpdateSelectionTransparency,
                        onSetAnchorMode = onSetAnchorMode,
                        onSetOrientation = onSetOrientation,
                        onSetSingleChunkMode = onSetSingleChunkMode,
                        onSetManualCoords = onSetManualCoords
                    )
                }

                AddonHubSubTab.AREAS -> {
                    BuildingAreasPane(
                        selection = selection,
                        addonNeedsResync = addonNeedsResync,
                        isAddonExporting = isAddonExporting,
                        onSetAnchorMode = onSetAnchorMode,
                        onSetOrientation = onSetOrientation,
                        onSetSingleChunkMode = onSetSingleChunkMode,
                        onApplyPreset = onApplyPreset,
                        onSavePresetArea = onSavePresetArea,
                        onLoadArea = onLoadArea,
                        onApplySavedAtMyPosition = onApplySavedAtMyPosition,
                        onDeleteArea = onDeleteArea,
                        onSyncAddonToMinecraft = onInstallImportAddon,
                        onCopyArea = { area ->
                            val m = area.measure()
                            val txt = "${area.name} [${area.presetType.label}]: Pos1 ${area.pos1.formatted()} → Pos2 ${area.pos2.formatted()} (${m.widthX}×${m.lengthZ}×${m.heightY}, ${m.totalSelectedBlocks} blocks)"
                            clipboard.setText(AnnotatedString(txt))
                            onShowCopiedToast("Copied ${area.name} coordinates.")
                        }
                    )
                }
            }
        }

        // Main Responsive Dual-Pane (Landscape/Tablet) or Stacked (Compact Portrait) Body
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isPortraitStack = maxWidth < 520.dp
            if (isPortraitStack) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorldChunkPreviewCard(
                        overlayConfig = overlayConfig,
                        selection = selection,
                        onStepPlayer = onStepPlayer,
                        onTapBlock = { bx, bz -> onSetPlayerPos(bx, selection.playerPos.y, bz) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    )
                    renderActivePane()
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT PANE: Interactive Mobile World / Chunk Preview (pan, pinch zoom, surrounding chunks, 1x1 block grid)
                    WorldChunkPreviewCard(
                        overlayConfig = overlayConfig,
                        selection = selection,
                        onStepPlayer = onStepPlayer,
                        onTapBlock = { bx, bz -> onSetPlayerPos(bx, selection.playerPos.y, bz) },
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                    )

                    // RIGHT PANE: Active Sub-Tab Controls
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        renderActivePane()
                    }
                }
            }
        }
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("Add-on Installation & Activation (1.26.66)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("1. Tap 'Install / Import Add-on' (also saves a copy to Downloads/BlockCraftAddons on Android 10+) or 'Save .mcaddon' to pick a folder.", style = MaterialTheme.typography.bodySmall)
                    Text("2. Select official Minecraft Bedrock (1.26.66 / compatible) to import BlockCraft_Builder_Tools_1_26_66.mcaddon.", style = MaterialTheme.typography.bodySmall)
                    Text("3. Wait for BOTH Behavior Pack (BP) and Resource Pack (RP) 'Successfully imported' banners.", style = MaterialTheme.typography.bodySmall)
                    Text("4. In World Settings → enable BOTH the Behavior Pack AND the Resource Pack. Uses stable @minecraft/server 1.17.0 & @minecraft/server-ui 1.3.0 (no Beta APIs toggle required).", style = MaterialTheme.typography.bodySmall)
                    Text("5. In-world controls: Use Compass (open touch menu), Sneak + Use Compass (quick-toggle Chunk Borders), Sneak + Use/Tap Wooden Axe (Point A via camera raycast), Use/Tap Wooden Axe (Point B), or chat !bc menu / !bc help.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Script API Note: Minecraft Bedrock renders 3D chunk edges and selection boxes using custom particles rather than solid shader walls or raw screen-touch interception. Public servers require the server owner to install the Behavior Pack.", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuideDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSaveAreaDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAreaDialog = false },
            title = { Text("Save Selected 3D Area", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = saveAreaName,
                        onValueChange = { saveAreaName = it },
                        label = { Text("Area Name") },
                        placeholder = { Text("e.g. Starter Base, Iron Farm #1") },
                        singleLine = true
                    )
                    Text("Preset Tag:", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BuildingPresetType.entries.forEach { t ->
                            FilterChip(
                                selected = saveAreaPreset == t,
                                onClick = { saveAreaPreset = t },
                                label = { Text(t.label.removeSuffix(" Building Area"), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveArea(saveAreaName, saveAreaPreset)
                    showSaveAreaDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveAreaDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLoadAreaDialog) {
        AlertDialog(
            onDismissRequest = { showLoadAreaDialog = false },
            title = { Text("Load Saved Area", fontWeight = FontWeight.Bold) },
            text = {
                if (selection.savedAreas.isEmpty()) {
                    Text("No saved areas yet. Save your current selection first.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selection.savedAreas.forEach { area ->
                            val m = area.measure()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onLoadArea(area)
                                        showLoadAreaDialog = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(area.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    Text("${m.widthX}×${m.lengthZ}×${m.heightY} (${m.totalSelectedBlocks} blocks)", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLoadAreaDialog = false }) { Text("Close") }
            }
        )
    }
}

// Left preview canvas moved to modular WorldChunkPreviewCard.kt

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddonInstallerPane(
    addonStatus: AddonStatusInfo,
    validation: AddonValidationReport?,
    isExporting: Boolean,
    onInstallImport: () -> Unit,
    onSaveManual: () -> Unit,
    onOpenGuide: () -> Unit,
    onCheckStatus: () -> Unit,
    onConfirmInstalled: (Boolean) -> Unit,
    onJumpToChunks: () -> Unit,
    onJumpToSelection: () -> Unit,
    onJumpToAreas: () -> Unit,
    onOpenOverlayTab: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, EmeraldPrimary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BlockCraft Builder Tools (.mcaddon)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Surface(shape = RoundedCornerShape(6.dp), color = EmeraldPrimary.copy(alpha = 0.18f)) {
                    Text(
                        text = "v1.26.66",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldGlow,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Bundles verified Behavior Pack (@minecraft/server 1.17.0 + @minecraft/server-ui 1.3.0) + Resource Pack (custom Molang-colored particles) with your X/Z/Y colors, Y-range, Performance Mode & saved areas baked in. Enable BOTH BP & RP in World Settings.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = GoldAccent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Bedrock Script API renders 3D chunk edges & selection boxes using lightweight particles (not solid shader walls) and uses Compass/Axe interactions instead of raw screen-touch interception.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary 3 required Add-on actions (NO "Open Minecraft" button)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onInstallImport,
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color(0xFF041A0B)),
                    modifier = Modifier.weight(1f).testTag("install_import_addon_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("Install / Import Add-on", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSaveManual,
                    enabled = !isExporting,
                    modifier = Modifier.testTag("save_addon_manual_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save .mcaddon", maxLines = 1)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenGuide,
                    modifier = Modifier.weight(1f).testTag("addon_guide_button")
                ) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add-on Installation Guide", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onCheckStatus,
                    modifier = Modifier.weight(1f).testTag("check_addon_status_button")
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check Add-on Status", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Honest Add-on Status Display (Never claims installed until confirmed)
            val statusColor = when (addonStatus.installState) {
                AddonInstallState.CONFIRMED_BY_USER -> EmeraldGlow
                AddonInstallState.EXPORTED_AWAITING_CONFIRMATION -> GoldAccent
                AddonInstallState.NOT_EXPORTED -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Status: ${addonStatus.installState.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    if (validation != null) {
                        Text(
                            text = validation.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (validation.isValid) EmeraldGlow else RoseAccent
                        )
                    }
                    Text(
                        text = "Android prevents apps from reading Minecraft's private world database. Only mark confirmed after seeing Minecraft's 'Import Successful' banner.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onConfirmInstalled(true) }) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Confirm Imported", style = MaterialTheme.typography.labelSmall)
                        }
                        if (addonStatus.installState == AddonInstallState.CONFIRMED_BY_USER) {
                            TextButton(onClick = { onConfirmInstalled(false) }) {
                                Text("Reset Status", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick navigation hub to all 8 requested client tool areas
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Client Tools Shortcuts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onJumpToChunks) {
                    Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chunk Border Settings", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onJumpToSelection) {
                    Icon(Icons.Filled.SelectAll, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Block Selection Settings", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onJumpToAreas) {
                    Icon(Icons.Filled.Architecture, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Building Area Manager", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onOpenOverlayTab) {
                    Text("Eco Mode, FPS & Custom Controls", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ChunkBorderSettingsPane(
    config: OverlayHudConfig,
    onUpdate: ((OverlayHudConfig) -> OverlayHudConfig) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Full World Chunk Borders (16×16 + 64×64)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            SimpleSwitchRow("16×16 True Chunk Borders (Primary)", "floor(X/16), floor(Z/16) • Inclusive bounds [cx*16, cx*16+15]", config.showChunkBorders, "chunk_16_toggle") {
                onUpdate { c -> c.copy(showChunkBorders = it) }
            }
            SimpleSwitchRow("X-Axis Chunk Edges (North/South)", "Default: Neon Green (#00E676)", config.showChunkEdgeX, "chunk_edge_x_toggle") {
                onUpdate { c -> c.copy(showChunkEdgeX = it) }
            }
            ColorSwatchRow("X-Axis Edge Color (Neon Green default)", config.chunkBorderColorHex) { hex ->
                onUpdate { it.copy(chunkBorderColorHex = hex) }
            }

            SimpleSwitchRow("Z-Axis Chunk Edges (East/West)", "Default: Bright Red (#FF1744)", config.showChunkEdgeZ, "chunk_edge_z_toggle") {
                onUpdate { c -> c.copy(showChunkEdgeZ = it) }
            }
            ColorSwatchRow("Z-Axis Edge Color (Bright Red default)", config.chunkEdgeZColorHex) { hex ->
                onUpdate { it.copy(chunkEdgeZColorHex = hex) }
            }

            SimpleSwitchRow("Y-Axis Vertical Columns", "Default: Yellow (#FFEA00)", config.showChunkHeightY, "chunk_edge_y_toggle") {
                onUpdate { c -> c.copy(showChunkHeightY = it) }
            }
            ColorSwatchRow("Y-Axis Height Color (Yellow default)", config.chunkEdgeYColorHex) { hex ->
                onUpdate { it.copy(chunkEdgeYColorHex = hex) }
            }

            SimpleSwitchRow("3D Chunk Grid Layers", "Stacked horizontal particle rings inside Y range", config.show3DChunkGrid, "chunk_3d_grid_toggle") {
                onUpdate { c -> c.copy(show3DChunkGrid = it) }
            }
            SimpleSwitchRow("Real-Time Chunk Updates", "Auto-refresh particle borders as you cross chunk edges", config.realTimeChunkUpdates, "chunk_realtime_toggle") {
                onUpdate { c -> c.copy(realTimeChunkUpdates = it) }
            }
            SimpleSwitchRow("Performance Mode (Eco)", "Reduces particle density & tick rate for low-end devices", config.ecoFriendlyMode, "chunk_perf_mode_toggle") {
                onUpdate { c -> c.copy(ecoFriendlyMode = it) }
            }

            Text(
                text = "Y-Height Range: ${config.chunkYMin} to ${config.chunkYMax} (${config.chunkYMax - config.chunkYMin + 1} blocks)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Min Y: ${config.chunkYMin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = config.chunkYMin.toFloat(),
                        onValueChange = { v ->
                            val nextMin = v.roundToInt().coerceIn(BlockPos.WORLD_MIN_Y, config.chunkYMax)
                            onUpdate { it.copy(chunkYMin = nextMin) }
                        },
                        valueRange = BlockPos.WORLD_MIN_Y.toFloat()..BlockPos.WORLD_MAX_Y.toFloat(),
                        modifier = Modifier.testTag("chunk_ymin_slider")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Max Y: ${config.chunkYMax}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = config.chunkYMax.toFloat(),
                        onValueChange = { v ->
                            val nextMax = v.roundToInt().coerceIn(config.chunkYMin, BlockPos.WORLD_MAX_Y)
                            onUpdate { it.copy(chunkYMax = nextMax) }
                        },
                        valueRange = BlockPos.WORLD_MIN_Y.toFloat()..BlockPos.WORLD_MAX_Y.toFloat(),
                        modifier = Modifier.testTag("chunk_ymax_slider")
                    )
                }
            }

            SimpleSwitchRow("64×64 Region Grid (4×4 Chunks)", "Optional macro-grid via floor(X/64), floor(Z/64)", config.showRegionGrid64, "region_64_toggle") {
                onUpdate { c -> c.copy(showRegionGrid64 = it) }
            }
            ColorSwatchRow("64×64 Region Border Color", config.regionBorderColorHex) { hex ->
                onUpdate { it.copy(regionBorderColorHex = hex) }
            }

            SimpleSwitchRow("1×1 Block Grid (Active Chunk)", "256 blocks per horizontal layer inside active chunk", config.showBlockGrid1x1, "block_grid_1_toggle") {
                onUpdate { c -> c.copy(showBlockGrid1x1 = it) }
            }
            ColorSwatchRow("1×1 Block Grid Color", config.blockGridColorHex) { hex ->
                onUpdate { it.copy(blockGridColorHex = hex) }
            }

            Text("Border Line Thickness: ${String.format("%.1f", config.borderThicknessDp)} dp", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = config.borderThicknessDp,
                onValueChange = { v -> onUpdate { it.copy(borderThicknessDp = v) } },
                valueRange = 1.0f..5.0f
            )

            SimpleSwitchRow("Show Coordinates HUD", "Real-time Block, Chunk & Region coordinates", config.showCoordinatesHud, "coords_hud_toggle") {
                onUpdate { c -> c.copy(showCoordinatesHud = it) }
            }
            SimpleSwitchRow("Show Block Count HUD", "Selection dimensions & total volume", config.showBlockCountHud, "block_count_hud_toggle") {
                onUpdate { c -> c.copy(showBlockCountHud = it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockSelectionPane(
    selection: BlockSelectionState,
    onSelectPos1: () -> Unit,
    onSelectPos2: () -> Unit,
    onSelect3DArea: () -> Unit,
    onMarkArea: () -> Unit,
    onToggleLock: () -> Unit,
    onReselect: () -> Unit,
    onClear: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onShow: () -> Unit,
    onHide: () -> Unit,
    onOpenSave: () -> Unit,
    onOpenLoad: () -> Unit,
    onCopyCoords: () -> Unit,
    onReset: () -> Unit,
    onUpdateColor: (Int) -> Unit,
    onUpdateTransparency: (Float) -> Unit,
    onSetAnchorMode: (AnchorMode) -> Unit,
    onSetOrientation: (PlacementOrientation) -> Unit,
    onSetSingleChunkMode: (Boolean) -> Unit,
    onSetManualCoords: (BlockPos, BlockPos) -> Unit
) {
    var sX by remember(selection.pos1) { mutableStateOf((selection.pos1?.x ?: selection.playerPos.x).toString()) }
    var sY by remember(selection.pos1) { mutableStateOf((selection.pos1?.y ?: selection.playerPos.y).toString()) }
    var sZ by remember(selection.pos1) { mutableStateOf((selection.pos1?.z ?: selection.playerPos.z).toString()) }
    var eX by remember(selection.pos2) { mutableStateOf((selection.pos2?.x ?: (selection.playerPos.x + 7)).toString()) }
    var eY by remember(selection.pos2) { mutableStateOf((selection.pos2?.y ?: (selection.playerPos.y + 4)).toString()) }
    var eZ by remember(selection.pos2) { mutableStateOf((selection.pos2?.z ?: (selection.playerPos.z + 7)).toString()) }
    var coordInputError by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("3D Block Selection System", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (selection.isLocked) {
                    Surface(shape = RoundedCornerShape(6.dp), color = GoldAccent.copy(alpha = 0.18f)) {
                        Text(
                            text = "LOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Functional selection buttons (preserving all existing testTags + Lock/Unlock & Reselect)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onSelectPos1, enabled = !selection.isLocked, modifier = Modifier.testTag("btn_select_pos1")) {
                    Text("Select Position 1", style = MaterialTheme.typography.labelSmall)
                }
                Button(onClick = onSelectPos2, enabled = !selection.isLocked, modifier = Modifier.testTag("btn_select_pos2")) {
                    Text("Select Position 2", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onSelect3DArea, enabled = !selection.isLocked, modifier = Modifier.testTag("btn_select_3d_area")) {
                    Text("Select 3D Area", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onMarkArea, modifier = Modifier.testTag("btn_mark_area")) {
                    Text("Mark Area", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onToggleLock, modifier = Modifier.testTag("btn_toggle_lock_selection")) {
                    Icon(
                        if (selection.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(if (selection.isLocked) "Unlock" else "Lock", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onReselect, enabled = !selection.isLocked, modifier = Modifier.testTag("btn_reselect_area")) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Reselect", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onClear, enabled = !selection.isLocked, modifier = Modifier.testTag("btn_clear_selection")) {
                    Text("Clear Selection", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onUndo, enabled = selection.undoStack.isNotEmpty(), modifier = Modifier.testTag("btn_undo_selection")) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Undo Selection", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onRedo, enabled = selection.redoStack.isNotEmpty(), modifier = Modifier.testTag("btn_redo_selection")) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Redo Selection", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onShow, modifier = Modifier.testTag("btn_show_selection")) {
                    Text("Show Selection", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onHide, modifier = Modifier.testTag("btn_hide_selection")) {
                    Text("Hide Selection", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onOpenSave, modifier = Modifier.testTag("btn_save_selected_area")) {
                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Save Selected Area", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onOpenLoad, modifier = Modifier.testTag("btn_load_saved_area")) {
                    Text("Load Saved Area", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onCopyCoords, modifier = Modifier.testTag("btn_copy_coordinates")) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Copy Coordinates", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onReset, modifier = Modifier.testTag("btn_reset_selection")) {
                    Text("Reset Selection", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Placement Anchor, Orientation & Single Chunk Mode
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Placement Anchor & Orientation", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldGlow)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnchorMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selection.anchorMode == mode,
                                onClick = { onSetAnchorMode(mode) },
                                label = { Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("chip_anchor_${mode.name.lowercase()}")
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlacementOrientation.entries.forEach { orient ->
                            FilterChip(
                                selected = selection.orientation == orient,
                                onClick = { onSetOrientation(orient) },
                                label = { Text(orient.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("chip_orient_${orient.name.lowercase()}")
                            )
                        }
                    }
                    SimpleSwitchRow(
                        label = "Single Chunk Mode (Warn on Multi-Chunk)",
                        subtitle = "Warns clearly if selected area exceeds 16×16 without cropping or shrinking",
                        checked = selection.singleChunkMode,
                        tag = "single_chunk_mode_toggle",
                        onCheckedChange = onSetSingleChunkMode
                    )
                    selection.singleChunkWarning?.let { warn ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = RoseAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RoseAccent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = warn,
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseAccent,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Manual Starting & Ending Coordinates Editor (X, Y, Z)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Manual Starting & Ending Coordinates (X, Y, Z)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = GoldAccent)
                    Text("Start (Position 1)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = sX, onValueChange = { sX = it }, label = { Text("Start X") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_start_x")
                        )
                        OutlinedTextField(
                            value = sY, onValueChange = { sY = it }, label = { Text("Start Y") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_start_y")
                        )
                        OutlinedTextField(
                            value = sZ, onValueChange = { sZ = it }, label = { Text("Start Z") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_start_z")
                        )
                    }
                    Text("End (Position 2)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = eX, onValueChange = { eX = it }, label = { Text("End X") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_end_x")
                        )
                        OutlinedTextField(
                            value = eY, onValueChange = { eY = it }, label = { Text("End Y") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_end_y")
                        )
                        OutlinedTextField(
                            value = eZ, onValueChange = { eZ = it }, label = { Text("End Z") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("manual_end_z")
                        )
                    }
                    coordInputError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = RoseAccent)
                    }
                    Button(
                        onClick = {
                            val sx = sX.trim().toIntOrNull()
                            val sy = sY.trim().toIntOrNull()
                            val sz = sZ.trim().toIntOrNull()
                            val ex = eX.trim().toIntOrNull()
                            val ey = eY.trim().toIntOrNull()
                            val ez = eZ.trim().toIntOrNull()
                            if (sx == null || sy == null || sz == null || ex == null || ey == null || ez == null) {
                                coordInputError = "Enter valid integer numbers (positive or negative) for all 6 X/Y/Z fields."
                            } else {
                                coordInputError = null
                                onSetManualCoords(BlockPos(sx, sy, sz), BlockPos(ex, ey, ez))
                            }
                        },
                        enabled = !selection.isLocked,
                        modifier = Modifier.fillMaxWidth().testTag("btn_apply_manual_coords")
                    ) {
                        Text("Apply Manual Coordinates", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Full Inclusive Measurement Panel
            val m = selection.measurement
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Building Area Measurement (Inclusive)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = CyanAccent)
                    Text("Player Feet Pos: ${selection.playerPos.formatted()} | Chunk (${selection.playerPos.chunkX}, ${selection.playerPos.chunkZ})", style = MaterialTheme.typography.labelSmall)
                    val targetDesc = when (selection.activeApplyTargetKind) {
                        ApplyTargetKind.MY_POSITION -> "Apply at My Position (${selection.activeApplySourceName})"
                        ApplyTargetKind.SAVED_POSITION -> "Apply at Saved Position (${selection.activeApplySourceName})"
                        ApplyTargetKind.NONE -> selection.activeApplySourceName.ifBlank { "Manual / Raycast Selection" }
                    }
                    Text("Apply Target: $targetDesc", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                    if (m == null) {
                        Text("Tap 'Select Position 1' and 'Select Position 2' (or enter manual X/Y/Z).", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Text("Width (X): ${m.widthX}  •  Length (Z): ${m.lengthZ}  •  Height (Y): ${m.heightY}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Horizontal Area: ${m.horizontalArea} sq blocks  •  Volume: ${m.volume} cubic blocks", style = MaterialTheme.typography.labelSmall)
                        Text("Total Selected Blocks: ${m.totalSelectedBlocks}", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow, fontWeight = FontWeight.Bold)
                        Text("Start: ${selection.pos1?.formatted()}  →  End: ${selection.pos2?.formatted()}", style = MaterialTheme.typography.labelSmall)
                        Text("Min Corner: ${m.minCorner.formatted()}  →  Max Corner: ${m.maxCorner.formatted()}", style = MaterialTheme.typography.labelSmall)
                        Text(m.chunkSpanLabel(), style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                        Text(m.regionSpanLabel(), style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                    }
                }
            }

            ColorSwatchRow("Selection Box Color", selection.selectionColorHex, onUpdateColor)
            Text("Selection Transparency: ${(selection.selectionTransparency * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = selection.selectionTransparency,
                onValueChange = onUpdateTransparency,
                valueRange = 0.1f..0.85f
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildingAreasPane(
    selection: BlockSelectionState,
    addonNeedsResync: Boolean,
    isAddonExporting: Boolean,
    onSetAnchorMode: (AnchorMode) -> Unit,
    onSetOrientation: (PlacementOrientation) -> Unit,
    onSetSingleChunkMode: (Boolean) -> Unit,
    onApplyPreset: (BuildingPresetType, Int, Int, Int) -> Unit,
    onSavePresetArea: (String, BuildingPresetType, Int, Int, Int) -> Unit,
    onLoadArea: (SavedBuildingArea) -> Unit,
    onApplySavedAtMyPosition: (SavedBuildingArea) -> Unit,
    onDeleteArea: (String) -> Unit,
    onSyncAddonToMinecraft: () -> Unit,
    onCopyArea: (SavedBuildingArea) -> Unit
) {
    val savedAreas = selection.savedAreas
    val isSelectionLocked = selection.isLocked
    var selectedPreset by remember { mutableStateOf(BuildingPresetType.SMALL_STARTER_HOUSE) }
    var editW by remember(selectedPreset) { mutableIntStateOf(selectedPreset.defaultWidthX) }
    var editL by remember(selectedPreset) { mutableIntStateOf(selectedPreset.defaultLengthZ) }
    var editH by remember(selectedPreset) { mutableIntStateOf(selectedPreset.defaultHeightY) }
    var customSaveName by remember(selectedPreset) { mutableStateOf(selectedPreset.label) }

    val activeBlocks = editW.toLong() * editL.toLong() * editH.toLong()
    val previewBox = CoordinateEngine.computeApplyAtMyPosition(
        playerFeetPos = selection.playerPos,
        widthX = editW,
        lengthZ = editL,
        heightY = editH,
        anchorMode = selection.anchorMode,
        orientation = selection.orientation
    )

    // 1. Selected Template Preview & Optional Custom W/L/H Panel (Select != Save != Apply)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Template Inspector & Custom Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(
                    onClick = {
                        editW = selectedPreset.defaultWidthX
                        editL = selectedPreset.defaultLengthZ
                        editH = selectedPreset.defaultHeightY
                        customSaveName = selectedPreset.label
                    }
                ) {
                    Text("Reset Size", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Visual mini 16x16 chunk vs template footprint preview
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A1422))
                        .border(1.dp, Color(selectedPreset.defaultColorHex).copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val maxSpan = maxOf(16, editW, editL).toFloat()
                        val chunkW = (16f / maxSpan) * size.width
                        val chunkH = (16f / maxSpan) * size.height
                        drawRect(
                            color = Color.White.copy(alpha = 0.20f),
                            topLeft = Offset.Zero,
                            size = Size(chunkW, chunkH),
                            style = Stroke(1.2f)
                        )
                        val boxW = (editW.toFloat() / maxSpan) * size.width
                        val boxH = (editL.toFloat() / maxSpan) * size.height
                        val col = Color(selectedPreset.defaultColorHex)
                        drawRect(color = col.copy(alpha = 0.35f), topLeft = Offset.Zero, size = Size(boxW, boxH))
                        drawRect(color = col, topLeft = Offset.Zero, size = Size(boxW, boxH), style = Stroke(2.2f))
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(selectedPreset.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "${editW}W × ${editL}L × ${editH}H  •  $activeBlocks blocks",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldGlow,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "My Pos Target: ${previewBox.first.formatted()} → ${previewBox.second.formatted()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                    Text(
                        selectedPreset.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AnchorMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selection.anchorMode == mode,
                        onClick = { onSetAnchorMode(mode) },
                        label = { Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                PlacementOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = selection.orientation == orient,
                        onClick = { onSetOrientation(orient) },
                        label = { Text(orient.shortLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            SimpleSwitchRow(
                label = "Single Chunk Mode",
                subtitle = "Warn if multi-chunk (preserves full 18×18+ dimensions)",
                checked = selection.singleChunkMode,
                tag = "areas_single_chunk_toggle",
                onCheckedChange = onSetSingleChunkMode
            )

            CoordinateEngine.singleChunkWarning(previewBox.first, previewBox.second, selection.singleChunkMode)?.let { warn ->
                Text(warn, style = MaterialTheme.typography.labelSmall, color = RoseAccent)
            }

            OutlinedTextField(
                value = customSaveName,
                onValueChange = { customSaveName = it },
                label = { Text("Saved Area Name (for Save only)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("template_save_name_input")
            )

            Text("Optional Custom Dimensions: ${editW}W × ${editL}L × ${editH}H", style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Slider(value = editW.toFloat(), onValueChange = { editW = it.roundToInt() }, valueRange = 4f..64f, modifier = Modifier.weight(1f))
                Slider(value = editL.toFloat(), onValueChange = { editL = it.roundToInt() }, valueRange = 4f..64f, modifier = Modifier.weight(1f))
                Slider(value = editH.toFloat(), onValueChange = { editH = it.roundToInt() }, valueRange = 2f..64f, modifier = Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onSavePresetArea(customSaveName.ifBlank { selectedPreset.label }, selectedPreset, editW, editL, editH) },
                    modifier = Modifier.weight(1f).testTag("btn_save_selected_template")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Only", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onApplyPreset(selectedPreset, editW, editL, editH) },
                    enabled = !isSelectionLocked,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color(0xFF041A0B)),
                    modifier = Modifier.weight(1f).testTag("btn_apply_selected_template")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply at My Position", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // 2. Realistic House Building Templates (4 distinct non-chunk-forced options)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "House Building Templates (${BuildingPresetType.houseTemplates.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            BuildingPresetType.houseTemplates.forEach { preset ->
                PresetTemplateRow(
                    preset = preset,
                    isSelected = selectedPreset == preset,
                    isSelectionLocked = isSelectionLocked,
                    onSelect = { selectedPreset = preset },
                    onSaveOnly = { onSavePresetArea(preset.label, preset, preset.defaultWidthX, preset.defaultLengthZ, preset.defaultHeightY) },
                    onApplyOnly = { onApplyPreset(preset, preset.defaultWidthX, preset.defaultLengthZ, preset.defaultHeightY) }
                )
            }
        }
    }

    // 3. Preserved Farm & Custom Building Templates
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Farm & Custom Templates (${BuildingPresetType.farmAndCustomTemplates.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            BuildingPresetType.farmAndCustomTemplates.forEach { preset ->
                PresetTemplateRow(
                    preset = preset,
                    isSelected = selectedPreset == preset,
                    isSelectionLocked = isSelectionLocked,
                    onSelect = { selectedPreset = preset },
                    onSaveOnly = { onSavePresetArea(preset.label, preset, preset.defaultWidthX, preset.defaultLengthZ, preset.defaultHeightY) },
                    onApplyOnly = { onApplyPreset(preset, preset.defaultWidthX, preset.defaultLengthZ, preset.defaultHeightY) }
                )
            }
        }
    }

    // 4. Saved Building Areas + Dual Apply (My Position vs Saved Position) + Honest Android -> Minecraft Sync Banner
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Building Areas (${savedAreas.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = onSyncAddonToMinecraft,
                    enabled = !isAddonExporting,
                    modifier = Modifier.testTag("btn_sync_saved_areas_mcaddon")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (addonNeedsResync) "Sync Updated .mcaddon" else "Export .mcaddon to MC",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = (if (addonNeedsResync) GoldAccent else CyanAccent).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, (if (addonNeedsResync) GoldAccent else CyanAccent).copy(alpha = 0.45f))
            ) {
                Text(
                    text = if (addonNeedsResync) {
                        "Saved locally and packaged into BlockCraft_Builder_Tools_1_26_66.mcaddon. Android Scoped Storage blocks direct edits to Minecraft's private folder — tap 'Sync Updated .mcaddon' to import into Minecraft."
                    } else {
                        "In-game sync path: Saved areas bundle into BlockCraft_Builder_Tools_1_26_66.mcaddon (PRELOADED_AREAS) and merge automatically with Minecraft world dynamic storage."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            if (savedAreas.isEmpty()) {
                Text(
                    "No saved areas yet. Tap 'Save' on any House/Farm template or save your active 3D selection.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                savedAreas.forEach { area ->
                    val m = area.measure()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(area.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${m.widthX}×${m.lengthZ}×${m.heightY} (${m.totalSelectedBlocks} blks) • ${m.chunksCovered} ch • ${area.anchorMode.shortLabel} • ${area.orientation.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Saved Pos: ${area.pos1.formatted()} → ${area.pos2.formatted()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanAccent
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onCopyArea(area) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy area coordinates", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onDeleteArea(area.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete saved area", tint = RoseAccent, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onLoadArea(area) },
                                    enabled = !isSelectionLocked,
                                    modifier = Modifier.weight(1f).testTag("btn_apply_saved_area_${area.id}")
                                ) {
                                    Text("Apply at Saved Pos", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                Button(
                                    onClick = { onApplySavedAtMyPosition(area) },
                                    enabled = !isSelectionLocked,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color(0xFF041A0B)),
                                    modifier = Modifier.weight(1f).testTag("btn_apply_my_pos_${area.id}")
                                ) {
                                    Text("Apply at My Pos", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTemplateRow(
    preset: BuildingPresetType,
    isSelected: Boolean,
    isSelectionLocked: Boolean,
    onSelect: () -> Unit,
    onSaveOnly: () -> Unit,
    onApplyOnly: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(preset.defaultColorHex).copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = if (isSelected) BorderStroke(1.dp, Color(preset.defaultColorHex)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("preset_row_${preset.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(preset.defaultColorHex)))
                    Spacer(Modifier.width(6.dp))
                    Text(preset.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "${preset.defaultWidthX}W × ${preset.defaultLengthZ}L × ${preset.defaultHeightY}H (${preset.defaultBlockCount} blocks) — ${preset.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onSaveOnly,
                    modifier = Modifier.testTag("btn_save_preset_${preset.name.lowercase()}")
                ) {
                    Text("Save", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onApplyOnly,
                    enabled = !isSelectionLocked,
                    modifier = Modifier.testTag("btn_apply_preset_${preset.name.lowercase()}")
                ) {
                    Text("Apply", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SimpleSwitchRow(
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
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    selectedHex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayHudConfig.BORDER_COLOR_SWATCHES.forEach { (_, hex) ->
                val active = selectedHex == hex
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else Color.Gray, CircleShape)
                        .clickable { onSelect(hex) }
                )
            }
        }
    }
}
