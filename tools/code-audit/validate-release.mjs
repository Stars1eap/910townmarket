import { readFileSync, readdirSync, statSync } from "node:fs";
import { join, resolve } from "node:path";

const root = resolve(new URL("../..", import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1"));
const resources = join(root, "neoforge", "src", "main", "resources");
const javaRoot = join(root, "neoforge", "src", "main", "java", "com", "starsleap", "townmarket");
const failures = [];

function fail(message) {
  failures.push(message);
}

function walk(directory, suffix, result = []) {
  for (const name of readdirSync(directory)) {
    const path = join(directory, name);
    if (statSync(path).isDirectory()) {
      walk(path, suffix, result);
    } else if (name.endsWith(suffix)) {
      result.push(path);
    }
  }
  return result;
}

for (const file of walk(resources, ".json")) {
  try {
    JSON.parse(readFileSync(file, "utf8"));
  } catch (error) {
    fail(`Invalid JSON: ${file}: ${error.message}`);
  }
}

const blocks = readdirSync(join(resources, "assets", "townmarket910", "blockstates"))
  .filter(name => name.startsWith("market_") && name.endsWith(".json"))
  .map(name => name.slice(0, -5));
for (const block of blocks) {
  for (const path of [
    `assets/townmarket910/blockstates/${block}.json`,
    `assets/townmarket910/items/${block}.json`,
    `data/townmarket910/loot_table/blocks/${block}.json`,
    `data/townmarket910/recipe/${block}.json`
  ]) {
    try {
      statSync(join(resources, path));
    } catch {
      fail(`Missing block resource: ${path}`);
    }
  }
}

const animated = [
  "market_plaster", "market_brick", "market_wall", "market_roof_blue",
  "market_roof_black", "market_road", "market_awning_blue",
  "market_awning_gold", "market_wood_frame", "market_floor",
  "market_grate", "market_planter", "market_bookshelf", "market_storage",
  "market_gold_trim"
];
for (const name of animated) {
  const png = readFileSync(join(
    resources, "assets", "townmarket910", "textures", "block", `${name}.png`
  ));
  if (png.toString("ascii", 1, 4) !== "PNG") {
    fail(`Not a PNG: ${name}`);
    continue;
  }
  const width = png.readUInt32BE(16);
  const height = png.readUInt32BE(20);
  if (width !== 32 || height !== 256) {
    fail(`Expected 32x256 animated texture, got ${width}x${height}: ${name}`);
  }
  const meta = JSON.parse(readFileSync(join(
    resources, "assets", "townmarket910", "textures", "block", `${name}.png.mcmeta`
  ), "utf8"));
  if (!meta.animation) {
    fail(`Missing animation metadata: ${name}`);
  }
}

const town = readFileSync(join(javaRoot, "MarketOutpostBuilder.java"), "utf8");
const loader = readFileSync(join(javaRoot, "TownNpcLoader.java"), "utf8");
const main = readFileSync(join(javaRoot, "TownMarketMod.java"), "utf8");
const commands = readFileSync(join(javaRoot, "VillageMarketCommands.java"), "utf8");
const policy = readFileSync(join(javaRoot, "MarketPolicy.java"), "utf8");

if (!town.includes("new int[]{-44, -32, -20, -8, 8, 32, 44}")) {
  fail("Expected 22 authored residences");
}
if ((town.match(/"市场守卫"/g) ?? []).length < 20) {
  fail("Central market guard roles were not expanded");
}
const guardRolesStart = town.indexOf("static List<String> guardRoles()");
const guardPositionsStart = town.indexOf("static List<BlockPos> guardPositions", guardRolesStart);
const guardRoles = town.slice(guardRolesStart, guardPositionsStart);
const specialRoleStart = guardRoles.indexOf("roles.addAll(List.of(");
const specialRoleEnd = guardRoles.indexOf("));", specialRoleStart);
const specialRoleCount = (guardRoles.slice(specialRoleStart, specialRoleEnd)
  .match(/"[^"]+"/g) ?? []).length;
const specialPositionStart = town.indexOf("positions.addAll(List.of(", guardPositionsStart);
const specialPositionEnd = town.indexOf("));", specialPositionStart);
const specialPositionCount = (town.slice(specialPositionStart, specialPositionEnd)
  .match(/floor\.offset\(/g) ?? []).length;
if (40 + specialRoleCount !== 40 + specialPositionCount) {
  fail(`Guard role/position mismatch: ${40 + specialRoleCount} roles, ${40 + specialPositionCount} positions`);
}
if (!loader.includes("int budget = 5")) {
  fail("NPC batch budget must remain hard-capped at five");
}
if (!loader.includes("center.cursor = (center.cursor + 1) % center.tasks.size()")) {
  fail("NPC queue cursor is missing");
}
for (const marker of [
  "LOAD_RADIUS = 1",
  "NO_LEGACY_IMPORT",
  "NpcAiThrottle.canRepath",
  "hasSpawnRoom",
  "dialogueNodes",
  "special_quest_giver",
  "isCraftedMaterialDerivative"
]) {
  const all = [town, loader, main, commands, policy,
    readFileSync(join(javaRoot, "TeamStore.java"), "utf8"),
    readFileSync(join(javaRoot, "TownResident.java"), "utf8")].join("\n");
  if (marker === "NO_LEGACY_IMPORT") {
    if (main.includes("teams-legacy-imported") || main.includes("legacyTeamFile")) {
      fail("Legacy cross-world team import still exists");
    }
  } else if (!all.includes(marker)) {
    fail(`Release invariant missing: ${marker}`);
  }
}
if (commands.includes("backfillNow(") || commands.includes("placeAtPlayer(")) {
  fail("Removed old-save backfill/runtime construction was reintroduced");
}
const residents = readdirSync(join(
  resources, "assets", "townmarket910", "textures", "entity", "resident"
)).filter(name => name.endsWith(".png"));
if (residents.length < 16) {
  fail(`Expected at least 16 resident skins, found ${residents.length}`);
}
for (const derivative of [
  "bone_meal", "blaze_powder", "magma_cream", "ender_eye", "paper"
]) {
  if (!policy.includes(`path.equals("${derivative}")`)) {
    fail(`Crafted derivative remains sellable: ${derivative}`);
  }
}

if (failures.length > 0) {
  console.error(failures.join("\n"));
  process.exit(1);
}
console.log(`Release audit passed: ${blocks.length} town blocks, ${animated.length} animated 32px textures`);
