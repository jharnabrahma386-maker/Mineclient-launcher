// BlockCraft Builder Tools - Minecraft Bedrock 1.26.66+ Script API Engine
// Uses official stable @minecraft/server (1.17.0) and @minecraft/server-ui (1.3.0) APIs:
// - ActionFormData / ModalFormData touch-friendly in-game menu
// - getBlockFromViewDirection camera raycasting (with null/undefined safety)
// - itemUse & playerInteractWithBlock events
// - dimension.spawnParticle + MolangVariableMap custom Resource Pack particles
// Note: Bedrock Script API represents 3D boundaries/grids using particles rather than solid shader walls.

import { world, system, MolangVariableMap } from "@minecraft/server";
import { ActionFormData, ModalFormData } from "@minecraft/server-ui";
import { DEFAULT_CONFIG, PRELOADED_AREAS } from "./config.js";

const CHUNK_SIZE = 16;
const REGION_SIZE = 64;
const WORLD_MIN_Y = -64;
const WORLD_MAX_Y = 319;
const RAYCAST_MAX_DISTANCE = 24;
const SAVED_AREAS_KEY = "blockcraft:saved_areas_v1";
const DELETED_AREAS_KEY = "blockcraft:deleted_area_ids_v1";

const COLOR_PALETTE = [
  { name: "Neon Green", rgba: [0.0, 1.0, 0.42, 1.0] },
  { name: "Bright Red", rgba: [1.0, 0.06, 0.18, 1.0] },
  { name: "Yellow", rgba: [1.0, 0.94, 0.0, 1.0] },
  { name: "Cyan", rgba: [0.0, 0.92, 1.0, 1.0] },
  { name: "Gold", rgba: [1.0, 0.76, 0.02, 1.0] },
  { name: "Violet", rgba: [0.70, 0.45, 1.0, 1.0] },
  { name: "White", rgba: [1.0, 1.0, 1.0, 1.0] },
  { name: "Orange", rgba: [1.0, 0.50, 0.0, 1.0] }
];

const PRESETS = {
  small_starter_house: { label: "Small Starter House", w: 8, l: 8, h: 5 },
  compact_modern_house: { label: "Compact Modern House", w: 10, l: 10, h: 6 },
  medium_modern_house: { label: "Medium Modern House", w: 12, l: 12, h: 8 },
  large_compact_house: { label: "Large Compact House", w: 12, l: 12, h: 9 },
  zombie_farm: { label: "Zombie Farm Building Area", w: 9, l: 9, h: 28 },
  cow_farm: { label: "Cow Farm Building Area", w: 12, l: 10, h: 6 },
  iron_farm: { label: "Iron Farm Building Area", w: 21, l: 21, h: 14 },
  crop_farm: { label: "Crop Farm Building Area", w: 16, l: 16, h: 4 },
  custom: { label: "Custom Building Area", w: 32, l: 32, h: 16 }
};

const playerStates = new Map();
const lastBlockInteractTick = new Map();

function floorDiv(a, b) {
  return Math.floor(a / b);
}

function floorMod(a, b) {
  return ((a % b) + b) % b;
}

function clampY(y) {
  return Math.max(WORLD_MIN_Y, Math.min(WORLD_MAX_Y, Math.floor(y)));
}

function makeColorVars(rgba) {
  const vars = new MolangVariableMap();
  vars.setColorRGBA("variable.color", {
    red: rgba[0] ?? 1.0,
    green: rgba[1] ?? 1.0,
    blue: rgba[2] ?? 1.0,
    alpha: rgba[3] ?? 1.0
  });
  return vars;
}

function closestPaletteIndex(rgba, fallbackIdx) {
  if (!Array.isArray(rgba) || rgba.length < 3) return fallbackIdx;
  let bestIdx = fallbackIdx;
  let bestDist = Infinity;
  for (let i = 0; i < COLOR_PALETTE.length; i++) {
    const p = COLOR_PALETTE[i].rgba;
    const dr = p[0] - rgba[0];
    const dg = p[1] - rgba[1];
    const db = p[2] - rgba[2];
    const d = dr * dr + dg * dg + db * db;
    if (d < bestDist) {
      bestDist = d;
      bestIdx = i;
    }
  }
  return bestIdx;
}

const ANCHOR_MODES = [
  { id: "PLAYER_FEET", label: "Player Feet / Ground Anchor" },
  { id: "CHUNK_CORNER", label: "Chunk Corner Anchor (Min X/Z)" }
];

const ORIENTATIONS = [
  { id: "NORTH_EAST", label: "+X, +Z (Default)", sx: 1, sz: 1 },
  { id: "NORTH_WEST", label: "-X, +Z", sx: -1, sz: 1 },
  { id: "SOUTH_EAST", label: "+X, -Z", sx: 1, sz: -1 },
  { id: "SOUTH_WEST", label: "-X, -Z", sx: -1, sz: -1 }
];

function getAnchorIndex(id) {
  const idx = ANCHOR_MODES.findIndex((m) => m.id === id);
  return idx >= 0 ? idx : 0;
}

function getOrientationObj(id) {
  return ORIENTATIONS.find((o) => o.id === id) || ORIENTATIONS[0];
}

function getOrientationIndex(id) {
  const idx = ORIENTATIONS.findIndex((o) => o.id === id);
  return idx >= 0 ? idx : 0;
}

function getOrCreateState(playerId) {
  if (!playerStates.has(playerId)) {
    const xRgba = DEFAULT_CONFIG.chunkColorRgba ?? COLOR_PALETTE[0].rgba;
    const zRgba = DEFAULT_CONFIG.chunkEdgeZColorRgba ?? COLOR_PALETTE[1].rgba;
    const yRgba = DEFAULT_CONFIG.chunkEdgeYColorRgba ?? COLOR_PALETTE[2].rgba;
    const selRgba = DEFAULT_CONFIG.selectionColorRgba ?? COLOR_PALETTE[3].rgba;
    const regRgba = DEFAULT_CONFIG.regionColorRgba ?? COLOR_PALETTE[4].rgba;
    const blkRgba = DEFAULT_CONFIG.blockGridColorRgba ?? COLOR_PALETTE[3].rgba;

    const minY = clampY(DEFAULT_CONFIG.chunkYMin ?? WORLD_MIN_Y);
    const maxY = clampY(DEFAULT_CONFIG.chunkYMax ?? WORLD_MAX_Y);

    playerStates.set(playerId, {
      showChunks: Boolean(DEFAULT_CONFIG.showChunkBorders),
      showEdgeX: DEFAULT_CONFIG.showChunkEdgeX !== false,
      showEdgeZ: DEFAULT_CONFIG.showChunkEdgeZ !== false,
      showHeightY: DEFAULT_CONFIG.showChunkHeightY !== false,
      show3DGrid: DEFAULT_CONFIG.show3DChunkGrid !== false,
      realTimeUpdates: DEFAULT_CONFIG.realTimeChunkUpdates !== false,
      chunkYMin: Math.min(minY, maxY),
      chunkYMax: Math.max(minY, maxY),
      showRegion64: Boolean(DEFAULT_CONFIG.showRegionGrid64),
      showBlockGrid: Boolean(DEFAULT_CONFIG.showBlockGrid1x1),
      showCoords: DEFAULT_CONFIG.showCoordinatesHud !== false,
      showBlockCount: DEFAULT_CONFIG.showBlockCountHud !== false,
      showSelection: true,
      isLocked: false,
      ecoMode: Boolean(DEFAULT_CONFIG.ecoFriendlyMode),
      anchorMode: "PLAYER_FEET",
      orientation: "NORTH_EAST",
      singleChunkMode: false,
      applyTargetKind: "NONE",
      applySourceName: "",
      colorXIdx: closestPaletteIndex(xRgba, 0),
      colorZIdx: closestPaletteIndex(zRgba, 1),
      colorYIdx: closestPaletteIndex(yRgba, 2),
      colorSelIdx: closestPaletteIndex(selRgba, 3),
      varsX: makeColorVars(xRgba),
      varsZ: makeColorVars(zRgba),
      varsY: makeColorVars(yRgba),
      varsSel: makeColorVars(selRgba),
      varsRegion: makeColorVars(regRgba),
      varsBlock: makeColorVars(blkRgba),
      lastChunkKey: "",
      forceRenderOnce: true,
      pos1: null,
      pos2: null,
      marked: false,
      undoStack: [],
      redoStack: []
    });
  }
  return playerStates.get(playerId);
}

function pushUndo(state) {
  state.undoStack.push({
    pos1: state.pos1 ? { ...state.pos1 } : null,
    pos2: state.pos2 ? { ...state.pos2 } : null,
    marked: state.marked
  });
  if (state.undoStack.length > 25) state.undoStack.shift();
  state.redoStack.length = 0;
}

