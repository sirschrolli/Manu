// Wie oft irrt sich die Vorhersage? Ein ganzes Stück Land, Feld für Feld: Rund um den Chunk, in dem der Generator etwas ansetzt, wird geladen, und was sich dort
// meldet, muss das Vorhergesagte sein – auch „nichts“.   TESTS=generator_zufall … 700
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { biomeOf, tempo } from "../../world/climate.js";
import { foretell, startOf } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces } from "../../world/places.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Generator Zufall", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), start = system.currentTick, wrong = [];
  dimension.runCommand("gamerule domobspawning false");
  tempo.rest = 0;
  let right = 0, empty = 0, n = 0;
  outer: for (const [mx, mz] of [[24, -30], [-22, 14], [5, 40]]) {
    for (let i = 0; i < 5; i++) for (let j = 0; j < 5; j++) {
      if (system.currentTick - start > 12000) break outer;
      const cx = mx + i, cz = mz + j, [x, z] = startOf("land", cx, cz), told = await work(foretell(dimension, "land", cx, cz), "Vorhersage");
      await withLoaded(dimension, { x0: x * 16 - 16, z0: z * 16 - 16, x1: x * 16 + 31, z1: z * 16 + 31 }, async () => {
        await wait(30);
        const there = [...cellPlaces("overworld", cx, cz)].find(p => !p.key.endsWith("/t") && p.standing), biome = await work(biomeOf(dimension, x * 16, z * 16), "Biom");
        const real = [[0, 0], [8, 8], [-8, 8], [8, -8], [-8, -8]].map(([a, b]) => dimension.getBiome({ x: x * 16 + a, y: dimension.getTopmostBlock({ x: x * 16 + a, z: z * 16 + b })?.y ?? 64, z: z * 16 + b })?.id.split(":")[1]);
        const at64 = dimension.getBiome({ x: x * 16, y: 64, z: z * 16 })?.id.split(":")[1], want = told?.natural ? told.kind : undefined;
        n++;
        if (there?.kind === want) want ? right++ : empty++;
        else wrong.push(`${cx},${cz}: vorhergesagt ${told ? told.kind : "nichts"}, da ist ${there?.kind ?? "nichts"}; Biom gerechnet ${biome?.split(":")[1]}, in Höhe 64 ${at64}, oben ${real.join("/")}`);
      }, "probe");
    }
  }
  for (const text of wrong) say(text);
  ok(wrong.length <= n * 0.04, `${right} Bauwerke und ${empty} leere Felder stimmen, ${wrong.length} von ${n} falsch`);
  say(`${right} Bauwerke und ${empty} leere Felder stimmen, ${wrong.length} von ${n} falsch`);
}, { seconds: 680 });
