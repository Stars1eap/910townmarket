import { readFileSync, readdirSync, statSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { gunzipSync } from "node:zlib";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..", "..");
const templates = join(
  root,
  "neoforge",
  "src",
  "main",
  "resources",
  "data",
  "townmarket910",
  "structure"
);
const failures = [];
const resourceReplacements = JSON.parse(readFileSync(join(
  root, "tools", "structure-gen", "building-material-replacements.json"
), "utf8"));

class Reader {
  constructor(buffer) {
    this.buffer = buffer;
    this.offset = 0;
  }

  byte() {
    return this.buffer.readUInt8(this.offset++);
  }

  short() {
    const value = this.buffer.readUInt16BE(this.offset);
    this.offset += 2;
    return value;
  }

  int() {
    const value = this.buffer.readInt32BE(this.offset);
    this.offset += 4;
    return value;
  }

  text() {
    const length = this.short();
    const value = this.buffer.toString("utf8", this.offset, this.offset + length);
    this.offset += length;
    return value;
  }

  payload(type) {
    switch (type) {
      case 1: return this.byte();
      case 2: {
        const value = this.buffer.readInt16BE(this.offset);
        this.offset += 2;
        return value;
      }
      case 3: return this.int();
      case 4: {
        const value = this.buffer.readBigInt64BE(this.offset);
        this.offset += 8;
        return value;
      }
      case 5: {
        const value = this.buffer.readFloatBE(this.offset);
        this.offset += 4;
        return value;
      }
      case 6: {
        const value = this.buffer.readDoubleBE(this.offset);
        this.offset += 8;
        return value;
      }
      case 7: {
        const length = this.int();
        this.offset += length;
        return null;
      }
      case 8: return this.text();
      case 9: {
        const childType = this.byte();
        const length = this.int();
        const values = [];
        for (let index = 0; index < length; index++) {
          values.push(this.payload(childType));
        }
        return values;
      }
      case 10: {
        const value = {};
        while (true) {
          const childType = this.byte();
          if (childType === 0) break;
          const name = this.text();
          value[name] = this.payload(childType);
        }
        return value;
      }
      case 11: {
        const length = this.int();
        const values = [];
        for (let index = 0; index < length; index++) values.push(this.int());
        return values;
      }
      case 12: {
        const length = this.int();
        const values = [];
        for (let index = 0; index < length; index++) values.push(this.int());
        return values;
      }
      default:
        throw new Error(`Unsupported NBT tag type ${type}`);
    }
  }
}

function walk(directory, result = []) {
  for (const name of readdirSync(directory)) {
    const path = join(directory, name);
    if (statSync(path).isDirectory()) walk(path, result);
    else if (name.endsWith(".nbt")) result.push(path);
  }
  return result;
}

const files = walk(templates);
const importedManifestPath = join(
  root,
  "tools",
  "structure-gen",
  "imported-litematic-manifest.json"
);
let importedManifest = [];
try {
  importedManifest = JSON.parse(readFileSync(importedManifestPath, "utf8"));
} catch (error) {
  failures.push(`Invalid imported structure manifest: ${error.message}`);
}
// The converter also derives a gate-matched watchtower from the source tower.
const expectedImports = new Set(["matched_watchtower.nbt", "oak_wall_watchtower.nbt"]);
for (const { converted } of importedManifest) {
  if (typeof converted !== "string" || !/^[a-z0-9_]+\.nbt$/.test(converted)) {
    failures.push(`Invalid converted template name: ${converted}`);
  } else if (expectedImports.has(converted)) {
    failures.push(`Duplicate imported template: ${converted}`);
  } else {
    expectedImports.add(converted);
  }
}
const importedFiles = files.filter(file => dirname(file) === join(templates, "imported"));
for (const file of importedFiles) {
  const name = file.slice(dirname(file).length + 1);
  if (!expectedImports.delete(name)) failures.push(`Unlisted imported template: ${name}`);
}
for (const name of expectedImports) failures.push(`Missing imported template: ${name}`);
const authoredCount = files.length - importedFiles.length;
if (authoredCount !== 24) failures.push(`Expected 24 authored templates, found ${authoredCount}`);

const builderSource = readFileSync(join(root, "neoforge", "src", "main", "java", "com", "starsleap", "townmarket",
  "TownMarketTownBuilder.java"), "utf8");
const fixtureSection = builderSource.split("private static void furnishTownInterior(")[1].split("private static void fixture(")[0];
const fixtures = new Map([...fixtureSection.matchAll(/case "([^"]+)" -> \{([^}]+)\}/g)].map(([, name, body]) => [
  `imported/${name}.nbt`, [...body.matchAll(/fixture\(city, anchor, size, rotation, (\d+), (\d+), (\d+), Blocks\.\w+, (true|false)\);/g)]
    .map(([, x, y, z, light]) => [Number(x), Number(y), Number(z), light === "true"])
]));

