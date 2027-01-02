// Stehen in den Seelensandtälern noch Minecrafts Netherfossilien (Gerippe aus Knochenblöcken)? Zählt Haufen von Knochenblöcken und wem sie gehören (TESTS=netherfossil SAMEN=… 200)
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";
import { placesNear } from "../../world/places.js";

const say = text => console.warn(`[KAW] MESS ${text}`), BONE = { includeTypes: ["minecraft:bone_block"] };
probe("Netherfossilien", async ({ ok, wait }) => {
  const d = world.getDimension("nether"), seen = [];
  let valleys = 0, foreign = 0;
  for (const [x, z] of [[0, 0], [900, 0], [0, 900], [-900, 0], [0, -900], [900, 900], [-900, -900]]) {
    const at = d.calculateClosestBiomeFromSeed({ x, y: 64, z }, "minecraft:soulsand_valley");
    if (!at || valleys >= 5 || seen.some(one => Math.hypot(one.x - at.x, one.z - at.z) < 200)) continue;
    seen.push(at);
    valleys++;
    const x0 = (at.x >> 4) * 16 - 64, z0 = (at.z >> 4) * 16 - 64, box = { x0, z0, x1: x0 + 127, z1: z0 + 127 };
    await withLoaded(d, box, async () => {
      await wait(40);
      const cells = new Map();
      for (let y = 5; y < 125; y += 30) for (let a = x0; a < x0 + 128; a += 16) {
        for (let b = z0; b < z0 + 128; b += 16) for (const p of d.getBlocks(new BlockVolume({ x: a, y, z: b }, { x: a + 15, y: Math.min(124, y + 29), z: b + 15 }), BONE, true).getBlockLocationIterator()) cells.set(`${p.x} ${p.y} ${p.z}`, p);
        await wait(1);
      }
      const heaps = [];
      while (cells.size) {
        const [key, first] = cells.entries().next().value, heap = [first], open = [first];
        cells.delete(key);
        for (let p; (p = open.pop());) for (let dx = -2; dx <= 2; dx++) for (let dy = -2; dy <= 2; dy++) for (let dz = -2; dz <= 2; dz++) {
          const k = `${p.x + dx} ${p.y + dy} ${p.z + dz}`, next = cells.get(k);
          if (next) cells.delete(k), heap.push(next), open.push(next);
        }
        const mine = placesNear(d, first, 200, undefined, true).find(({ box: b }) => first.x >= b.x0 - 3 && first.x <= b.x1 + 3 && first.z >= b.z0 - 3 && first.z <= b.z1 + 3);
        if (!mine) foreign++;
        const ys = heap.map(p => p.y), xs = heap.map(p => p.x), zs = heap.map(p => p.z);
        heaps.push(`${heap.length} bei ${first.x} ${first.y} ${first.z} (${Math.max(...xs) - Math.min(...xs) + 1}×${Math.max(...ys) - Math.min(...ys) + 1}×${Math.max(...zs) - Math.min(...zs) + 1}${mine ? `, ${mine.kind}` : ""})`);
      }
      say(`Tal ${at.x} ${at.z}: ${heaps.join(" | ") || "keine Knochen"}`);
    }, "probe");
  }
  ok(valleys >= 2, `nur ${valleys} Täler`);
  ok(!foreign, `${foreign} Gerippe, die nicht von uns sind`);
}, { seconds: 200 });
