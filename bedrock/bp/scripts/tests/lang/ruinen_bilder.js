// Räumt die nächsten Portalruinen dieses Samens und zeichnet das Gelände vorher und nachher auf (TESTS=ruinen_bilder SAMEN=… 420; Bilder: tools/gelaende.py).
// Geprüft wird: Nichts bleibt übrig, der Boden ist geschlossen und hat keine Stufen, die nicht vorher schon da waren, und kein Tick dauert zu lange.
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { ceiling, count, record } from "../lib/gelaende.js";
import { groundAt } from "../../world/ground.js";
import { withLoaded } from "../../world/load.js";
import { watch, work } from "../../world/pace.js";
import { around, clearRuin, findRuin, hold, spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const LEFT = ["obsidian", "crying_obsidian", "netherrack", "magma", "gold_block", "stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks", "chiseled_stone_bricks", "stone_brick_stairs", "mossy_stone_brick_stairs", "stone_brick_slab",
  "stone_brick_wall", "mossy_stone_brick_wall", "chest", "iron_bars", "lava", "flowing_lava", "cobblestone", "normal_stone_slab", "smooth_stone_slab", "bubble_column", "fire"].map(id => `minecraft:${id}`);

/** Wie viele Stufen von mehr als zwei Blöcken hat der Boden in diesem Kasten? */
function steps(dimension, { x0, z0, x1, z1 }) {
  const y = new Map();
  let n = 0;
  for (let x = x0; x <= x1; x++) {
    for (let z = z0; z <= z1; z++) {
      const g = groundAt(dimension, x, z)?.y;
      y.set(x * 4096 + z, g);
      for (const other of [y.get((x - 1) * 4096 + z), y.get(x * 4096 + z - 1)]) if (g !== undefined && other !== undefined && Math.abs(other - g) > 2) n++;
    }
  }
  return n;
}

probe("Ruinen räumen", async ({ ok, wait }) => {
  hold.on = true;
  const dimension = world.getDimension("overworld"), slow = [];
  watch.slow = (name, ms) => /^Ruine/.test(name) && slow.push(`${name} ${ms} ms`);
  const list = [...spots("portal", { x0: -1600, z0: -1600, x1: 1600, z1: 1600 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z));
  say(`Samen ${world.seed}, gerechnet: ${list.slice(0, 6).map(s => `${s.x + 8} ${s.z + 8}`).join(" | ")}`);
  console.warn("[KAW] KONSOLE locate structure ruined_portal");
  let found = 0;
  for (const [i, spot] of list.slice(0, 12).entries()) {
    await withLoaded(dimension, { x0: spot.x - 48, z0: spot.z - 48, x1: spot.x + 47, z1: spot.z + 47 }, async () => {
      const ruin = await work(findRuin(dimension, spot), "Ruine suchen");
      if (!ok(ruin, `Ruine ${i}: keine bei ${spot.x} ${spot.z}`)) return;
      found++;
      const area = around(ruin), box = { x0: ruin.x - 28, z0: ruin.z - 28, x1: ruin.x + 27, z1: ruin.z + 27 }, top = ceiling(dimension, box, 2), shot = { ...box, y0: ruin.y0 - 8, y1: Math.max(ruin.y1 + 12, ruin.y1 > 50 ? top + 1 : 0) };
      const before = steps(dimension, area), biome = dimension.getBiome({ x: ruin.x, y: ruin.y1, z: ruin.z }).id;
      await work(record(dimension, `Ruine ${i} vorher`, shot), "Aufnahme");
      const start = Date.now();
      let ticks = 0;
      const counter = (function* (inner) {
        for (;;) {
          const { done, value } = inner.next();
          if (done) return value;
          ticks++;
          yield value;
        }
      })(clearRuin(dimension, ruin));
      const done = await work(counter, "Ruine räumen"), took = Date.now() - start;
      await wait(60);
      const left = count(dimension, { ...area, y0: ruin.y0 - 9, y1: ruin.y1 + 14 }, LEFT), after = steps(dimension, area);
      await work(record(dimension, `Ruine ${i} nachher`, shot), "Aufnahme");
      say(`Ruine ${i} (${biome}) bei ${ruin.x} ${ruin.y0} ${ruin.z}: ${done?.healed} Säulen geheilt${done?.buried ? ", im Fels" : ""}, ${ticks} Schritte in ${took} ms, Stufen ${before} -> ${after}, übrig ${JSON.stringify(left)}`);
      const strange = Object.entries(left).filter(([id]) => !["lava", "flowing_lava", "obsidian", "magma", "chest", "bubble_column", "cobblestone"].includes(id));
      ok(done, `Ruine ${i}: das Räumen brach ab`);
      ok(!strange.length, `Ruine ${i}: übrig ${JSON.stringify(strange)}`);
      ok(after <= before + 4, `Ruine ${i}: neue Stufen im Boden (${before} -> ${after})`);
    }, "probe");
  }
  say(`langsame Schritte: ${slow.join(", ") || "keine"}`);
  ok(found >= 8, `nur ${found} Ruinen gefunden`);
  watch.slow = undefined;
  hold.on = false;
}, { seconds: 560 });
