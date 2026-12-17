package com.example.domain.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * True Minecraft Bedrock / Java block position with accurate negative-safe floor math.
 */
data class BlockPos(
    val x: Int,
    val y: Int,
    val z: Int
) {
    val chunkX: Int get() = Math.floorDiv(x, CHUNK_SIZE)
    val chunkZ: Int get() = Math.floorDiv(z, CHUNK_SIZE)

    /** Local offset inside the 16x16 chunk (0..15). */
    val localX: Int get() = Math.floorMod(x, CHUNK_SIZE)
    val localZ: Int get() = Math.floorMod(z, CHUNK_SIZE)

    /** Macro region coordinate (64x64 blocks = 4x4 chunks). */
    val regionX: Int get() = Math.floorDiv(x, REGION_SIZE)
    val regionZ: Int get() = Math.floorDiv(z, REGION_SIZE)

    /** Local chunk offset inside the 4x4 chunk region (0..3). */
    val regionLocalChunkX: Int get() = Math.floorMod(chunkX, REGION_CHUNKS)
    val regionLocalChunkZ: Int get() = Math.floorMod(chunkZ, REGION_CHUNKS)

    val chunkMinX: Int get() = chunkX * CHUNK_SIZE
    val chunkMaxX: Int get() = chunkMinX + CHUNK_SIZE - 1
    val chunkMinZ: Int get() = chunkZ * CHUNK_SIZE
    val chunkMaxZ: Int get() = chunkMinZ + CHUNK_SIZE - 1

    val regionMinX: Int get() = regionX * REGION_SIZE
    val regionMaxX: Int get() = regionMinX + REGION_SIZE - 1
    val regionMinZ: Int get() = regionZ * REGION_SIZE
    val regionMaxZ: Int get() = regionMinZ + REGION_SIZE - 1

    fun formatted(): String = "($x, $y, $z)"

    companion object {
        const val CHUNK_SIZE = 16
        const val REGION_SIZE = 64
        const val REGION_CHUNKS = 4
        const val WORLD_MIN_Y = -64
        const val WORLD_MAX_Y = 319
        const val WORLD_HEIGHT = WORLD_MAX_Y - WORLD_MIN_Y + 1 // 384 blocks
    }
}

/**
 * Inclusive 3D building area measurements across multiple 16x16 chunks and 64x64 regions.
 */
data class AreaMeasurement(
    val minCorner: BlockPos,
    val maxCorner: BlockPos,
    val widthX: Int,
    val lengthZ: Int,
    val heightY: Int,
    val horizontalArea: Long,
    val volume: Long,
    val minChunkX: Int,
    val maxChunkX: Int,
    val minChunkZ: Int,
    val maxChunkZ: Int,
    val chunksCovered: Int,
    val minRegionX: Int,
    val maxRegionX: Int,
    val minRegionZ: Int,
    val maxRegionZ: Int,
    val regionsCovered: Int
) {
    val totalSelectedBlocks: Long get() = volume

    fun chunkSpanLabel(): String =
        if (minChunkX == maxChunkX && minChunkZ == maxChunkZ) {
            "Chunk ($minChunkX, $minChunkZ) • 1 chunk"
        } else {
            "Chunks ($minChunkX,$minChunkZ) → ($maxChunkX,$maxChunkZ) • $chunksCovered chunks"
        }

    fun regionSpanLabel(): String =
        if (minRegionX == maxRegionX && minRegionZ == maxRegionZ) {
            "Region ($minRegionX, $minRegionZ) • 1 region (4×4 ch)"
        } else {
            "Regions ($minRegionX,$minRegionZ) → ($maxRegionX,$maxRegionZ) • $regionsCovered regions"
        }

    companion object {
        fun fromCorners(p1: BlockPos, p2: BlockPos): AreaMeasurement {
            val minC = BlockPos(min(p1.x, p2.x), min(p1.y, p2.y), min(p1.z, p2.z))
            val maxC = BlockPos(max(p1.x, p2.x), max(p1.y, p2.y), max(p1.z, p2.z))
            val width = abs(p2.x - p1.x) + 1
            val length = abs(p2.z - p1.z) + 1
            val height = abs(p2.y - p1.y) + 1
            val area = width.toLong() * length.toLong()
            val vol = area * height.toLong()
            val minCx = minC.chunkX
            val maxCx = maxC.chunkX
            val minCz = minC.chunkZ
            val maxCz = maxC.chunkZ
            val chunks = (maxCx - minCx + 1) * (maxCz - minCz + 1)
            val minRx = minC.regionX
            val maxRx = maxC.regionX
            val minRz = minC.regionZ
            val maxRz = maxC.regionZ
            val regions = (maxRx - minRx + 1) * (maxRz - minRz + 1)
            return AreaMeasurement(
                minCorner = minC,
                maxCorner = maxC,
                widthX = width,
                lengthZ = length,
                heightY = height,
                horizontalArea = area,
                volume = vol,
                minChunkX = minCx,
                maxChunkX = maxCx,
                minChunkZ = minCz,
                maxChunkZ = maxCz,
                chunksCovered = chunks,
                minRegionX = minRx,
                maxRegionX = maxRx,
                minRegionZ = minRz,
                maxRegionZ = maxRz,
                regionsCovered = regions
            )
        }
    }
}