// Exact inclusive coordinate, chunk, and volume math using Math.floor division
function measureSelection(pos1, pos2) {
  if (!pos1 || !pos2) return null;
  const minX = Math.min(pos1.x, pos2.x);
  const maxX = Math.max(pos1.x, pos2.x);
  const minY = Math.min(pos1.y, pos2.y);
  const maxY = Math.max(pos1.y, pos2.y);
  const minZ = Math.min(pos1.z, pos2.z);
  const maxZ = Math.max(pos1.z, pos2.z);

  const width = maxX - minX + 1;
  const length = maxZ - minZ + 1;
  const height = maxY - minY + 1;
  const area = width * length;
  const volume = area * height;

  const minCx = floorDiv(minX, CHUNK_SIZE);
  const maxCx = floorDiv(maxX, CHUNK_SIZE);
  const minCz = floorDiv(minZ, CHUNK_SIZE);
  const maxCz = floorDiv(maxZ, CHUNK_SIZE);
  const chunks = (maxCx - minCx + 1) * (maxCz - minCz + 1);

  const minRx = floorDiv(minX, REGION_SIZE);
  const maxRx = floorDiv(maxX, REGION_SIZE);
  const minRz = floorDiv(minZ, REGION_SIZE);
  const maxRz = floorDiv(maxZ, REGION_SIZE);
  const regions = (maxRx - minRx + 1) * (maxRz - minRz + 1);

  return {
    minX, maxX, minY, maxY, minZ, maxZ,
    width, length, height, area, volume,
    minCx, maxCx, minCz, maxCz, chunks,
    minRx, maxRx, minRz, maxRz, regions
  };
}

function getChunkBounds(x, z) {
  const chunkX = floorDiv(x, CHUNK_SIZE);
  const chunkZ = floorDiv(z, CHUNK_SIZE);
  const minX = chunkX * CHUNK_SIZE;
  const maxX = minX + CHUNK_SIZE; // Geometric outer edge (spans full 16 blocks: [minX..minX+16])
  const minZ = chunkZ * CHUNK_SIZE;
  const maxZ = minZ + CHUNK_SIZE;
  return {
    chunkX,
    chunkZ,
    minX,
    maxX,
    maxBlockX: minX + CHUNK_SIZE - 1,
    minZ,
    maxZ,
    maxBlockZ: minZ + CHUNK_SIZE - 1
  };
}

function getPlayerFeetPos(player) {
  const loc = player.location;
  return {
    x: Math.floor(loc.x),
    y: clampY(Math.floor(loc.y)),
    z: Math.floor(loc.z)
  };
}

function computeTargetBox(origin, widthX, lengthZ, heightY, anchorMode, orientationId) {
  const w = Math.max(1, Math.floor(widthX));
  const l = Math.max(1, Math.floor(lengthZ));
  const h = Math.max(1, Math.floor(heightY));
  const orient = getOrientationObj(orientationId);
  const baseY = clampY(origin.y);
  const cb = getChunkBounds(origin.x, origin.z);
  const baseX = anchorMode === "CHUNK_CORNER" ? cb.minX : Math.floor(origin.x);
  const baseZ = anchorMode === "CHUNK_CORNER" ? cb.minZ : Math.floor(origin.z);
  return {
    pos1: { x: baseX, y: baseY, z: baseZ },
    pos2: {
      x: baseX + orient.sx * (w - 1),
      y: clampY(baseY + (h - 1)),
      z: baseZ + orient.sz * (l - 1)
    }
  };
}

function checkSingleChunkWarning(pos1, pos2, singleChunkMode) {
  if (!singleChunkMode || !pos1 || !pos2) return null;
  const m = measureSelection(pos1, pos2);
  if (!m) return null;
  if (m.chunks <= 1 && m.width <= CHUNK_SIZE && m.length <= CHUNK_SIZE) return null;
  return `Single Chunk Mode Warning: ${m.width}×${m.length}×${m.height} spans ${m.chunks} Chunks (${m.minCx},${m.minCz} -> ${m.maxCx},${m.maxCz}) and exceeds 16×16!`;
}

// Camera direction raycasting with full null/undefined safety
function getTargetBlockPosition(player, maxDistance = RAYCAST_MAX_DISTANCE) {
  try {
    const hit = player.getBlockFromViewDirection({
      maxDistance,
      includeLiquidBlocks: false,
      includePassableBlocks: false
    });
    if (hit && hit.block && hit.block.location) {
      const l = hit.block.location;
      return {
        pos: { x: Math.floor(l.x), y: clampY(Math.floor(l.y)), z: Math.floor(l.z) },
        viaRaycast: true,
        typeId: hit.block.typeId ?? "block"
      };
    }
  } catch {
    // Fallback cleanly if raycast is unavailable or crosses unloaded chunk
  }
  return {
    pos: getPlayerFeetPos(player),
    viaRaycast: false,
    typeId: "player_feet"
  };
}

function normalizeSavedArea(entry, fallbackSource = "ingame") {
  if (!entry || typeof entry !== "object" || !entry.pos1 || !entry.pos2) return null;
  const p1 = {
    x: Math.floor(Number(entry.pos1.x)),
    y: clampY(Number(entry.pos1.y)),
    z: Math.floor(Number(entry.pos1.z))
  };
  const p2 = {
    x: Math.floor(Number(entry.pos2.x)),
    y: clampY(Number(entry.pos2.y)),
    z: Math.floor(Number(entry.pos2.z))
  };
  if ([p1.x, p1.y, p1.z, p2.x, p2.y, p2.z].some((n) => Number.isNaN(n))) return null;
  const m = measureSelection(p1, p2);
  if (!m) return null;
  const name = typeof entry.name === "string" && entry.name.trim().length > 0 ? entry.name.trim() : "Saved Area";
  const id = typeof entry.id === "string" && entry.id.trim().length > 0
    ? entry.id.trim()
    : `area_${name.toLowerCase().replace(/[^a-z0-9]+/g, "_")}`;
  const anchorMode = entry.anchorMode === "CHUNK_CORNER" ? "CHUNK_CORNER" : "PLAYER_FEET";
  const orientation = getOrientationObj(entry.orientation).id;
  return {
    id,
    name,
    presetType: typeof entry.presetType === "string" ? entry.presetType : "CUSTOM",
    templateLabel: typeof entry.templateLabel === "string" && entry.templateLabel.trim().length > 0
      ? entry.templateLabel.trim()
      : "Custom Building Area",
    width: m.width,
    length: m.length,
    height: m.height,
    blockCount: m.volume,
    anchorMode,
    orientation,
    singleChunkMode: Boolean(entry.singleChunkMode),
    createdAtMs: Number(entry.createdAtMs) || 0,
    source: typeof entry.source === "string" ? entry.source : fallbackSource,
    pos1: p1,
    pos2: p2
  };
}

function loadDeletedAreaIds() {
  try {
    const raw = world.getDynamicProperty(DELETED_AREAS_KEY);
    if (typeof raw === "string" && raw.length > 0) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) return new Set(parsed.map((x) => String(x)));
    }
  } catch {
    // ignore malformed property
  }
  return new Set();
}

function saveDeletedAreaIds(idSet) {
  try {
    world.setDynamicProperty(DELETED_AREAS_KEY, JSON.stringify(Array.from(idSet).slice(-40)));
    return true;
  } catch {
    return false;
  }
}

function loadWorldSavedAreasOnly() {
  try {
    const raw = world.getDynamicProperty(SAVED_AREAS_KEY);
    if (typeof raw === "string" && raw.length > 0) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) {
        return parsed.map((e) => normalizeSavedArea(e, "ingame")).filter(Boolean);
      }
    }
  } catch {
    // ignore malformed dynamic property
  }
  return [];
}

function loadSavedAreas() {
  const worldAreas = loadWorldSavedAreasOnly();
  const deletedIds = loadDeletedAreaIds();
  const preloaded = Array.isArray(PRELOADED_AREAS)
    ? PRELOADED_AREAS.map((e) => normalizeSavedArea(e, "android")).filter(Boolean)
    : [];

  const merged = [...worldAreas];
  for (const androidArea of preloaded) {
    if (deletedIds.has(androidArea.id)) continue;
    const idx = merged.findIndex(
      (existing) =>
        existing.id === androidArea.id ||
        existing.name.toLowerCase() === androidArea.name.toLowerCase()
    );
    if (idx === -1) {
      merged.push(androidArea);
    } else if (merged[idx].source === "android" || androidArea.createdAtMs > (merged[idx].createdAtMs || 0)) {
      merged[idx] = androidArea;
    }
  }
  return merged.slice(0, 25);
}

function saveAreasList(list) {
  try {
    const normalized = list
      .map((e) => normalizeSavedArea(e, "ingame"))
      .filter(Boolean)
      .slice(0, 20);
    world.setDynamicProperty(SAVED_AREAS_KEY, JSON.stringify(normalized));
    return true;
  } catch {
    return false;
  }
}

