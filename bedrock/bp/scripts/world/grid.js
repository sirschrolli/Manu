// Wo der Weltgenerator unsere Bauwerke hinsetzt – aus dem Weltsamen gerechnet, ohne etwas zu laden.
//
// Die Bauwerke der Oberwelt entstehen zusammen mit dem Land (tools/kaw/puzzle.py): je Masche von 256 Blöcken höchstens eins an der Oberfläche („land“) und
// eins tief im Fels („deep“). Das Spiel verteilt sie mit Javas Zufallszahlen (gemessen auf 1.26.71: Ort, Auswahl, Drehung und Spielart stimmten jedes Mal), nur
// ob die Landschaft passt, muss man nachsehen – auch das beantwortet der Weltsamen (climate.js).
//
//   yield* foretell(dimension, "land", cx, cz)     // was in diesem Feld entsteht: { kind, variant, q, x, z, box, natural } oder undefined
//   yield* comingIn(dimension, kasten)             // alles, was in einen Kasten hineinragt
//   yield* seek(dimension, "crypt", ort, 2000)     // das nächste Feld, in dem der Generator so etwas setzt
//   yield* vacant(dimension, kasten)               // steht dort nichts, und kommt auch nichts mehr?
//
// Dörfer stehen zwar im selben Los, ihre Häuser folgen aber jedes für sich dem Land: Sie baut das Script (yard.js) genau dort, wo das Los sie hinlegt. In Land,
// das älter ist als diese Fassung, hat der Generator nichts gesetzt (`isOldLand`).
import { world } from "@minecraft/server";
import { among, biomeOf, ring, tempo } from "./climate.js";
import { PUZZLE } from "./generated/puzzle.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { CELL, isOldLand, placesNear, spin } from "./places.js";

const MASK = (1n << 48n) - 1n, FACTOR = 0x5DEECE66Dn, signed = v => BigInt.asIntN(64, v);
/** Javas Zufallszahlen (java.util.Random) */
class Random {
  constructor(seed) {
    this.seed = (BigInt.asUintN(64, seed) ^ FACTOR) & MASK;
  }
  next(bits) {
    this.seed = (this.seed * FACTOR + 0xBn) & MASK;
    return Number(BigInt.asIntN(32, this.seed >> BigInt(48 - bits)));
  }
  int(n) {
    if ((n & (n - 1)) === 0) return Number((BigInt(n) * BigInt(this.next(31))) >> 31n);
    for (;;) {
      const u = this.next(31), r = u % n;
      if (u - r + (n - 1) < 2 ** 31) return r;
    }
  }
  long() {
    return signed((BigInt(this.next(32)) << 32n) + BigInt(this.next(32)));
  }
}
let seed;
const seeded = () => (seed ??= BigInt(world.seed));

/** Der Chunk, in dem diese Masche ihr Bauwerk hat */
export function startOf(layer, cx, cz) {
  const { spacing, separation, layers } = PUZZLE, r = new Random(signed(BigInt(cx) * 341873128712n + BigInt(cz) * 132897987541n + seeded() + BigInt(layers[layer].salt)));
  const wide = spacing - separation, x = r.int(wide), z = r.int(wide);
  return [cx * spacing + x, cz * spacing + z];
}
/** Die Zufallszahlen eines Chunks: Mit ihnen beginnen die Auswahl und dann noch einmal jedes Bauwerk */
export function chunkRandom(x, z) {
  const r = new Random(seeded()), a = r.long(), b = r.long();
  return new Random(signed((BigInt(x) * a) ^ (BigInt(z) * b) ^ seeded()));
}
/** Je Los: die Biome, in denen es passt (eine Art mit mehreren Bauarten hat mehrere Lose: Eisverlies, Sandgrab …) */
const homes = new Map(Object.values(PUZZLE.layers).flatMap(({ order }) => order).filter(lot => lot[3]).map(lot => [lot, new Set(lot[3])]));
/** Um welche Säule sich eine Spielart dreht („Art/Nummer“ -> [x, z] im Muster) */
const pivots = new Map(Object.values(PUZZLE.anchors).map(([kind, variant, , , , x, z]) => [`${kind}/${variant}`, [x, z]]));

/** Setzt der Generator diese Art selbst (oder legt er nur fest, wo das Script sie baut)? */
export const byGenerator = kind => pivots.has(`${kind}/0`);
/** In welcher Schicht liegt eine Art? undefined: Der Generator kennt sie nicht. */
export const layerOf = kind => Object.keys(PUZZLE.layers).find(layer => PUZZLE.layers[layer].order.some(([k]) => k === kind));

