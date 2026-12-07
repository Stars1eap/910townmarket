import assert from 'node:assert/strict';
import {readFileSync, existsSync} from 'node:fs';
const base = new URL('../../neoforge/src/main/', import.meta.url);
const read = name => readFileSync(new URL(`java/com/starsleap/townmarket/${name}.java`, base), 'utf8');
const plan = read('TownGenerationPlan');
const builder = read('TownMarketTownBuilder');
assert.match(plan, /TownMarketTownBuilder\.templateIds\(heights\)/, 'production preload must select the repair blueprint manifest for an r2 world');
const manifest = builder.slice(builder.indexOf('static List<Identifier> templateIds('), builder.indexOf('private static void buildBase'));
for (const id of ['town_hall','civic_exchange','oak_watchtower','oak_wall_watchtower','cattle_barn','earth_tree_statue','harbor_lighthouse','cherry_park_tree','cherry_farmhouse','strawberry_cottage','jungle_pavilion']) {
  assert.ok(existsSync(new URL(`resources/data/townmarket910/structure/imported/${id}.nbt`, base)), `${id} NBT must ship`);
  const reference = ['oak_watchtower','oak_wall_watchtower'].includes(id) ? id.toUpperCase() : `"${id}"`;
  assert.ok(manifest.includes(reference) || (['cherry_farmhouse','strawberry_cottage','jungle_pavilion'].includes(id) && manifest.includes('NEIGHBORHOOD_VARIANTS')), `${id} must be preloaded`);
}
console.log('Repair production template manifest checks passed');
