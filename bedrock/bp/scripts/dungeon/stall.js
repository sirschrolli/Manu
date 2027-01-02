// Der Dungeonhändler der Dörfer: Kommt jemand in ein Dorf (keins der Vampire), baut er am Rand des Dorfplatzes seinen dunklen Stand auf – Theke aus Fässern,
// Schädel, violette Kerzen, Seelenlaternen, ein Sonnensegel aus schwarzer und violetter Wolle. Der Stand blickt zur Mitte und steht an der schönsten Stelle
// (vorn offen, kein Baum daneben, keine Tür versperrt). Fehlt der Händler später, tritt ein neuer an seinen Platz. (Was er führt und wie er sich benimmt:
// town/keepers.js; die Stände selbst sind kleine Bauwerke aus tools/kaw/dungeon.py.)
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { PEOPLED, placeOf } from "../world/places.js";
import { isFirm } from "../world/ground.js";
import { work } from "./work.js";

const TRADER = "kingdomsatwar:dungeon_trader", KEY = "dungeonhaendler";
/** Ring um die Mitte des Platzes, in dem der Stand stehen darf; in diesem Umkreis um seinen Platz zählt ein Händler als „da“. */
const RING = [5, 13], PRESENT = 12;
const FACINGS = { north: [0, -1], east: [1, 0], south: [0, 1], west: [-1, 0] };

// ------------------------------------------------------------------------------------------------ Der Platz
const FREE = 0, FIRM = 1, ROAD = 2, DOOR = 3, TREE = 4, OTHER = 5;
const YIELDS = /^minecraft:(?:short_grass|tall_grass|fern|large_fern|dead_?bush|snow_layer|dandelion|poppy|blue_orchid|allium|azure_bluet|\w+_tulip|oxeye_daisy|cornflower|lily_of_the_valley|(?:firefly_|rose_)?bush|leaf_litter|wildflowers|pink_petals|(?:short|tall)_dry_grass|sunflower|lilac|peony)$/;
function kindOf(block) {
  if (!block) return OTHER;
  const id = block.typeId;
  if (block.isAir || YIELDS.test(id)) return FREE;
  if (/_door$/.test(id)) return DOOR;
  if (/_log$|_wood$|_stem$|leaves/.test(id)) return TREE;
  if (/(?:grass_path|gravel|coarse_dirt)$/.test(id)) return ROAD;
  return isFirm(block) && !/farmland$|slab|stairs|fence|wall$/.test(id) ? FIRM : OTHER;
}
/** Sucht den schönsten Platz für den Stand (ein Generator, über viele Ticks): { h: [x, y, z], f: Blickrichtung, s: 1, wenn es für einen Stand reicht }. */
export function* search(dimension, { x: cx, y: cy, z: cz }) {
  const seen = new Map(), at = (x, y, z) => {
    const key = `${x} ${y} ${z}`;
    let found = seen.get(key);
    if (found === undefined) seen.set(key, (found = kindOf(dimension.getBlock({ x, y, z }))));
    return found;
  };
  /** Wo man in dieser Spalte steht (höchstens zwei höher oder tiefer als der Platz) – oder undefined. */
  const height = (x, z) => {
    for (let y = cy + 3; y >= cy - 2; y--) if (at(x, y, z) === FREE && at(x, y - 1, z) !== FREE) return y;
    return undefined;
  };
  const ground = (x, y, z, roads) => at(x, y, z) === FIRM || (roads && at(x, y, z) === ROAD);
  const toMiddle = (x, z) => (Math.abs(cx - x) >= Math.abs(cz - z) ? (cx > x ? "east" : "west") : cz > z ? "south" : "north");
  /** Hinter-, Theken- und Kundenreihe je drei breit: eben, fest, darüber vier Blöcke frei; keine Tür ringsum, und hinter dem Händler Luft. */
  function fits(x, y, z, facing, roads) {
    const [fx, fz] = FACINGS[facing], spot = (d, w, up) => [x + fx * d - fz * w, y + up, z + fz * d + fx * w];
    for (let d = 0; d <= 2; d++) for (let w = -1; w <= 1; w++) {
      if (!ground(...spot(d, w, -1), roads || d === 2)) return false;
      for (let up = 0; up <= 3; up++) if (at(...spot(d, w, up)) !== FREE) return false;
    }
    for (let d = -2; d <= 3; d++) for (let w = -2; w <= 2; w++) for (let up = 0; up <= 1; up++) if (at(...spot(d, w, up)) === DOOR) return false;
    return at(...spot(-1, 0, 0)) === FREE && at(...spot(-1, 0, 1)) === FREE;
  }
  /** Wie schön: vor der Kundenreihe offen (fünf breit, drei tief), kein Baum daneben. */
  function openness(x, y, z, facing) {
    const [fx, fz] = FACINGS[facing], spot = (d, w, up) => [x + fx * d - fz * w, y + up, z + fz * d + fx * w];
    let score = 0;
    for (let d = 3; d <= 5; d++) for (let w = -2; w <= 2; w++) {
      const [px, , pz] = spot(d, w, 0), top = height(px, pz);
      if (top !== undefined && Math.abs(top - y) <= (d === 3 ? 0 : 1) && at(px, top + 1, pz) === FREE) score++;
    }
    for (let d = -2; d <= 4; d++) for (let w = -3; w <= 3; w++) for (let up = 0; up <= 4; up++) if (at(...spot(d, w, up)) === TREE) score -= 0.5;
    return score;
  }
  for (const roads of [false, true]) {
    let best, most = -Infinity;
    for (let r = RING[0]; r <= RING[1]; r++) {
      const steps = Math.max(12, r * 6);
      for (let i = 0; i < steps; i++) {
        const angle = (i * Math.PI * 2) / steps + r * 0.37, x = cx + Math.round(Math.cos(angle) * r), z = cz + Math.round(Math.sin(angle) * r), y = height(x, z);
        if (y === undefined || Math.abs(y - cy) > 2) continue;
        const facing = toMiddle(x, z);
        if (fits(x, y, z, facing, roads)) {
          const score = openness(x, y, z, facing) - r * 0.4;
          if (score > most) [most, best] = [score, { h: [x, y, z], f: facing, s: 1 }];
        }
        yield "Platz für den Stand";
      }
    }
    if (best) return best;
  }
  // ohne Stand: fester Boden, zwei Blöcke frei – oder eben mitten auf dem Platz
  for (let r = RING[0] - 1; r <= RING[1]; r++) for (let i = 0; i < 16; i++) {
    const x = cx + Math.round(Math.cos((i * Math.PI) / 8) * r), z = cz + Math.round(Math.sin((i * Math.PI) / 8) * r), y = height(x, z);
    if (y !== undefined && ground(x, y - 1, z, true) && at(x, y + 1, z) === FREE) return { h: [x, y, z], f: toMiddle(x, z), s: 0 };
  }
  return { h: [cx, height(cx, cz) ?? cy, cz], f: "south", s: 0 };
}

