// Das Land kennen, bevor es entsteht (world/foresee.js): Stimmen Höhe und Landschaft mit dem überein, was der Server danach erzeugt? Zuerst wird überall gefragt,
// dann erst geladen und nachgemessen. Läuft nur, wenn man sie nennt: --proben ahnung (mit mehreren Startwerten: SAMEN=…)
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { foresee } from "../../world/foresee.js";
import { groundAt } from "../../world/ground.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const say = text => console.warn(`[KAW] MESS ${text}`), FAR = 5200, WANT = 4;
probe("Ahnung", async ({ ok }) => {
  const dimension = world.getDimension("overworld"), points = [], many = new Map();
  let from = Date.now(), spent = 0, asked = 0;
  // weit verstreut, von jeder Landschaft ein paar Stellen
  await work((function* () {
    for (let k = 0; k < 420 && points.length < 90; k++) {
      const a = k * 2.399963, r = 700 + (FAR * k) / 420, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r);
      from = Date.now();
      const land = yield* foresee(dimension, x, z);
      spent += Date.now() - from;
      asked++;
      yield;
      if (!land || (many.get(land.biome) ?? 0) >= WANT) continue;
      many.set(land.biome, (many.get(land.biome) ?? 0) + 1);
      points.push([x, z, land]);
    }
  })(), "Ahnung");
  say(`Samen ${world.seed}: ${asked} Stellen befragt in ${spent} ms (mit Pausen), ${points.length} werden nachgemessen, ${many.size} Landschaften: ${[...many.keys()].map(id => id.replace(/^.*:/, "")).join(" ")}`);
  let exact = 0, close = 0, n = 0;
  const bad = [];
  for (const [x, z, land] of points) {
    await withLoaded(dimension, { x0: x, z0: z, x1: x, z1: z }, () => {
      const ground = groundAt(dimension, x, z), level = ground && ground.y + (ground.water ?? 0);
      if (level === undefined) return;
      const off = land.y - level;
      n++;
      if (!off) exact++;
      if (Math.abs(off) <= 1) close++;
      else bad.push(`${land.biome.replace(/^.*:/, "")} ${x} ${z}: geahnt ${land.y}, Boden ${ground.y}${ground.water ? `, ${ground.water} Wasser` : ""} (${ground.id.replace("minecraft:", "")})`);
    }, "probe");
  }
  say(`Samen ${world.seed}: genau ${exact}, auf einen Block ${close} von ${n}`);
  for (const line of bad.slice(0, 30)) say(`daneben: ${line}`);
  ok(n > 40 && close >= n * 0.9, `Nur an ${close} von ${n} Stellen stimmt die Höhe`);
}, { seconds: 500 });
