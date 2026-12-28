// Wer in den eigenen Welten umgeht – im Feenreich, in der Schattenwelt, der Leere, dem Abgrund und dem Urmeer. Bedrock kennt je Welt nur ein Biom,
// darum können Regeln in spawn_rules/ die Gegenden nicht unterscheiden: Hier sieht das Script um jeden Spieler nach, wer fehlt, und setzt Rudel nach
// denselben Listen und Bedingungen wie in Java (data/spawns.js). Welche Gegend wo liegt, beantwortet das Thema, das diese Welten baut (`ask("land")`).
import { Difficulty, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { rand, randInt } from "../core/vec.js";
import { LANDS, NEEDS, SITES } from "../data/spawns.js";
import { placeAt } from "../world/places.js";
import { arrived } from "./arrival.js";
import { draw, findSpot, unloaded } from "./spots.js";

/** So nah und so weit vom Spieler erscheint jemand; in diesem Umkreis wird gezählt. */
const NEAR = 24, FAR = 44, AROUND = 72, WIDE = 256;
/** So viele aus jedem Vorrat leben höchstens um einen Spieler – etwa so viele, wie das Spiel selbst in der Oberwelt zulässt. */
export const MOST = { monster: 9, animal: 7, ambient: 6, water: 4, shoal: 12 };
const POOL_OF = {};
for (const pools of Object.values(LANDS)) for (const [pool, rows] of Object.entries(pools)) for (const [id] of rows) POOL_OF[id] ??= pool;

/** Versucht einmal, in der Gegend dieses Spielers ein Rudel zu setzen; gibt zurück, wer kam. */
export function populate(player) {
  const { dimension, location } = player, angle = rand(0, Math.PI * 2), far = rand(NEAR, FAR);
  let x = Math.floor(location.x + Math.cos(angle) * far), z = Math.floor(location.z + Math.sin(angle) * far);
  const name = ask("land", { dimension: dimension.id, x, y: Math.floor(location.y), z }), land = LANDS[name];
  if (!land) return [];
  // An manchen Bauwerken geht niemand um
  const lists = { ...land, ...SITES[placeAt(dimension, { x, y: location.y, z }, 8)?.kind] };
  const count = {}, kinds = {};
  for (const entity of dimension.getEntities({ location, maxDistance: AROUND, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"] })) {
    const pool = POOL_OF[entity.typeId];
    if (!pool) continue;
    count[pool] = (count[pool] ?? 0) + 1;
    kinds[entity.typeId] = (kinds[entity.typeId] ?? 0) + 1;
  }
  const peaceful = world.getDifficulty() === Difficulty.Peaceful;
  const pools = Object.keys(lists).filter(pool => lists[pool].length && (count[pool] ?? 0) < MOST[pool] && !(peaceful && pool === "monster"));
  if (!pools.length) return [];
  const [id, , low, high] = draw(lists[pools[randInt(0, pools.length - 1)]]), need = NEEDS[id] ?? { limit: 3 }, room = need.limit - (kinds[id] ?? 0);
  if (room <= 0 || (need.wide && dimension.getEntities({ type: id, location, maxDistance: WIDE }).length >= need.wide)) return [];
  let from = location.y + (need.where === "air" ? rand(-4, 20) : rand(3, 22));
  const found = [];
  // In den Höhlen der Schattentiefen ist ringsum fast nur Fels: Wo man stehen kann, weiß, wer sie gräbt (worlds/depths.js)
  const cave = name === "shadow_depths" && need.where !== "air" ? ask("cave", { dimension, location, near: NEAR, far: FAR }) : undefined;
  if (cave) [x, z, from] = [cave.x, cave.z, cave.y + 3];
  for (let i = 0, n = Math.min(room, randInt(low, high)); i < n; i++) {
    const at = findSpot(dimension, x + (i && randInt(-4, 4)), z + (i && randInt(-4, 4)), from, need);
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
      if (!unloaded(error)) throw error;
    }
  });
}, "Eigene Welten: wer umgeht");
