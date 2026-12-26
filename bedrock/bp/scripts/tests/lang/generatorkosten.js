// Was kostet jedes Bauwerk den Weltgenerator? Zu jeder Art das nächste Feld, das Land darum (11 × 11 Chunks) wird erzeugt, und auslastung.py misst die Chunk-Fäden;
// zum Vergleich Felder, in denen nichts steht.   LAST=1 TESTS=generatorkosten … 600
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { tempo } from "../../world/climate.js";
import { PUZZLE } from "../../world/generated/puzzle.js";
import { foretell, seek, startOf } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const say = text => console.warn(`[KAW] MESS ${text}`), phase = name => console.warn(`[KAW] PHASE ${name}`);
probe("Generatorkosten", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld");
  dimension.runCommand("gamerule domobspawning false");
  tempo.rest = 0;
  const jobs = [], from = { x: -14000, z: 9000 };
  // Felder ohne alles
  for (let i = 0; jobs.length < 6 && i < 200; i++) {
    const cx = 60 + (i % 14) * 3, cz = 50 + ((i / 14) | 0) * 3, [x, z] = startOf("land", cx, cz);
    const near = await work((function* () {
      let n = 0;
      for (const [a, b] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) for (const layer of ["land", "deep"]) if (yield* foretell(dimension, layer, cx + a, cz + b)) n++;
      return n;
    })(), "Umschau");
    if (!near) jobs.push(["leer", x, z]);
  }
  const kinds = [...new Set(Object.values(PUZZLE.layers).flatMap(({ order }) => order.map(([kind]) => kind)))].filter(kind => kind !== "nothing" && !kind.startsWith("village_"));
  for (const kind of kinds) {
    const told = await work(seek(dimension, kind, from, 7000), "Suche");
    if (told) jobs.push([`${kind}/${told.variant}`, told.start[0] >> 4, told.start[1] >> 4]);
    else say(`${kind}: nicht gefunden`);
  }
  say(`${jobs.length} Gebiete`);
  await wait(60);
  for (const [name, x, z] of jobs) {
    phase(name);
    const start = Date.now();
    let took = 0;
    await withLoaded(dimension, { x0: (x - 5) * 16, z0: (z - 5) * 16, x1: (x + 6) * 16 - 1, z1: (z + 6) * 16 - 1 }, async () => {
      took = Date.now() - start;
      await wait(4);
    }, "probe");
    await wait(16);
    phase("Pause");
    say(`${name}: ${took} ms`);
    await wait(4);
  }
  ok(jobs.length > 30, "gemessen");
}, { seconds: 600 });