/** Welche Spielarten einer Art in diese Landschaft gehören; undefined: jede */
export function looks(kind, biome) {
  const own = [...homes].filter(([lot]) => lot[0] === kind);
  return own.length > 1 ? own.find(([, biomes]) => biomes.has(biome))?.[0][2] : undefined;
}

/** Was der Generator hier der Reihe nach versuchte, bis er sich für nichts entscheidet: Es entsteht das Erste, dessen Landschaft passt. Lose:
 *  [Art, Gewicht, Spielarten, Biome, in der Tiefe auch die Höhe von – bis] */
export function draws(layer, x, z) {
  const out = [], pick = chunkRandom(x, z), left = PUZZLE.layers[layer].order.slice();
  for (let total = left.reduce((sum, e) => sum + e[1], 0); left.length;) {
    let roll = pick.int(total), i = 0;
    for (; i < left.length - 1; i++) if ((roll -= left[i][1]) < 0) break;
    if (left[i][0] === "nothing") break;
    out.push(left[i]);
    total -= left[i][1];
    left.splice(i, 1);
  }
  return out;
}
/** Der ganze Kasten einer Spielart: [x0, y0, z0, x1, y1, z1] */
function boxOf(kind, variant) {
  const spec = SITES[kind].variants[variant], whole = spec.box ?? spec.whole;
  if (whole) return whole;
  const parts = spec.parts ?? [spec];
  return [0, 1, 2, 3, 4, 5].map(i => Math[i < 3 ? "min" : "max"](...parts.map(p => p.box[i])));
}
/** In welcher Höhe der Generator etwas Tiefes ansetzt: Das würfelt er zuerst; an der Oberfläche zählt das Land. */
const depth = ([, , , , range], random) => (range ? range[0] + random.int(range[1] - range[0] + 1) : undefined);
/** Wie dieses Bauwerk in diesem Chunk steht: Drehung, Spielart, Ursprung, Kasten */
function lie(layer, lot, x, z) {
  const own = chunkRandom(x, z), [kind, , variants] = lot, y = depth(lot, own), turn = own.int(4), variant = variants[own.int(variants.length)], pivot = pivots.get(`${kind}/${variant}`), q = pivot ? turn : 0;
  const [px, pz] = pivot ? spin(...pivot, q) : [0, 0], at = { x: x * 16 - px, z: z * 16 - pz }, [x0, , z0, x1, , z1] = boxOf(kind, variant), [ax, az] = spin(x0, z0, q), [bx, bz] = spin(x1, z1, q);
  return { layer, lot, kind, variant, q, ...at, y, natural: Boolean(pivot), start: [x * 16, z * 16],
    box: { x0: at.x + Math.min(ax, bx), z0: at.z + Math.min(az, bz), x1: at.x + Math.max(ax, bx), z1: at.z + Math.max(az, bz) } };
}

/** Welches Los hier gewinnt, wenn der Generator die Landschaft bei x, z (Blöcke) abliest; `up`: in der Tiefe so viel höher */
function* winner(dimension, order, x, z, y, up = 0) {
  for (const lot of order) if (homes.get(lot).has(yield* biomeOf(dimension, x, z, y(lot) === undefined ? undefined : y(lot) + up))) return lot;
  return undefined;
}
/** Steht es auch dann fest, wenn die Grenze einer Landschaft gleich nebenan verläuft? (Das Spiel liest sie auf vier Blöcke genau ab, einen Block neben der Ecke:
 *  Dort irrt sich die Vorhersage in einem von achtzig Feldern. Eine Karte weist nur dorthin, wo kein Zweifel ist.) */
function* certain(dimension, { layer, lot, start: [x, z] }) {
  const order = draws(layer, x >> 4, z >> 4), y = one => depth(one, chunkRandom(x >> 4, z >> 4));
  return (yield* winner(dimension, order, x - 1, z - 1, y, 1)) === lot && (!lot[4] || (yield* winner(dimension, order, x, z, y, -1)) === lot);
}

/** Schon Vorhergesagtes: Es ändert sich nie („Schicht/Feld“ -> wie `foretell`, oder null) */
const told = new Map();
/** Was der Generator in diesem Feld der Oberwelt setzt (in Land, das er noch erzeugen wird oder in dieser Fassung erzeugt hat). `old`: auch in Feldern, die eine ältere
 *  Fassung schon erledigt hat – dort gilt es nur für den Teil, den damals niemand erkundet hat. */
