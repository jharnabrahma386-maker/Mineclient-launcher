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

const COLOR_PALETTE = [
  { name: "Neon Green", rgba: [0.0, 0.902, 0.463, 1.0] },
  { name: "Bright Red", rgba: [1.0, 0.09, 0.267, 1.0] },
  { name: "Yellow", rgba: [1.0, 0.918, 0.0, 1.0] },
  { name: "Cyan", rgba: [0.0, 0.898, 1.0, 1.0] },
  { name: "Gold", rgba: [1.0, 0.757, 0.027, 1.0] },
  { name: "Violet", rgba: [0.702, 0.533, 1.0, 1.0] },
  { name: "White", rgba: [1.0, 1.0, 1.0, 1.0] },
  { name: "Orange", rgba: [1.0, 0.569, 0.0, 1.0] }
];

const PRESETS = {
  house: { label: "House Building Area", w: 16, l: 16, h: 12 },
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
  const maxX = minX + CHUNK_SIZE - 1;
  const minZ = chunkZ * CHUNK_SIZE;
  const maxZ = minZ + CHUNK_SIZE - 1;
  return { chunkX, chunkZ, minX, maxX, minZ, maxZ };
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

function loadSavedAreas() {
  try {
    const raw = world.getDynamicProperty(SAVED_AREAS_KEY);
    if (typeof raw === "string" && raw.length > 0) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) return parsed;
    }
  } catch {
    // fallback to preloaded areas
  }
  return Array.isArray(PRELOADED_AREAS) ? [...PRELOADED_AREAS] : [];
}

function saveAreasList(list) {
  try {
    const trimmed = list.slice(0, 20);
    world.setDynamicProperty(SAVED_AREAS_KEY, JSON.stringify(trimmed));
    return true;
  } catch {
    return false;
  }
}

function safeSpawnParticle(dimension, id, loc, molang) {
  try {
    dimension.spawnParticle(id, loc, molang);
  } catch {
    // Ignore unloaded chunks or out-of-range coordinates
  }
}

function renderChunkBorders(player, bx, by, bz, state) {
  const dim = player.dimension;
  const cx = floorDiv(bx, CHUNK_SIZE);
  const cz = floorDiv(bz, CHUNK_SIZE);
  const eco = state.ecoMode;
  const radius = eco ? 0 : 1;
  const stepXZ = eco ? 2 : 1;
  const windowDown = eco ? 8 : 16;
  const windowUp = eco ? 12 : 24;
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - windowDown));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + windowUp));
  const yStep = eco ? 4 : 2;
  const ringY = clampY(by) + 0.15;

  for (let dcx = -radius; dcx <= radius; dcx++) {
    for (let dcz = -radius; dcz <= radius; dcz++) {
      const minX = (cx + dcx) * CHUNK_SIZE;
      const minZ = (cz + dcz) * CHUNK_SIZE;
      const maxX = minX + CHUNK_SIZE;
      const maxZ = minZ + CHUNK_SIZE;

      // Vertical Y corner pillars (Yellow by default)
      if (state.showHeightY) {
        for (let y = yStart; y <= yEnd; y += yStep) {
          safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y, z: minZ }, state.varsY);
          safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y, z: minZ }, state.varsY);
          safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y, z: maxZ }, state.varsY);
          safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y, z: maxZ }, state.varsY);
        }
      }

      // Horizontal X & Z perimeter edges (and optional 3D stacked Y-layer rings)
      const ringLevels = [ringY];
      if (state.show3DGrid && dcx === 0 && dcz === 0) {
        const layerStep = eco ? 16 : 8;
        const firstLayer = Math.ceil(yStart / layerStep) * layerStep;
        for (let ly = firstLayer; ly <= yEnd; ly += layerStep) {
          if (Math.abs(ly - ringY) > 2) ringLevels.push(ly);
        }
      }

      for (const y of ringLevels) {
        const isPrimaryRing = y === ringY;
        const localStep = isPrimaryRing ? stepXZ : (eco ? 4 : 2);
        for (let i = 0; i <= CHUNK_SIZE; i += localStep) {
          // X edges run along X axis at minZ and maxZ (Neon Green by default)
          if (state.showEdgeX) {
            safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX + i, y, z: minZ }, state.varsX);
            safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX + i, y, z: maxZ }, state.varsX);
          }
          // Z edges run along Z axis at minX and maxX (Bright Red by default)
          if (state.showEdgeZ) {
            safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y, z: minZ + i }, state.varsZ);
            safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y, z: minZ + i }, state.varsZ);
          }
        }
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
  const step = state.ecoMode ? 8 : 4;
  const ringY = by + 0.35;
  const yStart = Math.max(state.chunkYMin, Math.max(WORLD_MIN_Y, by - 12));
  const yEnd = Math.min(state.chunkYMax, Math.min(WORLD_MAX_Y, by + 28));

  for (let i = 0; i <= REGION_SIZE; i += step) {
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX + i, y: ringY, z: minZ }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX + i, y: ringY, z: maxZ }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y: ringY, z: minZ + i }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y: ringY, z: minZ + i }, state.varsRegion);
  }
  for (let y = yStart; y <= yEnd; y += 4) {
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y, z: minZ }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y, z: minZ }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y, z: maxZ }, state.varsRegion);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y, z: maxZ }, state.varsRegion);
  }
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

