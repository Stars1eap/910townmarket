import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { gzipSync } from "node:zlib";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..", "..");
const output = process.argv[2] ? resolve(process.argv[2]) : join(root, "neoforge", "src", "main", "resources", "data", "townmarket910", "structure");
const DATA_VERSION = 5023;
const resourceReplacements = JSON.parse(readFileSync(
  new URL("building-material-replacements.json", import.meta.url), "utf8"
));

class Structure {
  constructor(name, width, depth, offsetX = 0, offsetZ = 0) {
    this.name = name;
    this.width = width;
    this.depth = depth;
    this.offsetX = offsetX;
    this.offsetZ = offsetZ;
    this.blocks = new Map();
    this.maxY = 0;
  }

  set(x, y, z, state) {
    const worldX = x + this.offsetX;
    const worldZ = z + this.offsetZ;
    if (worldX < 0 || worldZ < 0 || worldX >= this.width || worldZ >= this.depth || y < 0) return;
    this.blocks.set(
      `${worldX},${y},${worldZ}`,
      typeof state === "string" ? state : keyOf(state)
    );
    this.maxY = Math.max(this.maxY, y);
  }

  clear(x, y, z) {
    const worldX = x + this.offsetX;
    const worldZ = z + this.offsetZ;
    if (worldX < 0 || worldZ < 0 || worldX >= this.width || worldZ >= this.depth || y < 0) return;
    this.blocks.delete(`${worldX},${y},${worldZ}`);
  }

  fill(x1, y1, z1, x2, y2, z2, state) {
    for (let y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
      for (let x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
        for (let z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
          this.set(x, y, z, state);
        }
      }
    }
  }
}

