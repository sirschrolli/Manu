// Orte, an denen jemand Bestimmtes umgeht: Piraten an ihren Schiffen, Wächter um den versunkenen Tempel, Glutwesen in der Aschenschmiede – und Orte, an
// denen niemand umgeht (Burgen, der stille Dom). In Java stehen diese Listen am Bauwerk (spawn_overrides), hier in data/spawns.js. Dazu die Yetis, die im
// Schneesturm auch bei Tag von den Gipfeln steigen.
import { Difficulty, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { openSky } from "../core/sky.js";
import { every, guard, later } from "../core/time.js";
import { chance, dist, rand, randInt } from "../core/vec.js";
import { NEEDS, SITES } from "../data/spawns.js";
import { placeAt, placesNear } from "../world/places.js";
import { arrived } from "./arrival.js";
import { STYLE } from "./fight.js";
import { isMonster } from "./foes.js";
import { draw, findSpot, glow, unloaded } from "./spots.js";

const OVERWORLD = "minecraft:overworld", NETHER = "minecraft:nether";
const lively = () => world.gameRules.doMobSpawning && world.getDifficulty() !== Difficulty.Peaceful;
const HAUNTED = Object.keys(SITES).filter(kind => Object.values(SITES[kind]).some(rows => rows.length));
const QUIET = new Set(Object.keys(SITES).filter(kind => SITES[kind].monster?.length === 0));
/** So viele gehen an einem Ort höchstens um; so weit weg muss ein Spieler sein, ehe jemand auftaucht. */
const CROWD = { monster: 4, animal: 1 }, CLEAR = 16;
/** Wächter und Fische leben im Wasser um den Ort */
const SWIMS = new Set(["minecraft:guardian"]);

/** Dunkel genug für Monster: kein Licht von Lampen, und Nacht oder ein Dach darüber. */
const dark = (dimension, at) => glow(dimension, at) <= 7 && ((world.getTimeOfDay() >= 13000 && world.getTimeOfDay() < 23000) || !openSky(dimension, at));

/** Versucht einmal, an diesem Ort jemanden erscheinen zu lassen; gibt zurück, wer kam. */
export function haunt(place) {
  const { dimension, box } = place, found = [];
  const x = randInt(box.x0, box.x1), z = randInt(box.z0, box.z1), middle = { x: (box.x0 + box.x1) / 2, y: (box.y0 + box.y1) / 2, z: (box.z0 + box.z1) / 2 };
  for (const [pool, rows] of Object.entries(SITES[place.kind])) {
    if (!rows.length) continue;
    const reach = Math.hypot(box.x1 - box.x0, box.z1 - box.z0) / 2 + 20, crowd = rows.reduce((sum, [id]) => sum + dimension.getEntities({ type: id, location: middle, maxDistance: reach }).length, 0);
    const [id, , low, high] = draw(rows), room = CROWD[pool] - crowd, swims = SWIMS.has(id);
    for (let i = 0; i < Math.min(room, randInt(low, high)); i++) {
      const at = findSpot(dimension, x + (i && randInt(-3, 3)), z + (i && randInt(-3, 3)), swims ? middle.y : randInt(box.y0 + 3, box.y1 + 2), { ...NEEDS[id], on: undefined, high: undefined, where: swims ? "water" : "ground" }, CLEAR);
      // Monster kommen im Dunkeln; im Nether und unter Wasser ist es gleich
      if (!at || at.y < box.y0 - 2 || at.y > box.y1 + 2 || (dimension.id === OVERWORLD && !swims && pool === "monster" && !dark(dimension, at))) continue;
      const entity = dimension.spawnEntity(id, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { initialRotation: rand(-180, 180) });
      entity.addTag("kaw_called");                                            // (es kam nicht von selbst: lamplight.js)
      arrived(entity);
      found.push(entity);
    }
  }
  return found;
}
every(100, () => {
  if (!lively()) return;
  const done = new Set();
  for (const player of everyone()) {
    if (!player.isValid || (player.dimension.id !== OVERWORLD && player.dimension.id !== NETHER)) continue;
    for (const place of placesNear(player.dimension, player.location, 80)) {
      if (!HAUNTED.includes(place.kind) || done.has(place.id)) continue;
      done.add(place.id);
      try {
        haunt(place);
      } catch (error) {
        if (!unloaded(error)) throw error;
      }
    }
  }
}, "Bewohnte Orte");

/** Von selbst erscheint in einer Burg oder im stillen Dom niemand. (Wer dort hingehört oder herbeigerufen wird, erscheint nah bei einem Spieler oder trägt seinen Ort.) */
world.afterEvents.entitySpawn.subscribe(guard("Stille Orte", ({ entity, cause }) => {
  if (cause !== "Spawned" || !entity.isValid || !entity.typeId.startsWith("minecraft:") || !isMonster(entity)) return;
  const { dimension, location } = entity, place = placeAt(dimension, location, 2);
  if (!place || !QUIET.has(place.kind) || dimension.getPlayers({ location, maxDistance: 23 }).length) return;
  later(1, () => entity.isValid && !entity.getDynamicPropertyIds().some(id => id !== STYLE) && !entity.nameTag && entity.remove(), "Stille Orte");
}));

// ------------------------------------------------------------------------------------------------ Yetis im Schneesturm
const YETI = "kingdomsatwar:yeti", stormy = new Map();
on("snowstorm", ({ phase, player }) => {
  if (!player) return;
  if (phase === "start") stormy.set(player.id, player);
  else stormy.delete(player.id);
});
/** Lässt im Schneetreiben um diesen Spieler einen Yeti erscheinen, wenn keiner in der Gegend ist. */
export function comeDown(player) {
  const { dimension, location } = player;
  if (dimension.getEntities({ type: YETI, location, maxDistance: 64 }).length) return undefined;
  for (let i = 0; i < 6; i++) {
    const angle = rand(0, Math.PI * 2), far = rand(24, 40);
    const at = findSpot(dimension, Math.floor(location.x + Math.cos(angle) * far), Math.floor(location.z + Math.sin(angle) * far), location.y + 20, { on: "snow" });
    if (!at || !openSky(dimension, at) || dist(at, location) > 56) continue;
    const yeti = dimension.spawnEntity(YETI, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    arrived(yeti);
    return yeti;
  }
  return undefined;
}
every(600, () => {
  for (const [id, player] of stormy) {
    if (!player.isValid) stormy.delete(id);
    else if (lively() && player.dimension.id === OVERWORLD && chance(1 / 3)) comeDown(player);
  }
}, "Yetis im Sturm");