function deleteSavedAreaEntry(target) {
  const worldAreas = loadWorldSavedAreasOnly().filter(
    (a) => a.id !== target.id && a.name.toLowerCase() !== target.name.toLowerCase()
  );
  saveAreasList(worldAreas);
  if (Array.isArray(PRELOADED_AREAS) && PRELOADED_AREAS.some((p) => p && (p.id === target.id || String(p.name || "").toLowerCase() === target.name.toLowerCase()))) {
    const deletedIds = loadDeletedAreaIds();
    deletedIds.add(target.id);
    saveDeletedAreaIds(deletedIds);
  }
}

function safeSpawnParticle(dimension, id, loc, molang) {
  try {
    dimension.spawnParticle(id, loc, molang);
  } catch {
    // Ignore unloaded chunks or out-of-range coordinates
  }
}

// -----------------------------------------------------------------------------
// REAL 1x1x1 BLOCK-SCALE CONNECTED 3D LATTICE RENDERERS (UNIT STEP = 1 BLOCK)
// Every tile is [0.5, 0.5] billboard (= 1.0x1.0 block) centered at (bx + 0.5, by + 0.5, bz + 0.5)
// -----------------------------------------------------------------------------

function spawnUnitLineX(dim, id, bx0, bx1, by, bz, molang, intStep = 1) {
  const s = Math.max(1, Math.floor(intStep));
  for (let bx = bx0; bx <= bx1; bx += s) {
    safeSpawnParticle(dim, id, { x: bx + 0.5, y: by + 0.5, z: bz + 0.5 }, molang);
  }
  if ((bx1 - bx0) % s !== 0) {
    safeSpawnParticle(dim, id, { x: bx1 + 0.5, y: by + 0.5, z: bz + 0.5 }, molang);
  }
}

function spawnUnitLineZ(dim, id, bx, by, bz0, bz1, molang, intStep = 1) {
  const s = Math.max(1, Math.floor(intStep));
  for (let bz = bz0; bz <= bz1; bz += s) {
    safeSpawnParticle(dim, id, { x: bx + 0.5, y: by + 0.5, z: bz + 0.5 }, molang);
  }
  if ((bz1 - bz0) % s !== 0) {
    safeSpawnParticle(dim, id, { x: bx + 0.5, y: by + 0.5, z: bz1 + 0.5 }, molang);
  }
}

function spawnUnitColumnY(dim, id, bx, by0, by1, bz, molang, intStep = 1) {
  const s = Math.max(1, Math.floor(intStep));
  for (let by = by0; by <= by1; by += s) {
    safeSpawnParticle(dim, id, { x: bx + 0.5, y: by + 0.5, z: bz + 0.5 }, molang);
  }
  if ((by1 - by0) % s !== 0) {
    safeSpawnParticle(dim, id, { x: bx + 0.5, y: by1 + 0.5, z: bz + 0.5 }, molang);
  }
}

function buildIntegerRowLevels(yStart, yEnd, groundY, rowPitch, show3DGrid, eco) {
  const levels = [];
  const addInt = (val) => {
    const iv = Math.max(yStart, Math.min(yEnd, Math.floor(val)));
    if (!levels.includes(iv)) levels.push(iv);
  };
  addInt(groundY);
  addInt(yStart);
  addInt(yEnd);
  if (!show3DGrid) {
    if (yEnd - yStart >= 2) addInt(groundY + (eco ? 4 : 3));
    return levels.sort((a, b) => a - b);
  }
  const pitch = Math.max(1, Math.floor(rowPitch));
  const firstTier = Math.ceil(yStart / pitch) * pitch;
  for (let ly = firstTier; ly <= yEnd; ly += pitch) {
    addInt(ly);
  }
  return levels.sort((a, b) => a - b);
}

// 1x1x1 block-scale connected 3D Chunk Border grid around player's current 16x16 Chunk
function renderChunkBorders(player, bx, by, bz, state) {
  const dim = player.dimension;
  const cb = getChunkBounds(bx, bz); // Math.floor(coord / 16) * 16 (negative-safe)
  const minX = cb.minX;
  const maxBlockX = cb.maxBlockX; // minX + 15
  const minZ = cb.minZ;
  const maxBlockZ = cb.maxBlockZ; // minZ + 15

  const eco = state.ecoMode;
  const yDown = eco ? 4 : 6;
  const yUp = eco ? 6 : 10;
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - yDown));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + yUp));
  if (yEnd < yStart) return;

  const rowLevels = buildIntegerRowLevels(yStart, yEnd, by, eco ? 4 : 2, state.show3DGrid, eco);

  // Connected Horizontal X (Green) & Z (Red) 1x1x1 Block Rows along all 4 chunk walls
  for (let r = 0; r < rowLevels.length; r++) {
    const ry = rowLevels[r];
    if (state.showEdgeX) {
      spawnUnitLineX(dim, "blockcraft:chunk_border", minX, maxBlockX, ry, minZ, state.varsX, 1);
      spawnUnitLineX(dim, "blockcraft:chunk_border", minX, maxBlockX, ry, maxBlockZ, state.varsX, 1);
    }
    if (state.showEdgeZ) {
      spawnUnitLineZ(dim, "blockcraft:chunk_border", minX, ry, minZ, maxBlockZ, state.varsZ, 1);
      spawnUnitLineZ(dim, "blockcraft:chunk_border", maxBlockX, ry, minZ, maxBlockZ, state.varsZ, 1);
    }
  }

  // Connected 1x1x1 Vertical Columns intersecting the Horizontal Rows at exact block centers
  if (state.showHeightY) {
    const cornerYStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - (eco ? 5 : 8)));
    const cornerYEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + (eco ? 7 : 12)));

    // 4 Y corner pillars (Yellow by default)
    spawnUnitColumnY(dim, "blockcraft:chunk_border", minX, cornerYStart, cornerYEnd, minZ, state.varsY, 1);
    spawnUnitColumnY(dim, "blockcraft:chunk_border", maxBlockX, cornerYStart, cornerYEnd, minZ, state.varsY, 1);
    spawnUnitColumnY(dim, "blockcraft:chunk_border", minX, cornerYStart, cornerYEnd, maxBlockZ, state.varsY, 1);
    spawnUnitColumnY(dim, "blockcraft:chunk_border", maxBlockX, cornerYStart, cornerYEnd, maxBlockZ, state.varsY, 1);

    // Regular intermediate grid columns along all 4 outer chunk faces
    const colOffsets = eco ? [4, 8, 12] : [2, 4, 6, 8, 10, 12, 14];
    for (const off of colOffsets) {
      if (state.showEdgeX) {
        spawnUnitColumnY(dim, "blockcraft:chunk_border", minX + off, yStart, yEnd, minZ, state.varsX, 1);
        spawnUnitColumnY(dim, "blockcraft:chunk_border", minX + off, yStart, yEnd, maxBlockZ, state.varsX, 1);
      }
      if (state.showEdgeZ) {
        spawnUnitColumnY(dim, "blockcraft:chunk_border", minX, yStart, yEnd, minZ + off, state.varsZ, 1);
        spawnUnitColumnY(dim, "blockcraft:chunk_border", maxBlockX, yStart, yEnd, minZ + off, state.varsZ, 1);
      }
    }
  }
}

function renderRegionGrid64(player, bx, by, bz, state) {
  const dim = player.dimension;
  const rx = floorDiv(bx, REGION_SIZE);
  const rz = floorDiv(bz, REGION_SIZE);
  const minX = rx * REGION_SIZE;
  const minZ = rz * REGION_SIZE;
  const maxBlockX = minX + REGION_SIZE - 1;
  const maxBlockZ = minZ + REGION_SIZE - 1;
  const step = state.ecoMode ? 2 : 1;
  const ringY = clampY(by);
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - 12));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + 24));

  spawnUnitLineX(dim, "blockcraft:region_border", minX, maxBlockX, ringY, minZ, state.varsRegion, step);
  spawnUnitLineX(dim, "blockcraft:region_border", minX, maxBlockX, ringY, maxBlockZ, state.varsRegion, step);
  spawnUnitLineZ(dim, "blockcraft:region_border", minX, ringY, minZ, maxBlockZ, state.varsRegion, step);
  spawnUnitLineZ(dim, "blockcraft:region_border", maxBlockX, ringY, minZ, maxBlockZ, state.varsRegion, step);

  spawnUnitColumnY(dim, "blockcraft:region_border", minX, yStart, yEnd, minZ, state.varsRegion, step);
  spawnUnitColumnY(dim, "blockcraft:region_border", maxBlockX, yStart, yEnd, minZ, state.varsRegion, step);
  spawnUnitColumnY(dim, "blockcraft:region_border", minX, yStart, yEnd, maxBlockZ, state.varsRegion, step);
  spawnUnitColumnY(dim, "blockcraft:region_border", maxBlockX, yStart, yEnd, maxBlockZ, state.varsRegion, step);
}

