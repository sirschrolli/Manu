// Wo der Weltgenerator unsere Bauwerke hinsetzt – aus dem Weltsamen gerechnet, ohne etwas zu laden.
//
// Die Bauwerke der Oberwelt entstehen zusammen mit dem Land (tools/kaw/puzzle.py): je Masche von 256 Blöcken höchstens eins an der Oberfläche („land“) und
// eins tief im Fels („deep“). Das Spiel verteilt sie mit Javas Zufallszahlen (gemessen auf 1.26.71: Ort, Auswahl, Drehung und Spielart stimmten jedes Mal), nur
// ob die Landschaft passt, muss man nachsehen – auch das beantwortet der Weltsamen (climate.js).
//
//   yield* foretell(dimension, "land", cx, cz)     // was in diesem Feld entsteht: { kind, variant, q, x, z, box, natural } oder undefined
//   yield* tales(dimension, "land", cx, cz)        // alles, was dort stehen kann: am Rand älteren Landes auch, was eine frühere Fassung setzte
//   yield* comingIn(dimension, kasten)             // alles, was in einen Kasten hineinragt
//   yield* seek(dimension, "crypt", ort, 2000)     // das nächste Feld, in dem der Generator so etwas setzt
//   yield* vacant(dimension, kasten)               // steht dort nichts, und kommt auch nichts mehr?
//
// Ändern sich die Lose, setzt der Generator in neuem Land anderes als in dem Land daneben, das eine frühere Fassung erzeugt hat. Darum kennt das Paket jede Tabelle, die je
// ausgeliefert wurde (tools/kaw/lose.json). Der Chunk, in dem ein Feld sein Bauwerk hat, bleibt immer derselbe: Dort steht das eine oder das andere, nie beides nebeneinander.
//
// Dörfer stehen zwar im selben Los, ihre Häuser folgen aber jedes für sich dem Land: Sie baut das Script (yard.js) genau dort, wo das Los sie hinlegt. In Land,
// das älter ist als diese Fassung, hat der Generator nichts gesetzt (`isOldLand`).
import { among, biomeOf, ring, tempo } from "./climate.js";
import { formerEditions } from "./era.js";
import { PUZZLE } from "./generated/puzzle.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { ageing, CELL, isOldLand, placesNear, spin } from "./places.js";
import { JavaRandom, signed, worldSeed } from "./random.js";

/** Der Chunk, in dem diese Masche ihr Bauwerk hat */
export function startOf(layer, cx, cz) {
  const { spacing, separation, layers } = PUZZLE, r = new JavaRandom(signed(BigInt(cx) * 341873128712n + BigInt(cz) * 132897987541n + worldSeed() + BigInt(layers[layer].salt)));
  const wide = spacing - separation, x = r.int(wide), z = r.int(wide);
  return [cx * spacing + x, cz * spacing + z];
}
/** Die Zufallszahlen eines Chunks: Mit ihnen beginnen die Auswahl und dann noch einmal jedes Bauwerk */
export function chunkRandom(x, z) {
  const r = new JavaRandom(worldSeed()), a = r.long(), b = r.long();
  return new JavaRandom(signed((BigInt(x) * a) ^ (BigInt(z) * b) ^ worldSeed()));
}
/** Je Ausgabe der Lostabelle: Schicht -> Lose. In einer früheren steht statt eines Loses, das es noch gibt, nur dessen Nummer: [Nummer, Gewicht, Spielarten] */
const tables = new Map([[PUZZLE.edition, Object.fromEntries(Object.entries(PUZZLE.layers).map(([layer, { order }]) => [layer, order]))]]);
for (const [edition, layers] of Object.entries(PUZZLE.former)) {
  const now = tables.get(PUZZLE.edition);
  tables.set(Number(edition), Object.fromEntries(Object.entries(layers).map(([layer, order]) => [layer, order.map(lot => {
    const same = now[layer][lot[0]];
    return same ? [same[0], lot[1], lot[2] ?? same[2], ...same.slice(3)] : lot;
  })])));
}
/** Je Los: die Biome, in denen es passt (eine Art mit mehreren Bauarten hat mehrere Lose: Eisverlies, Sandgrab …) */
const homes = new Map([...tables.values()].flatMap(layers => Object.values(layers).flat()).filter(lot => lot[3]).map(lot => [lot, new Set(lot[3])]));
/** Um welche Säule sich eine Spielart dreht („Art/Nummer“ -> [x, z] im Muster) */
const pivots = new Map(Object.values(PUZZLE.anchors).map(([kind, variant, , , , x, z]) => [`${kind}/${variant}`, [x, z]]));

