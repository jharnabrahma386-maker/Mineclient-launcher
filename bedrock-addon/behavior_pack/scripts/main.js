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
        pos: { x: Math.floor(l.x), y: Math.floor(l.y), z: Math.floor(l.z) },
        viaRaycast: true,
        typeId: hit.block.typeId ?? "block"
      };
    }
  } catch {
    // Fallback cleanly if raycast is unavailable or crosses unloaded chunk
  }
  const loc = player.location;
  return {
    pos: { x: Math.floor(loc.x), y: Math.floor(loc.y), z: Math.floor(loc.z) },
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

function spawnLineX(dim, id, x0, x1, y, z, step, molang, thicken) {
  for (let x = x0; x <= x1 + 0.001; x += step) {
    const cx = x > x1 ? x1 : x;
    safeSpawnParticle(dim, id, { x: cx, y, z }, molang);
    if (thicken) {
      safeSpawnParticle(dim, id, { x: cx, y: y + 0.07, z }, molang);
    }
  }
}

function spawnLineZ(dim, id, x, y, z0, z1, step, molang, thicken) {
  for (let z = z0; z <= z1 + 0.001; z += step) {
    const cz = z > z1 ? z1 : z;
    safeSpawnParticle(dim, id, { x, y, z: cz }, molang);
    if (thicken) {
      safeSpawnParticle(dim, id, { x, y: y + 0.07, z: cz }, molang);
    }
  }
}

function spawnColumnY(dim, id, x, y0, y1, z, step, molang, thicken) {
  for (let y = y0; y <= y1 + 0.001; y += step) {
    const cy = y > y1 ? y1 : y;
    safeSpawnParticle(dim, id, { x, y: cy, z }, molang);
    if (thicken) {
      safeSpawnParticle(dim, id, { x: x + 0.06, y: cy, z: z + 0.06 }, molang);
    }
  }
}

function buildRowLevels(yStart, yEnd, anchorY, rowStep, show3DGrid, eco) {
  const levels = [];
  const addUnique = (val) => {
    const clamped = Math.max(yStart, Math.min(yEnd, val));
    if (!levels.some((existing) => Math.abs(existing - clamped) < 0.75)) {
      levels.push(clamped);
    }
  };

  addUnique(anchorY);
  if (!show3DGrid) {
    if (yEnd - yStart >= 2) {
      addUnique(Math.min(yEnd, anchorY + (eco ? 4 : 6)));
    }
    return levels;
  }

  if (!eco && yEnd - yStart >= 2) {
    addUnique(anchorY + 2);
  }
  const firstTier = Math.ceil(yStart / rowStep) * rowStep;
  for (let ly = firstTier; ly <= yEnd + 0.001; ly += rowStep) {
    addUnique(ly + 0.05);
  }
  addUnique(yEnd);
  return levels;
}

// 4-edge wall-like connected columns & rows in real 3D world space (0.2 tight step when Performance Mode OFF)
function renderChunkBorders(player, bx, by, bz, state) {
  const dim = player.dimension;
  const cb = getChunkBounds(bx, bz); // Math.floor(coord / 16) * 16 (negative-safe)
  const minX = cb.minX;
  const maxX = cb.maxX; // minX + 16
  const minZ = cb.minZ;
  const maxZ = cb.maxZ; // minZ + 16

  const eco = state.ecoMode;
  const lineStep = eco ? 0.75 : 0.2;
  const yDown = eco ? 4 : 6;
  const yUp = eco ? 6 : 10;
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - yDown));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + yUp));
  if (yEnd < yStart) return;

  const anchorY = Math.max(yStart, Math.min(yEnd, clampY(by) + 0.1));
  const rowLevels = buildRowLevels(yStart, yEnd, anchorY, eco ? 5 : 4, state.show3DGrid, eco);

  // Horizontal X & Z Rows along the 4 outer chunk edges
  for (let r = 0; r < rowLevels.length; r++) {
    const ry = rowLevels[r];
    const isPrimaryRail = !eco && Math.abs(ry - anchorY) < 0.8;
    if (state.showEdgeX) {
      spawnLineX(dim, "blockcraft:chunk_border", minX, maxX, ry, minZ, lineStep, state.varsX, isPrimaryRail);
      spawnLineX(dim, "blockcraft:chunk_border", minX, maxX, ry, maxZ, lineStep, state.varsX, isPrimaryRail);
    }
    if (state.showEdgeZ) {
      spawnLineZ(dim, "blockcraft:chunk_border", minX, ry, minZ, maxZ, lineStep, state.varsZ, isPrimaryRail);
      spawnLineZ(dim, "blockcraft:chunk_border", maxX, ry, minZ, maxZ, lineStep, state.varsZ, isPrimaryRail);
    }
  }

  // Thick Vertical Columns along all 4 outer chunk edges + reinforced 4 corners
  if (state.showHeightY) {
    const cornerYStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - (eco ? 6 : 8)));
    const cornerYEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + (eco ? 8 : 12)));
    const cornerThicken = !eco;

    // 4 primary Y corner pillars (Yellow by default)
    spawnColumnY(dim, "blockcraft:chunk_border", minX, cornerYStart, cornerYEnd, minZ, lineStep, state.varsY, cornerThicken);
    spawnColumnY(dim, "blockcraft:chunk_border", maxX, cornerYStart, cornerYEnd, minZ, lineStep, state.varsY, cornerThicken);
    spawnColumnY(dim, "blockcraft:chunk_border", minX, cornerYStart, cornerYEnd, maxZ, lineStep, state.varsY, cornerThicken);
    spawnColumnY(dim, "blockcraft:chunk_border", maxX, cornerYStart, cornerYEnd, maxZ, lineStep, state.varsY, cornerThicken);

    // Connected edge wall columns at regular intervals along all 4 outer sides
    const colOffsets = eco ? [8] : [4, 8, 12];
    for (const off of colOffsets) {
      if (state.showEdgeX) {
        spawnColumnY(dim, "blockcraft:chunk_border", minX + off, yStart, yEnd, minZ, lineStep, state.varsX, false);
        spawnColumnY(dim, "blockcraft:chunk_border", minX + off, yStart, yEnd, maxZ, lineStep, state.varsX, false);
      }
      if (state.showEdgeZ) {
        spawnColumnY(dim, "blockcraft:chunk_border", minX, yStart, yEnd, minZ + off, lineStep, state.varsZ, false);
        spawnColumnY(dim, "blockcraft:chunk_border", maxX, yStart, yEnd, minZ + off, lineStep, state.varsZ, false);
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
  const maxX = minX + REGION_SIZE;
  const maxZ = minZ + REGION_SIZE;
  const step = state.ecoMode ? 2.0 : 0.75;
  const ringY = by + 0.35;
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - 12));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + 24));

  spawnLineX(dim, "blockcraft:region_border", minX, maxX, ringY, minZ, step, state.varsRegion, false);
  spawnLineX(dim, "blockcraft:region_border", minX, maxX, ringY, maxZ, step, state.varsRegion, false);
  spawnLineZ(dim, "blockcraft:region_border", minX, ringY, minZ, maxZ, step, state.varsRegion, false);
  spawnLineZ(dim, "blockcraft:region_border", maxX, ringY, minZ, maxZ, step, state.varsRegion, false);

  const colStep = state.ecoMode ? 2.0 : 0.75;
  spawnColumnY(dim, "blockcraft:region_border", minX, yStart, yEnd, minZ, colStep, state.varsRegion, false);
  spawnColumnY(dim, "blockcraft:region_border", maxX, yStart, yEnd, minZ, colStep, state.varsRegion, false);
  spawnColumnY(dim, "blockcraft:region_border", minX, yStart, yEnd, maxZ, colStep, state.varsRegion, false);
  spawnColumnY(dim, "blockcraft:region_border", maxX, yStart, yEnd, maxZ, colStep, state.varsRegion, false);
}