function renderBlockGrid1x1(player, bx, by, bz, state) {
  const dim = player.dimension;
  const minX = floorDiv(bx, CHUNK_SIZE) * CHUNK_SIZE;
  const minZ = floorDiv(bz, CHUNK_SIZE) * CHUNK_SIZE;
  const step = state.ecoMode ? 2 : 1;
  const y = clampY(by);

  for (let dx = 0; dx < CHUNK_SIZE; dx += step) {
    for (let dz = 0; dz < CHUNK_SIZE; dz += step) {
      safeSpawnParticle(dim, "blockcraft:block_grid", { x: minX + dx + 0.5, y: y + 0.5, z: minZ + dz + 0.5 }, state.varsBlock);
    }
  }
}

// Selected Building Area Border using the EXACT same 1x1x1 block-scale lattice geometry
function renderSelectionBox(player, state) {
  if (!state.showSelection || !state.pos1 || !state.pos2) return;
  const m = measureSelection(state.pos1, state.pos2);
  if (!m) return;

  const dim = player.dimension;
  const eco = state.ecoMode;
  const playerY = clampY(Math.floor(player.location.y));

  const x0 = m.minX;
  const x1 = m.maxX;
  const y0 = m.minY;
  const y1 = m.maxY;
  const z0 = m.minZ;
  const z1 = m.maxZ;

  // Clip vertical wall slice only on ultra-tall selections while preserving full ground footprint
  const visY0 = m.height > 32 ? Math.max(y0, playerY - 12) : y0;
  const visY1 = m.height > 32 ? Math.min(y1, playerY + 16) : y1;
  const visSpanY = Math.max(1, visY1 - visY0 + 1);

  const unitStepX = m.width > 48 ? Math.max(1, Math.ceil(m.width / 48)) : 1;
  const unitStepZ = m.length > 48 ? Math.max(1, Math.ceil(m.length / 48)) : 1;
  const unitStepY = visSpanY > 36 ? Math.max(1, Math.ceil(visSpanY / 36)) : 1;

  // 1. Bottom & Top perimeter caps + regular intermediate horizontal 1x1x1 lattice rows
  const rowPitch = eco ? Math.max(4, Math.ceil(visSpanY / 3)) : Math.max(2, Math.ceil(visSpanY / 6));
  const yLevels = buildIntegerRowLevels(visY0, visY1, visY0, rowPitch, true, eco);

  for (const ry of yLevels) {
    spawnUnitLineX(dim, "blockcraft:selection_box", x0, x1, ry, z0, state.varsSel, unitStepX);
    if (z1 !== z0) spawnUnitLineX(dim, "blockcraft:selection_box", x0, x1, ry, z1, state.varsSel, unitStepX);
    spawnUnitLineZ(dim, "blockcraft:selection_box", x0, ry, z0, z1, state.varsSel, unitStepZ);
    if (x1 !== x0) spawnUnitLineZ(dim, "blockcraft:selection_box", x1, ry, z0, z1, state.varsSel, unitStepZ);
  }

  // 2. 4 Corner Vertical Columns at exact block centers
  spawnUnitColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, z0, state.varsSel, unitStepY);
  if (x1 !== x0) spawnUnitColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, z0, state.varsSel, unitStepY);
  if (z1 !== z0) spawnUnitColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, z1, state.varsSel, unitStepY);
  if (x1 !== x0 && z1 !== z0) spawnUnitColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, z1, state.varsSel, unitStepY);

  // 3. Intermediate Vertical Wall Columns meeting the horizontal rows cleanly at integer centers
  if (m.width >= 4) {
    const colPitchX = eco ? Math.max(4, Math.ceil(m.width / 4)) : Math.max(2, Math.ceil(m.width / 8));
    for (let bx = x0 + colPitchX; bx < x1; bx += colPitchX) {
      spawnUnitColumnY(dim, "blockcraft:selection_box", bx, visY0, visY1, z0, state.varsSel, unitStepY);
      if (z1 !== z0) spawnUnitColumnY(dim, "blockcraft:selection_box", bx, visY0, visY1, z1, state.varsSel, unitStepY);
    }
  }
  if (m.length >= 4) {
    const colPitchZ = eco ? Math.max(4, Math.ceil(m.length / 4)) : Math.max(2, Math.ceil(m.length / 8));
    for (let bz = z0 + colPitchZ; bz < z1; bz += colPitchZ) {
      spawnUnitColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, bz, state.varsSel, unitStepY);
      if (x1 !== x0) spawnUnitColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, bz, state.varsSel, unitStepY);
    }
  }
}

function setSelectionPoint(player, state, isPointA, pos, viaLabel) {
  if (state.isLocked) {
    player.sendMessage("§e[BlockCraft] §fSelection is §cLOCKED§f. Unlock it from the Compass menu or §e!bc unlock§f.");
    return;
  }
  pushUndo(state);
  if (isPointA) {
    state.pos1 = pos;
    player.sendMessage(`§a[BlockCraft] §fPoint A set to §b(${pos.x}, ${pos.y}, ${pos.z}) §7[${viaLabel}]`);
  } else {
    state.pos2 = pos;
    player.sendMessage(`§a[BlockCraft] §fPoint B set to §b(${pos.x}, ${pos.y}, ${pos.z}) §7[${viaLabel}]`);
  }
  state.showSelection = true;
  state.forceRenderOnce = true;
  const m = measureSelection(state.pos1, state.pos2);
  if (m) {
    state.marked = true;
    player.sendMessage(`§7Size: §f${m.width}W × ${m.length}L × ${m.height}H §7| Area: §f${m.area} §7| Volume: §a${m.volume} §7| Chunks: §e${m.chunks}`);
  }
}

// -----------------------------------------------------------------------------
// TOUCH-FRIENDLY IN-GAME MENU (@minecraft/server-ui ActionFormData / ModalFormData)
// -----------------------------------------------------------------------------

async function openMainMenu(player) {
  const state = getOrCreateState(player.id);
  const loc = player.location;
  const bx = Math.floor(loc.x);
  const bz = Math.floor(loc.z);
  const cb = getChunkBounds(bx, bz);
  const m = measureSelection(state.pos1, state.pos2);

  const body = [
    `§7Chunk: §e(${cb.chunkX}, ${cb.chunkZ}) §8| §7X[${cb.minX}..${cb.maxBlockX}] Z[${cb.minZ}..${cb.maxBlockZ}]`,
    `§7Borders: ${state.showChunks ? "§aON" : "§cOFF"} §8| §7Perf Mode: ${state.ecoMode ? "§aON" : "§eOFF"}`,
    m
      ? `§7Selection: §b${m.width}×${m.length}×${m.height} §7(${m.volume} blocks, ${m.chunks} ch) ${state.isLocked ? "§c[LOCKED]" : ""}`
      : "§7Selection: §8None (use Wooden Axe or Raycast menu)",
    "§8Note: Particles draw 3D edges/grids (Script API limit — not solid shader walls)."
  ].join("\n");

  const form = new ActionFormData()
    .title("BlockCraft World Tools")
    .body(body)
    .button(`Chunk Borders: ${state.showChunks ? "ON" : "OFF"}`, "textures/items/compass_item")
    .button("Chunk Border & Y-Height Settings")
    .button("Axis & Selection Colors (X/Z/Y)")
    .button("3D Selection & Raycast (Point A/B)")
    .button("Saved Building Areas")
    .button("Refresh Particles Now")
    .button("Controls & Script API Notes")
    .button("Building Templates (Houses & Farms)");

  try {
    const res = await form.show(player);
    if (res.canceled) return;
    switch (res.selection) {
      case 0:
        state.showChunks = !state.showChunks;
        state.forceRenderOnce = true;
        player.sendMessage(`§a[BlockCraft] §fChunk Borders: ${state.showChunks ? "§aON" : "§cOFF"}`);
        break;
      case 1:
        await openChunkSettingsModal(player);
        break;
      case 2:
        await openColorSettingsModal(player);
        break;
      case 3:
        await openSelectionMenu(player);
        break;
      case 4:
        await openSavedAreasMenu(player);
        break;
      case 5:
        state.forceRenderOnce = true;
        player.sendMessage("§a[BlockCraft] §fRefreshed 3D chunk & selection particles.");
        break;
      case 6:
        sendHelp(player);
        break;
      case 7:
        await openBuildingTemplatesMenu(player);
        break;
    }
  } catch {
    player.sendMessage("§c[BlockCraft] Could not open UI menu. Close other screens and try again.");
  }
}

