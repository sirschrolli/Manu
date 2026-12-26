// Trägt ab, was von einem Bauwerk des Weltgenerators dasteht, und heilt das Land nach dem Muster ringsum (heal.js); im Fels schließt sich der Stein. Gebraucht wird es am Rand älteren
// Landes, wo auf demselben Fleck zweierlei stehen kann (borders.js) – nur in Chunks, die neu sind und die noch niemand gesehen hat.
//
//   belongs(place)                      // gehört dieser Block an diese Stelle des Bauwerks?
//   await raze(place, keys, other)      // place: Ort und Drehung genügen, er muss in keinem Verzeichnis stehen; keys: nur in diesen Chunks („cx,cz“); other: was daneben stehen bleibt.
//                                       // Gibt die Chunks zurück, in denen etwas verschwunden ist – undefined, wenn sich dort schon jemand eingerichtet hat (`untouched`: Dort
//                                       // war noch nie jemand, dann wird nicht danach gesucht). Alles muss geladen sein.
import { BlockVolume, system, world } from "@minecraft/server";
import { SITES } from "./generated/sites.js";
import { BASE, Wound } from "./heal.js";
import { DEEP } from "./layers.js";
import { trace } from "./load.js";
import { work } from "./pace.js";
import { spin } from "./places.js";
import { Slate } from "./slate.js";
import { lived, marksOf, missing, stands } from "./torn.js";

/** So viel Land ringsum muss geladen sein (heal.js sieht sich sieben Blöcke weit um), und so weit außerhalb liegen noch Platzhalter (tools/kaw/puzzle.py: RIM) */
const AROUND = 10, RIM = 3;
const HUSH = { includeTypes: ["kingdomsatwar:site_hush"] }, OPEN = { excludeTypes: ["minecraft:air", "minecraft:water", "minecraft:flowing_water"] };
const chunk = (x, z) => `${x >> 4},${z >> 4}`;

