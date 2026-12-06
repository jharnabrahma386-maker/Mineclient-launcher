// BlockCraft Builder Tools - Minecraft Bedrock 1.26.66 Script API Engine
// Uses @minecraft/server stable APIs (particles, actionbar HUD, dynamic properties, item use events).
import { world, system, MolangVariableMap } from "@minecraft/server";
import { DEFAULT_CONFIG, PRELOADED_AREAS } from "./config.js";

const CHUNK_SIZE = 16;
const REGION_SIZE = 64;
const WORLD_MIN_Y = -64;
const WORLD_MAX_Y = 319;
const SAVED_AREAS_KEY = "blockcraft:saved_areas_v1";

const PRESETS = {
  house: { label: "House Building Area", w: 16, l: 16, h: 12 },
  zombie_farm: { label: "Zombie Farm Building Area", w: 9, l: 9, h: 28 },
  cow_farm: { label: "Cow Farm Building Area", w: 12, l: 10, h: 6 },
  iron_farm: { label: "Iron Farm Building Area", w: 21, l: 21, h: 14 },
  crop_farm: { label: "Crop Farm Building Area", w: 16, l: 16, h: 4 },
  custom: { label: "Custom Building Area", w: 32, l: 32, h: 16 }
};

const playerStates = new Map();

function floorDiv(a, b) {
  return Math.floor(a / b);
}

function floorMod(a, b) {
  return ((a % b) + b) % b;
}

function getOrCreateState(playerId) {
  if (!playerStates.has(playerId)) {
    playerStates.set(playerId, {
      showChunks: Boolean(DEFAULT_CONFIG.showChunkBorders),
      showRegion64: Boolean(DEFAULT_CONFIG.showRegionGrid64),
      showBlockGrid: Boolean(DEFAULT_CONFIG.showBlockGrid1x1),
      showCoords: Boolean(DEFAULT_CONFIG.showCoordinatesHud),
      showBlockCount: Boolean(DEFAULT_CONFIG.showBlockCountHud),
      showSelection: true,
      ecoMode: Boolean(DEFAULT_CONFIG.ecoFriendlyMode),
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

function makeColorVars(rgba) {
  const vars = new MolangVariableMap();
  vars.setColorRGBA("variable.color", {
    red: rgba[0],
    green: rgba[1],
    blue: rgba[2],
    alpha: rgba[3] ?? 1.0
  });
  return vars;
}

const chunkVars = makeColorVars(DEFAULT_CONFIG.chunkColorRgba);
const regionVars = makeColorVars(DEFAULT_CONFIG.regionColorRgba);
const blockVars = makeColorVars(DEFAULT_CONFIG.blockGridColorRgba);
const selectionVars = makeColorVars(DEFAULT_CONFIG.selectionColorRgba);

function renderChunkBorders(player, bx, by, bz, ecoMode) {
  const dim = player.dimension;
  const cx = floorDiv(bx, CHUNK_SIZE);
  const cz = floorDiv(bz, CHUNK_SIZE);
  const radius = ecoMode ? 0 : 1; // Current chunk + neighbors when Eco Mode is OFF
  const stepXZ = ecoMode ? 2 : 1;
  const yStart = Math.max(WORLD_MIN_Y, by - (ecoMode ? 8 : 16));
  const yEnd = Math.min(WORLD_MAX_Y, by + (ecoMode ? 12 : 24));
  const yStep = ecoMode ? 4 : 2;
  const ringY = by + 0.15;

  for (let dcx = -radius; dcx <= radius; dcx++) {
    for (let dcz = -radius; dcz <= radius; dcz++) {
      const minX = (cx + dcx) * CHUNK_SIZE;
      const minZ = (cz + dcz) * CHUNK_SIZE;
      const maxX = minX + CHUNK_SIZE;
      const maxZ = minZ + CHUNK_SIZE;

      // Full vertical column corner indicators (represents Y = -64 to 319)
      for (let y = yStart; y <= yEnd; y += yStep) {
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y, z: minZ }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y, z: minZ }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y, z: maxZ }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y, z: maxZ }, chunkVars);
      }

      // Horizontal 16x16 perimeter ring at player eye/feet height
      for (let i = 0; i <= CHUNK_SIZE; i += stepXZ) {
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX + i, y: ringY, z: minZ }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX + i, y: ringY, z: maxZ }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: minX, y: ringY, z: minZ + i }, chunkVars);
        safeSpawnParticle(dim, "blockcraft:chunk_border", { x: maxX, y: ringY, z: minZ + i }, chunkVars);
      }
    }
  }
}

