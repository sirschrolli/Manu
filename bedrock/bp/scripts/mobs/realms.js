// Wer in den eigenen Welten umgeht – im Feenreich, in der Schattenwelt, der Leere, dem Abgrund und dem Urmeer. Bedrock kennt je Welt nur ein Biom,
// darum können Regeln in spawn_rules/ die Gegenden nicht unterscheiden: Hier sieht das Script um jeden Spieler nach, wer fehlt, und setzt Rudel nach
// denselben Listen und Bedingungen wie in Java (data/spawns.js). Welche Gegend wo liegt, beantwortet das Thema, das diese Welten baut (`ask("land")`).
import { Difficulty, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { rand, randInt } from "../core/vec.js";
import { GROUNDS, LANDS, NEEDS } from "../data/spawns.js";
import { arrived } from "./arrival.js";

/** So nah und so weit vom Spieler erscheint jemand; in diesem Umkreis wird gezählt. */
const NEAR = 24, FAR = 44, AROUND = 72, WIDE = 256;
/** So viele aus jedem Vorrat leben höchstens um einen Spieler – etwa so viele, wie das Spiel selbst in der Oberwelt zulässt. */
export const MOST = { monster: 9, animal: 7, ambient: 6, water: 4, shoal: 12 };
const POOL_OF = {};
for (const pools of Object.values(LANDS)) for (const [pool, rows] of Object.entries(pools)) for (const [id] of rows) POOL_OF[id] ??= pool;
const SOILS = Object.fromEntries(Object.entries(GROUNDS).map(([name, blocks]) => [name, new Set(blocks)]));

function pickRow(rows) {
  let left = Math.random() * rows.reduce((sum, row) => sum + row[1], 0);
  return rows.find(row => (left -= row[1]) < 0) ?? rows[0];
}
const typeAt = (dimension, x, y, z) => dimension.getBlock({ x, y, z })?.typeId ?? "";
const isWater = id => id === "minecraft:water" || id === "minecraft:flowing_water";
const isAir = id => id === "minecraft:air";
/** Licht von Fackeln und leuchtenden Blöcken; 0, wo nur der Himmel scheint. */
function glow(dimension, at) {
  const light = dimension.getLightLevel(at);
  return light > dimension.getSkyLightLevel(at) ? light : 0;
}

/** Wo eine Art hier stehen, schweben oder schwimmen könnte; undefined, wenn es nicht passt. */
const SPOTS = {
  ground(dimension, x, from, z, need) {
    const block = dimension.getBlockBelow({ x, y: from, z }, { maxDistance: 60, includePassableBlocks: false, includeLiquidBlocks: true });
    // Zwei Blöcke Platz über dem Boden: Die Suche kam von oben ungehindert herunter
    if (!block || from - block.y < 3 || block.isLiquid || (need.on && !SOILS[need.on].has(block.typeId))) return undefined;
    const y = block.y + 1;
    if (need.shore && !water(dimension, x, y, z, need.shore)) return undefined;
    if (need.deep && !water(dimension, x, y, z, need.deep[1])) return undefined;
    return { x, y, z };
  },
  air(dimension, x, from, z) {
    for (let up = 0; up < 3; up++) if (!isAir(typeAt(dimension, x, from + up, z))) return undefined;
    return { x, y: from, z };
  },
  water(dimension, x, from, z, need) {
    const floor = dimension.getTopmostBlock({ x, z });
    if (!floor) return undefined;
    let top = floor.y;
    while (top - floor.y < 120 && isWater(typeAt(dimension, x, top + 6, z))) top += 6;
    while (isWater(typeAt(dimension, x, top + 1, z))) top++;
    const [least, most] = need.deep ?? [1, 40], low = Math.max(floor.y + 1, top - most), high = top - least;
    return high < low ? undefined : { x, y: randInt(low, high), z };
  },
};
/** Ist Wasser in der Nähe? */
function water(dimension, x, y, z, reach) {
  for (let dx = -reach; dx <= reach; dx += 2) for (let dz = -reach; dz <= reach; dz += 2) if (isWater(typeAt(dimension, x + dx, y - 1, z + dz))) return true;
  return false;
}

function spot(dimension, x, z, from, need) {
  const { min, max } = dimension.heightRange;
  if (from <= min + 2 || from >= max - 4 || (need.high && (from < need.high[0] || from > need.high[1]) && need.where === "air")) return undefined;
  const at = SPOTS[need.where](dimension, x, Math.floor(from), z, need);
  if (!at || (need.high && (at.y < need.high[0] || at.y > need.high[1])) || (need.dark !== undefined && glow(dimension, at) > need.dark)) return undefined;
  return dimension.getPlayers({ location: at, maxDistance: NEAR - 4 }).length ? undefined : at;
}

/** Versucht einmal, in der Gegend dieses Spielers ein Rudel zu setzen; gibt zurück, wer kam. `pool`: nur aus diesem Vorrat. */
export function populate(player, only) {
  const { dimension, location } = player, angle = rand(0, Math.PI * 2), far = rand(NEAR, FAR);
  const x = Math.floor(location.x + Math.cos(angle) * far), z = Math.floor(location.z + Math.sin(angle) * far);
  const lists = LANDS[ask("land", { dimension: dimension.id, x, y: Math.floor(location.y), z })];
  if (!lists) return [];
  const count = {}, kinds = {};
  for (const entity of dimension.getEntities({ location, maxDistance: AROUND, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"] })) {
    const pool = POOL_OF[entity.typeId];
    if (!pool) continue;
    count[pool] = (count[pool] ?? 0) + 1;
    kinds[entity.typeId] = (kinds[entity.typeId] ?? 0) + 1;
  }
  const peaceful = world.getDifficulty() === Difficulty.Peaceful;
  const pools = Object.keys(lists).filter(pool => (!only || pool === only) && (count[pool] ?? 0) < MOST[pool] && !(peaceful && pool === "monster"));
  if (!pools.length) return [];
  const [id, , low, high] = pickRow(lists[pools[randInt(0, pools.length - 1)]]), need = NEEDS[id], room = need.limit - (kinds[id] ?? 0);
  if (room <= 0 || (need.wide && dimension.getEntities({ type: id, location, maxDistance: WIDE }).length >= need.wide)) return [];
  const from = location.y + (need.where === "air" ? rand(-4, 20) : rand(3, 22)), found = [];
  for (let i = 0, n = Math.min(room, randInt(low, high)); i < n; i++) {
    const at = spot(dimension, x + (i && randInt(-4, 4)), z + (i && randInt(-4, 4)), from, need);
    if (!at) {
      if (!i) break;
      continue;
    }
    const entity = dimension.spawnEntity(id, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { initialRotation: rand(-180, 180) });
    arrived(entity);
    found.push(entity);
  }
  return found;
}

let turn = 0;
every(10, () => {
  turn++;
  if (!world.gameRules.doMobSpawning) return;
  everyone().forEach((player, i) => {
    // jeder Spieler alle zwei Sekunden einmal, reihum
    if ((turn + i) % 4 || !player.isValid || !player.dimension.id.startsWith("kingdomsatwar:")) return;
    try {
      populate(player);
    } catch (error) {
      if (!/[Uu]nloaded|OutOfWorld/.test(String(error))) throw error;
    }
  });
}, "Eigene Welten: wer umgeht");
