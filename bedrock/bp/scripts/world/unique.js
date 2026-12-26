// Was es in der Oberwelt nur einmal gibt: sechs Drachennester, der Siegelkreis, das versunkene Atoll und die Stammburgen der vier großen Reiche. Beim ersten Mal
// werden ihre Plätze gesucht und vorgemerkt – aus dem Weltsamen, ohne etwas zu laden, und in kleinen Schritten. Gebaut wird erst, wenn jemand hinkommt (yard.js).
import { world } from "@minecraft/server";
import { closest, deeper } from "./climate.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { builtUp } from "./grid.js";
import { trace } from "./load.js";
import { plot } from "./plot.js";
import { CELL, enter, entryAt, isSettled, placesNear, PLANNED, strike, WORLDS } from "./places.js";
import { Dice } from "./random.js";
import { drowned, greatSeats } from "./realms.js";
import { span } from "./spot.js";

const cell = v => Math.floor(v / CELL);
/** Merkt ein Bauwerk für ein Feld vor; gebaut wird es, wenn jemand in die Nähe kommt. */
export const reserve = (name, kind, x, z, extra = {}) => enter(name, cell(x), cell(z), { k: kind, p: [Math.round(x), 64, Math.round(z)], s: PLANNED, ...extra });

/** Drachennester: jedes in seinem Sechstel, so weit draußen wie in Java */
const SECTORS = ["fire", "ice", "lightning", "nature", "earth", "water"].map(e => `${e}_dragon_lair`);
const free = (x, z) => !isSettled("overworld", cell(x), cell(z)) && !entryAt("overworld", cell(x), cell(z)) && Math.hypot(x, z) > 160;
/** Der beste Platz im Umkreis: eben, trocken (außer im Meer), in einem freien Feld und nicht dort, wo der Weltgenerator etwas setzt: { x, z } oder undefined */
export function* aside(dimension, kind, { x, z }, variant = 0) {
  const far = 192, around = { x0: x - far - 80, z0: z - far - 80, x1: x + far + 80, z1: z + far + 80 };
  const taken = (yield* builtUp(dimension, around)).map(b => ({ x0: b.x0 - 12, z0: b.z0 - 12, x1: b.x1 + 12, z1: b.z1 + 12 }));
  if (["land", "rock"].includes(SITES[kind].ground)) {
    const found = yield* plot(dimension, kind, { x, z, variant, far, allowed: free, taken, biomes: RULES.homes[kind], most: 80 });
    return found && found.wet < 0.3 && found.cost < 40 ? found : undefined;
  }
  // (auf dem Meer und an seinem Grund sagt die Höhe nichts: Dort zählt nur, dass nichts im Weg ist)
  const size = span(SITES[kind].variants[variant]);
  for (const out of [0, 48, 96, 144, 192]) {
    for (let k = 0; k < (out ? 8 : 1); k++) {
      const px = Math.round(x + Math.cos((k * Math.PI) / 4) * out), pz = Math.round(z + Math.sin((k * Math.PI) / 4) * out);
      if (free(px, pz) && !taken.some(b => px + size[0] <= b.x1 && px + size[2] >= b.x0 && pz + size[1] <= b.z1 && pz + size[3] >= b.z0)) return { x: px, z: pz };
    }
  }
  return undefined;
}

export function* findUnique() {
  const dimension = world.getDimension(WORLDS.overworld), dice = new Dice(0x0e57), base = dice.next() * Math.PI * 2;
  const wanted = [...SECTORS.map((kind, i) => [kind, base + (i * Math.PI) / 3, 0.5]), ["seal_circle", dice.next() * Math.PI * 2, Math.PI], ["sunken_atoll", dice.next() * Math.PI * 2, Math.PI]];
  for (const [kind, angle, wide] of wanted) {
    if (!SITES[kind] || placesNear(dimension, { x: 0, z: 0 }, 6000, kind, true).length) continue;
    const [low, high] = RULES.alone[kind], middle = (low + high) / 2, biomes = RULES.homes[kind];
    let best;
    // erst im eigenen Sechstel, dann ringsum: Wo liegt das passende Biom in der richtigen Entfernung?
    for (let i = 0; i < 18 && !best; i++) {
      const a = angle + (i < 6 ? (dice.next() - 0.5) * 2 * wide : ((i - 6) * Math.PI) / 6), r = i % 2 ? middle : dice.range(low, high);
      const found = yield* closest(dimension, biomes, Math.round(Math.cos(a) * r), Math.round(Math.sin(a) * r), i < 6 ? 640 : 1024);
      if (!found) continue;
      // ein Stück weiter hinein ins Biom, nicht genau auf die Grenze
      const at = yield* aside(dimension, kind, yield* deeper(dimension, biomes, found)), far = at && Math.hypot(at.x, at.z);
      if (at && far > low * 0.8 && far < high * 1.2) best = at;
    }
    // findet sich kein passendes Biom, dann eben irgendwo in der richtigen Entfernung
    for (let i = 0; i < 30 && !best; i++) {
      const a = angle + (dice.next() - 0.5) * 2 * wide, r = dice.range(low, high);
      best = yield* aside(dimension, kind, { x: Math.cos(a) * r, z: Math.sin(a) * r });
    }
    if (best) reserve("overworld", kind, best.x, best.z);
    trace("einmalig", kind, best && [best.x, best.z], best ? "" : "ohne Platz");
    yield 4;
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