function renderRegionGrid64(player, bx, by, bz, ecoMode) {
  const dim = player.dimension;
  const rx = floorDiv(bx, REGION_SIZE);
  const rz = floorDiv(bz, REGION_SIZE);
  const minX = rx * REGION_SIZE;
  const minZ = rz * REGION_SIZE;
  const maxX = minX + REGION_SIZE;
  const maxZ = minZ + REGION_SIZE;
  const step = ecoMode ? 8 : 4;
  const ringY = by + 0.35;
  const yStart = Math.max(WORLD_MIN_Y, by - 12);
  const yEnd = Math.min(WORLD_MAX_Y, by + 28);

  for (let i = 0; i <= REGION_SIZE; i += step) {
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX + i, y: ringY, z: minZ }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX + i, y: ringY, z: maxZ }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y: ringY, z: minZ + i }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y: ringY, z: minZ + i }, regionVars);
  }
  for (let y = yStart; y <= yEnd; y += 4) {
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y, z: minZ }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y, z: minZ }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: minX, y, z: maxZ }, regionVars);
    safeSpawnParticle(dim, "blockcraft:region_border", { x: maxX, y, z: maxZ }, regionVars);
  }
}

function renderBlockGrid1x1(player, bx, by, bz, ecoMode) {
  const dim = player.dimension;
  const minX = floorDiv(bx, CHUNK_SIZE) * CHUNK_SIZE;
  const minZ = floorDiv(bz, CHUNK_SIZE) * CHUNK_SIZE;
  const step = ecoMode ? 2 : 1;
  const y = by + 0.08;

  for (let dx = 1; dx < CHUNK_SIZE; dx += step) {
    for (let dz = 1; dz < CHUNK_SIZE; dz += ecoMode ? 4 : 2) {
      safeSpawnParticle(dim, "blockcraft:block_grid", { x: minX + dx, y, z: minZ + dz }, blockVars);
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
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y0, z: z0 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y0, z: z1 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y1, z: z0 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x, y: y1, z: z1 }, selectionVars);
  }
  for (let z = z0; z <= z1; z += maxStepZ) {
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y: y0, z }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y: y0, z }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y: y1, z }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y: y1, z }, selectionVars);
  }
  for (let y = y0; y <= y1; y += maxStepY) {
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y, z: z0 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y, z: z0 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x0, y, z: z1 }, selectionVars);
    safeSpawnParticle(dim, "blockcraft:selection_box", { x: x1, y, z: z1 }, selectionVars);
  }
}

function sendHelp(player) {
  player.sendMessage("§a[BlockCraft 1.26.66] §fCommands:");
  player.sendMessage("§e!bc chunks §7- Toggle 16x16 True Chunk Borders");
  player.sendMessage("§e!bc region §7- Toggle 64x64 (4x4 Chunk) Region Grid");
  player.sendMessage("§e!bc grid §7- Toggle 1x1 Block Grid inside active chunk");
  player.sendMessage("§e!bc eco §7- Toggle Eco-Friendly low-end particle mode");
  player.sendMessage("§e!bc pos1 §7/ §e!bc pos2 §7- Mark 3D selection corners");
  player.sendMessage("§e!bc info §7- Show inclusive W×L×H, area, volume, chunks");
  player.sendMessage("§e!bc preset <house|zombie_farm|cow_farm|iron_farm|crop_farm|custom>");
  player.sendMessage("§e!bc save <name> §7/ §e!bc load <name> §7/ §e!bc list");
  player.sendMessage("§e!bc undo §7/ §e!bc redo §7/ §e!bc show §7/ §e!bc hide §7/ §e!bc clear §7/ §e!bc reset");
  player.sendMessage("§7Tip: Sneak+Use §fWooden Axe§7 = Pos1, Use §fWooden Axe§7 = Pos2.");
}