async function openChunkSettingsModal(player) {
  const state = getOrCreateState(player.id);
  const form = new ModalFormData()
    .title("Chunk Border Settings")
    .toggle("Chunk Borders ON/OFF", state.showChunks)
    .toggle("Chunk Edge X (East-West)", state.showEdgeX)
    .toggle("Chunk Edge Z (North-South)", state.showEdgeZ)
    .toggle("Chunk Height / Y Pillars", state.showHeightY)
    .toggle("3D Chunk Grid Layers", state.show3DGrid)
    .toggle("Real-Time Updates", state.realTimeUpdates)
    .toggle("Show Selected Area", state.showSelection)
    .toggle("Show Chunk Coordinates HUD", state.showCoords)
    .toggle("Performance Mode (Throttle)", state.ecoMode)
    .toggle("64×64 Region Grid (4×4 ch)", state.showRegion64)
    .toggle("1×1 Block Grid (Active Chunk)", state.showBlockGrid)
    .slider("Min Y Height", WORLD_MIN_Y, WORLD_MAX_Y, 16, state.chunkYMin)
    .slider("Max Y Height", WORLD_MIN_Y, WORLD_MAX_Y, 16, state.chunkYMax);

  const res = await form.show(player);
  if (res.canceled || !res.formValues) return;
  const v = res.formValues;
  state.showChunks = Boolean(v[0]);
  state.showEdgeX = Boolean(v[1]);
  state.showEdgeZ = Boolean(v[2]);
  state.showHeightY = Boolean(v[3]);
  state.show3DGrid = Boolean(v[4]);
  state.realTimeUpdates = Boolean(v[5]);
  state.showSelection = Boolean(v[6]);
  state.showCoords = Boolean(v[7]);
  state.ecoMode = Boolean(v[8]);
  state.showRegion64 = Boolean(v[9]);
  state.showBlockGrid = Boolean(v[10]);
  const rawMin = clampY(Number(v[11] ?? WORLD_MIN_Y));
  const rawMax = clampY(Number(v[12] ?? WORLD_MAX_Y));
  state.chunkYMin = Math.min(rawMin, rawMax);
  state.chunkYMax = Math.max(rawMin, rawMax);
  state.forceRenderOnce = true;
  player.sendMessage(`§a[BlockCraft] §fUpdated Chunk Border settings (Y: ${state.chunkYMin}..${state.chunkYMax}).`);
}

async function openColorSettingsModal(player) {
  const state = getOrCreateState(player.id);
  const names = COLOR_PALETTE.map((c) => c.name);
  const form = new ModalFormData()
    .title("Axis & Selection Colors")
    .dropdown("Edge X Color (Default: Neon Green)", names, state.colorXIdx)
    .dropdown("Edge Z Color (Default: Bright Red)", names, state.colorZIdx)
    .dropdown("Height Y Color (Default: Yellow)", names, state.colorYIdx)
    .dropdown("Selected Area Color (Default: Cyan)", names, state.colorSelIdx);

  const res = await form.show(player);
  if (res.canceled || !res.formValues) return;
  const [ix, iz, iy, isel] = res.formValues.map((n) => Math.max(0, Math.min(COLOR_PALETTE.length - 1, Number(n) || 0)));
  state.colorXIdx = ix;
  state.colorZIdx = iz;
  state.colorYIdx = iy;
  state.colorSelIdx = isel;
  state.varsX = makeColorVars(COLOR_PALETTE[ix].rgba);
  state.varsZ = makeColorVars(COLOR_PALETTE[iz].rgba);
  state.varsY = makeColorVars(COLOR_PALETTE[iy].rgba);
  state.varsSel = makeColorVars(COLOR_PALETTE[isel].rgba);
  state.forceRenderOnce = true;
  player.sendMessage(`§a[BlockCraft] §fColors: X=${names[ix]}, Z=${names[iz]}, Y=${names[iy]}, Sel=${names[isel]}`);
}

async function openPlacementOptionsModal(player) {
  const state = getOrCreateState(player.id);
  const form = new ModalFormData()
    .title("Anchor, Orientation & Single Chunk")
    .dropdown("Anchor Mode", ANCHOR_MODES.map((m) => m.label), getAnchorIndex(state.anchorMode))
    .dropdown("Orientation", ORIENTATIONS.map((o) => o.label), getOrientationIndex(state.orientation))
    .toggle("Single Chunk Mode (Warn on multi-chunk)", state.singleChunkMode);

  const res = await form.show(player);
  if (res.canceled || !res.formValues) return await openSelectionMenu(player);
  const aIdx = Math.max(0, Math.min(ANCHOR_MODES.length - 1, Number(res.formValues[0]) || 0));
  const oIdx = Math.max(0, Math.min(ORIENTATIONS.length - 1, Number(res.formValues[1]) || 0));
  state.anchorMode = ANCHOR_MODES[aIdx].id;
  state.orientation = ORIENTATIONS[oIdx].id;
  state.singleChunkMode = Boolean(res.formValues[2]);
  const warn = checkSingleChunkWarning(state.pos1, state.pos2, state.singleChunkMode);
  player.sendMessage(`§a[BlockCraft] §fAnchor: §b${ANCHOR_MODES[aIdx].label} §7| Orientation: §b${ORIENTATIONS[oIdx].label}`);
  if (warn) player.sendMessage(`§e[BlockCraft] ${warn}`);
  return await openSelectionMenu(player);
}

async function openManualCoordsModal(player) {
  const state = getOrCreateState(player.id);
  if (state.isLocked) {
    player.sendMessage("§e[BlockCraft] §fUnlock selection before editing coordinates.");
    return await openSelectionMenu(player);
  }
  const feet = getPlayerFeetPos(player);
  const p1 = state.pos1 || feet;
  const p2 = state.pos2 || { x: p1.x + 7, y: clampY(p1.y + 4), z: p1.z + 7 };
  const form = new ModalFormData()
    .title("Manual Start & End Coordinates")
    .textField("Start X", `${p1.x}`, `${p1.x}`)
    .textField("Start Y", `${p1.y}`, `${p1.y}`)
    .textField("Start Z", `${p1.z}`, `${p1.z}`)
    .textField("End X", `${p2.x}`, `${p2.x}`)
    .textField("End Y", `${p2.y}`, `${p2.y}`)
    .textField("End Z", `${p2.z}`, `${p2.z}`);

  const res = await form.show(player);
  if (res.canceled || !res.formValues) return await openSelectionMenu(player);
  const nums = res.formValues.map((v) => parseInt(String(v).trim(), 10));
  if (nums.some((n) => Number.isNaN(n))) {
    player.sendMessage("§c[BlockCraft] Enter valid integer numbers for all X, Y, Z fields.");
    return await openSelectionMenu(player);
  }
  const start = { x: nums[0], y: clampY(nums[1]), z: nums[2] };
  const end = { x: nums[3], y: clampY(nums[4]), z: nums[5] };
  applySelectionBoxOnly(player, state, "Manual Coordinates", start, end, "NONE");
  return await openSelectionMenu(player);
}

async function openSelectionMenu(player) {
  const state = getOrCreateState(player.id);
  const m = measureSelection(state.pos1, state.pos2);
  const warn = checkSingleChunkWarning(state.pos1, state.pos2, state.singleChunkMode);
  const info = m
    ? `Min (${m.minX},${m.minY},${m.minZ}) → Max (${m.maxX},${m.maxY},${m.maxZ})\n${m.width}W × ${m.length}L × ${m.height}H | Area ${m.area} | Vol ${m.volume} blocks | ${m.chunks} ch`
    : "Point A / Point B not both set yet.";

  const form = new ActionFormData()
    .title("3D Building Area Selection")
    .body(
      [
        info,
        `Status: ${state.showSelection ? "§aVisible" : "§7Hidden"} §8| ${state.isLocked ? "§cLocked" : "§aUnlocked"}`,
        `§7Anchor: §f${ANCHOR_MODES[getAnchorIndex(state.anchorMode)].label} §8| §7Orient: §f${getOrientationObj(state.orientation).label}`,
        warn ? `§e${warn}` : ""
      ].filter(Boolean).join("\n")
    )
    .button("Set Point A (Camera Raycast)")
    .button("Set Point B (Camera Raycast)")
    .button(state.showSelection ? "Hide Selection" : "Show Selection")
    .button(state.isLocked ? "Unlock Selection" : "Lock Selection")
    .button("Reselect (Start New at Look Target)")
    .button("Reset to Current 16×16 Chunk")
    .button("Clear Selection")
    .button("Undo")
    .button("Redo")
    .button("Anchor, Orientation & Single Chunk")
    .button("Manual Start / End Coordinates (X,Y,Z)");

  const res = await form.show(player);
  if (res.canceled) return;
  const feet = getPlayerFeetPos(player);

  switch (res.selection) {
    case 0: {
      const t = getTargetBlockPosition(player);
      setSelectionPoint(player, state, true, t.pos, t.viaRaycast ? "raycast" : "feet");
      break;
    }
    case 1: {
      const t = getTargetBlockPosition(player);
      setSelectionPoint(player, state, false, t.pos, t.viaRaycast ? "raycast" : "feet");
      break;
    }
    case 2:
      state.showSelection = !state.showSelection;
      state.forceRenderOnce = true;
      player.sendMessage(`§a[BlockCraft] §fSelection ${state.showSelection ? "visible" : "hidden"}.`);
      break;
    case 3:
      state.isLocked = !state.isLocked;
      player.sendMessage(`§a[BlockCraft] §fSelection ${state.isLocked ? "§cLOCKED" : "§aUNLOCKED"}§f.`);
      break;
    case 4: {
      if (state.isLocked) {
        player.sendMessage("§e[BlockCraft] §fUnlock selection before reselecting.");
        break;
      }
      pushUndo(state);
      const t = getTargetBlockPosition(player);
      state.pos1 = t.pos;
      state.pos2 = null;
      state.marked = false;
      state.showSelection = true;
      state.applyTargetKind = "NONE";
      state.applySourceName = "";
      player.sendMessage(`§a[BlockCraft] §fReselect started: Point A = §b(${t.pos.x}, ${t.pos.y}, ${t.pos.z})§f. Pick Point B next.`);
      break;
    }
    case 5: {
      if (state.isLocked) {
        player.sendMessage("§e[BlockCraft] §fUnlock selection before resetting.");
        break;
      }
      pushUndo(state);
      const cb = getChunkBounds(feet.x, feet.z);
      state.pos1 = { x: cb.minX, y: feet.y, z: cb.minZ };
      state.pos2 = { x: cb.maxBlockX, y: Math.min(WORLD_MAX_Y, feet.y + 11), z: cb.maxBlockZ };
      state.marked = true;
      state.showSelection = true;
      state.applyTargetKind = "NONE";
      state.applySourceName = "";
      state.forceRenderOnce = true;
      player.sendMessage(`§a[BlockCraft] §fSelection reset to Chunk (${cb.chunkX}, ${cb.chunkZ}).`);
      break;
    }
    case 6:
      if (state.isLocked) {
        player.sendMessage("§e[BlockCraft] §fUnlock selection before clearing.");
        break;
      }
      pushUndo(state);
      state.pos1 = null;
      state.pos2 = null;
      state.marked = false;
      state.applyTargetKind = "NONE";
      state.applySourceName = "";
      player.sendMessage("§a[BlockCraft] §fSelection cleared.");
      break;
    case 7:
      if (state.undoStack.length > 0) {
        state.redoStack.push({ pos1: state.pos1, pos2: state.pos2, marked: state.marked });
        const prev = state.undoStack.pop();
        state.pos1 = prev.pos1;
        state.pos2 = prev.pos2;
        state.marked = prev.marked;
        state.forceRenderOnce = true;
        player.sendMessage("§a[BlockCraft] §fUndid selection.");
      } else {
        player.sendMessage("§7[BlockCraft] Nothing to undo.");
      }
      break;
    case 8:
      if (state.redoStack.length > 0) {
        state.undoStack.push({ pos1: state.pos1, pos2: state.pos2, marked: state.marked });
        const next = state.redoStack.pop();
        state.pos1 = next.pos1;
        state.pos2 = next.pos2;
        state.marked = next.marked;
        state.forceRenderOnce = true;
        player.sendMessage("§a[BlockCraft] §fRedid selection.");
      } else {
        player.sendMessage("§7[BlockCraft] Nothing to redo.");
      }
      break;
    case 9:
      await openPlacementOptionsModal(player);
      break;
    case 10:
      await openManualCoordsModal(player);
      break;
  }
}