/** Die Ecke des Chunks, auf der ein Bauwerk des Generators sitzt („x,z“); undefined: Er setzt diese Spielart nicht. In allen Fassungen hat ein Feld dafür denselben Chunk. */
export function cornerOf(kind, variant, q, { x, z }) {
  const pivot = pivots.get(`${kind}/${variant}`);
  if (!pivot) return undefined;
  const [px, pz] = spin(...pivot, q);
  return `${x + px},${z + pz}`;
}

/** Setzt der Generator diese Art selbst (oder legt er nur fest, wo das Script sie baut)? */
export const byGenerator = kind => pivots.has(`${kind}/0`);
/** In welcher Schicht liegt eine Art? undefined: Der Generator kennt sie nicht. */
export const layerOf = kind => Object.keys(PUZZLE.layers).find(layer => PUZZLE.layers[layer].order.some(([k]) => k === kind));

/** Welche Spielarten einer Art in diese Landschaft gehören; undefined: jede */
export function looks(kind, biome) {
  const own = Object.values(tables.get(PUZZLE.edition)).flat().filter(lot => lot[0] === kind).map(lot => [lot, homes.get(lot)]);
  return own.length > 1 ? own.find(([, biomes]) => biomes.has(biome))?.[0][2] : undefined;
}

/** Was der Generator hier der Reihe nach versuchte, bis er sich für nichts entscheidet: Es entsteht das Erste, dessen Landschaft passt. Lose:
 *  [Art, Gewicht, Spielarten, Biome, in der Tiefe auch die Höhe von – bis] */
export function draws(layer, x, z, edition = PUZZLE.edition) {
  const out = [], pick = chunkRandom(x, z), left = tables.get(edition)[layer].slice();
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
  return { layer, lot, kind, variant, q, ...at, y, edition: tables.get(PUZZLE.edition)[layer].includes(lot) ? PUZZLE.edition : 0, natural: Boolean(pivot), start: [x * 16, z * 16],
    box: { x0: at.x + Math.min(ax, bx), z0: at.z + Math.min(az, bz), x1: at.x + Math.max(ax, bx), z1: at.z + Math.max(az, bz) } };
}

