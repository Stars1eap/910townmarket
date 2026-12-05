import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const html = resolve(here, "market_910.html");
const edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe";
const output = resolve(
  here,
  "..",
  "..",
  "neoforge",
  "src",
  "main",
  "resources",
  "assets",
  "townmarket910",
  "textures",
  "entity",
  "banner",
  "market_910.png"
);
const dom = execFileSync(edge, [
  "--headless=new",
  "--disable-gpu",
  "--allow-file-access-from-files",
  "--virtual-time-budget=3000",
  "--dump-dom",
  new URL(`file:///${html.replaceAll("\\", "/")}`).href
], {
  encoding: "utf8",
  maxBuffer: 8 * 1024 * 1024
});
const match = dom.match(/<pre id="asset-data" hidden="">([\s\S]*?)<\/pre>/);
if (!match || !match[1].startsWith("data:image/png;base64,")) {
  throw new Error("Could not extract the 910 banner pattern PNG.");
}
mkdirSync(dirname(output), { recursive: true });
writeFileSync(output, Buffer.from(match[1].split(",", 2)[1], "base64"));
console.log(output);
