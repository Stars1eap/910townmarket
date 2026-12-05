import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const html = resolve(here, "npc-assets.html");
const edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe";
const output = resolve(
  here, "..", "..", "neoforge", "src", "main", "resources",
  "assets", "townmarket910", "textures", "entity"
);
const dom = execFileSync(edge, [
  "--headless=new",
  "--disable-gpu",
  "--allow-file-access-from-files",
  "--virtual-time-budget=5000",
  "--dump-dom",
  new URL(`file:///${html.replaceAll("\\", "/")}`).href
], { encoding: "utf8", maxBuffer: 8 * 1024 * 1024 });
const match = dom.match(/<pre id="asset-data" hidden="">([\s\S]*?)<\/pre>/);
if (!match) throw new Error("NPC canvas data missing");
const [broker, guard] = match[1].trim().split(/\r?\n/);
mkdirSync(output, { recursive: true });
for (const [data, name] of [[broker, "market_vendor.png"], [guard, "market_guard.png"]]) {
  if (!data || !data.startsWith("data:image/png;base64,")) {
    throw new Error(`Invalid ${name} canvas`);
  }
  writeFileSync(join(output, name), Buffer.from(data.split(",", 2)[1], "base64"));
}
console.log(join(output, "market_vendor.png"));
console.log(join(output, "market_guard.png"));