function applySelectionBoxOnly(player, state, label, pos1, pos2, targetKind = "MY_POSITION") {
  if (state.isLocked) {
    player.sendMessage("§e[BlockCraft] §fUnlock selection before applying a building area.");
    return false;
  }
  pushUndo(state);
  state.pos1 = { x: pos1.x, y: clampY(pos1.y), z: pos1.z };
  state.pos2 = { x: pos2.x, y: clampY(pos2.y), z: pos2.z };
  state.marked = true;
  state.showSelection = true;
  state.applyTargetKind = targetKind;
  state.applySourceName = label;
  state.forceRenderOnce = true;
  const m = measureSelection(state.pos1, state.pos2);
  const dimInfo = m ? ` §7(${m.width}×${m.length}×${m.height} • ${m.volume} blks • ${m.chunks} ch)` : "";
  player.sendMessage(`§a[BlockCraft] §fApplied §e${label}§f at §b(${state.pos1.x},${state.pos1.y},${state.pos1.z})§f${dimInfo}.`);
  const warn = checkSingleChunkWarning(state.pos1, state.pos2, state.singleChunkMode);
  if (warn) player.sendMessage(`§e[BlockCraft] ${warn}`);
  return true;
}

function saveAreaRecordOnly(name, presetType, templateLabel, pos1, pos2, anchorMode = "PLAYER_FEET", orientation = "NORTH_EAST", singleChunkMode = false) {
  const cleanName = (name || "").trim() || `Area_${Date.now() % 10000}`;
  const m = measureSelection(pos1, pos2);
  if (!m) return null;
  const id = `ingame_${Date.now()}`;
  const entry = {
    id,
    name: cleanName,
    presetType: presetType || "CUSTOM",
    templateLabel: templateLabel || "Custom Building Area",
    width: m.width,
    length: m.length,
    height: m.height,
    blockCount: m.volume,
    anchorMode,
    orientation,
    singleChunkMode: Boolean(singleChunkMode),
    createdAtMs: Date.now(),
    source: "ingame",
    pos1: { x: pos1.x, y: clampY(pos1.y), z: pos1.z },
    pos2: { x: pos2.x, y: clampY(pos2.y), z: pos2.z }
  };
  const existing = loadWorldSavedAreasOnly().filter(
    (a) => a.name.toLowerCase() !== cleanName.toLowerCase()
  );
  saveAreasList([entry, ...existing]);
  return entry;
}

async function openSaveCurrentSelectionModal(player) {
  const state = getOrCreateState(player.id);
  if (!state.pos1 || !state.pos2) {
    player.sendMessage("§e[BlockCraft] §fSet Point A and Point B first to save the active selection.");
    return await openSavedAreasMenu(player);
  }
  const m = measureSelection(state.pos1, state.pos2);
  const form = new ModalFormData()
    .title("Save Current Selection")
    .textField("Area Name", `Build_${m ? `${m.width}x${m.length}` : "Custom"}`, "");
  const res = await form.show(player);
  if (res.canceled || !res.formValues) return await openSavedAreasMenu(player);
  const entered = String(res.formValues[0] || "").trim() || `Area_${Date.now() % 10000}`;
  const saved = saveAreaRecordOnly(
    entered,
    "CUSTOM",
    "Saved 3D Selection",
    state.pos1,
    state.pos2,
    state.anchorMode,
    state.orientation,
    state.singleChunkMode
  );
  if (saved) {
    player.sendMessage(`§a[BlockCraft] §fSaved §e${saved.name} §7(${saved.width}×${saved.length}×${saved.height} • ${saved.blockCount} blocks) §fwithout changing active selection.`);
  }
  return await openSavedAreasMenu(player);
}

async function openBuildingTemplatesMenu(player) {
  const entries = Object.entries(PRESETS);
  const state = getOrCreateState(player.id);
  const form = new ActionFormData()
    .title("Building Templates (Houses & Farms)")
    .body(`Select a House or Farm template.\nAnchor: ${ANCHOR_MODES[getAnchorIndex(state.anchorMode)].label}\nOrientation: ${getOrientationObj(state.orientation).label}`);

  entries.forEach(([, p]) => {
    const blks = p.w * p.l * p.h;
    form.button(`${p.label}\n${p.w}×${p.l}×${p.h} (${blks} blocks)`);
  });
  form.button("Back");

  const res = await form.show(player);
  if (res.canceled || res.selection === undefined) return;
  if (res.selection >= entries.length) {
    return await openSavedAreasMenu(player);
  }

  const [key, template] = entries[res.selection];
  const feet = getPlayerFeetPos(player);
  const box = computeTargetBox(feet, template.w, template.l, template.h, state.anchorMode, state.orientation);
  const origin = box.pos1;
  const p2 = box.pos2;
  const blocks = template.w * template.l * template.h;
  const warn = checkSingleChunkWarning(origin, p2, state.singleChunkMode);

  const actionForm = new ActionFormData()
    .title(template.label)
    .body(
      [
        `§7Template: §f${template.label}`,
        `§7Size: §b${template.w}W × ${template.l}L × ${template.h}H`,
        `§7Block Count: §a${blocks} blocks`,
        `§7Anchor (${ANCHOR_MODES[getAnchorIndex(state.anchorMode)].label}): §e(${origin.x}, ${origin.y}, ${origin.z})`,
        `§7Orientation: §f${getOrientationObj(state.orientation).label}`,
        warn ? `§e${warn}` : ""
      ].filter(Boolean).join("\n")
    )
    .button("Save to Saved Areas (No Apply)")
    .button("Apply at My Position (No Save)")
    .button("Back");

  const act = await actionForm.show(player);
  if (act.canceled || act.selection === undefined) return;
  if (act.selection === 0) {
    saveAreaRecordOnly(template.label, key.toUpperCase(), template.label, origin, p2, state.anchorMode, state.orientation, state.singleChunkMode);
    player.sendMessage(`§a[BlockCraft] §fSaved template §e${template.label} §7(${template.w}×${template.l}×${template.h})§f.`);
    return await openSavedAreasMenu(player);
  } else if (act.selection === 1) {
    applySelectionBoxOnly(player, state, template.label, origin, p2, "MY_POSITION");
    return;
  }
  return await openBuildingTemplatesMenu(player);
}

