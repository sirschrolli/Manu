// Welten von früher: Was schon erzeugt war, fasst der Weltgenerator nicht mehr an. Reicht eins seiner Bauwerke über den Rand dieses Landes, fehlt ihm dort ein Stück,
// manchmal samt dem Anker. Hier steht, woran man das merkt. Nachgebaut wird es vom Bauhof (yard.js), wenn gerade niemand hinsieht.
//
//   const marks = yield* marksOf(place);                 // Chunk („cx,cz“) -> Stellen, an denen man das Bauwerk erkennt
//   stands(dimension, marks.get(key))                    // 0 … 1: so viel davon steht; undefined: dort ist nichts geladen, oder es gibt dort nichts zu erkennen
//   glimpse(place, marks, seen)                          // ohne Anker: in welcher Höhe steht ein Stück davon?
//   yield* lived(dimension, kästen)                      // hat dort schon jemand gebaut?
//   const { gone, all } = yield* gaps(place)             // nach einem Absturz: In welchen Chunks steht nichts davon?
import { world } from "@minecraft/server";
import { isNatural, isSoft } from "./ground.js";

/** So viele Stellen je Chunk werden verglichen, wenigstens so viele müssen es sein; so viele Zellen je Kachel werden höchstens angesehen (genug, dass auch eine Ecke, die nur
 *  mit ein paar Säulen in einen Chunk ragt, ihre Stellen bekommt) */
const MARKS = 14, ENOUGH = 4, LOOKS = 1500;
/** Ab diesem Anteil steht das Bauwerk in einem Chunk (Spieler dürfen schon etwas verändert haben). Wo nur ein Graben oder Keller liegt, zählt die ausgehobene Luft; Wasser
 *  oder eine Höhle können sie verändert haben */
const STANDS = 0.4, PLAIN = 0.35;
export const missing = (share, marks) => share < (marks.plain ? PLAIN : STANDS);
/** Daran erkennt man nichts: Das gibt es auch ohne Bauwerk */
const DULL = /^minecraft:(?:air|water|lava|structure_void|light_block.*)$|_log$|leaves/;

/** `under`: nur, was tiefer liegt als diese Lage des Musters; `from`: nur, was wenigstens so hoch liegt */
export function* marksOf(place, under = Infinity, from = -Infinity) {
  const out = new Map(), dug = new Map(), { spec } = place;
  const note = (into, at, id) => {
    const key = `${at.x >> 4},${at.z >> 4}`, list = into.get(key);
    if (!list) into.set(key, [[at, id]]);
    else if (list.length < MARKS) list.push([at, id]);
  };
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = b < under && world.structureManager.get(`kaw:${spec.name}_${i}`);
    if (!tile) continue;
    const { x: w, y: h, z: l } = tile.size, all = w * h * l;
    // in großen Schritten kreuz und quer durch die Kachel
    for (let n = 0, cell = 0; n < Math.min(LOOKS, all); n++, cell = (cell + 7919) % all) {
      if (n % 400 === 399) yield;
      const y = cell % h, x = Math.floor(cell / h) % w, z = Math.floor(cell / h / w), id = b + y < under && b + y >= from && tile.getBlockPermutation({ x, y, z })?.type.id;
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

/** In welchen Chunks fehlt ein Bauwerk? { gone: ihre Schlüssel, all: so viele hat es im Ganzen } – das Gebiet muss geladen sein. Bei einem Dorf zählen die Häuser: Seine Wege liegen Säule
 *  für Säule auf dem Land, an ihnen erkennt man nichts. */
export function* gaps(place) {
  const { spec, dimension } = place, gone = new Set(), all = new Set();
  const shapes = !spec.parts ? [place] : spec.parts.flatMap((part, i) => (part.floor === undefined ? [] : [{ spec: { name: `${spec.name}/${part.n ?? i}`, tiles: part.tiles }, at: v => place.at(v, place.lifted(i)) }]));
  for (const shape of shapes) {
    for (const [key, list] of yield* marksOf(shape)) {
      all.add(key);
      if (missing(stands(dimension, list) ?? 0, list)) gone.add(key);
    }
  }
  return { gone, all: all.size };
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

/** Daran sieht man, dass hier jemand wohnt oder gebaut hat: Davon genügt ein Stück */
const HOME = new RegExp(":(?:.*_)?(?:chest|barrel|shulker_box|bed|furnace|smoker|crafting_table|enchanting_table|cartography_table|smithing_table|fletching_table|stonecutter_block|grindstone|"
  + "loom|anvil|brewing_stand|lectern|bookshelf|hopper|dispenser|dropper|crafter|beacon|respawn_anchor|lodestone|sign|frame|jukebox|noteblock|composter|campfire|flower_pot|door|ladder|"
  + "scaffolding|wheat|carrots|potatoes|beetroot|redstone_wire|repeater|comparator|piston|observer|target|conduit|portal|cauldron|cake|lit_pumpkin|beehive|daylight_detector|"
  + "glazed_terracotta|(?:netherite|diamond|emerald|lapis|redstone|coal)_block)$");
/** Und davon müssen es ein paar sein, denn eine Fackel lässt man auch unterwegs zurück */
const CRAFTED = new RegExp(":(?:.*_)?(?:planks|fence|fence_gate|slab|stairs|wall|glass|glass_pane|wool|torch|lantern|candle|concrete|bricks|brick_block|trapdoor|button|pressure_plate|rail|"
  + "iron_bars|farmland|hay_block|tnt|iron_block|gold_block|quartz_block|lamp|lever|banner)$|:(?:stripped_|polished_|cut_|chiseled_)|(?<!moss)_carpet$"), SOME = 8;
const sorts = new Map();
function sortOf(id) {
  let sort = sorts.get(id);
  if (sort === undefined) sorts.set(id, (sort = HOME.test(id) ? 2 : CRAFTED.test(id) ? 1 : 0));
  return sort;
}
/** Hat in einem dieser Kästen ({ x0, y0, z0, x1, y1, z1 }, geladen) schon jemand gebaut? Dort steht im alten Land vielleicht sein Haus oder seine Mine. `own(x, y, z, Kennung)`:
 *  Dieser Block gehört zu unserem Bauwerk und verrät nichts. Gibt zurück, was wo stand (für die Fehlersuche), oder undefined. */
export function* lived(dimension, boxes, own = () => false) {
  const { min, max } = dimension.heightRange;
  let n = 0;
  for (const { x0, y0, z0, x1, y1, z1 } of boxes) {
    let few = 0;
    for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
      const top = Math.min(y1, max - 1, dimension.getTopmostBlock({ x, z })?.y ?? y1);
      for (let y = Math.max(min, y0); y <= top; y++) {
        if (++n % 300 === 0) yield;
        const id = dimension.getBlock({ x, y, z })?.typeId, sort = id ? sortOf(id) : 0;
        if (!sort || own(x, y, z, id)) continue;
        if (sort === 2 || ++few >= SOME) return `${id} ${x},${y},${z}`;
      }
    }
  }
  return undefined;
}
