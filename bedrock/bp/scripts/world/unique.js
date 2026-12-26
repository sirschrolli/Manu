// Was es in der Oberwelt nur einmal gibt: sechs Drachennester, der Siegelkreis, das versunkene Atoll und die Stammburgen der vier großen Reiche. Beim ersten Mal
// werden ihre Plätze gesucht (wie in Java von innen nach außen, rings.js) und vorgemerkt – aus dem Weltsamen, ohne etwas zu laden, und in kleinen Schritten. Gebaut wird
// erst, wenn jemand hinkommt (yard.js).
import { world } from "@minecraft/server";
import { closest, deeper, everywhere, nearby, SEAS } from "./climate.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { builtUp } from "./grid.js";
import { trace } from "./load.js";
import { plot } from "./plot.js";
import { CELL, enter, entryAt, isSettled, placesNear, PLANNED, strike, WORLDS } from "./places.js";
import { drowned, greatSeats } from "./realms.js";
import { bearings, HOW, NESTS, rounds, samples } from "./rings.js";
import { span } from "./spot.js";

const cell = v => Math.floor(v / CELL);
/** Merkt ein Bauwerk für ein Feld vor; gebaut wird es, wenn jemand in die Nähe kommt. */
export const reserve = (name, kind, x, z, extra = {}) => enter(name, cell(x), cell(z), { k: kind, p: [Math.round(x), 64, Math.round(z)], s: PLANNED, ...extra });

const free = (x, z) => !isSettled("overworld", cell(x), cell(z)) && !entryAt("overworld", cell(x), cell(z)) && Math.hypot(x, z) > 160;
/** Der beste Platz im Umkreis: eben, trocken (außer im Meer), in einem freien Feld und nicht dort, wo der Weltgenerator etwas setzt: { x, z } oder undefined */
export function* aside(dimension, kind, { x, z }, variant = 0, far = 192) {
  const around = { x0: x - far - 80, z0: z - far - 80, x1: x + far + 80, z1: z + far + 80 };
  const taken = yield* builtUp(dimension, around);
  if (["land", "rock"].includes(SITES[kind].ground)) {
    const found = yield* plot(dimension, kind, { x, z, variant, far, allowed: free, taken, biomes: RULES.homes[kind], most: 80 });
    return found && found.wet < 0.3 && found.cost - found.crowded < 40 ? found : undefined;
  }
  // (auf dem Meer und an seinem Grund sagt die Höhe nichts: Dort zählt nur, dass nichts im Weg ist)
  const size = span(SITES[kind].variants[variant]);
  for (let out = 0; out <= far; out += 48) {
    for (let k = 0; k < (out ? 8 : 1); k++) {
      const px = Math.round(x + Math.cos((k * Math.PI) / 4) * out), pz = Math.round(z + Math.sin((k * Math.PI) / 4) * out);
      if (free(px, pz) && !taken.some(b => px + size[0] <= b.x1 + 12 && px + size[2] >= b.x0 - 12 && pz + size[1] <= b.z1 + 12 && pz + size[3] >= b.z0 - 12)) return { x: px, z: pz };
    }
  }
  return undefined;
}

/** So weit rückt etwas Einmaliges von der Stelle ab, die Java nähme, damit es eben steht und niemandem im Weg */
const ASIDE = 96;
/** Der erste Platz, den Java nähme (rings.js): von innen nach außen, ganz in der richtigen Landschaft, `others` ({ x, z }) nicht zu nah. */
function* innermost(dimension, kind, angle, others) {
  const biomes = RULES.homes[kind], { apart = 0, inland } = HOW[kind], cells = new Map(), bad = [];
  // (erst eine billige Frage je Feld: Kommt die Landschaft hier überhaupt vor?)
  const perhaps = function* (cx, cz) {
    const key = `${cx},${cz}`;
    if (!cells.has(key)) cells.set(key, yield* nearby(dimension, biomes, (cx + 0.5) * CELL, (cz + 0.5) * CELL));
    return cells.get(key);
  };
  for (const pass of [0, 1]) {
    for (const [x, z] of rounds(kind, angle, pass)) {
      if (others.some(o => Math.hypot(o.x - x, o.z - z) < apart) || bad.some(b => Math.hypot(b[0] - x, b[1] - z) < ASIDE)) continue;
      if (!(yield* perhaps(cell(x), cell(z))) || !(yield* everywhere(dimension, biomes, [[x, z]]))) continue;
      // (Landesinneres: Das Meer ist wenigstens hundertdreißig Blöcke weit weg)
      if (inland && (yield* nearby(dimension, SEAS, x, z))) continue;
      if (!(yield* everywhere(dimension, biomes, samples(kind, x, z)))) continue;
      const at = yield* aside(dimension, kind, { x, z }, 0, ASIDE);
      if (at) return at;
      bad.push([x, z]);
    }
  }
  return undefined;
}

export function* findUnique() {
  const dimension = world.getDimension(WORLDS.overworld), nests = [];
  for (const [kind, angle] of bearings()) {
    if (!SITES[kind]) continue;
    let [best] = placesNear(dimension, { x: 0, z: 0 }, 9000, kind, true);
    if (!best) {
      best = yield* innermost(dimension, kind, angle, nests);
      // findet sich kein passendes Biom, dann in seiner Richtung, so nah es geht
      const spare = rounds(kind, angle, 0);
      for (let i = 0; i < 200 && !best; i++) {
        const [x, z] = spare.next().value ?? [];
        if (i % 5 === 0 && x !== undefined) best = yield* aside(dimension, kind, { x, z });
      }
      if (best) reserve("overworld", kind, best.x, best.z);
      trace("einmalig", kind, best && [best.x, best.z], best ? Math.round(Math.hypot(best.x, best.z)) : "ohne Platz");
      yield 4;
    }
    if (best && NESTS.includes(kind)) nests.push(best);
  }
  // Die vier Stammburgen: jede genau einmal, gleich in welchem Feld sie ihr Biom gefunden hat (in Welten bis Weihnachten 2026 konnte eine doppelt vorgemerkt sein)
  for (const seat of greatSeats()) {
    const all = placesNear(dimension, seat, 4000, "realm_castle", true).filter(place => place.entry.r === seat.id), home = all.find(place => place.standing) ?? all[0];
    for (const place of all) {
      const [field, extra] = place.key.split("/"), [cx, cz] = field.split(",").map(Number);
      if (place !== home && !place.standing) strike("overworld", cx, cz, extra);
    }
    drowned.delete(seat.id);
    if (home) continue;
    const near = yield* closest(dimension, RULES.homes.realm_castle, seat.x, seat.z, 1024);
    let at;
    for (const spot of [near && (yield* deeper(dimension, RULES.homes.realm_castle, near)), seat, { x: seat.x + 320, z: seat.z }, { x: seat.x - 320, z: seat.z }, { x: seat.x, z: seat.z + 320 }, { x: seat.x, z: seat.z - 320 }]) {
      at ??= spot && (yield* aside(dimension, "realm_castle", spot, seat.variant));
    }
    if (at) reserve("overworld", "realm_castle", at.x, at.z, { v: seat.variant, r: seat.id });
    trace("Stammburg", seat.id, at ? `${at.x},${at.z}` : "ohne Platz");
    yield 4;
  }
}
