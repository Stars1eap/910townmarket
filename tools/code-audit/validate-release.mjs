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
  .filter(name => name.endsWith(".json"))
  .map(name => name.slice(0, -5));
const questRewards = new Set(["north_gate_lantern"]);
for (const reward of questRewards) {
  if (!blocks.includes(reward)) fail(`Missing quest reward block: ${reward}`);
  for (const resource of [
    `models/block/${reward}.json`, `models/block/${reward}_hanging.json`, `models/item/${reward}.json`,
    `textures/block/${reward}.png`, `textures/item/${reward}.png`
  ]) {
    try {
      statSync(join(resources, "assets/townmarket910", resource));
    } catch {
      fail(`Missing quest reward resource: ${resource}`);
    }
  }
}
for (const block of blocks) {
  for (const path of [
    `assets/townmarket910/blockstates/${block}.json`,
    `assets/townmarket910/items/${block}.json`,
    `data/townmarket910/loot_table/blocks/${block}.json`,
    ...(questRewards.has(block) ? [] : [`data/townmarket910/recipe/${block}.json`])
  ]) {
    try {
      statSync(join(resources, path));
    } catch {
      fail(`Missing block resource: ${path}`);
    }
  }
}

for (const path of [
  "assets/townmarket910/models/block/town_notice_board.json",
  "assets/townmarket910/textures/block/town_notice_board.png",
  "assets/townmarket910/models/block/town_notice_header_1.json",
  "assets/townmarket910/textures/block/town_notice_header_1.png",
  "assets/townmarket910/models/block/town_notice_header_2.json",
  "assets/townmarket910/textures/block/town_notice_header_2.png",
  "assets/townmarket910/models/block/town_notice_header_3.json",
  "assets/townmarket910/textures/block/town_notice_header_3.png",
  "assets/townmarket910/items/town_journal.json",
  "assets/townmarket910/models/item/town_journal.json",
  "assets/townmarket910/textures/item/town_journal.png",
  "data/townmarket910/recipe/town_journal.json"
]) {
  try {
    statSync(join(resources, path));
  } catch {
    fail(`Missing town journal or notice board resource: ${path}`);
  }
}

const town = readFileSync(join(javaRoot, "TownMarketTownBuilder.java"), "utf8");
const loader = readFileSync(join(javaRoot, "TownNpcLoader.java"), "utf8");
const population = readFileSync(join(javaRoot, "TownPopulation.java"), "utf8");
const main = readFileSync(join(javaRoot, "TownMarketMod.java"), "utf8");
const commands = readFileSync(join(javaRoot, "VillageMarketCommands.java"), "utf8");
const policy = readFileSync(join(javaRoot, "MarketPolicy.java"), "utf8");
const allJava = walk(javaRoot, ".java")
  .map(file => readFileSync(file, "utf8"))
  .join("\n");