function renderSelectionBox(player, state) {
  if (!state.showSelection || !state.pos1 || !state.pos2) return;
  const m = measureSelection(state.pos1, state.pos2);
  if (!m) return;
  const dim = player.dimension;
  const maxStepX = Math.max(1, Math.ceil(m.width / (state.ecoMode ? 8 : 16)));
  const maxStepY = Math.max(1, Math.ceil(m.height / (state.ecoMode ? 6 : 12)));
  const maxStepZ = Math.max(1, Math.ceil(m.length / (state.ecoMode ? 8 : 16)));
  const x0 = m.minX;
  const x1 = m.maxX + 1;
  const y0 = m.minY;
  const y1 = m.maxY + 1;
  const z0 = m.minZ;
  const z1 = m.maxZ + 1;

  for (let x = x0; x <= x1; x += maxStepX) {
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y0, z: z0 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y0, z: z1 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y1, z: z0 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y1, z: z1 }, state.varsSel);
  }
  for (let z = z0; z <= z1; z += maxStepZ) {
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y: y0, z }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y: y0, z }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y: y1, z }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y: y1, z }, state.varsSel);
  }
  for (let y = y0; y <= y1; y += maxStepY) {
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y, z: z0 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y, z: z0 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y, z: z1 }, state.varsSel);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y, z: z1 }, state.varsSel);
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
    `§7Chunk: §e(${cb.chunkX}, ${cb.chunkZ}) §8| §7X[${cb.minX}..${cb.maxX}] Z[${cb.minZ}..${cb.maxZ}]`,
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
    .button("Controls & Script API Notes");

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
      state.pos2 = { x: cb.maxX, y: Math.min(WORLD_MAX_Y, feet.y + 11), z: cb.maxZ };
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

async function openSavedAreasMenu(player) {
  const list = loadSavedAreas();
  const form = new ActionFormData()
    .title("Saved Building Areas")
    .body(list.length === 0 ? "No saved areas yet. Use !bc save <name> or pre-save in the Android app." : "Tap an area to load its 3D selection box.");

  list.forEach((a) => {
    const m = measureSelection(a.pos1, a.pos2);
    form.button(m ? `${a.name} (${m.width}×${m.length}×${m.height})` : a.name);
  });
  form.button("Back");

  const res = await form.show(player);
  if (res.canceled || res.selection === undefined || res.selection >= list.length) return;
  const state = getOrCreateState(player.id);
  if (state.isLocked) {
    player.sendMessage("§e[BlockCraft] §fUnlock selection before loading a saved area.");
    return;
  }
  const chosen = list[res.selection];
  pushUndo(state);
  state.pos1 = chosen.pos1;
  state.pos2 = chosen.pos2;
  state.marked = true;
  state.showSelection = true;
  state.forceRenderOnce = true;
  player.sendMessage(`§a[BlockCraft] §fLoaded area §e${chosen.name}§f.`);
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
          state.pos2 = { x: cb.maxX, y: Math.min(WORLD_MAX_Y, pos.y + 11), z: cb.maxZ };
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
          const p = PRESETS[arg.toLowerCase()];
          if (!p) {
            player.sendMessage("§cPresets: house, zombie_farm, cow_farm, iron_farm, crop_farm, custom");
          } else {
            pushUndo(state);
            state.pos1 = pos;
            state.pos2 = { x: pos.x + p.w - 1, y: Math.min(WORLD_MAX_Y, pos.y + p.h - 1), z: pos.z + p.l - 1 };
            state.marked = true;
            state.showSelection = true;
            state.forceRenderOnce = true;
            player.sendMessage(`§a[BlockCraft] §fApplied preset §e${p.label} §7(${p.w}×${p.l}×${p.h})`);
          }
          break;
        }
        case "save": {
          if (!state.pos1 || !state.pos2) {
            player.sendMessage("§cSet Point A and Point B first.");
            break;
          }
          const name = arg || `Area_${Date.now() % 10000}`;
          const list = loadSavedAreas().filter((a) => a.name.toLowerCase() !== name.toLowerCase());
          list.unshift({ name, pos1: state.pos1, pos2: state.pos2 });
          saveAreasList(list);
          player.sendMessage(`§a[BlockCraft] §fSaved area §e${name}§f.`);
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
            pushUndo(state);
            state.pos1 = found.pos1;
            state.pos2 = found.pos2;
            state.marked = true;
            state.showSelection = true;
            state.forceRenderOnce = true;
            player.sendMessage(`§a[BlockCraft] §fLoaded area §e${found.name}§f.`);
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
            player.sendMessage(`§7Block (${pos.x},${pos.y},${pos.z}) | Chunk (${cb.chunkX},${cb.chunkZ}) X[${cb.minX}..${cb.maxX}] Z[${cb.minZ}..${cb.maxZ}]`);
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

// Tick loop (respects Real-Time Updates toggle and Performance Mode throttling)
let tickCounter = 0;
system.runInterval(() => {
  tickCounter++;
  for (const player of world.getAllPlayers()) {
    const state = getOrCreateState(player.id);
    const intervalMod = state.ecoMode ? 2 : 1;
    if (tickCounter % intervalMod !== 0) continue;

    const loc = player.location;
    const bx = Math.floor(loc.x);
    const by = Math.floor(loc.y);
    const bz = Math.floor(loc.z);
    const cx = floorDiv(bx, CHUNK_SIZE);
    const cz = floorDiv(bz, CHUNK_SIZE);
    const chunkKey = `${cx}:${cz}`;
    const chunkChanged = chunkKey !== state.lastChunkKey;
    state.lastChunkKey = chunkKey;

    const shouldRender = state.realTimeUpdates || chunkChanged || state.forceRenderOnce;
    if (shouldRender) {
      state.forceRenderOnce = false;
      if (state.showChunks) renderChunkBorders(player, bx, by, bz, state);
      if (state.showRegion64) renderRegionGrid64(player, bx, by, bz, state);
      if (state.showBlockGrid) renderBlockGrid1x1(player, bx, by, bz, state);
      if (state.showSelection && state.pos1 && state.pos2) renderSelectionBox(player, state);
    }

    if (state.showCoords) {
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
}, 10);