async function openSavedAreaDetailMenu(player, area) {
  const state = getOrCreateState(player.id);
  const m = measureSelection(area.pos1, area.pos2);
  const width = m ? m.width : area.width;
  const length = m ? m.length : area.length;
  const height = m ? m.height : area.height;
  const blocks = m ? m.volume : area.blockCount;
  const srcLabel = area.source === "android" ? "Synced from BlockCraft Android" : "Saved In-Game";
  const feet = getPlayerFeetPos(player);
  const myTarget = computeTargetBox(
    feet,
    Math.max(1, width),
    Math.max(1, length),
    Math.max(1, height),
    state.anchorMode,
    area.orientation || state.orientation
  );

  const form = new ActionFormData()
    .title(area.name)
    .body(
      [
        `§7Template: §f${area.templateLabel || "Custom Building Area"}`,
        `§7Dimensions: §b${width}W × ${length}L × ${height}H (${blocks} blks • ${m ? m.chunks : 1} ch)`,
        `§7Source: §e${srcLabel}`,
        `§7Saved Position: §f(${area.pos1.x},${area.pos1.y},${area.pos1.z}) → (${area.pos2.x},${area.pos2.y},${area.pos2.z})`,
        `§7My Position Target: §a(${myTarget.pos1.x},${myTarget.pos1.y},${myTarget.pos1.z}) → (${myTarget.pos2.x},${myTarget.pos2.y},${myTarget.pos2.z})`,
        `§7Saved Anchor/Orient: §f${area.anchorMode || "PLAYER_FEET"} / ${area.orientation || "NORTH_EAST"}`
      ].join("\n")
    )
    .button("Apply at Saved Coordinates")
    .button("Apply at My Position")
    .button("Delete Saved Area")
    .button("Back");

  const res = await form.show(player);
  if (res.canceled || res.selection === undefined) return;
  switch (res.selection) {
    case 0:
      state.anchorMode = area.anchorMode || state.anchorMode;
      state.orientation = area.orientation || state.orientation;
      applySelectionBoxOnly(player, state, area.name, area.pos1, area.pos2, "SAVED_POSITION");
      return;
    case 1:
      applySelectionBoxOnly(player, state, area.name, myTarget.pos1, myTarget.pos2, "MY_POSITION");
      return;
    case 2:
      deleteSavedAreaEntry(area);
      player.sendMessage(`§e[BlockCraft] §fDeleted saved area §e${area.name}§f.`);
      return await openSavedAreasMenu(player);
    case 3:
    default:
      return await openSavedAreasMenu(player);
  }
}

async function openSavedAreasMenu(player) {
  const list = loadSavedAreas();
  const body = list.length === 0
    ? "No saved building areas yet.\n\nSave a House/Farm template or 3D selection in BlockCraft Android and re-import .mcaddon, or save your current selection right here."
    : `Found ${list.length} saved building area(s). Tap any area to view details and Apply or Back.`;

  const form = new ActionFormData()
    .title("Saved Building Areas")
    .body(body);

  list.forEach((a) => {
    const tag = a.source === "android" ? "App" : "World";
    form.button(`${a.name}\n${a.width}×${a.length}×${a.height} (${a.blockCount} blks) [${tag}]`);
  });
  form.button("+ Save Current Selection");
  form.button("Building Templates (Houses & Farms)");
  form.button("Back");

  const res = await form.show(player);
  if (res.canceled || res.selection === undefined) return;

  if (res.selection < list.length) {
    return await openSavedAreaDetailMenu(player, list[res.selection]);
  }
  if (res.selection === list.length) {
    return await openSaveCurrentSelectionModal(player);
  }
  if (res.selection === list.length + 1) {
    return await openBuildingTemplatesMenu(player);
  }
  return await openMainMenu(player);
}

function sendHelp(player) {
  player.sendMessage("§a[BlockCraft World Tools] §fControls & Commands:");
  player.sendMessage("§f• §eUse Compass§7 = Open touch-friendly World Tools Menu");
  player.sendMessage("§f• §eSneak + Use Compass§7 = Quick toggle 3D Chunk Borders");
  player.sendMessage("§f• §eSneak + Use Wooden Axe§7 = Set Point A (raycast/block)");
  player.sendMessage("§f• §eUse Wooden Axe§7 = Set Point B (raycast/block)");
  player.sendMessage("§e!bc menu §7| §e!bc chunks §7| §e!bc region §7| §e!bc grid §7| §e!bc eco");
  player.sendMessage("§e!bc pos1 §7| §e!bc pos2 §7| §e!bc lock §7| §e!bc unlock §7| §e!bc reselect");
  player.sendMessage("§e!bc info §7| §e!bc save <name> §7| §e!bc load <name> §7| §e!bc list");
  player.sendMessage("§8Script API Note: Uses Resource Pack particles for 3D boundaries (non-destructive; no solid shader walls).");
}

// Block interaction event: Wooden Axe tapping a block sets Point A (sneaking) or Point B (standing)
if (world.afterEvents.playerInteractWithBlock) {
  world.afterEvents.playerInteractWithBlock.subscribe((ev) => {
    const player = ev.player;
    const item = ev.itemStack;
    const block = ev.block;
    if (!player || !item || !block || item.typeId !== "minecraft:wooden_axe") return;
    lastBlockInteractTick.set(player.id, system.currentTick);
    const state = getOrCreateState(player.id);
    const l = block.location;
    const pos = { x: Math.floor(l.x), y: Math.floor(l.y), z: Math.floor(l.z) };
    setSelectionPoint(player, state, player.isSneaking, pos, "block");
  });
}

// Item use event: Wooden Axe camera raycast (Point A/B); Compass opens touch UI menu or toggles chunks
world.afterEvents.itemUse.subscribe((ev) => {
  const player = ev.source;
  const item = ev.itemStack;
  if (!player || !item) return;
  const state = getOrCreateState(player.id);

  if (item.typeId === "minecraft:wooden_axe") {
    const prevTick = lastBlockInteractTick.get(player.id) ?? -99;
    if (system.currentTick - prevTick <= 1) return; // avoid duplicate fire with playerInteractWithBlock
    const target = getTargetBlockPosition(player);
    setSelectionPoint(player, state, player.isSneaking, target.pos, target.viaRaycast ? "raycast" : "feet");
  } else if (item.typeId === "minecraft:compass") {
    if (player.isSneaking) {
      state.showChunks = !state.showChunks;
      state.forceRenderOnce = true;
      player.sendMessage(`§a[BlockCraft] §f16×16 Chunk Borders: ${state.showChunks ? "§aON" : "§cOFF"}`);
    } else {
      system.run(() => {
        openMainMenu(player);
      });
    }
  }
});