/** Die Kacheln eines Bauwerks, wie sie in der Welt liegen: [{ x0, y0, z0, x1, y1, z1, at(x, y, z) -> Kennung oder undefined }] */
export function tilesOf({ spec, turn: q, x, y, z }) {
  const out = [];
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}_${i}`);
    if (!tile) continue;
    const { x: w, y: h, z: l } = tile.size, [ax, az] = spin(a, c, q), [bx, bz] = spin(a + w - 1, c + l - 1, q), back = (4 - q) % 4;
    const at = { x: 0, y: 0, z: 0 };
    out.push({
      x0: x + Math.min(ax, bx), y0: y + b, z0: z + Math.min(az, bz), x1: x + Math.max(ax, bx), y1: y + b + h - 1, z1: z + Math.max(az, bz),
      at(px, py, pz) {
        [at.x, at.z] = spin(px - x, pz - z, back);
        at.x -= a;
        at.z -= c;
        at.y = py - y - b;
        return tile.getBlockPermutation(at)?.type.id;
      },
    });
  }
  return out;
}
/** Gehört dieser Block an diese Stelle des Bauwerks? (x, y, z, Kennung) => ja oder nein – für `lived` (torn.js): Was von ihm selbst dasteht, hat niemand hingesetzt */
export function belongs(place, tiles = tilesOf(place)) {
  return (x, y, z, id) => tiles.some(t => x >= t.x0 && x <= t.x1 && y >= t.y0 && y <= t.y1 && z >= t.z0 && z <= t.z1 && t.at(x, y, z) === id);
}
/** Jedes Stück eines Kastens, das in einem dieser Chunks liegt: [x0, z0, x1, z1] */
function* within({ x0, z0, x1, z1 }, keys) {
  for (let cx = x0 >> 4; cx <= x1 >> 4; cx++) for (let cz = z0 >> 4; cz <= z1 >> 4; cz++) {
    if (keys.has(`${cx},${cz}`)) yield [Math.max(x0, cx * 16), Math.max(z0, cz * 16), Math.min(x1, cx * 16 + 15), Math.min(z1, cz * 16 + 15)];
  }
}

/** In welchen dieser Chunks steht es? Wo das andere deutlicher zu erkennen ist, gehört der Chunk jenem (zwei Labyrinthe gleichen sich in vielen Mauern). */
function* whereabouts(place, keys, other) {
  const { dimension } = place, marks = yield* marksOf(place), mine = new Set(), open = [], theirs = other ? yield* marksOf(other) : new Map();
  const others = key => stands(dimension, theirs.get(key)) ?? 0;
  for (const key of keys) {
    const own = marks.get(key), share = stands(dimension, own);
    if (share === undefined) open.push(key);
    else if (!missing(share, own) && share > others(key)) mine.add(key);
    yield;
  }
  // (wo zu wenig steht, um es zu erkennen, entscheidet der Nachbar)
  for (const key of open) {
    const [cx, cz] = key.split(",").map(Number);
    if (others(key) < 0.4 && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => mine.has(`${cx + a},${cz + b}`))) mine.add(key);
  }
  return mine;
}

/** Trägt ab, was davon in diesen Chunks steht. */
function* strip(place, tiles, keys) {
  const { dimension, box } = place, slate = new Slate(dimension), { min, max } = dimension.heightRange, land = !DEEP.has(place.kind);
  for (const [x0, z0, x1, z1] of within({ x0: box.x0 - RIM, z0: box.z0 - RIM, x1: box.x1 + RIM, z1: box.z1 + RIM }, keys)) {
    dimension.fillBlocks(new BlockVolume({ x: x0, y: Math.max(min, box.y0 - 2), z: z0 }, { x: x1, y: Math.min(max - 1, box.y1 + 2), z: z1 }), "minecraft:air", { blockFilter: HUSH });
    yield;
  }
  if (!land) {
    // Im Fels: Alles, was es ausgehoben oder gemauert hat, ist wieder Stein
    let n = 0;
    for (const tile of tiles) for (const [x0, z0, x1, z1] of within(tile, keys)) {
      for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
        for (let y = tile.y0; y <= tile.y1; y++) {
          if (++n % 300 === 0) yield;
          if (tile.at(x, y, z)) slate.run(x, z, y, y, y < 0 ? "minecraft:deepslate" : "minecraft:stone");
        }
      }
    }
    yield* slate.carve();
    return;
  }
  const area = { x0: Infinity, z0: Infinity, x1: -Infinity, z1: -Infinity };
  for (const [x0, z0, x1, z1] of within(box, keys)) Object.assign(area, { x0: Math.min(area.x0, x0), z0: Math.min(area.z0, z0), x1: Math.max(area.x1, x1), z1: Math.max(area.z1, z1) });
  const { ground } = SITES[place.kind], floor = place.y - 1 + (ground === "rock" ? 31 : 0);
  const wound = new Wound(dimension, { x0: area.x0 - AROUND, z0: area.z0 - AROUND, x1: area.x1 + AROUND, z1: area.z1 + AROUND }, { most: 2, cut: ground !== "seabed" && ground !== "water", rooms: box.y0 < floor - 4 });
  for (const tile of tiles) for (const [x0, z0, x1, z1] of within(tile, keys)) {
    const volume = new BlockVolume({ x: x0, y: Math.max(min, tile.y0), z: z0 }, { x: x1, y: Math.min(max - 1, tile.y1), z: z1 });
    let n = 0;
    for (const { x, y, z } of dimension.getBlocks(volume, OPEN, true).getBlockLocationIterator()) {
      if (dimension.getBlock({ x, y, z })?.typeId === tile.at(x, y, z)) wound.take(x, y, z, BASE);
      if (++n % 80 === 0) yield;
    }
    yield;
  }
  yield* wound.heal(slate);
  yield* slate.carve();
}

export async function raze(place, wanted, other, { untouched = false } = {}) {
  const { dimension, box } = place, keys = await work(whereabouts(place, wanted, other), "Reste"), tiles = tilesOf(place);
  if (!keys.size) return [];
  // Hat sich darin schon jemand eingerichtet, bleibt es stehen
  const sign = !untouched && await work(lived(dimension, [...within(box, keys)].map(([x0, z0, x1, z1]) => ({ x0, z0, x1, z1, y0: box.y0 - 2, y1: box.y1 + 6 })), belongs(place, tiles)), "Nachsehen");
  if (sign) return void trace("im Rest wohnt jemand", place.kind, sign);
  const lying = new Set(dimension.getEntities({ type: "minecraft:item" }).map(item => item.id));
  await work(strip(place, tiles, keys), "Reste abtragen");
  await system.waitTicks(2);
  // (was mit den Mauern fiel: Fackeln, Rahmen, Banner)
  for (const item of dimension.getEntities({ type: "minecraft:item", location: { x: box.x0 - 2, y: box.y0 - 2, z: box.z0 - 2 }, volume: { x: box.x1 - box.x0 + 4, y: box.y1 - box.y0 + 12, z: box.z1 - box.z0 + 4 } })) {
    if (!lying.has(item.id)) item.remove();
  }
  trace("Rest fort", place.kind, place.x, place.y, place.z, "Chunks", keys.size);
  return [...keys];
}
