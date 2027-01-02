// Wie oft steht jede Art von Bauwerk wirklich? Oberwelt: was der Weltgenerator setzt, aus dem Weltsamen gerechnet (KANTE × KANTE Felder), dazu die Dörfer und Burgen des Bauhofs.
// Ausgabe je Quadratkilometer; die Vergleichszahlen aus Java stehen in tools/kaw/dichte.json.      SAMEN=1 TESTS=dichte … 1500
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly, landAt, tempo } from "../../world/climate.js";
import { foretell, startOf } from "../../world/grid.js";
import { work } from "../../world/pace.js";
import { CELL } from "../../world/places.js";
import { shifted } from "../../world/plan.js";
import { lesserSeat } from "../../world/realms.js";
import { chores } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), KANTE = 58;
probe("Dichte", async ({ ok }) => {
  const dimension = world.getDimension("overworld"), sums = { land: new Map(), deep: new Map() }, lands = new Map(), towns = [], rows = [];
  tempo.rest = 0;
  const half = KANTE / 2, start = Date.now();
  await eagerly(work((function* () {
    for (let cx = -half; cx < half; cx++) for (let cz = -half; cz < half; cz++) {
      for (const layer of ["land", "deep"]) {
        const told = yield* foretell(dimension, layer, cx, cz), kind = told?.kind ?? "nichts";
        sums[layer].set(kind, (sums[layer].get(kind) ?? 0) + 1);
        if (kind.startsWith("village_")) towns.push([cx, cz, kind]);
        yield;
      }
      const [sx, sz] = startOf("land", cx, cz), land = (yield* landAt(dimension, sx * 16, sz * 16))?.biome;
      lands.set(land, (lands.get(land) ?? 0) + 1);
      (rows[cx + half] ??= []).push(land);
    }
  })(), "Dichte"));
  const area = (KANTE * CELL / 1000) ** 2, list = map => [...map].sort((a, b) => b[1] - a[1]).map(([k, n]) => `${String(k).replace("minecraft:", "").replace("kingdomsatwar:", "k:")}=${n}`).join(" ");
  say(`Samen ${world.seed}, ${KANTE * KANTE} Felder, ${area.toFixed(1)} km2, ${Date.now() - start} ms`);
  say(`LAND ${list(sums.land)}`);
  say(`TIEFE ${list(sums.deep)}`);
  const biomes = list(lands);
  for (let i = 0; i < biomes.length; i += 900) say(`BIOME ${biomes.slice(i, i + 900)}`);
  // (die Landschaft jedes Felds, je ein Zeichen: Damit lässt sich jede andere Lostabelle nachrechnen, ohne den Server noch einmal zu fragen – tools/kaw/dichte.py)
  const names = [...lands.keys()], sign = land => String.fromCharCode(48 + names.indexOf(land));
  for (let i = 0; i < names.length; i += 12) say(`LEGENDE ${names.slice(i, i + 12).map(name => `${sign(name)}=${name}`).join(" ")}`);
  for (let i = 0; i < rows.length; i += 6) say(`KARTE ${rows.slice(i, i + 6).map(row => row.map(sign).join("")).join("/")}`);
  // Wie viele der ausgelosten Dörfer finden wirklich Platz, und wie rau sind die besten Bauplätze der Reiche?
  let built = 0;
  for (const [cx, cz, kind] of towns) if ((await eagerly(work(chores("overworld", cx, cz), "Vorhaben")))?.some(job => job.kinds[0] === kind)) built++;
  say(`DÖRFER ${built} von ${towns.length} finden Platz`);
  const costs = [];
  let seats = 0;
  for (let i = -7; i < 7; i++) for (let j = -7; j < 7; j++) {
    const seat = lesserSeat(i, j);
    if (!seat) continue;
    seats++;
    const at = await eagerly(work(shifted(dimension, Math.floor(seat.x / CELL), Math.floor(seat.z / CELL), "realm_castle", seat.variant, seat), "Burg"));
    costs.push(at && at.wet <= 0.2 ? at.cost - at.crowded : 999);
  }
  costs.sort((x, y) => x - y);
  say(`BURGEN ${seats} Sitze auf ${((14 * 1.024) ** 2).toFixed(0)} km2; so viele bis Rauheit 8 ${costs.filter(c => c <= 8).length}, 12 ${costs.filter(c => c <= 12).length}, 16 ${costs.filter(c => c <= 16).length}, 20 ${costs.filter(c => c <= 20).length}, 25 ${costs.filter(c => c <= 25).length}, 30 ${costs.filter(c => c <= 30).length}, trocken ${costs.filter(c => c < 999).length}`);
  // Und was baut der Bauhof sonst noch (Buchten, Grenztürme)? Jedes vierte Feld
  const others = new Map();
  let asked = 0;
  for (let cx = -half; cx < half; cx += 2) for (let cz = -half; cz < half; cz += 2) {
    if (Date.now() - start > 1450000) break;
    asked++;
    for (const { kinds: [kind], told, place } of (await eagerly(work(chores("overworld", cx, cz), "Vorhaben"))) ?? []) if (!told && !place) others.set(kind, (others.get(kind) ?? 0) + 1);
  }
  say(`BAUHOF ${asked} Felder, ${(asked * (CELL / 1000) ** 2).toFixed(1)} km2: ${list(others)}`);
  ok(sums.land.size > 20, "genug Arten");
}, { seconds: 1700 });