// Chat commands (!bc ...) — guarded for cross-version Script API safety
if (world.beforeEvents && world.beforeEvents.chatSend) {
  world.beforeEvents.chatSend.subscribe((ev) => {
    const msg = ev.message.trim();
    if (!msg.toLowerCase().startsWith("!bc")) return;
    ev.cancel = true;
    const player = ev.sender;
    const parts = msg.split(/\s+/);
    const cmd = (parts[1] || "help").toLowerCase();
    const arg = parts.slice(2).join(" ").trim();

    system.run(() => {
      const state = getOrCreateState(player.id);
      const loc = player.location;
      const pos = { x: Math.floor(loc.x), y: Math.floor(loc.y), z: Math.floor(loc.z) };

      switch (cmd) {
        case "menu":
        case "ui":
          openMainMenu(player);
          break;
        case "chunks":
          state.showChunks = !state.showChunks;
          state.forceRenderOnce = true;
          player.sendMessage(`§a[BlockCraft] §f16×16 Chunk Borders: ${state.showChunks ? "§aON" : "§cOFF"}`);
          break;
        case "region":
          state.showRegion64 = !state.showRegion64;
          state.forceRenderOnce = true;
          player.sendMessage(`§a[BlockCraft] §f64×64 (4×4 Chunk) Region Grid: ${state.showRegion64 ? "§aON" : "§cOFF"}`);
          break;
        case "grid":
          state.showBlockGrid = !state.showBlockGrid;
          state.forceRenderOnce = true;
          player.sendMessage(`§a[BlockCraft] §f1×1 Block Grid: ${state.showBlockGrid ? "§aON" : "§cOFF"}`);
          break;
        case "eco":
        case "perf":
          state.ecoMode = !state.ecoMode;
          player.sendMessage(`§a[BlockCraft] §fPerformance Mode: ${state.ecoMode ? "§aON (Throttled Smooth)" : "§eOFF"}`);
          break;
        case "pos1":
        case "a": {
          const t = getTargetBlockPosition(player);
          setSelectionPoint(player, state, true, t.pos, t.viaRaycast ? "raycast" : "feet");
          break;
        }
        case "pos2":
        case "b": {
          const t = getTargetBlockPosition(player);
          setSelectionPoint(player, state, false, t.pos, t.viaRaycast ? "raycast" : "feet");
          break;
        }
        case "lock":
          state.isLocked = true;
          player.sendMessage("§a[BlockCraft] §fSelection §cLOCKED§f.");
          break;
        case "unlock":
          state.isLocked = false;
          player.sendMessage("§a[BlockCraft] §fSelection §aUNLOCKED§f.");
          break;
        case "reselect": {
          if (state.isLocked) {
            player.sendMessage("§e[BlockCraft] §fSelection is locked. Use !bc unlock first.");
            break;
          }
          pushUndo(state);
          const t = getTargetBlockPosition(player);
          state.pos1 = t.pos;
          state.pos2 = null;
          state.marked = false;
          state.showSelection = true;
          player.sendMessage(`§a[BlockCraft] §fReselect: Point A = (${t.pos.x}, ${t.pos.y}, ${t.pos.z}).`);
          break;
        }
        case "clear":
          if (state.isLocked) {
            player.sendMessage("§e[BlockCraft] §fSelection is locked. Use !bc unlock first.");
            break;
          }
          pushUndo(state);
          state.pos1 = null;
          state.pos2 = null;
          state.marked = false;
          player.sendMessage("§a[BlockCraft] §fSelection cleared.");
          break;
        case "reset": {
          if (state.isLocked) {
            player.sendMessage("§e[BlockCraft] §fSelection is locked. Use !bc unlock first.");
            break;
          }
          pushUndo(state);
          const cb = getChunkBounds(pos.x, pos.z);
          state.pos1 = { x: cb.minX, y: pos.y, z: cb.minZ };
          state.pos2 = { x: cb.maxBlockX, y: Math.min(WORLD_MAX_Y, pos.y + 11), z: cb.maxBlockZ };
          state.marked = true;
          state.showSelection = true;
          state.forceRenderOnce = true;
          player.sendMessage("§a[BlockCraft] §fSelection reset to current 16×16 chunk.");
          break;
        }
        case "show":
          state.showSelection = true;
          state.forceRenderOnce = true;
          player.sendMessage("§a[BlockCraft] §fSelection visible.");
          break;
        case "hide":
          state.showSelection = false;
          player.sendMessage("§a[BlockCraft] §fSelection hidden.");
          break;
        case "undo":
          if (state.undoStack.length > 0) {
            state.redoStack.push({ pos1: state.pos1, pos2: state.pos2, marked: state.marked });
            const prev = state.undoStack.pop();
            state.pos1 = prev.pos1;
            state.pos2 = prev.pos2;
            state.marked = prev.marked;
            state.forceRenderOnce = true;
            player.sendMessage("§a[BlockCraft] §fUndid selection.");
          } else {
            player.sendMessage("§7[BlockCraft] Nothing to undo.");
          }
          break;
        case "redo":
          if (state.redoStack.length > 0) {
            state.undoStack.push({ pos1: state.pos1, pos2: state.pos2, marked: state.marked });
            const next = state.redoStack.pop();
            state.pos1 = next.pos1;
            state.pos2 = next.pos2;
            state.marked = next.marked;
            state.forceRenderOnce = true;
            player.sendMessage("§a[BlockCraft] §fRedid selection.");
          } else {
            player.sendMessage("§7[BlockCraft] Nothing to redo.");
          }
          break;
        case "preset": {
          if (state.isLocked) {
            player.sendMessage("§e[BlockCraft] §fSelection is locked. Use !bc unlock first.");
            break;
          }
          const key = arg.toLowerCase() === "house" ? "compact_modern_house" : arg.toLowerCase();
          const p = PRESETS[key];
          if (!p) {
            player.sendMessage("§cPresets: small_starter_house, compact_modern_house, medium_modern_house, large_compact_house, zombie_farm, cow_farm, iron_farm, crop_farm, custom");
          } else {
            const box = computeTargetBox(pos, p.w, p.l, p.h, state.anchorMode, state.orientation);
            applySelectionBoxOnly(player, state, p.label, box.pos1, box.pos2, "MY_POSITION");
          }
          break;
        }
        case "save": {
          if (!state.pos1 || !state.pos2) {
            player.sendMessage("§cSet Point A and Point B first.");
            break;
          }
          const saved = saveAreaRecordOnly(arg, "CUSTOM", "Saved 3D Selection", state.pos1, state.pos2, state.anchorMode, state.orientation, state.singleChunkMode);
          if (saved) {
            player.sendMessage(`§a[BlockCraft] §fSaved area §e${saved.name} §7(${saved.width}×${saved.length}×${saved.height} • ${saved.blockCount} blocks)§f.`);
          }
          break;
        }
        case "load": {
          if (state.isLocked) {
            player.sendMessage("§e[BlockCraft] §fSelection is locked. Use !bc unlock first.");
            break;
          }
          const found = loadSavedAreas().find((a) => a.name.toLowerCase() === arg.toLowerCase());
          if (!found) {
            player.sendMessage(`§cArea '${arg}' not found. Use !bc list.`);
          } else {
            applySelectionBoxOnly(player, state, found.name, found.pos1, found.pos2, "SAVED_POSITION");
          }
          break;
        }
        case "list": {
          const list = loadSavedAreas();
          if (list.length === 0) {
            player.sendMessage("§7[BlockCraft] No saved areas yet.");
          } else {
            player.sendMessage(`§a[BlockCraft] §fSaved areas: ${list.map((a) => a.name).join(", ")}`);
          }
          break;
        }
        case "info": {
          const cb = getChunkBounds(pos.x, pos.z);
          const m = measureSelection(state.pos1, state.pos2);
          if (!m) {
            player.sendMessage(`§7Block (${pos.x},${pos.y},${pos.z}) | Chunk (${cb.chunkX},${cb.chunkZ}) X[${cb.minX}..${cb.maxBlockX}] Z[${cb.minZ}..${cb.maxBlockZ}]`);
          } else {
            player.sendMessage(`§a[BlockCraft Measurement] §f${m.width}W × ${m.length}L × ${m.height}H ${state.isLocked ? "§c[LOCKED]" : ""}`);
            player.sendMessage(`§7Min (${m.minX},${m.minY},${m.minZ}) → Max (${m.maxX},${m.maxY},${m.maxZ})`);
            player.sendMessage(`§7Area: §f${m.area} sq §7| Volume: §a${m.volume} blocks`);
            player.sendMessage(`§7Chunks (16×16): §e${m.chunks} §7| Regions (64×64): §6${m.regions}`);
          }
          break;
        }
        default:
          sendHelp(player);
          break;
      }
    });
  });
}

// Responsive 2-tick (0.1s) watcher for instant chunk-cross & Point A/B updates,
// with continuous sustain cadence (12 ticks normal / 20 ticks Performance Mode throttle)
let tickStep = 0;
system.runInterval(() => {
  tickStep++;
  for (const player of world.getAllPlayers()) {
    const state = getOrCreateState(player.id);
    const loc = player.location;
    const bx = Math.floor(loc.x);
    const by = Math.floor(loc.y);
    const bz = Math.floor(loc.z);
    const cx = floorDiv(bx, CHUNK_SIZE);
    const cz = floorDiv(bz, CHUNK_SIZE);
    const chunkKey = `${cx}:${cz}`;
    const chunkChanged = chunkKey !== state.lastChunkKey;
    state.lastChunkKey = chunkKey;

    const sustainCycle = state.ecoMode ? 10 : 6; // 10*2=20 ticks (1.0s) Eco vs 6*2=12 ticks (0.6s) Normal
    const sustainTick = tickStep % sustainCycle === 0;
    const immediateTrigger = (state.realTimeUpdates && chunkChanged) || state.forceRenderOnce;
    const shouldRender = immediateTrigger || (sustainTick && state.realTimeUpdates);

    if (shouldRender) {
      state.forceRenderOnce = false;
      if (state.showChunks) renderChunkBorders(player, bx, by, bz, state);
      if (state.showRegion64) renderRegionGrid64(player, bx, by, bz, state);
      if (state.showBlockGrid) renderBlockGrid1x1(player, bx, by, bz, state);
      if (state.showSelection && state.pos1 && state.pos2) renderSelectionBox(player, state);
    }

    if (state.showCoords && (immediateTrigger || tickStep % 3 === 0)) {
      const lx = floorMod(bx, CHUNK_SIZE);
      const lz = floorMod(bz, CHUNK_SIZE);
      const rx = floorDiv(bx, REGION_SIZE);
      const rz = floorDiv(bz, REGION_SIZE);
      const m = state.showBlockCount ? measureSelection(state.pos1, state.pos2) : null;
      const selStr = m ? ` §8| §bSel: ${m.width}×${m.length}×${m.height} (${m.volume})${state.isLocked ? " §c[L]" : ""}` : "";
      const perfTag = state.ecoMode ? " §a[PERF]" : "";
      player.onScreenDisplay.setActionBar(
        `§fXYZ §a${bx} ${by} ${bz} §8| §fCh §e${cx},${cz} §7(${lx},${lz}) §8| §fReg §6${rx},${rz}${selStr}${perfTag}`
      );
    }
  }
}, 2);
