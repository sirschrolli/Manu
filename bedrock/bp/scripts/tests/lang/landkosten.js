// Was kostet es den Server, wenn wir Land laden lassen? Einsame Chunks, größere Gebiete, am Rand von schon Erzeugtem, noch einmal dasselbe – und was kostet
// die Frage nach einem Biom?   LAST=1 TESTS=landkosten … 420     (die Rechenzeit je Lage misst tools/auslastung.py von außen)
import { BiomeTypes, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] MESS ${text}`), phase = name => console.warn(`[KAW] PHASE ${name}`);
let n = 0;
/** Lädt `wide` × `long` Chunks ab cx, cz und gibt sie wieder frei; Millisekunden, bis sie da waren */
async function fetch(dimension, cx, cz, wide, long = wide) {
  const manager = world.tickingAreaManager, id = `kosten_${++n}`, start = Date.now();
  await manager.createTickingArea(id, { dimension, from: { x: cx * 16, y: 0, z: cz * 16 }, to: { x: (cx + wide) * 16 - 1, y: 0, z: (cz + long) * 16 - 1 } });
  const took = Date.now() - start;
  manager.removeTickingArea(id);
  await system.waitTicks(20);
  return took;
}

probe("Landkosten", async ({ ok, dimension, wait }) => {
  const spots = Array.from({ length: 6 }, (_, i) => [260 + i * 60, -300 - i * 35]);
  const run = async (name, list, work) => {
    await wait(100);
    phase(name);
    const times = [];
    for (const item of list) times.push(await work(item));
    phase("Pause");
    say(`${name}: ${times.map(t => (t / 1000).toFixed(1)).join(" ")} s`);
  };
  await run("ein einsamer Chunk, 6 mal", spots, ([x, z]) => fetch(dimension, x + 30, z + 30, 1));
  await run("2 x 2 einsam, 6 mal", spots, ([x, z]) => fetch(dimension, x - 30, z + 30, 2));
  await run("6 x 6 einsam, 6 mal", spots, ([x, z]) => fetch(dimension, x, z, 6));
  await run("6 x 6 noch einmal, 6 mal", spots, ([x, z]) => fetch(dimension, x, z, 6));
  await run("6 x 6 gleich daneben, 6 mal", spots, ([x, z]) => fetch(dimension, x + 6, z, 6));
  await run("1 x 6 am Rand, 6 mal", spots, ([x, z]) => fetch(dimension, x + 12, z, 1, 6));
  await run("ein Chunk mitten im Erzeugten, 6 mal", spots, ([x, z]) => fetch(dimension, x + 5, z + 3, 1));
  await run("9 x 9 einsam, 4 mal", spots.slice(0, 4), ([x, z]) => fetch(dimension, x, z + 40, 9));
  // Biomfragen: je Ort alle Biome des Spiels
  const biomes = BiomeTypes.getAll().map(b => b.id).slice(0, 60);
  for (const size of [96, 128, 256, 512]) {
    let ms = 0, most = 0, asked = 0, found = 0, failed;
    phase(`Biomfragen, Kasten ${size}`);
    for (const [x, z] of spots.slice(0, 3)) {
      for (const biome of biomes) {
        const start = Date.now();
        try {
          if (dimension.calculateClosestBiomeFromSeed({ x: x * 16, y: 64, z: z * 16 }, biome, { boundingSize: { x: size, y: 128, z: size } })) found++;
        } catch (error) {
          failed = String(error).slice(0, 80);
          break;
        }
        const took = Date.now() - start;
        ms += took;
        most = Math.max(most, took);
        if (++asked % 4 === 0) await wait(1);
      }
    }
    phase("Pause");
    say(`Biomfrage, Kasten ${size}: ${asked} Fragen, je ${(ms / Math.max(1, asked)).toFixed(2)} ms, längste ${most} ms, ${found} gefunden ${failed ?? ""}`);
  }
  ok(true, "gemessen");
}, { seconds: 380 });