if (!town.includes("buildDistrictCenter(city)") || !town.includes("buildDistrictOutskirts(city, random)")) {
  fail("Expanded towns must generate a market district and outlying lots");
}
if (!town.includes('"城墙巡逻"') || !town.includes('npcRoute("wall:" + index')) {
  fail("Wall patrols must use authored routes on the wall deck");
}
if (!town.includes('templateId("imported/watchtower_cottage")')
    || !town.includes("place(WATCHTOWER_COTTAGE")) {
  fail("Expanded wall towers must place the imported watchtower cottage");
}
if (!town.includes("buildOrganicWall(city)")) {
  fail("Curved organic city wall is missing");
}
if (town.includes("paveRingRoad")
    || town.includes("buildSecondaryRoadNetwork")) {
  fail("Legacy ring/grid road generation was reintroduced");
}
for (const organic of [
  "growRoadBranch",
  "placeOrganicBuildings",
  "placeConnectorProp",
  "getExistingBuildings"
]) {
  if (!town.includes(organic)) {
    fail(`Organic generation invariant is missing: ${organic}`);
  }
}
if (!town.includes("buildMainGatehouse(city, northGateZ())")
    || !town.includes("buildMainGatehouse(city, southGateZ())")) {
  fail("Expected exactly two north/south gatehouses");
}
if (!town.includes("boolean reverseColumns = faceZ == cz - halfDepth")) {
  fail("Gate crests must use the explicit north/south viewing orientation");
}
if (!town.includes("reserveRadius = terrain != null && terrain.adaptiveLayout() ? terrain.extent()")
    || !town.includes(": MarketTownHeightGrid.LANDSCAPE_EXTENT")
    || !town.includes("reserved = new boolean[reserveRadius * 2 + 1][reserveRadius * 2 + 1]")
    || !town.includes("roadMask = new boolean[reserveRadius * 2 + 1][reserveRadius * 2 + 1]")) {
  fail("Road and building masks must cover the selected adaptive extent without resizing existing layouts");
}
for (const imported of [
  'templateId(\"imported/trading_hall\")',
  'imported(\"medieval_grand_warehouse\"',
  'imported(\"grand_medieval_tavern\"',
  'imported(\"cherry_pond\"',
  'imported(\"airship_station_tower\"'
]) {
  if (!town.includes(imported)) {
    fail(`Imported main-city building is missing: ${imported}`);
  }
}
if (!loader.includes("int budget = 5")) {
  fail("NPC batch budget must remain hard-capped at five");
}
if (!loader.includes("center.cursor = (center.cursor + 1) % center.tasks.size()")) {
  fail("NPC queue cursor is missing");
}
for (const marker of [
  "city.flatSite = false",
  "private boolean flatSite",
  "wallRadiusAt(radians)",
  "population.occupied(level, task.tag())",
  "population.remember(task.tag(), entity)",
  "vendor.addTag(task.tag())",
  "resident.setPermanentlyInvulnerable(true)",
  '"npc_posts"',
  "level.areEntitiesLoaded(assignment.chunk())"
]) {
  if (![town, loader, population, readFileSync(join(javaRoot, "TownResident.java"), "utf8")]
      .join("\n")
      .includes(marker)) {
    fail(`Town integrity invariant missing: ${marker}`);
  }
}
const worldgenPiece = readFileSync(
  join(javaRoot, "MarketOutpostPiece.java"),
  "utf8"
);
const worldgenStructure = readFileSync(
  join(javaRoot, "MarketOutpostStructure.java"),
  "utf8"
);
const townPlan = readFileSync(join(javaRoot, "TownGenerationPlan.java"), "utf8");
if (!worldgenStructure.includes("BiomeTags.IS_OCEAN") || !worldgenPiece.includes('"Harbor"')
    || !town.includes("buildHarbor(city)")) {
  fail("Harbors must use coastal biome detection and persist their selected location");
}
const townPlacement = readFileSync(join(javaRoot, "MarketTownPlacement.java"), "utf8");
if (!worldgenPiece.includes("placeChunk(world, chunkPos, chunkBounds)")
    || !townPlan.includes("chunks.get(chunk.pack())")
    || !townPlan.includes("Math.min(x2, bounds.maxX())")
    || !townPlan.includes("MarketBanners.applyPatterns")) {
  fail("Town generation must run through bounded structure pieces");
}
if (!worldgenStructure.includes("MarketTownPlacement.tileBounds")
    || !townPlacement.includes("TILE_CHUNKS = 8")
    || !worldgenStructure.includes("Heightmap.Types.OCEAN_FLOOR_WG")
    || !worldgenStructure.includes("MarketTownHeightGrid")) {
  fail("Town starts must tile the site and share surface and seabed data");
}
if (worldgenPiece.includes("MarketOutpostDecorations.enqueueGeneration")) {
  fail("Worldgen must not launch the old whole-city background materializer");
}
if (town.includes("buildAdaptiveMoatAndBridges(city);")) {
  fail("The legacy terrain-cutting moat was reintroduced");
}
if (town.includes("fillVacantLots(city, random);")) {
  fail("Procedural vacant-lot clutter was reintroduced");
}
for (const marker of [
  "NO_LEGACY_IMPORT",
  "NpcAiThrottle.canRepath",
  "hasSpawnRoom",
  "dialogueNodes",
  "special_quest_giver",
  "isCraftedMaterialDerivative",
  "npcServiceDays",
  "TownNpcServices.use"
]) {
  const all = [town, loader, main, commands, policy,
    readFileSync(join(javaRoot, "TeamStore.java"), "utf8"),
    readFileSync(join(javaRoot, "TownResident.java"), "utf8"),
    allJava].join("\n");
  if (marker === "NO_LEGACY_IMPORT") {
    if (main.includes("teams-legacy-imported") || main.includes("legacyTeamFile")) {
      fail("Legacy cross-world team import still exists");
    }
  } else if (!all.includes(marker)) {
    fail(`Release invariant missing: ${marker}`);
  }
}
for (const obsolete of ["list", "nearest", "tp-nearest", "tp", "rebuild"]) {
  if (commands.includes(`literal("${obsolete}")`)) fail(`Obsolete town command: ${obsolete}`);
}
for (const active of ["locate", "tp-structure", "refresh"]) {
  if (!commands.includes(`literal("${active}")`)) fail(`Missing administrator town command: ${active}`);
}
if (!commands.includes(".requires(VillageMarketCommands::isAdmin)")
    || !commands.includes("getCollisionShape") || !commands.includes("getWorldBorder()")) {
  fail("Town teleport must require operator access and validate the landing surface and border");
}
const siteSearch = readFileSync(join(javaRoot, "MarketTownSiteSearch.java"), "utf8");
if (!worldgenStructure.includes("new MarketTownSiteSearch")
    || !siteSearch.includes("MIN_CLEARANCE = 4_000")
    || !siteSearch.includes("TownTerritory.distanceTo(")
    || !siteSearch.includes("MIN_CLEARANCE + SPAWN_MARGIN")) {
  fail("New town boundaries must stay at least 4000 horizontal blocks from world spawn");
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
const specialVariants = skinProfiles.special_profiles.map(profile => profile.variant);
if (skinProfiles.special_profiles.length < 10) {
  fail(`Expected at least 10 special NPC profiles, found ${skinProfiles.special_profiles.length}`);
}
if (new Set(specialVariants).size !== specialVariants.length) {
  fail("Special NPC profiles contain duplicate variants");
}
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
