import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const root = resolve(here, "..", "..");
const html = resolve(here, "town-block-suite.html");
const edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe";
const resourceRoot = resolve(root, "neoforge", "src", "main", "resources");

const names = [
  "market_plaster",
  "market_brick",
  "market_wall",
  "market_roof_blue",
  "market_roof_black",
  "market_road",
  "market_awning_blue",
  "market_awning_gold",
  "market_wood_frame",
  "market_floor",
  "market_grate",
  "market_planter",
  "market_bookshelf",
  "market_storage",
  "market_gold_trim"
];

const recipes = {
  market_plaster: {pattern:["SWS","WSW","SWS"], key:{S:"minecraft:stone",W:"minecraft:white_wool"}, count:4},
  market_brick: {pattern:["BSB","SBS","BSB"], key:{B:"minecraft:bricks",S:"minecraft:stone"}, count:4},
  market_wall: {pattern:["DGD","GDG","DGD"], key:{D:"minecraft:deepslate_bricks",G:"minecraft:gold_nugget"}, count:4},
  market_roof_blue: {pattern:["BPB","PBP","BPB"], key:{B:"minecraft:blue_wool",P:"minecraft:dark_oak_planks"}, count:4},
  market_roof_black: {pattern:["BPB","PBP","BPB"], key:{B:"minecraft:black_wool",P:"minecraft:dark_oak_planks"}, count:4},
  market_road: {pattern:["CGC","GCG","CGC"], key:{C:"minecraft:cobblestone",G:"minecraft:gravel"}, count:8},
  market_awning_blue: {pattern:["BBB","PPP","BBB"], key:{B:"minecraft:blue_wool",P:"minecraft:stick"}, count:4},
  market_awning_gold: {pattern:["YWY","WYW","YWY"], key:{Y:"minecraft:yellow_wool",W:"minecraft:blue_wool"}, count:4},
  market_wood_frame: {pattern:["LPL","PLP","LPL"], key:{L:"minecraft:dark_oak_log",P:"minecraft:dark_oak_planks"}, count:4},
  market_floor: {pattern:["DGD","GDG","DGD"], key:{D:"minecraft:polished_deepslate",G:"minecraft:gold_nugget"}, count:8},
  market_grate: {pattern:["IBI","BIB","IBI"], key:{I:"minecraft:iron_ingot",B:"minecraft:iron_bars"}, count:4},
  market_planter: {pattern:["DSD","SFS","DSD"], key:{D:"minecraft:dirt",S:"minecraft:oak_slab",F:"minecraft:flower_pot"}, count:2},
  market_bookshelf: {pattern:["PBP","BPB","PBP"], key:{P:"minecraft:dark_oak_planks",B:"minecraft:bookshelf"}, count:2},
  market_storage: {pattern:["PPP","PBP","PPP"], key:{P:"minecraft:spruce_planks",B:"minecraft:barrel"}, count:2},
  market_gold_trim: {pattern:["GNG","NDN","GNG"], key:{G:"minecraft:gold_ingot",N:"minecraft:gold_nugget",D:"minecraft:deepslate_tiles"}, count:4}
};

const dom = execFileSync(edge, [
  "--headless=new",
  "--disable-gpu",
  "--allow-file-access-from-files",
  "--virtual-time-budget=5000",
  "--dump-dom",
  new URL(`file:///${html.replaceAll("\\", "/")}`).href
], { encoding: "utf8", maxBuffer: 16 * 1024 * 1024 });

const match = dom.match(/<pre id="asset-data" hidden="">([\s\S]*?)<\/pre>/);
if (!match) throw new Error("Town block suite data missing");
const decoded = match[1]
  .replaceAll("&quot;", '"')
  .replaceAll("&amp;", "&")
  .replaceAll("&lt;", "<")
  .replaceAll("&gt;", ">");
const assets = JSON.parse(decoded);
if (Object.keys(assets).length !== names.length) {
  throw new Error(`Expected ${names.length} textures, got ${Object.keys(assets).length}`);
}

const directories = {
  texture: resolve(resourceRoot, "assets", "townmarket910", "textures", "block"),
  blockstate: resolve(resourceRoot, "assets", "townmarket910", "blockstates"),
  model: resolve(resourceRoot, "assets", "townmarket910", "models", "block"),
  item: resolve(resourceRoot, "assets", "townmarket910", "items"),
  loot: resolve(resourceRoot, "data", "townmarket910", "loot_table", "blocks"),
  recipe: resolve(resourceRoot, "data", "townmarket910", "recipe")
};
for (const directory of Object.values(directories)) mkdirSync(directory, { recursive: true });

function writeJson(path, value) {
  writeFileSync(path, JSON.stringify(value, null, 2) + "\n", "utf8");
}

for (const name of names) {
  const data = assets[name];
  if (!data || !data.startsWith("data:image/png;base64,")) {
    throw new Error(`Invalid texture for ${name}`);
  }
  writeFileSync(
    join(directories.texture, `${name}.png`),
    Buffer.from(data.split(",", 2)[1], "base64")
  );
  writeJson(join(directories.texture, `${name}.png.mcmeta`), {
    animation: { frametime: 5, interpolate: true }
  });
  writeJson(join(directories.blockstate, `${name}.json`), {
    variants: { "": { model: `townmarket910:block/${name}` } }
  });
  writeJson(join(directories.model, `${name}.json`), {
    parent: "minecraft:block/cube_all",
    textures: { all: `townmarket910:block/${name}` }
  });
  writeJson(join(directories.item, `${name}.json`), {
    model: { type: "minecraft:model", model: `townmarket910:block/${name}` }
  });
  writeJson(join(directories.loot, `${name}.json`), {
    type: "minecraft:block",
    pools: [{
      rolls: 1,
      entries: [{ type: "minecraft:item", name: `townmarket910:${name}` }],
      conditions: [{ condition: "minecraft:survives_explosion" }]
    }],
    random_sequence: `townmarket910:blocks/${name}`
  });
  const recipe = recipes[name];
  const resultName = name.replace(/^market_/, "");
  writeJson(join(directories.recipe, `${name}.json`), {
    type: "minecraft:crafting_shaped",
    category: "building",
    pattern: recipe.pattern,
    key: recipe.key,
    result: { id: `townmarket910:${name}`, count: recipe.count }
  });
}

console.log(`Generated ${names.length} animated town block sets in ${resourceRoot}`);