enum class BuildingPresetType(
    val label: String,
    val defaultWidthX: Int,
    val defaultLengthZ: Int,
    val defaultHeightY: Int,
    val defaultColorHex: Int,
    val notes: String,
    val isHouseTemplate: Boolean = false
) {
    SMALL_STARTER_HOUSE(
        "Small Starter House",
        8, 8, 5,
        0xFF29B6F6.toInt(),
        "Practical 8×8 starter cottage footprint with 5-block walls & roof",
        isHouseTemplate = true
    ),
    COMPACT_MODERN_HOUSE(
        "Compact Modern House",
        10, 10, 6,
        0xFF26C6DA.toInt(),
        "Balanced 10×10 2-story modern house layout",
        isHouseTemplate = true
    ),
    MEDIUM_MODERN_HOUSE(
        "Medium Modern House",
        12, 12, 8,
        0xFF42A5F5.toInt(),
        "Spacious 12×12 multi-room family home with 2 full floors",
        isHouseTemplate = true
    ),
    LARGE_COMPACT_HOUSE(
        "Large Compact House",
        12, 12, 9,
        0xFF5C6BC0.toInt(),
        "Tall 12×12 compact estate with loft & pitched roof clearance",
        isHouseTemplate = true
    ),
    ZOMBIE_FARM(
        "Zombie Farm Building Area",
        9, 9, 28,
        0xFF66BB6A.toInt(),
        "Standard spawner chamber + vertical drop tube"
    ),
    COW_FARM(
        "Cow Farm Building Area",
        12, 10, 6,
        0xFFFFA726.toInt(),
        "Fenced breeding pen & collection floor"
    ),
    IRON_FARM(
        "Iron Farm Building Area",
        21, 21, 14,
        0xFFEF5350.toInt(),
        "Bedrock 20-villager spawning platform (spans multiple chunks)"
    ),
    CROP_FARM(
        "Crop Farm Building Area",
        16, 16, 4,
        0xFFD4E157.toInt(),
        "1-chunk hydrated farm plot (wheat/carrot/potato)"
    ),
    CUSTOM(
        "Custom Building Area",
        32, 32, 16,
        0xFFAB47BC.toInt(),
        "2×2 chunk custom multi-chunk build zone"
    );

    val defaultBlockCount: Long
        get() = defaultWidthX.toLong() * defaultLengthZ.toLong() * defaultHeightY.toLong()

    companion object {
        val houseTemplates: List<BuildingPresetType>
            get() = entries.filter { it.isHouseTemplate }

        val farmAndCustomTemplates: List<BuildingPresetType>
            get() = entries.filterNot { it.isHouseTemplate }
    }
}

enum class AnchorMode(val label: String, val shortLabel: String) {
    PLAYER_FEET("Player Feet / Ground Anchor", "Player Feet"),
    CHUNK_CORNER("Chunk Corner Anchor (Min X/Z)", "Chunk Corner")
}

