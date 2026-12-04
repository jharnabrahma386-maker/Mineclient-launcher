package com.example.ui.screens

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Colorize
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BodyPart
import com.example.domain.model.CubeFace
import com.example.domain.model.EditorTool
import com.example.domain.model.SkinLayer
import com.example.domain.model.SkinModelType
import com.example.domain.skin.DefaultCharacterModel
import com.example.domain.skin.DefaultCharacterModels
import com.example.domain.skin.SkinPixelUtils
import com.example.domain.skin.SkinPresets
import com.example.domain.skin.SkinUvMap
import com.example.domain.skin.WardrobeCategory
import com.example.domain.skin.WardrobeItem
import com.example.ui.EditorUiState
import com.example.ui.components.Skin3DPreview
import com.example.ui.components.SkinFrontThumbnail
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SkinEditorScreen(
    state: EditorUiState,
    showGrid: Boolean,
    characterModels: List<DefaultCharacterModel>,
    characterModelPreviews: Map<String, IntArray>,
    onBack: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateModel: (SkinModelType) -> Unit,
    onSelectCharacterModel: (DefaultCharacterModel) -> Unit,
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

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column(modifier = Modifier.clickable { showRenameDialog = true }) {
                        Text(
                            text = state.skinName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${state.modelType.label} • Tap to rename",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRandomize,
                        modifier = Modifier.testTag("editor_randomize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Randomize Skin"
                        )
                    }
                    IconButton(
                        onClick = onUndo,
                        enabled = state.undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.cd_undo)
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = state.redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.cd_redo)
                        )
                    }
                    IconButton(
                        onClick = onSaveOnly,
                        modifier = Modifier.testTag("save_skin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = stringResource(R.string.cd_save)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Skin3DPreview(
                            pixels = state.pixels,
                            modelType = state.modelType,
                            showOverlay = state.showOverlayIn3D,
                            autoAnimate = false,
                            modifier = Modifier
                                .weight(1f)
                                .height(175.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.width(142.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ARM SHAPE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = state.modelType == SkinModelType.CLASSIC,
                                    onClick = { onUpdateModel(SkinModelType.CLASSIC) },
                                    modifier = Modifier.testTag("model_wide_chip"),
                                    label = { Text("4px", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = state.modelType == SkinModelType.SLIM,
                                    onClick = { onUpdateModel(SkinModelType.SLIM) },
                                    modifier = Modifier.testTag("model_slim_chip"),
                                    label = { Text("3px", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            Text(
                                text = "EDIT LAYER",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = state.selectedLayer == SkinLayer.BASE,
                                    onClick = { onSelectLayer(SkinLayer.BASE) },
                                    label = { Text("Base", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = state.selectedLayer == SkinLayer.OVERLAY,
                                    onClick = { onSelectLayer(SkinLayer.OVERLAY) },
                                    label = { Text("Outer", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onToggleOverlay3D)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (state.showOverlayIn3D) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = "Toggle 3D Overlay",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("3D Overlay", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Default Character Models Section (Ari, Eve, Juri, Noor, Sunny, Kai, Makena, Zuri)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MODELS • DEFAULT CAST",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap any character to customize",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(characterModels, key = { it.id }) { character ->
                                val isSelected = state.selectedCharacterModelId == character.id
                                val px = characterModelPreviews[character.id] ?: SkinPixelUtils.EMPTY_SKIN_PIXELS
                                val accent = Color(character.accentColor)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) accent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectCharacterModel(character) }
                                        .testTag("model_char_${character.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SkinFrontThumbnail(
                                            pixels = px,
                                            modelType = character.modelType,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Column {
                                            Text(
                                                text = character.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = character.roleTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BodyPart.entries) { part ->
                        FilterChip(
                            selected = state.selectedPart == part,
                            onClick = { onSelectPart(part) },
                            label = { Text(part.displayName) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CubeFace.entries) { face ->
                        FilterChip(
                            selected = state.selectedFace == face,
                            onClick = { onSelectFace(face) },
                            label = { Text(face.displayName) }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${state.selectedPart.displayName} • ${state.selectedFace.displayName} (${activeRect.width}×${activeRect.height} px • ${state.selectedLayer.displayName})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))

                        val aspect = activeRect.width.toFloat() / activeRect.height.toFloat()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (aspect >= 1f) 0.72f else 0.54f)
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
                                                drawRect(
                                                    color = Color(baseArg).copy(alpha = 0.35f),
                                                    topLeft = topLeft,
                                                    size = cellSize
                                                )
                                            }
                                        }

                                        val argb = state.pixels[(activeRect.y + y) * SkinPixelUtils.SKIN_SIZE + (activeRect.x + x)]
                                        if (AndroidColor.alpha(argb) > 0) {
                                            drawRect(
                                                color = Color(argb),
                                                topLeft = topLeft,
                                                size = cellSize
                                            )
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
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ToolChip("Paint", Icons.Filled.Brush, state.selectedTool == EditorTool.PAINT) {
                                onSelectTool(EditorTool.PAINT)
                            }
                            ToolChip("Erase", Icons.Filled.AutoFixHigh, state.selectedTool == EditorTool.ERASE) {
                                onSelectTool(EditorTool.ERASE)
                            }
                            ToolChip("Fill", Icons.Filled.FormatColorFill, state.selectedTool == EditorTool.FILL) {
                                onSelectTool(EditorTool.FILL)
                            }
                            ToolChip("Pick", Icons.Filled.Colorize, state.selectedTool == EditorTool.EYEDROPPER) {
                                onSelectTool(EditorTool.EYEDROPPER)
                            }
                            ToolChip("Mirror", Icons.Filled.Flip, state.mirrorMode) {
                                onToggleMirror()
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(state.selectedColor))
                                    .border(2.dp, Color.White, CircleShape)
                                    .clickable { showColorSheet = true }
                                    .testTag("active_color_swatch")
                            )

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
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(quickColors) { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(
                                                width = if (state.selectedColor == c) 2.5.dp else 1.dp,
                                                color = if (state.selectedColor == c) MaterialTheme.colorScheme.primary else Color.Gray,
                                                shape = CircleShape
                                            )
                                            .clickable { onSelectColor(c) }
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showColorSheet = true },
                                modifier = Modifier.testTag("color_picker_button")
                            ) {
                                Icon(
                                    Icons.Filled.Palette,
                                    contentDescription = stringResource(R.string.cd_color_picker)
                                )
                            }
                            IconButton(
                                onClick = { showWardrobeSheet = true },
                                modifier = Modifier.testTag("wardrobe_button")
                            ) {
                                Icon(
                                    Icons.Filled.Checkroom,
                                    contentDescription = stringResource(R.string.cd_wardrobe)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onNewBlank,
                        modifier = Modifier.testTag("blank_canvas_chip"),
                        label = { Text("Blank Canvas") },
                        leadingIcon = { Icon(Icons.Filled.Layers, contentDescription = null) }
                    )
                    Button(
                        onClick = onSaveAndImportToMinecraft,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("import_to_minecraft_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.import_to_minecraft),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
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
                Text(
                    "Wardrobe & Accessories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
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
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(item.previewColor))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    "Apply",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showRenameDialog) {
        var tempName by remember(state.skinName) { mutableStateOf(state.skinName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Skin") },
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
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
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

        Button(
            onClick = { onApply(previewColor) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select Color")
        }
        Spacer(Modifier.height(12.dp))
    }
}
