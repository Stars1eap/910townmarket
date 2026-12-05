import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const html = resolve(here, "guard-weapons.html");
const edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe";
const output = resolve(
  here, "..", "..", "neoforge", "src", "main", "resources",
  "assets", "townmarket910", "textures", "item"
);
const dom = execFileSync(edge, [
  "--headless=new", "--disable-gpu", "--allow-file-access-from-files",
  "--virtual-time-budget=3000", "--dump-dom",
  new URL(`file:///${html.replaceAll("\\", "/")}`).href
], { encoding: "utf8", maxBuffer: 8 * 1024 * 1024 });
const match = dom.match(/<pre id="asset-data" hidden="">([\s\S]*?)<\/pre>/);
if (!match) throw new Error("Weapon texture data missing");
const data = JSON.parse(match[1]
  .replaceAll("&quot;", '"').replaceAll("&amp;", "&")
  .replaceAll("&lt;", "<").replaceAll("&gt;", ">"));
mkdirSync(output, { recursive: true });
for (const [name, value] of Object.entries(data)) {
  writeFileSync(
    join(output, `guard_${name}.png`),
    Buffer.from(value.split(",", 2)[1], "base64")
  );
}
console.log(output);