enum class PlacementOrientation(
    val label: String,
    val shortLabel: String,
    val signX: Int,
    val signZ: Int
) {
    NORTH_EAST("+X, +Z (Default)", "+X/+Z", 1, 1),
    NORTH_WEST("-X, +Z", "-X/+Z", -1, 1),
    SOUTH_EAST("+X, -Z", "+X/-Z", 1, -1),
    SOUTH_WEST("-X, -Z", "-X/-Z", -1, -1)
}

enum class ApplyTargetKind(val label: String) {
    NONE("Manual / Custom Selection"),
    MY_POSITION("Apply at My Position"),
    SAVED_POSITION("Apply at Saved Position")
}

/**
 * Single authoritative coordinate & chunk placement engine used across Preview, Inspector,
 * HUD, Saved Building Areas, Apply at My Position, and Apply at Saved Position.
 */
object CoordinateEngine {
    fun floorDivChunk(coord: Int): Int = Math.floorDiv(coord, BlockPos.CHUNK_SIZE)
    fun floorModChunk(coord: Int): Int = Math.floorMod(coord, BlockPos.CHUNK_SIZE)
    fun chunkMinBlock(chunkCoord: Int): Int = chunkCoord * BlockPos.CHUNK_SIZE
    fun chunkMaxBlock(chunkCoord: Int): Int = chunkMinBlock(chunkCoord) + BlockPos.CHUNK_SIZE - 1

    fun clampGroundY(y: Int): Int = y.coerceIn(BlockPos.WORLD_MIN_Y, BlockPos.WORLD_MAX_Y)

    fun computeTargetBox(
        origin: BlockPos,
        widthX: Int,
        lengthZ: Int,
        heightY: Int,
        anchorMode: AnchorMode,
        orientation: PlacementOrientation
    ): Pair<BlockPos, BlockPos> {
        val cleanW = widthX.coerceAtLeast(1)
        val cleanL = lengthZ.coerceAtLeast(1)
        val cleanH = heightY.coerceAtLeast(1)
        val baseY = clampGroundY(origin.y)
        val baseX = when (anchorMode) {
            AnchorMode.PLAYER_FEET -> origin.x
            AnchorMode.CHUNK_CORNER -> chunkMinBlock(floorDivChunk(origin.x))
        }
        val baseZ = when (anchorMode) {
            AnchorMode.PLAYER_FEET -> origin.z
            AnchorMode.CHUNK_CORNER -> chunkMinBlock(floorDivChunk(origin.z))
        }
        val endX = baseX + orientation.signX * (cleanW - 1)
        val endZ = baseZ + orientation.signZ * (cleanL - 1)
        val endY = (baseY + (cleanH - 1)).coerceAtMost(BlockPos.WORLD_MAX_Y)
        return BlockPos(baseX, baseY, baseZ) to BlockPos(endX, endY, endZ)
    }

    fun computeApplyAtMyPosition(
        playerFeetPos: BlockPos,
        widthX: Int,
        lengthZ: Int,
        heightY: Int,
        anchorMode: AnchorMode,
        orientation: PlacementOrientation
    ): Pair<BlockPos, BlockPos> =
        computeTargetBox(playerFeetPos, widthX, lengthZ, heightY, anchorMode, orientation)

    fun computeApplyAtSavedPosition(area: SavedBuildingArea): Pair<BlockPos, BlockPos> =
        BlockPos(area.pos1.x, clampGroundY(area.pos1.y), area.pos1.z) to
            BlockPos(area.pos2.x, clampGroundY(area.pos2.y), area.pos2.z)

    fun singleChunkWarning(pos1: BlockPos, pos2: BlockPos, singleChunkMode: Boolean): String? {
        if (!singleChunkMode) return null
        val m = AreaMeasurement.fromCorners(pos1, pos2)
        if (m.chunksCovered <= 1 && m.widthX <= BlockPos.CHUNK_SIZE && m.lengthZ <= BlockPos.CHUNK_SIZE) {
            return null
        }
        return "Single Chunk Mode Warning: ${m.widthX}×${m.lengthZ}×${m.heightY} spans ${m.chunksCovered} Chunks (${m.minChunkX},${m.minChunkZ} → ${m.maxChunkX},${m.maxChunkZ}) and cannot fit inside one 16×16 Chunk."
    }
}