export function* foretell(dimension, layer, cx, cz, { old = false } = {}) {
  if (!old && isOldLand("overworld", cx, cz)) return undefined;
  const key = `${layer}/${cx},${cz}`, before = told.get(key);
  if (before !== undefined) return before ?? undefined;
  const [x, z] = startOf(layer, cx, cz);
  let found;
  for (const lot of draws(layer, x, z)) {
    if (!homes.get(lot).has(yield* biomeOf(dimension, x * 16, z * 16, depth(lot, chunkRandom(x, z))))) continue;
    found = lie(layer, lot, x, z);
    break;
  }
  if (told.size > 3000) told.clear();
  told.set(key, found ?? null);
  return found;
}

/** Was in einen Kasten der Oberwelt hineinragt (auch Dörfer, die das Script dort noch baut) */
export function* comingIn(dimension, { x0, z0, x1, z1 }) {
  const out = [];
  // (es sitzt höchstens 144 Blöcke von der Ecke seines Felds und reicht höchstens 80 weiter)
  for (let cx = Math.floor((x0 - 224) / CELL); cx <= Math.floor((x1 + 80) / CELL); cx++) {
    for (let cz = Math.floor((z0 - 224) / CELL); cz <= Math.floor((z1 + 80) / CELL); cz++) {
      const found = yield* foretell(dimension, "land", cx, cz, { old: true }), b = found?.box;
      if (!found?.natural && isOldLand("overworld", cx, cz)) continue;
      if (b && b.x0 <= x1 && b.x1 >= x0 && b.z0 <= z1 && b.z1 >= z0) out.push(found);
    }
  }
  return out;
}

/** Alles, was in einen Kasten der Oberwelt hineinragt, ob es schon steht, vorgemerkt ist oder erst noch entsteht: [{ x0, z0, x1, z1 }]. `except`: Kennung eines
 *  Orts, der nicht zählt; `villages`: auch Dörfer, die der Bauhof erst noch baut */
export function* builtUp(dimension, box, { except, villages = true } = {}) {
  const { x0, z0, x1, z1 } = box, middle = { x: (x0 + x1) / 2, z: (z0 + z1) / 2 }, far = Math.hypot(x1 - x0, z1 - z0) / 2 + 110;
  const out = placesNear(dimension, middle, far, undefined, true).filter(place => place.id !== except && !(place.kind in RULES.depths)).map(place => place.box);
  for (const { natural, box: b } of yield* comingIn(dimension, box)) if (natural || villages) out.push(b);
  return out.filter(b => b.x0 <= x1 && b.x1 >= x0 && b.z0 <= z1 && b.z1 >= z0);
}
/** Ist dieser Kasten der Oberwelt frei von Bauwerken – auch von allen, die dort erst noch entstehen? */
export function* vacant(dimension, box) {
  return !(yield* builtUp(dimension, box)).length;
}

/** Das nächste Feld, in dem der Generator eine Art setzt, höchstens `radius` Blöcke weit: wie `foretell`, dazu cx, cz, d. `wanted(told)`: gefällt es? */
export function* seek(dimension, kind, { x, z }, radius, wanted = () => true) {
  const layer = layerOf(kind), mx = Math.floor(x / CELL), mz = Math.floor(z / CELL);
  if (!layer) return undefined;
  let best;
  for (let r = 0, n = 0; (r - 1) * CELL <= radius; r++) {
    if (best && best.d < (r - 1) * CELL) break;
    for (const [i, j] of ring(r)) {
      if (++n % 12 === 0) yield tempo.rest;
      const cx = mx + i, cz = mz + j, [sx, sz] = startOf(layer, cx, cz), d = Math.hypot(sx * 16 - x, sz * 16 - z);
      if (d > radius || (best && d >= best.d)) continue;
      // fast immer kommt vorher „nichts“ – dann braucht es keine Frage nach der Landschaft
      const order = draws(layer, sx, sz);
      if (!order.some(lot => lot[0] === kind) || isOldLand("overworld", cx, cz)) continue;
      for (const [k, lot] of order.entries()) {
        if (lot[0] !== kind) continue;
        // (tief unten hat jedes Los seine eigene Höhe: Dann hilft nur nachsehen)
        const before = lot[4] ? [] : order.slice(0, k).map(e => homes.get(e)), fits = lot[3].filter(biome => !before.some(set => set.has(biome)));
        yield tempo.rest;
        if (!fits.length || !among(dimension, fits, sx * 16, sz * 16, depth(lot, chunkRandom(sx, sz)))) continue;
        // (genau weiß es erst die Vorhersage: In Höhe 64 kann unter einem Berg eine Höhlenlandschaft geantwortet haben)
        const real = yield* foretell(dimension, layer, cx, cz);
        if (real?.lot === lot && wanted({ ...real, cx, cz, d }) && (yield* certain(dimension, real))) best = { ...real, cx, cz, d };
        break;
      }
    }
  }
  return best;
}
