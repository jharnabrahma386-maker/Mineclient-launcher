package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApplyTargetKind
import com.example.domain.model.BlockPos
import com.example.domain.model.BlockSelectionState
import com.example.domain.model.CoordinateEngine
import com.example.domain.model.OverlayHudConfig
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoseAccent
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Interactive Mobile World / Chunk Preview supporting touch pan, pinch zoom + zoom buttons,
 * surrounding Chunk visibility in all directions, 1x1 block grid when zoomed in, X/Z/Y chunk
 * axis borders, Starting/Ending coordinates, Apply Target state, and honest coordinate-preview labeling.
 */
@Composable
fun WorldChunkPreviewCard(
    overlayConfig: OverlayHudConfig,
    selection: BlockSelectionState,
    onStepPlayer: (Int, Int, Int) -> Unit,
    onTapBlock: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val player = selection.playerPos
    var cameraCenterX by remember { mutableFloatStateOf(player.x + 0.5f) }
    var cameraCenterZ by remember { mutableFloatStateOf(player.z + 0.5f) }
    var viewSpanBlocks by remember { mutableFloatStateOf(64f) }

    LaunchedEffect(player.x, player.z) {
        cameraCenterX = player.x + 0.5f
        cameraCenterZ = player.z + 0.5f
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A121C))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (overlayConfig.showCoordinatesHud) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Player Feet: (${player.x}, ${player.y}, ${player.z})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldGlow,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ch (${player.chunkX},${player.chunkZ}) • Loc (${player.localX},${player.localZ})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "View: ${viewSpanBlocks.roundToInt()}×${viewSpanBlocks.roundToInt()} blks • Reg (${player.regionX},${player.regionZ})",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent
                    )
                    Text(
                        text = "Y: ${overlayConfig.chunkYMin}..${overlayConfig.chunkYMax}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(overlayConfig.chunkEdgeYColorHex)
                    )
                }
            }

            // Zoom & Recenter bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Drag to pan • Pinch/buttons to zoom • Tap block to move",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewSpanBlocks = (viewSpanBlocks * 0.72f).coerceIn(16f, 128f) },
                        modifier = Modifier.testTag("preview_zoom_in_button")
                    ) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in world preview", tint = CyanAccent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { viewSpanBlocks = (viewSpanBlocks * 1.35f).coerceIn(16f, 128f) },
                        modifier = Modifier.testTag("preview_zoom_out_button")
                    ) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out world preview", tint = CyanAccent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            cameraCenterX = player.x + 0.5f
                            cameraCenterZ = player.z + 0.5f
                            viewSpanBlocks = 64f
                        },
                        modifier = Modifier.testTag("preview_recenter_button")
                    ) {
                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Recenter on player chunk", tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Interactive Surrounding-Chunks + 1x1 Block Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                    .background(Color(0xFF070E17))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("world_chunk_preview_canvas")
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val newSpan = (viewSpanBlocks / zoom.coerceIn(0.6f, 1.8f)).coerceIn(16f, 128f)
                                val minDim = minOf(w, h)
                                val blocksPerPx = newSpan / minDim
                                cameraCenterX -= pan.x * blocksPerPx
                                cameraCenterZ -= pan.y * blocksPerPx
                                viewSpanBlocks = newSpan
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val minDim = minOf(w, h)
                                val pxPerBlock = minDim / viewSpanBlocks
                                val worldX = floor(cameraCenterX + (offset.x - w / 2f) / pxPerBlock).toInt()
                                val worldZ = floor(cameraCenterZ + (offset.y - h / 2f) / pxPerBlock).toInt()
                                onTapBlock(worldX, worldZ)
                            }
                        }
                ) {
                    val pxPerBlock = minOf(size.width, size.height) / viewSpanBlocks
                    val visibleWidthBlocks = size.width / pxPerBlock
                    val visibleHeightBlocks = size.height / pxPerBlock
                    val worldLeft = cameraCenterX - visibleWidthBlocks / 2f
                    val worldRight = cameraCenterX + visibleWidthBlocks / 2f
                    val worldTop = cameraCenterZ - visibleHeightBlocks / 2f
                    val worldBottom = cameraCenterZ + visibleHeightBlocks / 2f

                    fun toScreenX(wx: Float) = (wx - worldLeft) * pxPerBlock
                    fun toScreenY(wz: Float) = (wz - worldTop) * pxPerBlock

                    // 1. Highlight Player's Current 16x16 Chunk
                    val activeChMinX = player.chunkMinX.toFloat()
                    val activeChMinZ = player.chunkMinZ.toFloat()
                    drawRect(
                        color = Color(overlayConfig.chunkBorderColorHex).copy(alpha = 0.11f),
                        topLeft = Offset(toScreenX(activeChMinX), toScreenY(activeChMinZ)),
                        size = Size(16f * pxPerBlock, 16f * pxPerBlock)
                    )

                    // 2. Crisp 1x1 Block Grid when zoomed in (or toggled on & legible)
                    val showDetailedBlocks = viewSpanBlocks <= 38f || (overlayConfig.showBlockGrid1x1 && viewSpanBlocks <= 72f)
                    if (showDetailedBlocks) {
                        val gridColor = Color(overlayConfig.blockGridColorHex).copy(alpha = if (viewSpanBlocks <= 32f) 0.34f else 0.20f)
                        val startBx = floor(worldLeft).toInt()
                        val endBx = ceil(worldRight).toInt()
                        val startBz = floor(worldTop).toInt()
                        val endBz = ceil(worldBottom).toInt()
                        for (bx in startBx..endBx) {
                            val sx = toScreenX(bx.toFloat())
                            drawLine(gridColor, Offset(sx, 0f), Offset(sx, size.height), 1f)
                        }
                        for (bz in startBz..endBz) {
                            val sy = toScreenY(bz.toFloat())
                            drawLine(gridColor, Offset(0f, sy), Offset(size.width, sy), 1f)
                        }
                    }

                    // 3. Surrounding 16x16 Chunk Borders in all directions (X = Green, Z = Red, Y = Yellow corners)
                    val chunkStroke = overlayConfig.borderThicknessDp.coerceIn(1.2f, 4.5f)
                    if (overlayConfig.showChunkBorders) {
                        val xColor = Color(overlayConfig.chunkBorderColorHex)
                        val zColor = Color(overlayConfig.chunkEdgeZColorHex)
                        val yColor = Color(overlayConfig.chunkEdgeYColorHex)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 5f), 0f)

                        val minCx = CoordinateEngine.floorDivChunk(floor(worldLeft).toInt())
                        val maxCx = CoordinateEngine.floorDivChunk(ceil(worldRight).toInt()) + 1
                        val minCz = CoordinateEngine.floorDivChunk(floor(worldTop).toInt())
                        val maxCz = CoordinateEngine.floorDivChunk(ceil(worldBottom).toInt()) + 1

                        for (cx in minCx..maxCx) {
                            val bx = cx * 16f
                            val sx = toScreenX(bx)
                            val isActiveEdge = cx == player.chunkX || cx == player.chunkX + 1
                            if (overlayConfig.showChunkEdgeZ) {
                                drawLine(
                                    color = zColor.copy(alpha = if (isActiveEdge) 0.95f else 0.55f),
                                    start = Offset(sx, 0f),
                                    end = Offset(sx, size.height),
                                    strokeWidth = if (isActiveEdge) chunkStroke * 1.4f else chunkStroke,
                                    pathEffect = if (isActiveEdge) null else dash
                                )
                            }
                        }
                        for (cz in minCz..maxCz) {
                            val bz = cz * 16f
                            val sy = toScreenY(bz)
                            val isActiveEdge = cz == player.chunkZ || cz == player.chunkZ + 1
                            if (overlayConfig.showChunkEdgeX) {
                                drawLine(
                                    color = xColor.copy(alpha = if (isActiveEdge) 0.95f else 0.55f),
                                    start = Offset(0f, sy),
                                    end = Offset(size.width, sy),
                                    strokeWidth = if (isActiveEdge) chunkStroke * 1.4f else chunkStroke,
                                    pathEffect = if (isActiveEdge) null else dash
                                )
                            }
                        }
                        if (overlayConfig.showChunkHeightY) {
                            for (cx in minCx..maxCx) {
                                for (cz in minCz..maxCz) {
                                    val sx = toScreenX(cx * 16f)
                                    val sy = toScreenY(cz * 16f)
                                    if (sx in -8f..(size.width + 8f) && sy in -8f..(size.height + 8f)) {
                                        drawCircle(yColor, radius = 3.5f, center = Offset(sx, sy))
                                    }
                                }
                            }
                        }
                    }

                    // 4. Optional 64x64 Region Boundaries
                    if (overlayConfig.showRegionGrid64) {
                        val regColor = Color(overlayConfig.regionBorderColorHex)
                        val minRx = Math.floorDiv(floor(worldLeft).toInt(), 64)
                        val maxRx = Math.floorDiv(ceil(worldRight).toInt(), 64) + 1
                        val minRz = Math.floorDiv(floor(worldTop).toInt(), 64)
                        val maxRz = Math.floorDiv(ceil(worldBottom).toInt(), 64) + 1
                        for (rx in minRx..maxRx) {
                            val sx = toScreenX(rx * 64f)
                            drawLine(regColor.copy(alpha = 0.7f), Offset(sx, 0f), Offset(sx, size.height), chunkStroke * 1.8f)
                        }
                        for (rz in minRz..maxRz) {
                            val sy = toScreenY(rz * 64f)
                            drawLine(regColor.copy(alpha = 0.7f), Offset(0f, sy), Offset(size.width, sy), chunkStroke * 1.8f)
                        }
                    }

                    // 5. Active Building Area Selection Footprint + Start/End Corner Markers
                    val m = selection.measurement
                    if (selection.isVisible && m != null) {
                        val sx0 = toScreenX(m.minCorner.x.toFloat())
                        val sz0 = toScreenY(m.minCorner.z.toFloat())
                        val sx1 = toScreenX((m.maxCorner.x + 1).toFloat())
                        val sz1 = toScreenY((m.maxCorner.z + 1).toFloat())
                        val selColor = Color(selection.selectionColorHex)
                        drawRect(
                            color = selColor.copy(alpha = (1f - selection.selectionTransparency).coerceIn(0.16f, 0.7f)),
                            topLeft = Offset(sx0, sz0),
                            size = Size(sx1 - sx0, sz1 - sz0)
                        )
                        drawRect(
                            color = selColor,
                            topLeft = Offset(sx0, sz0),
                            size = Size(sx1 - sx0, sz1 - sz0),
                            style = Stroke(if (selection.isMarked) 3.0f else 1.8f)
                        )
                        // Start & End markers
                        selection.pos1?.let { p1 ->
                            drawCircle(GoldAccent, 5f, Offset(toScreenX(p1.x + 0.5f), toScreenY(p1.z + 0.5f)))
                        }
                        selection.pos2?.let { p2 ->
                            drawCircle(CyanAccent, 5f, Offset(toScreenX(p2.x + 0.5f), toScreenY(p2.z + 0.5f)))
                        }
                    }

                    // 6. Player Position Marker
                    val px = toScreenX(player.x + 0.5f)
                    val pz = toScreenY(player.z + 0.5f)
                    drawCircle(Color.White, radius = 6f, center = Offset(px, pz))
                    drawCircle(EmeraldPrimary, radius = 3.6f, center = Offset(px, pz))
                }
            }

            // X / Z / Y Step Navigation Controls (48dp accessible touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepNavButton("X-") { onStepPlayer(-16, 0, 0) }
                StepNavButton("X+") { onStepPlayer(16, 0, 0) }
                StepNavButton("Z-") { onStepPlayer(0, 0, -16) }
                StepNavButton("Z+") { onStepPlayer(0, 0, 16) }
                StepNavButton("Y-") { onStepPlayer(0, -1, 0) }
                StepNavButton("Y+") { onStepPlayer(0, 1, 0) }
            }

            // Synchronized Start / End / Dimensions / Apply Target summary
            val m = selection.measurement
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF132234)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (m != null && selection.isVisible) {
                        val applyTag = when (selection.activeApplyTargetKind) {
                            ApplyTargetKind.MY_POSITION -> "Target: My Position (${selection.activeApplySourceName})"
                            ApplyTargetKind.SAVED_POSITION -> "Target: Saved Position (${selection.activeApplySourceName})"
                            ApplyTargetKind.NONE -> "Start ${selection.pos1?.formatted()} → End ${selection.pos2?.formatted()}"
                        }
                        Text(
                            text = "${m.widthX}W×${m.lengthZ}L×${m.heightY}H • ${m.totalSelectedBlocks} blks • ${m.chunksCovered} ch",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$applyTag • Start ${selection.pos1?.formatted()} → End ${selection.pos2?.formatted()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "No active 3D selection • Pick Point A/B, Template, or Manual XYZ",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selection.singleChunkWarning != null) {
                        Text(
                            text = selection.singleChunkWarning!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Coordinate-based preview (live Minecraft terrain unavailable via Android API)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StepNavButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF1A2A3E),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
