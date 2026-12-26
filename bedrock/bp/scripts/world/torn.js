// Welten von früher: Was schon erzeugt war, fasst der Weltgenerator nicht mehr an. Reicht eins seiner Bauwerke über den Rand dieses Landes, fehlt ihm dort ein Stück,
// manchmal samt dem Anker. Hier steht, woran man das merkt. Nachgebaut wird es vom Bauhof (yard.js), wenn gerade niemand hinsieht.
//
//   const marks = yield* marksOf(place);                 // Chunk („cx,cz“) -> Stellen, an denen man das Bauwerk erkennt
//   stands(dimension, marks.get(key))                    // 0 … 1: so viel davon steht; undefined: dort ist nichts geladen, oder es gibt dort nichts zu erkennen
//   glimpse(place, marks, seen)                          // ohne Anker: in welcher Höhe steht ein Stück davon?
import { world } from "@minecraft/server";
import { isNatural, isSoft } from "./ground.js";

/** So viele Stellen je Chunk werden verglichen, wenigstens so viele müssen es sein; so viele Zellen je Kachel werden höchstens angesehen */
const MARKS = 14, ENOUGH = 4, LOOKS = 240;
/** Ab diesem Anteil steht das Bauwerk in einem Chunk (Spieler dürfen schon etwas verändert haben). Wo nur ein Graben oder Keller liegt, zählt die ausgehobene Luft; Wasser
 *  oder eine Höhle können sie verändert haben */
const STANDS = 0.4, PLAIN = 0.35;
export const missing = (share, marks) => share < (marks.plain ? PLAIN : STANDS);
/** Daran erkennt man nichts: Das gibt es auch ohne Bauwerk */
const DULL = /^minecraft:(?:air|water|lava|structure_void|light_block.*)$|_log$|leaves/;

export function* marksOf(place) {
  const out = new Map(), dug = new Map(), { spec } = place;
  const note = (into, at, id) => {
    const key = `${at.x >> 4},${at.z >> 4}`, list = into.get(key);
    if (!list) into.set(key, [[at, id]]);
    else if (list.length < MARKS) list.push([at, id]);
  };
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}_${i}`);
    if (!tile) continue;
    const { x: w, y: h, z: l } = tile.size, all = w * h * l;
    // in großen Schritten kreuz und quer durch die Kachel
    for (let n = 0, cell = 0; n < Math.min(LOOKS, all); n++, cell = (cell + 7919) % all) {
      const y = cell % h, x = Math.floor(cell / h) % w, z = Math.floor(cell / h / w), id = tile.getBlockPermutation({ x, y, z })?.type.id;
      if (!id) continue;
      if (!DULL.test(id) && !isNatural(id) && !isSoft(id)) note(out, place.at([a + x, b + y, c + z]), id);
      // (was unter dem Boden ausgehoben ist: ein Graben, ein Keller. Erde zählt nicht, gewachsenen Boden lässt der Generator stehen, wie er ist)
      else if (id === "minecraft:air" && b + y < -1) note(dug, place.at([a + x, b + y, c + z]), id);
    }
    yield;
  }
  for (const [key, list] of out) if (list.length < ENOUGH) out.delete(key);
  for (const [key, list] of dug) if (!out.has(key) && list.length >= MARKS / 2) out.set(key, Object.assign(list, { plain: true }));
  return out;
}

export function stands(dimension, marks, lift = 0) {
  if (!marks) return undefined;
  let right = 0;
  for (const [{ x, y, z }, id] of marks) {
    let block;
    try {
      block = dimension.getBlock({ x, y: y + lift, z });
    } catch {
      return undefined;                 // (nicht geladen, oder über den Rand der Welt hinaus)
    }
    if (!block) return undefined;
    if (block.typeId === id) right++;
  }
  return right / marks.length;
}

/** Sucht ein Bauwerk, dessen Anker nie kam: `place` steht an der vorhergesagten Stelle, nur seine Höhe ist ungewiss (`reach`: so weit darunter bis darüber).
 *  Gibt den Höhenunterschied zurück; undefined, wo nichts davon steht. `seen` merkt sich die Chunks, die schon geladen waren. */
export function* glimpse(place, marks, seen, [under, over] = [-18, 6]) {
  for (const [key, list] of marks) {
    if (seen.has(key) || stands(place.dimension, list) === undefined) continue;
    seen.add(key);
    if (list.plain) continue;
    for (let i = 0, lift = 0; i <= 2 * Math.max(-under, over); lift = ++i % 2 ? (i + 1) / 2 : -i / 2) {
      if (lift >= under && lift <= over && (stands(place.dimension, list, lift) ?? 0) >= 0.6) return lift;
      if (i % 12 === 11) yield;
    }
    yield;
  }
  return undefined;
}