// Item interaction: Wooden Axe marks Pos 1 (sneaking) / Pos 2 (standing); Compass toggles Chunk Borders
world.afterEvents.itemUse.subscribe((ev) => {
  const player = ev.source;
  const item = ev.itemStack;
  if (!player || !item) return;
  const state = getOrCreateState(player.id);
  const loc = player.location;
  const pos = { x: Math.floor(loc.x), y: Math.floor(loc.y), z: Math.floor(loc.z) };

  if (item.typeId === "minecraft:wooden_axe") {
    pushUndo(state);
    if (player.isSneaking) {
      state.pos1 = pos;
      player.sendMessage(`§a[BlockCraft] §fPos 1 set to §b(${pos.x}, ${pos.y}, ${pos.z})`);
    } else {
      state.pos2 = pos;
      player.sendMessage(`§a[BlockCraft] §fPos 2 set to §b(${pos.x}, ${pos.y}, ${pos.z})`);
    }
    const m = measureSelection(state.pos1, state.pos2);
    if (m) {
      state.marked = true;
      player.sendMessage(`§7Size: §f${m.width}×${m.length}×${m.height} §7| Area: §f${m.area} §7| Blocks: §a${m.volume} §7| Chunks: §e${m.chunks}`);
    }
  } else if (item.typeId === "minecraft:compass" && player.isSneaking) {
    state.showChunks = !state.showChunks;
    player.sendMessage(`§a[BlockCraft] §f16×16 Chunk Borders: ${state.showChunks ? "§aON" : "§cOFF"}`);
  }
});

