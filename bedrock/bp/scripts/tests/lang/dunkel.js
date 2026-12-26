// Sagt `biomeOf` auch tief im Fels, welche Landschaft dort liegt? Verglichen mit dem erzeugten Land: Säulen, unter denen irgendwo das Tiefe Dunkel liegt, und zufällige.
//      TESTS=dunkel … 700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { biomeOf, tempo } from "../../world/climate.js";
import { startOf } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const say = text => console.warn(`[KAW] MESS ${text}`), BOX = { boundingSize: { x: 128, y: 128, z: 128 } }, plain = id => String(id).replace(/^.*:(?:mc_)?/, "");
probe("Tiefes Dunkel", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), columns = [], mixed = new Map();
  tempo.rest = 0;
  for (let r = 4; r < 40 && columns.length < 26; r++) for (let i = -r; i <= r && columns.length < 26; i++) for (const j of [-r, r]) {
    const [cx, cz] = startOf("deep", i, j), x = cx * 16, z = cz * 16, at = dimension.calculateClosestBiomeFromSeed({ x, y: -40, z }, "minecraft:deep_dark", BOX);
    if (at?.x === x && at.z === z) columns.push([x, z]);
    if ((i + r) % 8 === 0) await wait(1);
  }
  for (let i = 0; i < 14; i++) columns.push([startOf("deep", 3 * i - 20, 17)[0] * 16, startOf("deep", 3 * i - 20, 17)[1] * 16]);
  let asked = 0, wrong = 0, dark = 0, missed = 0;
  for (const [x, z] of columns) {
    await withLoaded(dimension, { x0: x, z0: z, x1: x + 15, z1: z + 15 }, async () => {
      await wait(6);
      for (let y = -62; y <= 10; y += 6) {
        const real = plain(dimension.getBiome({ x, y, z })?.id), says = plain(await work(biomeOf(dimension, x, z, y), "Landschaft"));
        asked++;
        if (real === "deep_dark" || says === "deep_dark") dark++;
        if (real === says) continue;
        wrong++;
        if (real === "deep_dark" || says === "deep_dark") missed++;
        mixed.set(`${says} statt ${real}`, (mixed.get(`${says} statt ${real}`) ?? 0) + 1);
      }
    }, "probe");
  }
  say(`${columns.length} Säulen, ${asked} Stellen: ${wrong} falsch; Tiefes Dunkel ${dark}, davon ${missed} falsch: ${[...mixed].sort((a, b) => b[1] - a[1]).slice(0, 12).map(([k, n]) => `${k} ${n}`).join(", ")}`);
  // (gemessen: 44 von 520 falsch, fast alle am Rand einer Höhle)
  ok(wrong < asked * 0.12, `${asked - wrong} von ${asked} Antworten stimmen`);
}, { seconds: 660 });
