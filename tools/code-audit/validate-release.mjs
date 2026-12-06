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

const town = readFileSync(join(javaRoot, "TownMarketTownBuilder.java"), "utf8");
const loader = readFileSync(join(javaRoot, "TownNpcLoader.java"), "utf8");
const main = readFileSync(join(javaRoot, "TownMarketMod.java"), "utf8");
const commands = readFileSync(join(javaRoot, "VillageMarketCommands.java"), "utf8");
const policy = readFileSync(join(javaRoot, "MarketPolicy.java"), "utf8");
const allJava = walk(javaRoot, ".java")
  .map(file => readFileSync(file, "utf8"))
  .join("\n");

if (!town.includes("{-14, -45}, {14, -45}, {-45, -14}, {45, -14}")) {
  fail("Expected authored symmetric residence lots");
}
if (!town.includes('"城墙巡逻"')) {
  fail("Wall patrol guard role is missing");
}
if (!town.includes("for (int guard = 0; guard < 4; guard++)")) {
  fail("Wall guard role allocation is missing");
}
if (!loader.includes("int budget = 5")) {
  fail("NPC batch budget must remain hard-capped at five");
}
if (!loader.includes("center.cursor = (center.cursor + 1) % center.tasks.size()")) {
  fail("NPC queue cursor is missing");
}
for (const marker of [
  "city.flatSite = true",
  "private boolean flatSite",
  "positions.add(floor.offset(x, 8, z))",
  "resident.entityTags().contains(task.tag())",
  "guard.entityTags().contains(task.tag())",
  "vendor.addTag(task.tag())",
  "resident.setPermanentlyInvulnerable(true)"
]) {
  if (![town, loader, readFileSync(join(javaRoot, "TownResident.java"), "utf8")]
      .join("\n")
      .includes(marker)) {
    fail(`Town integrity invariant missing: ${marker}`);
  }
}
if (town.includes("buildAdaptiveMoatAndBridges(city);")) {
  fail("The legacy terrain-cutting moat was reintroduced");
}
if (town.includes("fillVacantLots(city, random);")) {
  fail("Procedural vacant-lot clutter was reintroduced");
}
for (const marker of [
  "TELEPORT_LOAD_RADIUS = 8",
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
if (commands.includes('literal("rebuild")')) {
  fail("Manual town construction command was reintroduced");
}
if (allJava.includes("FMLPaths.CONFIGDIR")) {
  fail("Gameplay code still reads the instance-wide config directory");
}
for (const marker of [
  "getWorldPath(LevelResource.ROOT)",
  'resolve("data")',
  'resolve("townmarket910")',
  'resolve("config")'
]) {
  if (!main.includes(marker)) {
    fail(`World-scoped data path invariant missing: ${marker}`);
  }
}
const residents = readdirSync(join(
  resources, "assets", "townmarket910", "textures", "entity", "resident"
)).filter(name => name.endsWith(".png"));
if (residents.length < 16) {
  fail(`Expected at least 16 resident skins, found ${residents.length}`);
}
const skinProfiles = JSON.parse(readFileSync(join(
  resources, "assets", "townmarket910", "npc_skins", "profiles.json"
), "utf8"));
for (const profile of [...skinProfiles.profiles, ...skinProfiles.special_profiles]) {
  for (const [folder, field] of [
    ["base", "skin_type"],
    ["hair", "hair_style"],
    ["outfit", "outfit_type"],
    ["accessory", "accessory"]
  ]) {
    const path = join(
      resources,
      "assets",
      "townmarket910",
      "textures",
      "entity",
      "resident",
      folder,
      `${profile[field]}.png`
    );
    try {
      statSync(path);
    } catch {
      fail(`Missing NPC appearance layer: ${folder}/${profile[field]}.png`);
    }
  }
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
console.log(`Release audit passed: ${blocks.length} functional/vanilla-backed blocks, no animated town materials`);
