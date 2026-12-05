import { execFileSync } from "node:child_process";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const html = resolve(here, "market-assets.html");
const edge = "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe";
const outputRoot = resolve(
  here,
  "..",
  "..",
  "neoforge",
  "src",
  "main",
  "resources",
  "assets",
  "townmarket910",
  "textures"
);

const dom = execFileSync(edge, [
  "--headless=new",
  "--disable-gpu",
  "--allow-file-access-from-files",
  "--virtual-time-budget=5000",
  "--dump-dom",
  new URL(`file:///${html.replaceAll("\\", "/")}`).href
], {
  encoding: "utf8",
  maxBuffer: 8 * 1024 * 1024
});

const match = dom.match(/<pre id="asset-data" hidden="">([\s\S]*?)<\/pre>/);
if (!match) {
  throw new Error("Texture canvas data was not found in the rendered HTML.");
}
const [vendorData, bannerData] = match[1].trim().split(/\r?\n/);
for (const [value, label] of [[vendorData, "vendor"], [bannerData, "banner"]]) {
  if (!value || !value.startsWith("data:image/png;base64,")) {
    throw new Error(`Invalid ${label} PNG data URL.`);
  }
}

const vendorPath = join(outputRoot, "entity", "market_vendor.png");
const bannerPath = join(outputRoot, "block", "market_banner.png");
mkdirSync(dirname(vendorPath), { recursive: true });
mkdirSync(dirname(bannerPath), { recursive: true });
writeFileSync(vendorPath, Buffer.from(vendorData.split(",", 2)[1], "base64"));
writeFileSync(bannerPath, Buffer.from(bannerData.split(",", 2)[1], "base64"));

console.log(vendorPath);
console.log(bannerPath);