for (const file of files) {
  try {
    const relative = file.slice(templates.length + 1).replaceAll("\\", "/");
    const reader = new Reader(gunzipSync(readFileSync(file)));
    const type = reader.byte();
    if (type !== 10) throw new Error(`Root tag is ${type}, expected compound`);
    reader.text();
    const root = reader.payload(10);
    if (root.DataVersion !== 5023) throw new Error("DataVersion is not 5023");
    if (!Array.isArray(root.size) || root.size.length !== 3) {
      throw new Error("Invalid size tag");
    }
    const [width, height, depth] = root.size;
    if (width <= 0 || height <= 0 || depth <= 0) throw new Error("Non-positive size");
    if (!Array.isArray(root.palette) || root.palette.length === 0) {
      throw new Error("Palette is empty");
    }
    if (!Array.isArray(root.blocks) || root.blocks.length === 0) {
      throw new Error("Template contains no blocks");
    }
    if (root.palette.some(entry => !entry.id || entry.Name || entry.Properties)) {
      throw new Error("Palette entries must use the Minecraft 26.3 id/properties keys");
    }
    const paletteNames = root.palette.map(entry => entry.id);
    const interior = fixtures.get(relative);
    if (interior) {
      const placed = new Map(root.blocks.map(entry => [String(entry.pos), paletteNames[entry.state]]));
      const empty = name => !name || /:(?:air|cave_air|structure_void)$/.test(name);
      for (const [x, y, z, light] of interior) {
        const support = interior.some(([i, j, k]) => i === x && j === y - 1 && k === z)
          || !empty(placed.get(`${x},${y - 1},${z}`));
        if (!support || !empty(placed.get(`${x},${y},${z}`))
          || (light && !empty(placed.get(`${x},${y + 1},${z}`)))) {
          throw new Error(`Interior fixture lacks support or would overwrite the template at ${x},${y},${z}`);
        }
      }
      fixtures.delete(relative);
    }
    const resources = paletteNames.filter(name => Object.hasOwn(resourceReplacements, name));
    if (resources.length) {
      throw new Error(`Template contains building resources: ${[...new Set(resources)].join(", ")}`);
    }
    if (!Array.isArray(root.entities) || root.entities.length) {
      throw new Error("Template must not contain entities");
    }
    if (relative.startsWith("imported/")) {
      const nonVanilla = paletteNames.filter(
        name => typeof name !== "string" || !name.startsWith("minecraft:")
      );
      if (nonVanilla.length) {
        throw new Error(
          `Imported structure needs non-vanilla blocks: ${nonVanilla.join(", ")}`
        );
      }
    }
    if (relative.startsWith("house/") || relative.startsWith("civic/")) {
      if (root.blocks.length < 1000) {
        throw new Error(`Authored building is too sparse: ${root.blocks.length} blocks`);
      }
      for (const forbidden of [
        "minecraft:smooth_quartz",
        "minecraft:white_concrete",
        "minecraft:white_concrete_powder"
      ]) {
        if (paletteNames.includes(forbidden)) {
          throw new Error(`Forbidden oversized pale material: ${forbidden}`);
        }
      }
      if (!paletteNames.some(name => [
        "minecraft:cobblestone",
        "minecraft:mossy_cobblestone",
        "minecraft:cobbled_deepslate",
        "minecraft:stone_bricks"
      ].includes(name))) {
        throw new Error("Building is missing an authored stone plinth");
      }
      if (!paletteNames.some(name => name.endsWith("_door"))) {
        throw new Error("Building is missing a door");
      }
    }
    const seen = new Set();
    for (const entry of root.blocks) {
      if (Object.hasOwn(entry, "nbt")) {
        throw new Error(`Template contains block-entity data at ${entry.pos}`);
      }
      if (!Array.isArray(entry.pos) || entry.pos.length !== 3) {
        throw new Error("Invalid block position");
      }
      const [x, y, z] = entry.pos;
      if (x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= depth) {
        throw new Error(`Out-of-bounds block ${x},${y},${z}`);
      }
      if (!Number.isInteger(entry.state) || entry.state < 0 || entry.state >= root.palette.length) {
        throw new Error("Invalid palette index");
      }
      const position = `${x},${y},${z}`;
      if (seen.has(position)) throw new Error(`Duplicate block ${position}`);
      seen.add(position);
    }
  } catch (error) {
    failures.push(`${file}: ${error.stack ?? error.message}`);
  }
}

for (const path of fixtures.keys()) failures.push(`Missing template for furniture audit: ${path}`);

if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
console.log(`Structure audit passed: ${files.length} NBT templates`);