// Chat commands (!bc ...)
if (world.beforeEvents.chatSend) {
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
        case "chunks":
          state.showChunks = !state.showChunks;
          player.sendMessage(`§a[BlockCraft] §f16×16 Chunk Borders: ${state.showChunks ? "§aON" : "§cOFF"}`);
          break;
        case "region":
          state.showRegion64 = !state.showRegion64;
          player.sendMessage(`§a[BlockCraft] §f64×64 (4×4 Chunk) Region Grid: ${state.showRegion64 ? "§aON" : "§cOFF"}`);
          break;
        case "grid":
          state.showBlockGrid = !state.showBlockGrid;
          player.sendMessage(`§a[BlockCraft] §f1×1 Block Grid: ${state.showBlockGrid ? "§aON" : "§cOFF"}`);
          break;
        case "eco":
          state.ecoMode = !state.ecoMode;
          player.sendMessage(`§a[BlockCraft] §fEco-Friendly Mode: ${state.ecoMode ? "§aON (Low-End Smooth)" : "§eOFF"}`);
          break;
        case "pos1":
          pushUndo(state);
          state.pos1 = pos;
          player.sendMessage(`§a[BlockCraft] §fPos 1 = §b(${pos.x}, ${pos.y}, ${pos.z})`);
          break;
        case "pos2":
          pushUndo(state);
          state.pos2 = pos;
          state.marked = Boolean(state.pos1);
          player.sendMessage(`§a[BlockCraft] §fPos 2 = §b(${pos.x}, ${pos.y}, ${pos.z})`);
          break;
        case "clear":
          pushUndo(state);
          state.pos1 = null;
          state.pos2 = null;
          state.marked = false;
          player.sendMessage("§a[BlockCraft] §fSelection cleared.");
          break;
        case "reset": {
          pushUndo(state);
          const minX = floorDiv(pos.x, CHUNK_SIZE) * CHUNK_SIZE;
          const minZ = floorDiv(pos.z, CHUNK_SIZE) * CHUNK_SIZE;
          state.pos1 = { x: minX, y: pos.y, z: minZ };
          state.pos2 = { x: minX + 15, y: Math.min(WORLD_MAX_Y, pos.y + 11), z: minZ + 15 };
          state.marked = true;
          state.showSelection = true;
          player.sendMessage("§a[BlockCraft] §fSelection reset to current 16×16 chunk.");
          break;
        }
        case "show":
          state.showSelection = true;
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
            player.sendMessage("§a[BlockCraft] §fRedid selection.");
          } else {
            player.sendMessage("§7[BlockCraft] Nothing to redo.");
          }
          break;
        case "preset": {
          const p = PRESETS[arg.toLowerCase()];
          if (!p) {
            player.sendMessage("§cPresets: house, zombie_farm, cow_farm, iron_farm, crop_farm, custom");
          } else {
            pushUndo(state);
            state.pos1 = pos;
            state.pos2 = { x: pos.x + p.w - 1, y: Math.min(WORLD_MAX_Y, pos.y + p.h - 1), z: pos.z + p.l - 1 };
            state.marked = true;
            state.showSelection = true;
            player.sendMessage(`§a[BlockCraft] §fApplied preset §e${p.label} §7(${p.w}×${p.l}×${p.h})`);
          }
          break;
        }
        case "save": {
          if (!state.pos1 || !state.pos2) {
            player.sendMessage("§cSet Pos 1 and Pos 2 first.");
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
          const found = loadSavedAreas().find((a) => a.name.toLowerCase() === arg.toLowerCase());
          if (!found) {
            player.sendMessage(`§cArea '${arg}' not found. Use !bc list.`);
          } else {
            pushUndo(state);
            state.pos1 = found.pos1;
            state.pos2 = found.pos2;
            state.marked = true;
            state.showSelection = true;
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
          const m = measureSelection(state.pos1, state.pos2);
          if (!m) {
            player.sendMessage(`§7Block (${pos.x},${pos.y},${pos.z}) | Chunk (${floorDiv(pos.x, 16)},${floorDiv(pos.z, 16)}) | Region (${floorDiv(pos.x, 64)},${floorDiv(pos.z, 64)})`);
          } else {
            player.sendMessage(`§a[BlockCraft Measurement] §f${m.width}W × ${m.length}L × ${m.height}H`);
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

// Tick loop (throttled cleanly for low-end Android devices & multiplayer servers)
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

    if (state.showChunks) renderChunkBorders(player, bx, by, bz, state.ecoMode);
    if (state.showRegion64) renderRegionGrid64(player, bx, by, bz, state.ecoMode);
    if (state.showBlockGrid) renderBlockGrid1x1(player, bx, by, bz, state.ecoMode);
    if (state.showSelection && state.pos1 && state.pos2) renderSelectionBox(player, state);

    if (state.showCoords) {
      const cx = floorDiv(bx, CHUNK_SIZE);
      const cz = floorDiv(bz, CHUNK_SIZE);
      const lx = floorMod(bx, CHUNK_SIZE);
      const lz = floorMod(bz, CHUNK_SIZE);
      const rx = floorDiv(bx, REGION_SIZE);
      const rz = floorDiv(bz, REGION_SIZE);
      const m = state.showBlockCount ? measureSelection(state.pos1, state.pos2) : null;
      const selStr = m ? ` §8| §bSel: ${m.width}×${m.length}×${m.height} (${m.volume})` : "";
      const ecoTag = state.ecoMode ? " §a[ECO]" : "";
      player.onScreenDisplay.setActionBar(
        `§fXYZ §a${bx} ${by} ${bz} §8| §fCh §e${cx},${cz} §7(${lx},${lz}) §8| §fReg §6${rx},${rz}${selStr}${ecoTag}`
      );
    }
  }
}, 10);
