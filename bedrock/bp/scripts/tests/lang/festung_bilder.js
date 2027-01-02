// Räumt eine Festung und zeichnet ein Stück davon vorher und nachher auf (TESTS=festung_bilder SAMEN=… 300; Bilder: tools/gelaende.py). Misst auch, was ein Chunk kostet.
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { count, record } from "../lib/gelaende.js";
import { comingIn } from "../../world/grid.js";
import { hold, sweep } from "../../world/mines.js";
import { work } from "../../world/pace.js";
import { placesNear } from "../../world/places.js";
import { fortIn } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), WALLS = ["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "infested_stone_bricks"].map(id => `minecraft:${id}`);
probe("Festung räumen", async ({ ok, wait }) => {
  const d = world.getDimension("overworld"), all = [];
  for (let rx = -5; rx <= 5; rx++) for (let rz = -5; rz <= 5; rz++) if (fortIn(rx, rz)) all.push(fortIn(rx, rz));
  all.sort((a, b) => Math.hypot(a.cx, a.cz) - Math.hypot(b.cx, b.cz));
  hold.on = true;
  for (const [i, { cx, cz }] of all.slice(0, 3).entries()) {
    const x = cx * 16, z = cz * 16, R = 8;
    // (17 × 17 Chunks: Mehr als 300 auf einmal lädt das Spiel nicht)
    world.tickingAreaManager.createTickingArea("festung", { dimension: d, from: { x: x - R * 16, y: 0, z: z - R * 16 }, to: { x: x + R * 16 + 15, y: 0, z: z + R * 16 + 15 } });
    await wait(200);
    const all = { x0: x - R * 16, z0: z - R * 16, x1: x + R * 16 + 15, z1: z + R * 16 + 15, y0: -63, y1: 80 }, before = count(d, all, WALLS), shot = { x0: x - 28, z0: z - 28, x1: x + 43, z1: z + 43, y0: -56, y1: 40 };
    let far = 0;
    count(d, all, WALLS, at => void (far = Math.max(far, Math.abs((at.x >> 4) - cx), Math.abs((at.z >> 4) - cz))));
    if (!i) await work(record(d, "Festung vorher", shot), "Aufnahme");
    const times = [], long = [];
    let blocks = 0;
    for (let a = cx - R; a <= cx + R; a++) for (let b = cz - R; b <= cz + R; b++) {
      const generator = sweep(d, a, b);
      let sum = 0, most = 0;
      for (;;) {
        const start = Date.now(), { done, value } = generator.next(), ms = Date.now() - start;
        sum += ms;
        most = Math.max(most, ms);
        if (done) {
          if (value?.fort) times.push(sum), long.push(most), (blocks += value.fort);
          break;
        }
        await wait(typeof value === "number" ? value : 1);
      }
    }
    if (!i) await work(record(d, "Festung nachher", shot), "Aufnahme");
    // (auch unsere Bauten haben Steinziegel: Was in ihrem Kasten steht, zählt nicht)
    const own = [...placesNear(d, { x, z }, 400, undefined, true).map(place => place.box), ...(await work(comingIn(d, all), "Probe")).map(one => one.box)];
    const foreign = at => !own.some(b => at.x >= b.x0 - 2 && at.x <= b.x1 + 2 && at.z >= b.z0 - 2 && at.z <= b.z1 + 2), after = count(d, all, WALLS, foreign), rest = Object.keys(after).length;
    say(`Festung ${x + 2} ${z + 2}: vorher ${JSON.stringify(before)}, am weitesten ${far} Chunks vom ersten; ${times.length} Chunks, ${blocks} Mauersteine, je Chunk ${(times.reduce((a, b) => a + b, 0) / times.length).toFixed(1)} ms (höchstens ${Math.max(...times)}), längster Schritt ${Math.max(...long)} ms; übrig ${JSON.stringify(after)}`);
    ok(!rest, `übrig ${JSON.stringify(after)}`);
    world.tickingAreaManager.removeTickingArea("festung");
    await wait(20);
  }
  hold.on = false;
}, { seconds: 500 });