/** Was in der Reihe noch nach diesem Bauwerk kam, als eine frühere Fassung es gelost hat (cellars.js): wie `foretell` */
export function runnersUp(place) {
  const { kind, turn: q, entry: { v = 0, e: edition = formerEditions()[0] } } = place, corner = cornerOf(kind, v, q, place);
  if (!corner || !tables.has(edition)) return [];
  const [x, z] = corner.split(",").map(n => Number(n) >> 4), all = draws("land", x, z, edition), i = all.findIndex(lot => lot[0] === kind && lot[2].includes(v));
  return i < 0 ? [] : all.slice(i + 1).map(lot => lie("land", lot, x, z)).filter(told => told.natural);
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

/** Schon Vorhergesagtes: Es ändert sich nie („Ausgabe/Schicht/Feld“ -> wie `foretell`, oder null) */
const told = new Map();
/** Was der Generator in diesem Feld der Oberwelt setzt (in Land, das er noch erzeugen wird oder in dieser Fassung erzeugt hat). `old`: auch in Feldern, die eine ältere
 *  Fassung schon erledigt hat – dort gilt es nur für den Teil, den damals niemand erkundet hat. `edition`: was eine frühere Lostabelle dort setzte */
export function* foretell(dimension, layer, cx, cz, { old = false, edition = PUZZLE.edition } = {}) {
  if (!old && isOldLand("overworld", cx, cz)) return undefined;
  const key = `${edition}/${layer}/${cx},${cz}`, before = told.get(key);
  if (before !== undefined) return before ?? undefined;
  const [x, z] = startOf(layer, cx, cz);
  let found;
  for (const lot of draws(layer, x, z, edition)) {
    if (!homes.get(lot).has(yield* biomeOf(dimension, x * 16, z * 16, depth(lot, chunkRandom(x, z))))) continue;
    found = lie(layer, lot, x, z);
    break;
  }
  if (told.size > 3000) told.clear();
  told.set(key, found ?? null);
  return found;
}

/** So viele Felder weit reicht Land über das hinaus, was der Bauhof von ihm schon gesehen hat: So weit kann jemand blicken */
const SIGHT = 2;
const rims = new Map();
let asked = 0;
/** Liegt in diesem Feld oder dicht daneben Land aus einer früheren Fassung? (Das ändert sich nach dem Laden der Welt nicht mehr) */
export function beside(cx, cz) {
  if (asked !== ageing || rims.size > 6000) rims.clear();
  asked = ageing;
  const key = `${cx},${cz}`;
  let found = rims.get(key);
  if (found !== undefined) return found;
  found = false;
  for (let i = -SIGHT; i <= SIGHT && !found; i++) for (let j = -SIGHT; j <= SIGHT && !found; j++) found = isOldLand("overworld", cx + i, cz + j);
  rims.set(key, found);
  return found;
}
const alike = (a, b) => a?.kind === b?.kind && a?.variant === b?.variant;
/** Welche früheren Fassungen in diesem Feld etwas gesetzt haben könnten */
const earlier = (cx, cz) => {
  const all = formerEditions().filter(edition => tables.has(edition));
  return all.length && beside(cx, cz) ? all : [];
};
/** Alles, was in diesem Feld stehen kann, das Neueste zuerst: was diese Fassung setzt, und wo älteres Land liegt oder gleich daneben, auch, was die früheren dort setzten */
export function* tales(dimension, layer, cx, cz) {
  const out = [];
  for (const edition of [PUZZLE.edition, ...earlier(cx, cz)]) {
    const found = yield* foretell(dimension, layer, cx, cz, { old: true, edition });
    if (found && !out.some(other => alike(other, found))) out.push(found);
  }
  return out;
}
/** Ein vorgemerkter Ort, den nur eine frühere Lostabelle hierher gesetzt hätte: wie `foretell`. undefined: Der Weltgenerator setzt es auch heute, oder es war nie seine Sache */
export function* formerly({ kind, entry: { v = 0 }, x, z, key, dimension }) {
  const layer = byGenerator(kind) && layerOf(kind), [cx, cz] = key.split("/")[0].split(",").map(Number);
  if (!layer) return undefined;
  const same = told => told?.natural && told.kind === kind && told.variant === v && Math.hypot(told.x - x, told.z - z) < 12;
  if (same(yield* foretell(dimension, layer, cx, cz, { old: true }))) return undefined;
  for (const edition of formerEditions().filter(one => tables.has(one))) {
    const told = yield* foretell(dimension, layer, cx, cz, { old: true, edition });
    if (same(told)) return told;
  }
  return undefined;
}
/** Setzten hier alle Fassungen dasselbe? (Sonst weiß man erst an Ort und Stelle, ob das Land schon stand: Dorthin weist keine Karte.) */
function* settled(dimension, layer, cx, cz) {
  const before = earlier(cx, cz), now = before.length && (yield* foretell(dimension, layer, cx, cz, { old: true }));
  for (const edition of before) if (!alike(now, yield* foretell(dimension, layer, cx, cz, { old: true, edition }))) return false;
  return true;
}

/** Was in einen Kasten der Oberwelt hineinragt (auch Dörfer, die das Script dort noch baut) */
export function* comingIn(dimension, { x0, z0, x1, z1 }) {
  const out = [];
  // (es sitzt höchstens 144 Blöcke von der Ecke seines Felds und reicht höchstens 80 weiter)
  for (let cx = Math.floor((x0 - 224) / CELL); cx <= Math.floor((x1 + 80) / CELL); cx++) {
    for (let cz = Math.floor((z0 - 224) / CELL); cz <= Math.floor((z1 + 80) / CELL); cz++) {
      for (const found of yield* tales(dimension, "land", cx, cz)) {
        const b = found.box;
        if (!found.natural && isOldLand("overworld", cx, cz)) continue;
        if (b.x0 <= x1 && b.x1 >= x0 && b.z0 <= z1 && b.z1 >= z0) out.push(found);
      }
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
        if (real?.lot === lot && wanted({ ...real, cx, cz, d }) && (yield* certain(dimension, real)) && (yield* settled(dimension, layer, cx, cz))) best = { ...real, cx, cz, d };
        break;
      }
    }
  }
  return best;
}
