// Portalruinen im Nether: Wo stehen sie, woraus bestehen sie, und was bleibt, wenn sie geräumt sind? (TESTS=lang/netherruinen SAMEN=… 420; Bilder: tools/gelaende.py)
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { record } from "../lib/gelaende.js";
import { withLoaded } from "../../world/load.js";
import { clearNether, findNether } from "../../world/netherruin.js";
import { watch, work } from "../../world/pace.js";
import { hold, spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Was im Nether von selbst vorkommt */
const WILD = /:(?:air|netherrack|soul_sand|soul_soil|basalt|gravel|lava|flowing_lava|blackstone|quartz_ore|nether_gold_ore|ancient_debris|glowstone|bedrock|crimson_\w+|warped_\w+|nether_wart_block|weeping_vines|twisting_vines|nether_sprouts|shroomlight|fire|soul_fire|brown_mushroom|red_mushroom|magma|\w*fire_opal_ore|\w+_bush)$/;
function* census(dimension, { x, z }, wild = WILD) {
  const many = new Map(), at = [999, 999, 999, -999, -999, -999];
  let n = 0;
  for (let y = 5; y <= 120; y++) for (let px = x - 18; px <= x + 18; px++) for (let pz = z - 18; pz <= z + 18; pz++) {
    if (++n % 1500 === 0) yield;
    const id = dimension.getBlock({ x: px, y, z: pz })?.typeId ?? "nichts";
    if (id === "minecraft:magma") many.set(id, (many.get(id) ?? 0) + 1);
    if (wild.test(id)) continue;
    many.set(id, (many.get(id) ?? 0) + 1);
    [px, y, pz].forEach((v, i) => ((at[i] = Math.min(at[i], v)), (at[i + 3] = Math.max(at[i + 3], v))));
  }
  return { many: Object.fromEntries([...many].map(([id, v]) => [id.replace("minecraft:", ""), v])), at };
}
probe("Portalruinen im Nether", async ({ ok, wait }) => {
  hold.on = true;
  const slow = [];
  watch.slow = (name, ms) => /uine/.test(name) && slow.push(`${name} ${ms} ms`);
  const dimension = world.getDimension("nether"), list = [...spots("nether", { x0: -1200, z0: -1200, x1: 1200, z1: 1200 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)).slice(0, 10);
  let there = 0;
  for (const [i, spot] of list.entries()) {
    await withLoaded(dimension, { x0: spot.x - 48, z0: spot.z - 48, x1: spot.x + 47, z1: spot.z + 47 }, async () => {
      const { many, at } = await work(census(dimension, spot), "Zählung"), land = dimension.getBiome({ x: spot.x, y: 64, z: spot.z }).id, ruin = await work(findNether(dimension, spot), "Ruine suchen");
      say(`Ruine ${i} Ecke ${spot.x} ${spot.z} (${land}): Kasten ${at.map((v, k) => v - [spot.x, 0, spot.z][k % 3])}, gefunden ${ruin && [ruin.x0 - spot.x, ruin.y0, ruin.z0 - spot.z, ruin.x1 - spot.x, ruin.y1, ruin.z1 - spot.z]}, ${JSON.stringify(many)}`);
      if (!ruin) return;
      there++;
      const shot = { x0: ruin.x0 - 14, y0: Math.max(4, ruin.y0 - 12), z0: ruin.z0 - 14, x1: ruin.x1 + 14, y1: ruin.y1 + 12, z1: ruin.z1 + 14 };
      if (i < 6) await work(record(dimension, `Netherruine ${i} vorher`, shot), "Aufnahme");
      const start = Date.now(), done = await work(clearNether(dimension, ruin), "Netherruine räumen"), took = Date.now() - start;
      await wait(40);
      const left = await work(census(dimension, spot), "Zählung");
      say(`Ruine ${i}: ${done?.healed} Blöcke geändert in ${took} ms, übrig ${JSON.stringify(left.many)}`);
      if (i < 6) await work(record(dimension, `Netherruine ${i} nachher`, shot), "Aufnahme");
      delete left.many.magma;
      ok(done && !Object.keys(left.many).length, `Ruine ${i}: übrig ${JSON.stringify(left.many)}`);
    }, "probe");
  }
  say(`langsame Schritte: ${slow.join(", ") || "keine"}`);
  ok(there >= 8, `nur an ${there} von ${list.length} Stellen steht etwas`);
  hold.on = false;
}, { seconds: 520 });