const state = (name, properties = {}) => ({ name, properties });
const mod = (value, divisor) => ((value % divisor) + divisor) % divisor;
const keyOf = value => {
  const properties = Object.entries(value.properties)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([key, val]) => `${key}=${val}`)
    .join(",");
  return `${value.name}${properties ? `[${properties}]` : ""}`;
};
const parseKey = key => {
  const match = key.match(/^([^\[]+)(?:\[(.*)\])?$/);
  const properties = {};
  if (match?.[2]) {
    for (const item of match[2].split(",")) {
      const [name, value] = item.split("=");
      properties[name] = value;
    }
  }
  return { name: match[1], properties };
};

const block = name => state(name);
const logY = name => state(name, { axis: "y" });
const stairs = (name, facing, half = "bottom") =>
  state(name, { facing, half, shape: "straight", waterlogged: "false" });
const slab = (name, type = "bottom") =>
  state(name, { type, waterlogged: "false" });
const pane = name => state(name, { waterlogged: "false" });
const bed = (color, facing, part) =>
  state(`minecraft:${color}_bed`, { facing, occupied: "false", part });

function addHouseModule(target, cfg) {
  const {
    width, depth, wallHeight, wall, roof, roofStairs, roofSlab, log,
    timber, doorOffset = Math.floor(width / 2), storeys = 2,
    balcony = false, dormers = 0, tower = false, asymmetric = false,
    porch = false, chimney = false, courtyard = false,
    ridgeAxis = "x", jetty = false, plinth = "minecraft:cobblestone",
    trim = "minecraft:stone_bricks", flowerBoxes = false, sideWing = false
  } = cfg;

  target.fill(0, 0, 0, width - 1, 0, depth - 1, block(cfg.floor ?? "minecraft:polished_andesite"));
  target.fill(-1, 1, -1, width, 1, depth, slab(cfg.plinthSlab ?? "minecraft:stone_brick_slab"));
  target.fill(0, 1, 0, width - 1, 2, depth - 1, block(plinth));

  for (let y = 2; y <= wallHeight; y++) {
    const upper = y >= 4;
    for (let x = 0; x < width; x++) {
      const state = upper && y !== 4 && y !== wallHeight ? block(wall) : block(y < 4 ? plinth : timber);
      target.set(x, y, 0, state);
      target.set(x, y, depth - 1, state);
    }
    for (let z = 0; z < depth; z++) {
      const state = upper && y !== 4 && y !== wallHeight ? block(wall) : block(y < 4 ? plinth : timber);
      target.set(0, y, z, state);
      target.set(width - 1, y, z, state);
    }
  }

  for (const [x, z] of [[0, 0], [width - 1, 0], [0, depth - 1], [width - 1, depth - 1]]) {
    for (let y = 1; y <= wallHeight; y++) target.set(x, y, z, logY(log));
  }
  for (let x = 3; x < width - 1; x += 3) {
    for (let y = 4; y <= wallHeight; y++) {
      target.set(x, y, 0, logY(timber));
      target.set(x, y, depth - 1, logY(timber));
    }
  }
  for (let z = 3; z < depth - 1; z += 3) {
    for (let y = 4; y <= wallHeight; y++) {
      target.set(0, y, z, logY(timber));
      target.set(width - 1, y, z, logY(timber));
    }
  }
  for (let x = 0; x < width; x++) {
    target.set(x, 4, 0, logY(timber));
    target.set(x, 4, depth - 1, logY(timber));
    target.set(x, wallHeight, 0, logY(timber));
    target.set(x, wallHeight, depth - 1, logY(timber));
  }
  for (let z = 0; z < depth; z++) {
    target.set(0, 4, z, logY(timber));
    target.set(width - 1, 4, z, logY(timber));
    target.set(0, wallHeight, z, logY(timber));
    target.set(width - 1, wallHeight, z, logY(timber));
  }

  const doorX = Math.max(1, Math.min(width - 2, doorOffset));
  target.clear(doorX, 2, depth - 1);
  target.clear(doorX, 3, depth - 1);
  target.set(doorX, 2, depth - 1, state("minecraft:dark_oak_door", {
    facing: "south", hinge: "left", half: "lower", open: "false", powered: "false"
  }));
  target.set(doorX, 3, depth - 1, state("minecraft:dark_oak_door", {
    facing: "south", hinge: "left", half: "upper", open: "false", powered: "false"
  }));
  target.set(doorX - 1, 4, depth, slab("minecraft:dark_oak_slab"));
  target.set(doorX, 4, depth, slab("minecraft:dark_oak_slab"));
  target.set(doorX + 1, 4, depth, slab("minecraft:dark_oak_slab"));
  target.set(doorX - 1, 1, depth, stairs("minecraft:stone_brick_stairs", "south"));
  target.set(doorX, 1, depth, stairs("minecraft:stone_brick_stairs", "south"));
  target.set(doorX + 1, 1, depth, stairs("minecraft:stone_brick_stairs", "south"));
  target.set(doorX - 2, 2, depth - 1, logY(timber));
  target.set(doorX + 2, 2, depth - 1, logY(timber));
  target.set(doorX - 2, 3, depth - 1, block(wall));
  target.set(doorX + 2, 3, depth - 1, block(wall));

  for (const y of [3, 7]) {
    if (y >= wallHeight) continue;
    for (let x = 2; x < width - 1; x += 3) {
      if (Math.abs(x - doorX) <= 1 && y === 3) continue;
      target.set(x, y, depth - 1, pane("minecraft:gray_stained_glass_pane"));
      target.set(x, y + 1, depth - 1, stairs(roofStairs, "south", "top"));
      target.set(x - 1, y, depth - 1, logY(timber));
      target.set(x + 1, y, depth - 1, logY(timber));
      if (flowerBoxes) {
        target.set(x, y - 1, depth, block(mod(x, 2) ? "minecraft:potted_fern" : "minecraft:flower_pot"));
      }
    }
    for (let z = 2; z < depth - 1; z += 3) {
      target.set(0, y, z, pane("minecraft:gray_stained_glass_pane"));
      target.set(width - 1, y, z, pane("minecraft:gray_stained_glass_pane"));
      target.set(0, y + 1, z, stairs(roofStairs, "east", "top"));
      target.set(width - 1, y + 1, z, stairs(roofStairs, "west", "top"));
    }
  }

  if (storeys >= 2) {
    target.fill(1, 5, 1, width - 2, 5, depth - 2, slab("minecraft:spruce_slab"));
    target.clear(doorX, 5, depth - 2);
    target.clear(doorX, 5, depth - 1);
    for (let step = 0; step < 3; step++) {
      target.set(width - 2, 2 + step, 1 + step, stairs("minecraft:spruce_stairs", "east"));
    }
  }
  if (storeys >= 3 && wallHeight >= 9) {
    target.fill(1, 8, 1, width - 2, 8, depth - 2, slab("minecraft:dark_oak_slab"));
    target.clear(doorX, 8, depth - 2);
    target.clear(doorX, 8, depth - 1);
  }

  const roofBase = wallHeight + 1;
  const roofSpan = ridgeAxis === "x" ? Math.floor(depth / 2) : Math.floor(width / 2);
  for (let layer = 0; layer <= roofSpan; layer++) {
    const y = roofBase + layer;
    if (ridgeAxis === "x") {
      const z1 = layer;
      const z2 = depth - 1 - layer;
      const inset = asymmetric && layer > 2 ? 1 : 0;
      for (let x = -1 + inset; x <= width - inset; x++) {
        if (layer === 0) {
          target.set(x, y, z1 - 1, stairs(roofStairs, "south"));
          target.set(x, y, z2 + 1, stairs(roofStairs, "north"));
        }
        target.set(x, y, z1, block(roof));
        target.set(x, y, z2, block(roof));
        if (z1 === z2) target.set(x, y + 1, z1, slab(roofSlab));
      }
      if (layer <= Math.floor(wallHeight / 2)) {
        const gableY = roofBase + layer;
        const start = Math.min(layer, Math.max(0, depth - 1 - layer));
        const end = Math.max(layer, depth - 1 - layer);
        target.fill(0, gableY, start + 1, 0, gableY, end - 1, block(wall));
        target.fill(width - 1, gableY, start + 1, width - 1, gableY, end - 1, block(wall));
      }
    } else {
      const x1 = layer;
      const x2 = width - 1 - layer;
      const inset = asymmetric && layer > 2 ? 1 : 0;
      for (let z = -1 + inset; z <= depth - inset; z++) {
        if (layer === 0) {
          target.set(x1 - 1, y, z, stairs(roofStairs, "east"));
          target.set(x2 + 1, y, z, stairs(roofStairs, "west"));
        }
        target.set(x1, y, z, block(roof));
        target.set(x2, y, z, block(roof));
        if (x1 === x2) target.set(x1, y + 1, z, slab(roofSlab));
      }
      if (layer <= Math.floor(wallHeight / 2)) {
        const gableY = roofBase + layer;
        const start = Math.min(layer, Math.max(0, width - 1 - layer));
        const end = Math.max(layer, width - 1 - layer);
        target.fill(start + 1, gableY, 0, end - 1, gableY, 0, block(wall));
        target.fill(start + 1, gableY, depth - 1, end - 1, gableY, depth - 1, block(wall));
      }
    }
  }

  if (jetty) {
    const jettyY = storeys >= 3 ? 7 : 4;
    target.fill(-1, jettyY, -1, width, jettyY, depth, slab("minecraft:dark_oak_slab"));
    for (let x = 1; x < width - 1; x += 3) {
      target.set(x, jettyY - 1, depth, stairs("minecraft:dark_oak_stairs", "north", "top"));
    }
  }

  if (courtyard) {
    target.fill(1, 1, 1, Math.max(2, width - 3), 1, Math.max(2, depth - 3), block("minecraft:coarse_dirt"));
    target.set(1, 2, 1, block("minecraft:water_cauldron"));
    target.set(2, 2, 1, block("minecraft:barrel"));
  }

  if (balcony) {
    target.fill(doorX - 2, 5, depth, doorX + 2, 5, depth + 1, slab("minecraft:dark_oak_slab"));
    for (let x = doorX - 2; x <= doorX + 2; x++) {
      target.set(x, 6, depth + 1, block("minecraft:dark_oak_fence"));
    }
    target.set(doorX - 2, 7, depth + 1, block("minecraft:lantern"));
  }

  for (let index = 0; index < dormers; index++) {
    const x = 2 + index * Math.max(3, Math.floor((width - 4) / Math.max(1, dormers)));
    const y = roofBase + 1;
    target.fill(x, y, depth - 3, x + 2, y + 2, depth - 2, block("minecraft:white_terracotta"));
    target.set(x + 1, y + 1, depth - 2, pane("minecraft:gray_stained_glass_pane"));
    target.fill(x - 1, y + 3, depth - 4, x + 3, y + 3, depth - 1, slab(roofSlab));
  }

  if (tower) {
    target.fill(width - 4, roofBase, 1, width - 2, roofBase + 5, 3, block(wall));
    target.fill(width - 4, roofBase + 6, 1, width - 2, roofBase + 6, 3, slab(roofSlab));
    target.set(width - 3, roofBase + 7, 2, block("minecraft:lantern"));
  }

  if (porch) {
    target.fill(0, 2, depth, width - 1, 2, depth + 1, slab("minecraft:dark_oak_slab"));
    target.set(0, 2, depth + 2, logY(log));
    target.set(width - 1, 2, depth + 2, logY(log));
    target.set(doorX, 3, depth + 2, block("minecraft:lantern"));
  }

  if (chimney) {
    target.fill(width - 2, 1, 1, width - 2, roofBase + 4, 1, block("minecraft:bricks"));
    target.set(width - 2, roofBase + 5, 1, block("minecraft:campfire"));
  }

  target.set(1, 1, 1, bed("red", "east", "foot"));
  target.set(2, 1, 1, bed("red", "east", "head"));
  target.set(Math.max(1, doorX - 1), 1, 1, block("minecraft:barrel"));
  target.set(Math.min(width - 2, doorX + 1), 1, 1, block("minecraft:chest"));
  target.set(doorX, 3, Math.max(1, depth - 4), block("minecraft:lantern"));
  target.set(1, 1, depth - 2, block("minecraft:hay_block"));
  target.set(Math.max(1, width - 3), 1, Math.max(1, depth - 3), block(trim));
  target.set(Math.max(1, width - 3), 2, Math.max(1, depth - 3), block("minecraft:flower_pot"));
  if (sideWing) {
    addSideWing(target, cfg);
  }
}

function addSideWing(target, cfg) {
  const {
    width, depth, wall, roofStairs, roofSlab, log, timber, plinth,
    ridgeAxis = "x"
  } = cfg;
  const x1 = width + 1;
  const x2 = width + 4;
  const z1 = Math.max(2, Math.floor(depth / 3));
  const z2 = Math.min(depth - 2, z1 + 7);
  const floor = cfg.floor ?? "minecraft:polished_andesite";

  target.fill(x1, 0, z1, x2, 0, z2, block(floor));
  target.fill(x1, 1, z1, x2, 2, z2, block(plinth));
  for (let y = 3; y <= 6; y++) {
    for (let x = x1; x <= x2; x++) {
      target.set(x, y, z1, block(y === 6 ? timber : wall));
      target.set(x, y, z2, block(y === 6 ? timber : wall));
    }
    for (let z = z1; z <= z2; z++) {
      target.set(x1, y, z, block(y === 6 ? timber : wall));
      target.set(x2, y, z, block(y === 6 ? timber : wall));
    }
  }
  for (const [x, z] of [[x1, z1], [x2, z1], [x1, z2], [x2, z2]]) {
    target.fill(x, 1, z, x, 6, z, logY(log));
  }
  target.clear(x2, 3, z2);
  target.clear(x2, 4, z2);
  target.set(x2, 3, z2, state("minecraft:dark_oak_door", {
    facing: "east", hinge: "right", half: "lower", open: "false", powered: "false"
  }));
  target.set(x2, 4, z2, state("minecraft:dark_oak_door", {
    facing: "east", hinge: "right", half: "upper", open: "false", powered: "false"
  }));
  target.set(x2 + 1, 1, z2, stairs("minecraft:stone_brick_stairs", "west"));
  for (let x = x1; x <= x2; x++) {
    target.set(x, 7, z1, block(roofSlab));
    target.set(x, 7, z2, block(roofSlab));
  }
  target.fill(x1, 6, z1 - 1, x2, 6, z2 + 1, block(timber));
  for (let layer = 0; layer <= 2; layer++) {
    const y = 7 + layer;
    target.fill(x1 + layer, y, z1 - 1 + layer, x2 - layer, y, z2 + 1 - layer,
      layer === 2 ? slab(roofSlab) : stairs(roofStairs, ridgeAxis === "x" ? "east" : "south"));
  }
  target.set(x2 - 1, 3, z1 - 1, block("minecraft:lantern"));
  target.set(x2 - 1, 1, z1 - 1, block("minecraft:barrel"));
}

function addCivicModule(target, cfg) {
  addHouseModule(target, { ...cfg, storeys: 2, dormers: cfg.dormers ?? 1 });
  const { width, depth, roofBase, kind } = cfg;
  if (kind === "smithy") {
    target.fill(1, 1, depth - 3, 3, 1, depth - 1, block("minecraft:blackstone"));
    target.set(2, 2, depth - 2, block("minecraft:anvil"));
    target.set(3, 2, depth - 2, block("minecraft:smithing_table"));
    target.fill(width - 2, 1, 1, width - 2, 10, 1, block("minecraft:bricks"));
  } else if (kind === "granary") {
    for (let y = 1; y <= 11; y++) {
      target.fill(width - 4, y, 1, width - 2, y, 3, block("minecraft:stripped_spruce_log"));
    }
    target.fill(width - 5, 1, 0, width - 1, 1, 4, block("minecraft:hay_block"));
    target.set(width - 3, 12, 2, block("minecraft:lantern"));
  } else if (kind === "chapel") {
    target.fill(Math.floor(width / 2) - 1, 1, 1, Math.floor(width / 2) + 1, 14, 3, block("minecraft:smooth_sandstone"));
    target.fill(Math.floor(width / 2) - 2, 15, 0, Math.floor(width / 2) + 2, 15, 4, slab("minecraft:smooth_sandstone_slab"));
    target.fill(Math.floor(width / 2), 16, 2, Math.floor(width / 2), 20, 2, block("minecraft:dark_oak_fence"));
  } else if (kind === "barracks") {
    target.fill(1, 1, 1, 3, 1, 2, block("minecraft:barrel"));
    target.fill(width - 3, 1, 1, width - 2, 1, 2, block("minecraft:chest"));
  } else if (kind === "warehouse") {
    target.fill(1, 1, 1, width - 2, 1, depth - 2, block("minecraft:barrel"));
    target.set(Math.floor(width / 2), 2, 1, block("minecraft:lantern"));
  } else if (kind === "inn") {
    target.fill(1, 1, 1, width - 2, 1, depth - 2, block("minecraft:spruce_planks"));
    target.set(2, 1, 2, block("minecraft:barrel"));
    target.set(width - 3, 1, 2, block("minecraft:barrel"));
  }
}

function addCanopyModule(target) {
  target.fill(0, 0, 0, 14, 0, 10, block("minecraft:smooth_stone"));
  for (const [x, z] of [[1, 1], [13, 1], [1, 9], [13, 9]]) {
    target.fill(x, 1, z, x, 4, z, logY("minecraft:stripped_dark_oak_log"));
  }
  target.fill(0, 5, 0, 14, 5, 10, slab("minecraft:dark_oak_slab"));
  for (let x = 0; x <= 14; x++) {
    target.set(x, 6, 0, stairs("minecraft:dark_oak_stairs", "south"));
    target.set(x, 6, 10, stairs("minecraft:dark_oak_stairs", "north"));
  }
  for (let z = 0; z <= 10; z++) {
    target.set(0, 6, z, stairs("minecraft:dark_oak_stairs", "east"));
    target.set(14, 6, z, stairs("minecraft:dark_oak_stairs", "west"));
  }
  for (let x = 2; x <= 12; x += 2) {
    target.set(x, 7, 5, block("minecraft:blue_wool"));
    target.set(x, 3, 5, block("minecraft:lantern"));
  }
  target.set(7, 1, 9, block("minecraft:barrel"));
  target.set(9, 1, 9, block("minecraft:chest"));
  target.set(3, 1, 8, block("minecraft:barrel"));
  target.set(11, 1, 8, block("minecraft:barrel"));
}

function addFountainModule(target) {
  target.fill(0, 0, 0, 12, 0, 12, block("minecraft:stone_bricks"));
  for (let x = 0; x < 13; x++) {
    for (let z = 0; z < 13; z++) {
      const distance = (x - 6) ** 2 + (z - 6) ** 2;
      if (distance >= 20 && distance <= 36) {
        target.set(x, 1, z,
          mod(x + z, 3) === 0
            ? block("minecraft:mossy_stone_brick_wall")
            : slab("minecraft:stone_brick_slab"));
      } else if (distance < 20) {
        target.set(x, 1, z, block("minecraft:water"));
      }
    }
  }
  target.fill(5, 1, 5, 7, 5, 7, block("minecraft:chiseled_stone_bricks"));
  target.fill(4, 6, 4, 8, 6, 8, slab("minecraft:stone_brick_slab"));
  target.set(6, 7, 6, block("minecraft:gold_block"));
  target.set(6, 8, 6, block("minecraft:lantern"));
  target.set(4, 6, 6, block("minecraft:stone_brick_wall"));
  target.set(8, 6, 6, block("minecraft:stone_brick_wall"));
}

function addStallModule(target, primary, secondary) {
  target.fill(0, 0, 0, 6, 0, 4, block("minecraft:spruce_planks"));
  for (const [x, z] of [[0, 0], [6, 0], [0, 4], [6, 4]]) {
    target.fill(x, 1, z, x, 3, z, logY("minecraft:dark_oak_log"));
  }
  for (let x = 0; x <= 6; x++) {
    for (let z = 0; z <= 4; z++) {
      target.set(x, 4, z, slab("minecraft:dark_oak_slab"));
      target.set(x, 5, z, block(mod(x + z, 2) === 0 ? primary : secondary));
    }
  }
  target.set(1, 1, 1, block("minecraft:barrel"));
  target.set(3, 1, 1, block("minecraft:cartography_table"));
  target.set(5, 1, 1, block("minecraft:barrel"));
  target.set(1, 2, 1, block("minecraft:hay_block"));
  target.set(5, 2, 1, block("minecraft:chest"));
  target.set(3, 1, 3, block("minecraft:lantern"));
  target.set(2, 1, 4, block("minecraft:red_carpet"));
  target.set(4, 1, 4, block("minecraft:yellow_carpet"));
}

const houses = [
  ["white_gable", 13, 11, 7, "minecraft:white_terracotta", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", { dormers: 1, balcony: false, ridgeAxis: "z", jetty: true, flowerBoxes: true, trim: "minecraft:andesite" }],
  ["brick_tower", 11, 13, 10, "minecraft:bricks", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", { dormers: 0, balcony: true, tower: true, chimney: true, storeys: 3, ridgeAxis: "x", jetty: true }],
  ["sandstone_longhouse", 17, 11, 7, "minecraft:smooth_sandstone", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:spruce_log", "minecraft:stripped_spruce_log", { dormers: 2, porch: true, ridgeAxis: "z", plinth: "minecraft:stone_bricks", sideWing: true }],
  ["blue_cottage", 13, 11, 6, "minecraft:light_blue_terracotta", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", { dormers: 1, courtyard: true, ridgeAxis: "x", flowerBoxes: true, plinth: "minecraft:mossy_cobblestone" }],
  ["timber_loft", 13, 13, 10, "minecraft:white_terracotta", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", { dormers: 1, balcony: true, storeys: 3, asymmetric: true, ridgeAxis: "z", jetty: true, flowerBoxes: true }],
  ["stone_keep", 11, 15, 11, "minecraft:stone_bricks", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", { dormers: 0, tower: true, chimney: true, asymmetric: true, ridgeAxis: "x", plinth: "minecraft:cobbled_deepslate" }],
  ["cherry_double_gable", 15, 11, 8, "minecraft:white_terracotta", "minecraft:cherry_planks", "minecraft:cherry_stairs", "minecraft:cherry_slab", "minecraft:dark_oak_log", "minecraft:cherry_wood", { dormers: 2, balcony: true, ridgeAxis: "z", jetty: true, flowerBoxes: true, trim: "minecraft:bricks" }],
  ["courtyard_house", 15, 13, 7, "minecraft:bricks", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", { courtyard: true, porch: true, ridgeAxis: "x", plinth: "minecraft:andesite", sideWing: true }],
  ["tall_painted_house", 11, 15, 11, "minecraft:light_blue_terracotta", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", { dormers: 1, balcony: true, tower: true, storeys: 3, ridgeAxis: "z", jetty: true }],
  ["farm_cottage", 17, 11, 6, "minecraft:spruce_planks", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:spruce_log", { porch: true, courtyard: true, ridgeAxis: "x", plinth: "minecraft:stone_bricks", flowerBoxes: true }],
  ["weaver_house", 11, 13, 9, "minecraft:white_terracotta", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", { balcony: true, dormers: 1, storeys: 3, ridgeAxis: "z", jetty: true, flowerBoxes: true }],
  ["sunset_manor", 17, 13, 9, "minecraft:smooth_sandstone", "minecraft:cherry_planks", "minecraft:cherry_stairs", "minecraft:cherry_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", { dormers: 2, balcony: true, chimney: true, courtyard: true, storeys: 3, ridgeAxis: "x", plinth: "minecraft:stone_bricks", sideWing: true }]
];

const civics = [
  ["smithy", 17, 13, 8, "minecraft:stone_bricks", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", "smithy"],
  ["inn", 19, 15, 11, "minecraft:white_terracotta", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", "inn"],
  ["granary", 17, 13, 10, "minecraft:spruce_planks", "minecraft:spruce_planks", "minecraft:spruce_stairs", "minecraft:spruce_slab", "minecraft:spruce_log", "minecraft:stripped_spruce_log", "granary"],
  ["chapel", 15, 19, 12, "minecraft:smooth_sandstone", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:smooth_sandstone", "chapel"],
  ["barracks", 19, 15, 9, "minecraft:deepslate_bricks", "minecraft:deepslate_tiles", "minecraft:deepslate_tile_stairs", "minecraft:deepslate_tile_slab", "minecraft:dark_oak_log", "minecraft:stripped_dark_oak_log", "barracks"],
  ["warehouse", 19, 15, 8, "minecraft:bricks", "minecraft:dark_oak_planks", "minecraft:dark_oak_stairs", "minecraft:dark_oak_slab", "minecraft:dark_oak_log", "minecraft:dark_oak_log", "warehouse"]
];

function fromRow(row, civic = false) {
  const [name, width, depth, wallHeight, wall, roof, roofStairs, roofSlab, log, timber, extra] = row;
  const cfg = {
    width, depth, wallHeight, wall, roof, roofStairs, roofSlab, log, timber,
    floor: "minecraft:polished_andesite",
    plinthSlab: "minecraft:stone_brick_slab"
  };
  if (civic) {
    cfg.kind = extra;
    cfg.ridgeAxis = extra === "chapel" ? "z" : "x";
    cfg.jetty = extra === "inn";
    cfg.dormers = extra === "chapel" ? 0 : 2;
    cfg.tower = extra === "chapel" || extra === "inn";
    cfg.chimney = extra !== "warehouse";
    cfg.flowerBoxes = extra === "inn" || extra === "barracks";
    cfg.plinth = extra === "barracks" ? "minecraft:cobbled_deepslate" : "minecraft:cobblestone";
    cfg.sideWing = extra === "inn" || extra === "chapel" || extra === "warehouse";
    return { name, cfg };
  }
  return { name, cfg: { ...cfg, ...extra } };
}

function writeU16(value) {
  const buffer = Buffer.alloc(2);
  buffer.writeUInt16BE(value);
  return buffer;
}

function writeI32(value) {
  const buffer = Buffer.alloc(4);
  buffer.writeInt32BE(value);
  return buffer;
}

function stringTag(value) {
  const content = Buffer.from(value, "utf8");
  return Buffer.concat([writeU16(content.length), content]);
}

function namedTag(type, name, payload) {
  return Buffer.concat([Buffer.from([type]), stringTag(name), payload]);
}

function compoundPayload(entries) {
  return Buffer.concat([...entries, Buffer.from([0])]);
}

function compoundTag(name, entries) {
  return namedTag(10, name, compoundPayload(entries));
}

function listTag(type, name, payloads) {
  return namedTag(9, name, Buffer.concat([Buffer.from([type]), writeI32(payloads.length), ...payloads]));
}

function intTag(name, value) {
  return namedTag(3, name, writeI32(value));
}

function stringNamedTag(name, value) {
  return namedTag(8, name, stringTag(value));
}

function listIntTag(name, values) {
  return listTag(3, name, values.map(value => writeI32(value)));
}

function structureNbt(structure) {
  const blocks = Array.from(structure.blocks, ([position, blockState]) => {
    const { name, properties } = parseKey(blockState);
    const replacement = resourceReplacements[name];
    if (!replacement) return [position, blockState];
    const replacementProperties = replacement === "minecraft:grindstone" && properties.facing
      ? { facing: properties.facing } : {};
    return [position, keyOf(state(replacement, replacementProperties))];
  });
  const palette = [...new Set(blocks.map(([, blockState]) => blockState))].sort();
  const paletteIndex = new Map(palette.map((value, index) => [value, index]));
  const paletteTags = palette.map(key => {
    const { name, properties } = parseKey(key);
    const entries = [stringNamedTag("id", name)];
    if (Object.keys(properties).length) {
      entries.push(compoundTag("properties", Object.entries(properties)
        .sort(([a], [b]) => a.localeCompare(b))
        .map(([k, v]) => stringNamedTag(k, v))));
    }
    return compoundPayload(entries);
  });
  const blockTags = blocks
    .sort(([a], [b]) => a.localeCompare(b, undefined, { numeric: true }))
    .map(([key, blockState]) => {
      const [x, y, z] = key.split(",").map(Number);
      return compoundPayload([
        listIntTag("pos", [x, y, z]),
        intTag("state", paletteIndex.get(blockState))
      ]);
    });
  const rootCompound = compoundTag("", [
    intTag("DataVersion", DATA_VERSION),
    listIntTag("size", [structure.width, structure.maxY + 1, structure.depth]),
    listTag(10, "palette", paletteTags),
    listTag(10, "blocks", blockTags),
    listTag(10, "entities", [])
  ]);
  return gzipSync(rootCompound, { level: 9 });
}

function emit(path, structure) {
  const file = join(output, path);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, structureNbt(structure));
  console.log(`${path}: ${structure.blocks.size} blocks`);
}

for (const row of houses) {
  const { name, cfg } = fromRow(row);
  const wingWidth = cfg.sideWing ? 5 : 0;
  const structure = new Structure(name, cfg.width + 2 + wingWidth, cfg.depth + 4, 1, 1);
  addHouseModule(structure, { ...cfg, width: cfg.width, depth: cfg.depth });
  emit(`house/${name}.nbt`, structure);
}

for (const row of civics) {
  const { name, cfg } = fromRow(row, true);
  const wingWidth = cfg.sideWing ? 5 : 0;
  const structure = new Structure(name, cfg.width + 2 + wingWidth, cfg.depth + 5, 1, 1);
  addCivicModule(structure, { ...cfg, width: cfg.width, depth: cfg.depth });
  emit(`civic/${name}.nbt`, structure);
}

{
  const structure = new Structure("canopy", 15, 11);
  addCanopyModule(structure);
  emit("market/canopy.nbt", structure);
}
{
  const structure = new Structure("fountain", 13, 13);
  addFountainModule(structure);
  emit("market/fountain.nbt", structure);
}
for (const [name, primary, secondary] of [
  ["stall_red", "minecraft:red_carpet", "minecraft:white_carpet"],
  ["stall_yellow", "minecraft:yellow_carpet", "minecraft:brown_carpet"],
  ["stall_blue", "minecraft:blue_carpet", "minecraft:light_blue_carpet"],
  ["stall_green", "minecraft:green_carpet", "minecraft:orange_carpet"]
]) {
  const structure = new Structure(name, 7, 5);
  addStallModule(structure, primary, secondary);
  emit(`market/${name}.nbt`, structure);
}