data class SavedBuildingArea(
    val id: String,
    val name: String,
    val presetType: BuildingPresetType = BuildingPresetType.CUSTOM,
    val pos1: BlockPos,
    val pos2: BlockPos,
    val anchorMode: AnchorMode = AnchorMode.PLAYER_FEET,
    val orientation: PlacementOrientation = PlacementOrientation.NORTH_EAST,
    val singleChunkMode: Boolean = false,
    val colorHex: Int = 0xFF29B6F6.toInt(),
    val transparency: Float = 0.35f,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun measure(): AreaMeasurement = AreaMeasurement.fromCorners(pos1, pos2)
}

data class SelectionSnapshot(
    val pos1: BlockPos?,
    val pos2: BlockPos?,
    val isAreaSelected: Boolean,
    val isMarked: Boolean
)

data class BlockSelectionState(
    val playerPos: BlockPos = BlockPos(0, 64, 0),
    val pos1: BlockPos? = BlockPos(0, 64, 0),
    val pos2: BlockPos? = BlockPos(15, 75, 15),
    val isAreaSelected: Boolean = true,
    val isMarked: Boolean = false,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val anchorMode: AnchorMode = AnchorMode.PLAYER_FEET,
    val orientation: PlacementOrientation = PlacementOrientation.NORTH_EAST,
    val singleChunkMode: Boolean = false,
    val activeApplyTargetKind: ApplyTargetKind = ApplyTargetKind.NONE,
    val activeApplySourceName: String = "",
    val selectionColorHex: Int = 0xFF00E5FF.toInt(),
    val selectionTransparency: Float = 0.35f,
    val undoStack: List<SelectionSnapshot> = emptyList(),
    val redoStack: List<SelectionSnapshot> = emptyList(),
    val savedAreas: List<SavedBuildingArea> = emptyList()
) {
    val measurement: AreaMeasurement?
        get() = if (pos1 != null && pos2 != null) AreaMeasurement.fromCorners(pos1, pos2) else null

    val singleChunkWarning: String?
        get() = if (pos1 != null && pos2 != null) CoordinateEngine.singleChunkWarning(pos1, pos2, singleChunkMode) else null

    private fun pushUndo(): List<SelectionSnapshot> {
        val snap = SelectionSnapshot(pos1, pos2, isAreaSelected, isMarked)
        return (undoStack + snap).takeLast(30)
    }

    fun selectPosition1(pos: BlockPos = playerPos): BlockSelectionState {
        if (isLocked) return this
        val clamped = pos.copy(y = CoordinateEngine.clampGroundY(pos.y))
        return copy(
            pos1 = clamped,
            isAreaSelected = pos2 != null,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun selectPosition2(pos: BlockPos = playerPos): BlockSelectionState {
        if (isLocked) return this
        val clamped = pos.copy(y = CoordinateEngine.clampGroundY(pos.y))
        return copy(
            pos2 = clamped,
            isAreaSelected = pos1 != null,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun setManualCoordinates(start: BlockPos, end: BlockPos): BlockSelectionState {
        if (isLocked) return this
        val safeStart = start.copy(y = CoordinateEngine.clampGroundY(start.y))
        val safeEnd = end.copy(y = CoordinateEngine.clampGroundY(end.y))
        return copy(
            pos1 = safeStart,
            pos2 = safeEnd,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "Manual Coordinates",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun select3DArea(): BlockSelectionState {
        if (isLocked) return this
        val p1 = pos1 ?: playerPos
        val p2 = pos2 ?: BlockPos(p1.x + 15, (p1.y + 11).coerceAtMost(BlockPos.WORLD_MAX_Y), p1.z + 15)
        return copy(
            pos1 = p1,
            pos2 = p2,
            isAreaSelected = true,
            isVisible = true,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun markArea(): BlockSelectionState {
        val ensured = if (pos1 == null || pos2 == null) select3DArea() else this
        return ensured.copy(isAreaSelected = true, isMarked = true, isVisible = true)
    }

    fun toggleLock(): BlockSelectionState = copy(isLocked = !isLocked)

    fun reselect(): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos1 = playerPos,
            pos2 = null,
            isAreaSelected = false,
            isMarked = false,
            isVisible = true,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun clearSelection(): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos1 = null,
            pos2 = null,
            isAreaSelected = false,
            isMarked = false,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun resetSelection(): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos1 = BlockPos(playerPos.chunkMinX, playerPos.y, playerPos.chunkMinZ),
            pos2 = BlockPos(playerPos.chunkMaxX, (playerPos.y + 11).coerceAtMost(BlockPos.WORLD_MAX_Y), playerPos.chunkMaxZ),
            isAreaSelected = true,
            isMarked = false,
            isVisible = true,
            activeApplyTargetKind = ApplyTargetKind.NONE,
            activeApplySourceName = "",
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun undo(): BlockSelectionState {
        val prev = undoStack.lastOrNull() ?: return this
        val current = SelectionSnapshot(pos1, pos2, isAreaSelected, isMarked)
        return copy(
            pos1 = prev.pos1,
            pos2 = prev.pos2,
            isAreaSelected = prev.isAreaSelected,
            isMarked = prev.isMarked,
            undoStack = undoStack.dropLast(1),
            redoStack = (redoStack + current).takeLast(30)
        )
    }

    fun redo(): BlockSelectionState {
        val next = redoStack.lastOrNull() ?: return this
        val current = SelectionSnapshot(pos1, pos2, isAreaSelected, isMarked)
        return copy(
            pos1 = next.pos1,
            pos2 = next.pos2,
            isAreaSelected = next.isAreaSelected,
            isMarked = next.isMarked,
            undoStack = (undoStack + current).takeLast(30),
            redoStack = redoStack.dropLast(1)
        )
    }

    fun applyPreset(
        preset: BuildingPresetType,
        widthX: Int = preset.defaultWidthX,
        lengthZ: Int = preset.defaultLengthZ,
        heightY: Int = preset.defaultHeightY,
        targetAnchor: AnchorMode = anchorMode,
        targetOrientation: PlacementOrientation = orientation
    ): BlockSelectionState {
        if (isLocked) return this
        val (start, end) = CoordinateEngine.computeApplyAtMyPosition(
            playerFeetPos = playerPos,
            widthX = widthX,
            lengthZ = lengthZ,
            heightY = heightY,
            anchorMode = targetAnchor,
            orientation = targetOrientation
        )
        return copy(
            pos1 = start,
            pos2 = end,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
            anchorMode = targetAnchor,
            orientation = targetOrientation,
            activeApplyTargetKind = ApplyTargetKind.MY_POSITION,
            activeApplySourceName = preset.label,
            selectionColorHex = preset.defaultColorHex,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    /**
     * Apply at Saved Position: preserves exact saved Starting/Ending coordinates, Y, dimensions,
     * orientation, and anchor settings without replacing them with the player's current position.
     */
    fun applySavedArea(area: SavedBuildingArea): BlockSelectionState {
        if (isLocked) return this
        val (start, end) = CoordinateEngine.computeApplyAtSavedPosition(area)
        return copy(
            pos1 = start,
            pos2 = end,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
            anchorMode = area.anchorMode,
            orientation = area.orientation,
            singleChunkMode = area.singleChunkMode,
            activeApplyTargetKind = ApplyTargetKind.SAVED_POSITION,
            activeApplySourceName = area.name,
            selectionColorHex = area.colorHex,
            selectionTransparency = area.transparency,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    /**
     * Apply at My Position for a Saved Building Area: recalculates fresh placement from player's
     * current feet/ground Y + anchor/orientation while preserving the saved template record unchanged.
     */
    fun applySavedAreaAtMyPosition(
        area: SavedBuildingArea,
        overrideAnchor: AnchorMode = anchorMode,
        overrideOrientation: PlacementOrientation = orientation
    ): BlockSelectionState {
        if (isLocked) return this
        val m = area.measure()
        val (start, end) = CoordinateEngine.computeApplyAtMyPosition(
            playerFeetPos = playerPos,
            widthX = m.widthX,
            lengthZ = m.lengthZ,
            heightY = m.heightY,
            anchorMode = overrideAnchor,
            orientation = overrideOrientation
        )
        return copy(
            pos1 = start,
            pos2 = end,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
            anchorMode = overrideAnchor,
            orientation = overrideOrientation,
            activeApplyTargetKind = ApplyTargetKind.MY_POSITION,
            activeApplySourceName = area.name,
            selectionColorHex = area.colorHex,
            selectionTransparency = area.transparency,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    /**
     * Persists a template or custom dimensions into savedAreas WITHOUT mutating active pos1/pos2/selection state.
     */
    fun savePresetWithoutApplying(
        name: String,
        preset: BuildingPresetType,
        widthX: Int = preset.defaultWidthX,
        lengthZ: Int = preset.defaultLengthZ,
        heightY: Int = preset.defaultHeightY,
        id: String = "area_${System.currentTimeMillis()}",
        targetAnchor: AnchorMode = anchorMode,
        targetOrientation: PlacementOrientation = orientation,
        targetSingleChunkMode: Boolean = singleChunkMode,
        explicitStart: BlockPos? = null
    ): BlockSelectionState {
        val origin = explicitStart ?: playerPos
        val cleanW = widthX.coerceAtLeast(1)
        val cleanL = lengthZ.coerceAtLeast(1)
        val cleanH = heightY.coerceAtLeast(1)
        val (start, end) = CoordinateEngine.computeTargetBox(
            origin = origin,
            widthX = cleanW,
            lengthZ = cleanL,
            heightY = cleanH,
            anchorMode = targetAnchor,
            orientation = targetOrientation
        )
        val cleanName = name.trim().ifEmpty { "${preset.label} (${cleanW}×${cleanL}×${cleanH})" }
        val newArea = SavedBuildingArea(
            id = id,
            name = cleanName,
            presetType = preset,
            pos1 = start,
            pos2 = end,
            anchorMode = targetAnchor,
            orientation = targetOrientation,
            singleChunkMode = targetSingleChunkMode,
            colorHex = preset.defaultColorHex,
            transparency = selectionTransparency
        )
        val updated = listOf(newArea) + savedAreas.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        return copy(savedAreas = updated)
    }

    fun formatCoordinatesSummary(): String {
        val m = measurement ?: return "Player: ${playerPos.formatted()} | Chunk (${playerPos.chunkX}, ${playerPos.chunkZ}) | Region (${playerPos.regionX}, ${playerPos.regionZ})"
        return buildString {
            appendLine("Pos 1 (Start): ${pos1?.formatted()} | Pos 2 (End): ${pos2?.formatted()}")
            appendLine("Min: ${m.minCorner.formatted()} | Max: ${m.maxCorner.formatted()}")
            appendLine("Size: ${m.widthX}W × ${m.lengthZ}L × ${m.heightY}H")
            appendLine("Area: ${m.horizontalArea} sq blocks | Volume: ${m.volume} blocks")
            appendLine("Anchor: ${anchorMode.label} | Orientation: ${orientation.label}")
            appendLine(m.chunkSpanLabel())
            append(m.regionSpanLabel())
        }
    }
}

enum class AddonInstallState(val label: String) {
    NOT_EXPORTED("Not Exported Yet"),
    EXPORTED_AWAITING_CONFIRMATION("Exported — Awaiting Minecraft Confirmation"),
    CONFIRMED_BY_USER("Confirmed Installed (User Verified)")
}

data class AddonStatusInfo(
    val installState: AddonInstallState = AddonInstallState.NOT_EXPORTED,
    val lastExportedFilePath: String = "",
    val lastExportedAtMs: Long = 0L,
    val targetMinecraftVersion: String = "1.26.66",
    val packVersion: String = "1.0.0"
)
