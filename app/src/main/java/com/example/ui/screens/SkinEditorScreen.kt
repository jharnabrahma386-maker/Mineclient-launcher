package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.EditorTool
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.skin.BodyStructure
import com.example.domain.skin.CharacterBuildConfig
import com.example.domain.skin.CharacterCustomizationEngine
import com.example.domain.skin.ClothingBottomStyle
import com.example.domain.skin.ClothingTopStyle
import com.example.domain.skin.EyeStyle
import com.example.domain.skin.HairStyle
import com.example.domain.skin.HeadAccessory
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.SkinTonePreset
import com.example.domain.skin.SkinUvMap
import com.example.domain.skin.WardrobeCategory
import com.example.domain.skin.WardrobeItem
import com.example.ui.EditorUiState
import com.example.ui.components.Skin3DPreview
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.VioletAccent
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SkinEditorScreen(
    state: EditorUiState,
    showGrid: Boolean,
    onSetDynamicMode: (Boolean) -> Unit,
    onUpdateCharacterBuild: ((CharacterBuildConfig) -> CharacterBuildConfig) -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateModel: (SkinModelType) -> Unit,
    onSelectPart: (BodyPart) -> Unit,
    onSelectFace: (CubeFace) -> Unit,
    onSelectLayer: (SkinLayer) -> Unit,
    onSelectTool: (EditorTool) -> Unit,
    onSelectColor: (Int) -> Unit,
    onToggleMirror: () -> Unit,
    onToggleOverlay3D: () -> Unit,
    onBeginStroke: () -> Unit,
    onPixelInput: (Int, Int, Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onApplyWardrobe: (WardrobeItem) -> Unit,
    onRandomize: () -> Unit,
    onNewBlank: () -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndImportToMinecraft: () -> Unit
) {
    var showColorSheet by remember { mutableStateOf(false) }
    var showWardrobeSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var selectedWardrobeCategory by remember { mutableStateOf(WardrobeCategory.CLOTHES) }

    val activeRect = remember(state.selectedPart, state.selectedFace, state.selectedLayer, state.modelType) {
        SkinUvMap.getFaceRect(state.selectedPart, state.selectedFace, state.selectedLayer, state.modelType)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Landscape Studio Top Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showRenameDialog = true }
                ) {
                    Text(
                        text = state.skinName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.modelType.label} • Tap to rename",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Segmented Mode Toggle: Dynamic Character Builder vs Pixel Editor
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.isDynamicBuilderMode,
                        onClick = { onSetDynamicMode(true) },
                        leadingIcon = { Icon(Icons.Filled.Face, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Character Builder", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("mode_dynamic_builder_chip")
                    )
                    FilterChip(
                        selected = !state.isDynamicBuilderMode,
                        onClick = { onSetDynamicMode(false) },
                        leadingIcon = { Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Pixel Editor", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("mode_pixel_editor_chip")
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRandomize,
                        modifier = Modifier.testTag("editor_randomize_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Randomize Character", tint = VioletAccent)
                    }
                    IconButton(
                        onClick = onUndo,
                        enabled = state.undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo))
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = state.redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.cd_redo))
                    }
                    IconButton(
                        onClick = onSaveOnly,
                        modifier = Modifier.testTag("save_skin_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = stringResource(R.string.cd_save), tint = EmeraldPrimary)
                    }
                }
            }
        }

        // Dual-Pane Landscape Workspace
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT PANE: Persistent Live 3D Character Preview & Export
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE 3D MODEL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyanAccent
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleOverlay3D)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (state.showOverlayIn3D) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "Toggle 3D Overlay",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Outer", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Skin3DPreview(
                        pixels = state.pixels,
                        modelType = state.modelType,
                        showOverlay = state.showOverlayIn3D,
                        autoAnimate = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Text(
                        text = stringResource(R.string.drag_rotate_pinch_zoom),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onSaveAndImportToMinecraft,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color(0xFF041A0B)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("import_to_minecraft_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.import_to_minecraft),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onNewBlank,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("blank_canvas_chip")
                    ) {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Blank Canvas", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // RIGHT PANE: Dynamic Character Customization OR Pixel-by-Pixel Editor
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxHeight()
            ) {
                if (state.isDynamicBuilderMode) {
                    DynamicCharacterBuilderPane(
                        config = state.buildConfig,
                        onUpdate = onUpdateCharacterBuild
                    )
                } else {
                    PixelEditorPane(
                        state = state,
                        activeRect = activeRect,
                        showGrid = showGrid,
                        onUpdateModel = onUpdateModel,
                        onSelectPart = onSelectPart,
                        onSelectFace = onSelectFace,
                        onSelectLayer = onSelectLayer,
                        onSelectTool = onSelectTool,
                        onSelectColor = onSelectColor,
                        onToggleMirror = onToggleMirror,
                        onBeginStroke = onBeginStroke,
                        onPixelInput = onPixelInput,
                        onOpenColorSheet = { showColorSheet = true },
                        onOpenWardrobeSheet = { showWardrobeSheet = true }
                    )
                }
            }
        }
    }

    if (showColorSheet) {
        ModalBottomSheet(onDismissRequest = { showColorSheet = false }) {
            HsvColorPickerSheet(
                initialColor = state.selectedColor,
                onApply = { c ->
                    onSelectColor(c)
                    showColorSheet = false
                }
            )
        }
    }

    if (showWardrobeSheet) {
        ModalBottomSheet(onDismissRequest = { showWardrobeSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Overlay Wardrobe & Accessories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WardrobeCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedWardrobeCategory == cat,
                            onClick = { selectedWardrobeCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                val filtered = SkinPresets.wardrobeItems.filter { it.category == selectedWardrobeCategory }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filtered.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onApplyWardrobe(item)
                                    showWardrobeSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(item.previewColor))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                }
                                Text("Apply", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showRenameDialog) {
        var tempName by remember(state.skinName) { mutableStateOf(state.skinName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Character Skin") },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    singleLine = true,
                    label = { Text("Skin Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateName(tempName)
                    showRenameDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicCharacterBuilderPane(
    config: CharacterBuildConfig,
    onUpdate: ((CharacterBuildConfig) -> CharacterBuildConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Body Structure
        SectionTitle("1. BODY STRUCTURE & MODEL")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BodyStructure.entries.forEach { structure ->
                FilterChip(
                    selected = config.bodyStructure == structure,
                    onClick = { onUpdate { it.copy(bodyStructure = structure) } },
                    label = { Text("${structure.label} (${structure.modelType.shortLabel})", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("body_structure_${structure.name.lowercase()}")
                )
            }
        }

        // 2. Diverse Skin Tones
        SectionTitle("2. SKIN TONE")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SkinTonePreset.entries) { tone ->
                val selected = config.skinTone == tone
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onUpdate { it.copy(skinTone = tone) } }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(tone.baseColor))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) EmeraldPrimary else Color.Gray,
                                shape = CircleShape
                            )
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tone.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Independent Hairstyle + Hair Color
        SectionTitle("3. HAIRSTYLE & COLOR")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HairStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.hairStyle == style,
                    onClick = { onUpdate { it.copy(hairStyle = style) } },
                    label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.hairColorSwatches,
            selectedColor = config.hairColor,
            onSelect = { c -> onUpdate { it.copy(hairColor = c) } }
        )

        // 4. Eyes & Expression + Color
        SectionTitle("4. EYES & EXPRESSION")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EyeStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.eyeStyle == style,
                    onClick = { onUpdate { it.copy(eyeStyle = style) } },
                    label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.eyeColorSwatches,
            selectedColor = config.eyeColor,
            onSelect = { c -> onUpdate { it.copy(eyeColor = c) } }
        )

        // 5. Clothing Top + Primary & Accent Colors
        SectionTitle("5. CLOTHING TOP & COLORS")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ClothingTopStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.topStyle == style,
                    onClick = { onUpdate { it.copy(topStyle = style) } },
                    label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Text("Primary Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.outfitColorSwatches,
            selectedColor = config.topPrimaryColor,
            onSelect = { c -> onUpdate { it.copy(topPrimaryColor = c) } }
        )
        Text("Accent / Trim Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.outfitColorSwatches,
            selectedColor = config.topAccentColor,
            onSelect = { c -> onUpdate { it.copy(topAccentColor = c) } }
        )

        // 6. Bottoms & Footwear
        SectionTitle("6. BOTTOMS & FOOTWEAR")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ClothingBottomStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.bottomStyle == style,
                    onClick = { onUpdate { it.copy(bottomStyle = style) } },
                    label = { Text(style.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Text("Bottoms Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.outfitColorSwatches,
            selectedColor = config.bottomColor,
            onSelect = { c -> onUpdate { it.copy(bottomColor = c) } }
        )
        Text("Shoes / Boots Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorSwatchRow(
            colors = CharacterCustomizationEngine.outfitColorSwatches,
            selectedColor = config.shoeColor,
            onSelect = { c -> onUpdate { it.copy(shoeColor = c) } }
        )

        // 7. Head Accessories
        SectionTitle("7. HEADGEAR & ACCESSORIES")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HeadAccessory.entries.forEach { acc ->
                FilterChip(
                    selected = config.accessory == acc,
                    onClick = { onUpdate { it.copy(accessory = acc) } },
                    label = { Text(acc.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = CyanAccent
    )
}

@Composable
private fun ColorSwatchRow(
    colors: List<Int>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(colors) { c ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(
                        width = if (selectedColor == c) 2.5.dp else 1.dp,
                        color = if (selectedColor == c) EmeraldPrimary else Color.Gray.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(c) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PixelEditorPane(
    state: EditorUiState,
    activeRect: com.example.domain.skin.UvRect,
    showGrid: Boolean,
    onUpdateModel: (SkinModelType) -> Unit,
    onSelectPart: (BodyPart) -> Unit,
    onSelectFace: (CubeFace) -> Unit,
    onSelectLayer: (SkinLayer) -> Unit,
    onSelectTool: (EditorTool) -> Unit,
    onSelectColor: (Int) -> Unit,
    onToggleMirror: () -> Unit,
    onBeginStroke: () -> Unit,
    onPixelInput: (Int, Int, Boolean) -> Unit,
    onOpenColorSheet: () -> Unit,
    onOpenWardrobeSheet: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pixel Canvas
        Column(
            modifier = Modifier
                .weight(0.52f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${state.selectedPart.displayName} • ${state.selectedFace.displayName} (${activeRect.width}×${activeRect.height} px • ${state.selectedLayer.displayName})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))

            val aspect = activeRect.width.toFloat() / activeRect.height.toFloat()
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .aspectRatio(aspect)
                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .testTag("pixel_canvas")
            ) {
                var lastPaintedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(activeRect, state.selectedTool, state.selectedColor, state.mirrorMode) {
                            detectTapGestures { offset ->
                                val px = floor(offset.x / (size.width.toFloat() / activeRect.width)).toInt()
                                val py = floor(offset.y / (size.height.toFloat() / activeRect.height)).toInt()
                                onPixelInput(px, py, true)
                            }
                        }
                        .pointerInput(activeRect, state.selectedTool, state.selectedColor, state.mirrorMode) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    onBeginStroke()
                                    val px = floor(offset.x / (size.width.toFloat() / activeRect.width)).toInt()
                                    val py = floor(offset.y / (size.height.toFloat() / activeRect.height)).toInt()
                                    lastPaintedCell = px to py
                                    onPixelInput(px, py, false)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val px = floor(change.position.x / (size.width.toFloat() / activeRect.width)).toInt()
                                    val py = floor(change.position.y / (size.height.toFloat() / activeRect.height)).toInt()
                                    if (lastPaintedCell != (px to py)) {
                                        lastPaintedCell = px to py
                                        onPixelInput(px, py, false)
                                    }
                                }
                            )
                        }
                ) {
                    val cellW = size.width / activeRect.width
                    val cellH = size.height / activeRect.height

                    for (y in 0 until activeRect.height) {
                        for (x in 0 until activeRect.width) {
                            val topLeft = Offset(x * cellW, y * cellH)
                            val cellSize = Size(cellW + 0.5f, cellH + 0.5f)
                            val checker = if ((x + y) % 2 == 0) CheckerLight else CheckerDark
                            drawRect(color = checker, topLeft = topLeft, size = cellSize)

                            if (state.selectedLayer == SkinLayer.OVERLAY) {
                                val baseRect = SkinUvMap.getFaceRect(
                                    state.selectedPart,
                                    state.selectedFace,
                                    SkinLayer.BASE,
                                    state.modelType
                                )
                                val baseArg = state.pixels[(baseRect.y + y) * 64 + (baseRect.x + x)]
                                if (AndroidColor.alpha(baseArg) > 0) {
                                    drawRect(color = Color(baseArg).copy(alpha = 0.35f), topLeft = topLeft, size = cellSize)
                                }
                            }

                            val argb = state.pixels[(activeRect.y + y) * SkinPixelUtils.SKIN_SIZE + (activeRect.x + x)]
                            if (AndroidColor.alpha(argb) > 0) {
                                drawRect(color = Color(argb), topLeft = topLeft, size = cellSize)
                            }

                            if (showGrid) {
                                drawRect(
                                    color = Color.White.copy(alpha = 0.14f),
                                    topLeft = topLeft,
                                    size = Size(cellW, cellH),
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pixel Tools Sidebar
        Column(
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.modelType == SkinModelType.CLASSIC,
                    onClick = { onUpdateModel(SkinModelType.CLASSIC) },
                    label = { Text("4px Wide", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("model_wide_chip")
                )
                FilterChip(
                    selected = state.modelType == SkinModelType.SLIM,
                    onClick = { onUpdateModel(SkinModelType.SLIM) },
                    label = { Text("3px Slim", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("model_slim_chip")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.selectedLayer == SkinLayer.BASE,
                    onClick = { onSelectLayer(SkinLayer.BASE) },
                    label = { Text("Base Layer", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = state.selectedLayer == SkinLayer.OVERLAY,
                    onClick = { onSelectLayer(SkinLayer.OVERLAY) },
                    label = { Text("Outer Layer", style = MaterialTheme.typography.labelSmall) }
                )
            }

            SectionTitle("BODY PART")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BodyPart.entries.forEach { part ->
                    FilterChip(
                        selected = state.selectedPart == part,
                        onClick = { onSelectPart(part) },
                        label = { Text(part.displayName, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            SectionTitle("FACE")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CubeFace.entries.forEach { face ->
                    FilterChip(
                        selected = state.selectedFace == face,
                        onClick = { onSelectFace(face) },
                        label = { Text(face.displayName, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            SectionTitle("TOOLS")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ToolChip("Paint", Icons.Filled.Brush, state.selectedTool == EditorTool.PAINT) { onSelectTool(EditorTool.PAINT) }
                ToolChip("Erase", Icons.Filled.AutoFixHigh, state.selectedTool == EditorTool.ERASE) { onSelectTool(EditorTool.ERASE) }
                ToolChip("Fill", Icons.Filled.FormatColorFill, state.selectedTool == EditorTool.FILL) { onSelectTool(EditorTool.FILL) }
                ToolChip("Pick", Icons.Filled.Colorize, state.selectedTool == EditorTool.EYEDROPPER) { onSelectTool(EditorTool.EYEDROPPER) }
                ToolChip("Mirror", Icons.Filled.Flip, state.mirrorMode) { onToggleMirror() }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(state.selectedColor))
                        .border(2.dp, Color.White, CircleShape)
                        .clickable(onClick = onOpenColorSheet)
                        .testTag("active_color_swatch")
                )
                IconButton(onClick = onOpenColorSheet, modifier = Modifier.minimumInteractiveComponentSize().testTag("color_picker_button")) {
                    Icon(Icons.Filled.Palette, contentDescription = stringResource(R.string.cd_color_picker))
                }
                IconButton(onClick = onOpenWardrobeSheet, modifier = Modifier.minimumInteractiveComponentSize().testTag("wardrobe_button")) {
                    Icon(Icons.Filled.Checkroom, contentDescription = stringResource(R.string.cd_wardrobe))
                }
            }

            val quickColors = remember {
                listOf(
                    AndroidColor.rgb(82, 196, 26),
                    AndroidColor.rgb(229, 184, 148),
                    AndroidColor.rgb(58, 39, 28),
                    AndroidColor.rgb(245, 245, 248),
                    AndroidColor.rgb(24, 28, 34),
                    AndroidColor.rgb(224, 52, 62),
                    AndroidColor.rgb(42, 134, 245),
                    AndroidColor.rgb(255, 204, 34)
                )
            }
            ColorSwatchRow(colors = quickColors, selectedColor = state.selectedColor, onSelect = onSelectColor)
        }
    }
}

@Composable
private fun ToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp)) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
    )
}

@Composable
private fun HsvColorPickerSheet(
    initialColor: Int,
    onApply: (Int) -> Unit
) {
    val hsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor, it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val previewColor = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Custom Color Picker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(previewColor))
                    .border(2.dp, Color.White, CircleShape)
            )
        }
        Text("Hue (${hue.toInt()}°)", style = MaterialTheme.typography.labelMedium)
        Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)

        Text("Saturation (${(sat * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)

        Text("Brightness (${(value * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)

        Button(onClick = { onApply(previewColor) }, modifier = Modifier.fillMaxWidth()) {
            Text("Select Color")
        }
        Spacer(Modifier.height(12.dp))
    }
}