function renderBlockGrid1x1(player, bx, by, bz, state) {
  const dim = player.dimension;
  const minX = floorDiv(bx, CHUNK_SIZE) * CHUNK_SIZE;
  const minZ = floorDiv(bz, CHUNK_SIZE) * CHUNK_SIZE;
  const step = state.ecoMode ? 2 : 1;
  const y = by + 0.08;

  for (let dx = 1; dx < CHUNK_SIZE; dx += step) {
    for (let dz = 1; dz < CHUNK_SIZE; dz += state.ecoMode ? 4 : 2) {
      safeSpawnParticle(dim, "blockcraft:block_grid", { x: minX + dx, y, z: minZ + dz }, state.varsBlock);
    }
  }
}

// Customized Selected Area (Point A to Point B) rendered with the same deep, thick, connected columns & rows
function renderSelectionBox(player, state) {
  if (!state.showSelection || !state.pos1 || !state.pos2) return;
  const m = measureSelection(state.pos1, state.pos2);
  if (!m) return;

  const dim = player.dimension;
  const eco = state.ecoMode;
  const playerY = Math.floor(player.location.y);

  const x0 = m.minX;
  const x1 = m.maxX + 1;
  const y0 = m.minY;
  const y1 = m.maxY + 1;
  const z0 = m.minZ;
  const z1 = m.maxZ + 1;

  const spanX = x1 - x0;
  const spanY = y1 - y0;
  const spanZ = z1 - z0;

  // Clip vertical wall density near player if selection is huge, while always enclosing y0/y1 when nearby
  const visY0 = spanY > 32 ? Math.max(y0, playerY - 12) : y0;
  const visY1 = spanY > 32 ? Math.min(y1, playerY + 16) : y1;
  const visSpanY = Math.max(1, visY1 - visY0);

  const baseStep = eco ? 0.75 : 0.2;
  const stepX = Math.max(baseStep, spanX / (eco ? 40 : 120));
  const stepZ = Math.max(baseStep, spanZ / (eco ? 40 : 120));
  const stepY = Math.max(baseStep, visSpanY / (eco ? 24 : 90));
  const gridStepX = !eco && state.showChunks ? Math.max(0.3, stepX) : stepX;
  const gridStepZ = !eco && state.showChunks ? Math.max(0.3, stepZ) : stepZ;
  const gridStepY = !eco && state.showChunks ? Math.max(0.3, stepY) : stepY;
  const thickenPrimary = !eco && spanX <= 48 && spanZ <= 48;

  // 1. Primary bottom (y0) & top (y1) horizontal edges + intermediate horizontal wall rows
  const rowStepY = eco ? Math.max(6, Math.ceil(visSpanY / 3)) : Math.max(3, Math.ceil(visSpanY / 5));
  const yLevels = [y0];
  if (y1 !== y0) yLevels.push(y1);
  if (visY1 - visY0 >= 3) {
    for (let ly = visY0 + rowStepY; ly < visY1; ly += rowStepY) {
      if (!yLevels.some((existing) => Math.abs(existing - ly) < 1.25)) {
        yLevels.push(ly);
      }
    }
  }

  for (const ry of yLevels) {
    const isOuterCap = ry === y0 || ry === y1;
    const sx = isOuterCap ? stepX : gridStepX;
    const sz = isOuterCap ? stepZ : gridStepZ;
    const thick = isOuterCap && thickenPrimary;
    spawnLineX(dim, "blockcraft:selection_box", x0, x1, ry, z0, sx, state.varsSel, thick);
    spawnLineX(dim, "blockcraft:selection_box", x0, x1, ry, z1, sx, state.varsSel, thick);
    spawnLineZ(dim, "blockcraft:selection_box", x0, ry, z0, z1, sz, state.varsSel, thick);
    spawnLineZ(dim, "blockcraft:selection_box", x1, ry, z0, z1, sz, state.varsSel, thick);
  }

  // 2. 4 thickened Corner Vertical Columns
  spawnColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, z0, stepY, state.varsSel, thickenPrimary);
  spawnColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, z0, stepY, state.varsSel, thickenPrimary);
  spawnColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, z1, stepY, state.varsSel, thickenPrimary);
  spawnColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, z1, stepY, state.varsSel, thickenPrimary);

  // 3. Intermediate Vertical Wall Columns along all 4 outer sides
  if (spanX >= 4) {
    const colStepX = eco ? Math.max(8, Math.ceil(spanX / 3)) : Math.max(4, Math.ceil(spanX / 6));
    for (let x = x0 + colStepX; x < x1 - 0.5; x += colStepX) {
      spawnColumnY(dim, "blockcraft:selection_box", x, visY0, visY1, z0, gridStepY, state.varsSel, false);
      spawnColumnY(dim, "blockcraft:selection_box", x, visY0, visY1, z1, gridStepY, state.varsSel, false);
    }
  }
  if (spanZ >= 4) {
    const colStepZ = eco ? Math.max(8, Math.ceil(spanZ / 3)) : Math.max(4, Math.ceil(spanZ / 6));
    for (let z = z0 + colStepZ; z < z1 - 0.5; z += colStepZ) {
      spawnColumnY(dim, "blockcraft:selection_box", x0, visY0, visY1, z, gridStepY, state.varsSel, false);
      spawnColumnY(dim, "blockcraft:selection_box", x1, visY0, visY1, z, gridStepY, state.varsSel, false);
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

async function openSelectionMenu(player) {
  const state = getOrCreateState(player.id);
  const m = measureSelection(state.pos1, state.pos2);
  const info = m
    ? `Min (${m.minX},${m.minY},${m.minZ}) → Max (${m.maxX},${m.maxY},${m.maxZ})\n${m.width}W × ${m.length}L × ${m.height}H | Area ${m.area} | Vol ${m.volume} blocks | ${m.chunks} ch`
    : "Point A / Point B not both set yet.";

  const form = new ActionFormData()
    .title("3D Building Area Selection")
    .body(`${info}\nStatus: ${state.showSelection ? "§aVisible" : "§7Hidden"} §8| ${state.isLocked ? "§cLocked" : "§aUnlocked"}`)
    .button("Set Point A (Camera Raycast)")
    .button("Set Point B (Camera Raycast)")
    .button(state.showSelection ? "Hide Selection" : "Show Selection")
    .button(state.isLocked ? "Unlock Selection" : "Lock Selection")
    .button("Reselect (Start New at Look Target)")
    .button("Reset to Current 16×16 Chunk")
    .button("Clear Selection")
    .button("Undo")
    .button("Redo");

  const res = await form.show(player);
  if (res.canceled) return;
  const loc = player.location;
  const feet = { x: Math.floor(loc.x), y: Math.floor(loc.y), z: Math.floor(loc.z) };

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
  }
}

function applySelectionBoxOnly(player, state, label, pos1, pos2) {
  if (state.isLocked) {
    player.sendMessage("§e[BlockCraft] §fUnlock selection before applying a building area.");
    return false;
  }
  pushUndo(state);
  state.pos1 = { x: pos1.x, y: pos1.y, z: pos1.z };
  state.pos2 = { x: pos2.x, y: pos2.y, z: pos2.z };
  state.marked = true;
  state.showSelection = true;
  state.forceRenderOnce = true;
  const m = measureSelection(state.pos1, state.pos2);
  const dimInfo = m ? ` §7(${m.width}×${m.length}×${m.height} • ${m.volume} blocks)` : "";
  player.sendMessage(`§a[BlockCraft] §fApplied §e${label}§f${dimInfo}.`);
  return true;
}

function saveAreaRecordOnly(name, presetType, templateLabel, pos1, pos2) {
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
    createdAtMs: Date.now(),
    source: "ingame",
    pos1: { x: pos1.x, y: pos1.y, z: pos1.z },
    pos2: { x: pos2.x, y: pos2.y, z: pos2.z }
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
  const saved = saveAreaRecordOnly(entered, "CUSTOM", "Saved 3D Selection", state.pos1, state.pos2);
  if (saved) {
    player.sendMessage(`§a[BlockCraft] §fSaved §e${saved.name} §7(${saved.width}×${saved.length}×${saved.height} • ${saved.blockCount} blocks) §fwithout changing active selection.`);
  }
  return await openSavedAreasMenu(player);
}

async function openBuildingTemplatesMenu(player) {
  const entries = Object.entries(PRESETS);
  const form = new ActionFormData()
    .title("Building Templates (Houses & Farms)")
    .body("Select a House or Farm template to Save Only or Apply at your current position.");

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
  const loc = player.location;
  const origin = { x: Math.floor(loc.x), y: clampY(loc.y), z: Math.floor(loc.z) };
  const p2 = {
    x: origin.x + template.w - 1,
    y: clampY(origin.y + template.h - 1),
    z: origin.z + template.l - 1
  };
  const blocks = template.w * template.l * template.h;

  const actionForm = new ActionFormData()
    .title(template.label)
    .body(
      [
        `§7Template: §f${template.label}`,
        `§7Size: §b${template.w}W × ${template.l}L × ${template.h}H`,
        `§7Block Count: §a${blocks} blocks`,
        `§7Anchor (Your Position): §e(${origin.x}, ${origin.y}, ${origin.z})`
      ].join("\n")
    )
    .button("Save to Saved Areas (No Apply)")
    .button("Apply at My Position (No Save)")
    .button("Back");

  const act = await actionForm.show(player);
  if (act.canceled || act.selection === undefined) return;
  if (act.selection === 0) {
    saveAreaRecordOnly(template.label, key.toUpperCase(), template.label, origin, p2);
    player.sendMessage(`§a[BlockCraft] §fSaved template §e${template.label} §7(${template.w}×${template.l}×${template.h})§f.`);
    return await openSavedAreasMenu(player);
  } else if (act.selection === 1) {
    const state = getOrCreateState(player.id);
    applySelectionBoxOnly(player, state, template.label, origin, p2);
    return;
  }
  return await openBuildingTemplatesMenu(player);
}

async function openSavedAreaDetailMenu(player, area) {
  const m = measureSelection(area.pos1, area.pos2);
  const width = m ? m.width : area.width;
  const length = m ? m.length : area.length;
  const height = m ? m.height : area.height;
  const blocks = m ? m.volume : area.blockCount;
  const srcLabel = area.source === "android" ? "Synced from BlockCraft Android" : "Saved In-Game";

  const form = new ActionFormData()
    .title(area.name)
    .body(
      [
        `§7Template: §f${area.templateLabel || "Custom Building Area"}`,
        `§7Dimensions: §b${width}W × ${length}L × ${height}H`,
        `§7Total Blocks: §a${blocks} blocks`,
        `§7Source: §e${srcLabel}`,
        `§7Saved Box: §f(${area.pos1.x},${area.pos1.y},${area.pos1.z}) → (${area.pos2.x},${area.pos2.y},${area.pos2.z})`
      ].join("\n")
    )
    .button("Apply at Saved Coordinates")
    .button("Apply at My Position")
    .button("Delete Saved Area")
    .button("Back");

  const res = await form.show(player);
  if (res.canceled || res.selection === undefined) return;
  const state = getOrCreateState(player.id);
  switch (res.selection) {
    case 0:
      applySelectionBoxOnly(player, state, area.name, area.pos1, area.pos2);
      return;
    case 1: {
      const loc = player.location;
      const origin = { x: Math.floor(loc.x), y: clampY(loc.y), z: Math.floor(loc.z) };
      const p2 = {
        x: origin.x + Math.max(1, width) - 1,
        y: clampY(origin.y + Math.max(1, height) - 1),
        z: origin.z + Math.max(1, length) - 1
      };
      applySelectionBoxOnly(player, state, area.name, origin, p2);
      return;
    }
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
            const p2 = { x: pos.x + p.w - 1, y: Math.min(WORLD_MAX_Y, pos.y + p.h - 1), z: pos.z + p.l - 1 };
            applySelectionBoxOnly(player, state, p.label, pos, p2);
          }
          break;
        }
        case "save": {
          if (!state.pos1 || !state.pos2) {
            player.sendMessage("§cSet Point A and Point B first.");
            break;
          }
          const saved = saveAreaRecordOnly(arg, "CUSTOM", "Saved 3D Selection", state.pos1, state.pos2);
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
            applySelectionBoxOnly(player, state, found.name, found.pos1, found.pos2);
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
