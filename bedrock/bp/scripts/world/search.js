// Das nächste Bauwerk einer Art – für Karten, Aufträge, Kompasse und Rätsel: eins, das schon steht oder vorgemerkt ist, sonst das nächste, das der
// Weltgenerator dort setzt (grid.js rechnet es aus dem Weltsamen), sonst eins, das der Bauhof in das nächste freie Feld im passenden Biom stellt (yard.js).
import { closest, ring } from "./climate.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { comingIn, layerOf, seek } from "./grid.js";
import { work } from "./pace.js";
import { CELL, cellPlaces, enter, entryAt, isSettled, placesNear, PLANNED, worldOf } from "./places.js";
import { seatIn } from "./realms.js";
import { reach } from "./spot.js";
import { reserve } from "./unique.js";

/** Weiter als so viele Blöcke sucht niemand; und weiter als WALK schickt ein Auftrag niemanden zu etwas, das der Bauhof auch näher bauen könnte */
const FARTHEST = 3200, WALK = 2200;
/** Welten, die ihr Gelände selbst erzeugen, bauen ihre Bauwerke gleich mit (worlds/sites.js): Name -> Suche nach dem nächsten Bauwerk einer Art */
export const PRIVATE = new Map();

/** Zwischen der Hauptinsel und den äußeren Inseln des Ends ist tausend Blöcke weit nichts als Leere. */
export const hollow = (name, cx, cz) => name === "end" && Math.hypot((cx + 0.5) * CELL, (cz + 0.5) * CELL) < 1060;

/** Merkt vor, was der Weltgenerator in einem Feld setzt (`g`: Er tut es selbst; ohne: Das Script baut es genau dort). */
function promise(told) {
  const { cx, cz, kind, variant, q, x, z, natural, layer } = told, name = "overworld";
  for (const place of cellPlaces(name, cx, cz)) if (place.kind === kind) return place;
  const own = layer === "deep" ? "t" : "", extra = own || !entryAt(name, cx, cz) ? own : "n";
  return enter(name, cx, cz, { k: kind, v: variant, p: [x, 64, z], s: PLANNED, ...(natural && { g: 1, ...(q && { q }) }) }, extra);
}

/** Ein freies Feld im nächsten passenden Biom: Dort baut der Bauhof. */
function* elsewhere(name, dimension, kind, location, most) {
  const biomes = RULES.homes[kind] ?? [], r = reach(kind) + 12, mx = Math.floor(location.x / CELL), mz = Math.floor(location.z / CELL);
  const near = biomes.length && (yield* closest(dimension, biomes, location.x, location.z, most));
  if (!near) return undefined;
  let best;
  for (let i = 0; (i - 1) * CELL <= most; i++) {
    if (best && best.d < (i - 1) * CELL) break;
    for (const [a, b] of ring(i)) {
      const cx = mx + a, cz = mz + b, middle = { x: (cx + 0.5) * CELL, z: (cz + 0.5) * CELL }, d = Math.hypot(middle.x - location.x, middle.z - location.z);
      // (näher als das nächste passende Biom gibt es nichts zu finden)
      if (d < near.d - CELL || (best && d >= best.d) || hollow(name, cx, cz) || isSettled(name, cx, cz) || entryAt(name, cx, cz) || (name === "overworld" && seatIn(cx, cz))) continue;
      const at = yield* closest(dimension, biomes, middle.x, middle.z, 56);
      yield;
      if (!at || (name === "overworld" && (yield* comingIn(dimension, { x0: at.x - r, z0: at.z - r, x1: at.x + r, z1: at.z + r })).length)) continue;
      best = { x: at.x, z: at.z, d };
    }
  }
  return best && reserve(name, kind, best.x, best.z);
}

/**
 * Das nächste Bauwerk einer Art als Place (oder undefined). `within`: So nah muss eins liegen, das schon bekannt ist (0: Es soll ein neues sein);
 * `reach`: So weit wird gesucht.
 */
export async function nearest(kind, dimension, location, { within = 1500, reach: far = FARTHEST } = {}) {
  const name = worldOf(dimension);
  if (PRIVATE.has(name)) return PRIVATE.get(name)(kind, location, within);
  const known = placesNear(dimension, location, within, kind, true)[0];
  if (known || !name || !SITES[kind] || RULES.alone[kind]) return known ?? placesNear(dimension, location, 20000, kind, true)[0];
  return work((function* () {
    const layer = name === "overworld" && layerOf(kind), unseen = ({ cx, cz }) => within > 0 || ![...cellPlaces(name, cx, cz)].some(place => place.kind === kind);
    const told = layer && (yield* seek(dimension, kind, location, Math.min(far, WALK), unseen));
    if (told) return promise(told);
    const own = yield* elsewhere(name, dimension, kind, location, Math.min(far, WALK));
    if (own) return own;
    const distant = layer && far > WALK && (yield* seek(dimension, kind, location, Math.min(far, 8192), unseen));
    return distant ? promise(distant) : yield* elsewhere(name, dimension, kind, location, Math.min(far, 8192));
  })(), "Suche");
}
