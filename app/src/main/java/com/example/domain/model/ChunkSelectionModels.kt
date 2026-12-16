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

data class SavedBuildingArea(
    val id: String,
    val name: String,
    val presetType: BuildingPresetType = BuildingPresetType.CUSTOM,
    val pos1: BlockPos,
    val pos2: BlockPos,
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
    val selectionColorHex: Int = 0xFF00E5FF.toInt(),
    val selectionTransparency: Float = 0.35f,
    val undoStack: List<SelectionSnapshot> = emptyList(),
    val redoStack: List<SelectionSnapshot> = emptyList(),
    val savedAreas: List<SavedBuildingArea> = emptyList()
) {
    val measurement: AreaMeasurement?
        get() = if (pos1 != null && pos2 != null) AreaMeasurement.fromCorners(pos1, pos2) else null

    private fun pushUndo(): List<SelectionSnapshot> {
        val snap = SelectionSnapshot(pos1, pos2, isAreaSelected, isMarked)
        return (undoStack + snap).takeLast(30)
    }

    fun selectPosition1(pos: BlockPos = playerPos): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos1 = pos,
            isAreaSelected = pos2 != null,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun selectPosition2(pos: BlockPos = playerPos): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos2 = pos,
            isAreaSelected = pos1 != null,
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
        heightY: Int = preset.defaultHeightY
    ): BlockSelectionState {
        if (isLocked) return this
        val origin = playerPos
        val p2 = BlockPos(
            x = origin.x + (widthX.coerceAtLeast(1) - 1),
            y = (origin.y + (heightY.coerceAtLeast(1) - 1)).coerceAtMost(BlockPos.WORLD_MAX_Y),
            z = origin.z + (lengthZ.coerceAtLeast(1) - 1)
        )
        return copy(
            pos1 = origin,
            pos2 = p2,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
            selectionColorHex = preset.defaultColorHex,
            undoStack = pushUndo(),
            redoStack = emptyList()
        )
    }

    fun applySavedArea(area: SavedBuildingArea): BlockSelectionState {
        if (isLocked) return this
        return copy(
            pos1 = area.pos1,
            pos2 = area.pos2,
            isAreaSelected = true,
            isMarked = true,
            isVisible = true,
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
        id: String = "area_${System.currentTimeMillis()}"
    ): BlockSelectionState {
        val origin = playerPos
        val cleanW = widthX.coerceAtLeast(1)
        val cleanL = lengthZ.coerceAtLeast(1)
        val cleanH = heightY.coerceAtLeast(1)
        val p2 = BlockPos(
            x = origin.x + (cleanW - 1),
            y = (origin.y + (cleanH - 1)).coerceAtMost(BlockPos.WORLD_MAX_Y),
            z = origin.z + (cleanL - 1)
        )
        val cleanName = name.trim().ifEmpty { "${preset.label} (${cleanW}×${cleanL}×${cleanH})" }
        val newArea = SavedBuildingArea(
            id = id,
            name = cleanName,
            presetType = preset,
            pos1 = origin,
            pos2 = p2,
            colorHex = preset.defaultColorHex,
            transparency = selectionTransparency
        )
        val updated = listOf(newArea) + savedAreas.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        return copy(savedAreas = updated)
    }

    fun formatCoordinatesSummary(): String {
        val m = measurement ?: return "Player: ${playerPos.formatted()} | Chunk (${playerPos.chunkX}, ${playerPos.chunkZ}) | Region (${playerPos.regionX}, ${playerPos.regionZ})"
        return buildString {
            appendLine("Pos 1: ${pos1?.formatted()} | Pos 2: ${pos2?.formatted()}")
            appendLine("Min: ${m.minCorner.formatted()} | Max: ${m.maxCorner.formatted()}")
            appendLine("Size: ${m.widthX}W × ${m.lengthZ}L × ${m.heightY}H")
            appendLine("Area: ${m.horizontalArea} sq blocks | Volume: ${m.volume} blocks")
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