// ------------------------------------------------------------------------------------------------ Stand und Händler
/** Stellt den Stand auf (drei mal drei Blöcke, vier hoch; was dort wuchs, weicht). */
function build(dimension, { h: [x, y, z], f }) {
  const [fx, fz] = FACINGS[f], corner = { x: x + Math.min(0, 2 * fx) - Math.abs(fz), y, z: z + Math.min(0, 2 * fz) - Math.abs(fx) };
  world.structureManager.place(`kaw:dungeon/stand/${f}`, dimension, corner);
}
const loaded = (dimension, { x, z }, radius) => {
  for (let cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) for (let cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) if (!dimension.isChunkLoaded({ x: cx * 16, y: 0, z: cz * 16 })) return false;
  return true;
};
/** Dörfer, an denen gerade gesucht wird; wie oft hintereinander der Händler fehlte (nach dem Laden kommen die Wesen später als die Blöcke). */
const busy = new Set(), missed = new Map();
/** Sorgt dafür, dass in diesem Dorf ein Dungeonhändler steht; gibt ihn zurück (oder nichts, solange es dafür zu früh ist). */
export async function settle(place, patience = 2) {
  const { dimension } = place;
  if (busy.has(place.id)) return undefined;
  let stand = place.data[KEY];
  if (!stand) {
    if (!loaded(dimension, place, RING[1] + 3)) return undefined;
    busy.add(place.id);
    try {
      stand = await work("Dungeonhändler", search(dimension, { x: Math.floor(place.x), y: Math.floor(place.y), z: Math.floor(place.z) }));
      if (stand.s) build(dimension, stand);
      place.data[KEY] = stand;
      place.save();
    } finally {
      busy.delete(place.id);
    }
  }
  const [x, y, z] = stand.h, home = { x: x + 0.5, y, z: z + 0.5 };
  if (!loaded(dimension, home, PRESENT + 2)) return undefined;
  const [present] = dimension.getEntities({ type: TRADER, location: home, maxDistance: PRESENT });
  if (present) {
    missed.delete(place.id);
    return present;
  }
  const times = (missed.get(place.id) ?? 0) + 1;
  missed.set(place.id, times);
  if (times < patience) return undefined;
  missed.delete(place.id);
  const [fx, fz] = FACINGS[stand.f], trader = dimension.spawnEntity(TRADER, home, { initialRotation: (Math.atan2(-fx, fz) * 180) / Math.PI, initialPersistence: true });
  emit("person_placed", { entity: trader, place, occasion: "bewohner", details: { variant: Math.floor(Math.random() * 3), home: { x, y, z } } });
  return trader;
}
every(100, () => {
  const seen = new Set();
  for (const player of everyone()) {
    const place = placeOf(player);
    if (!place || !place.kind.startsWith("village_") || place.kind === "village_vampire" || seen.has(place.id) || place.entry.s < PEOPLED) continue;
    seen.add(place.id);
    settle(place).catch(error => report("Dungeonhändler", error));
  }
}, "Dungeonhändler");
