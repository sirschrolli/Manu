// Die Felder: Alles, was in Stufen wächst, wächst nur halb so schnell (die Härte der Welt: rules/HardWorld in der Java-Mod), im Winter draußen
// noch einmal halb so schnell; im Frühling sprießt es ab und zu ein Stück weiter (season/Seasons).
//
// Die Pflanzen der Mod fragen vor jedem Wachsen (blocks/growth.js: „plant_rests“). Von denen aus Minecraft erfährt ein Script nicht, dass sie
// wachsen: Rings um jeden Spieler sieht es alle halbe Minute nach, und was seither eine Stufe weiter ist, fällt zur Hälfte wieder zurück – nie vor
// den Augen eines Spielers, sondern erst, wenn niemand hinsieht. Gedüngtes bleibt: Zwei Stufen auf einmal wächst nichts von selbst, und wer eine
// Pflanze mit Absicht um eine einzige wachsen lässt, sagt es („plant_fed“).
import { BlockVolume, world } from "@minecraft/server";
import { answer, on } from "../core/bus.js";
import { everyone, everyoneIn } from "../core/everyone.js";
import { every, guard, job, soon } from "../core/time.js";
import { chance } from "../core/vec.js";
import { season } from "./calendar.js";
import { CROPS, growth, setGrowth, VANILLA_PLANTS } from "./crops.js";
import { biomeAt, blockAt, isLoaded, openSky, seasonal } from "./land.js";

/** So oft wächst eine Pflanze noch, wenn sie es sonst getan hätte; im Winter draußen davon noch einmal so viel. */
const KEEP = 0.5, WINTER = 0.5;
/** Im Frühling: so oft wächst sie in einer halben Minute ein Stück, ohne an der Reihe zu sein. */
const SPRING = 0.012;
/** So viele Chunks weit wird nachgesehen, und so weit sieht jemand eine Pflanze schrumpfen. */
const REACH = 5, SIGHT = 48;

const changes = (dimension, at) => dimension.id === "minecraft:overworld" && seasonal(biomeAt(dimension, at));
/** Ruht diese Pflanze diesmal, statt zu wachsen? */
function rests(dimension, at, now) {
  if (!chance(KEEP)) return true;
  return now === "winter" && changes(dimension, at) && openSky(dimension, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }) && !chance(WINTER);
}
answer("plant_rests", block => rests(block.dimension, block.location, season()));

/** Sieht gerade jemand dorthin? */
function watched(viewers, at) {
  return viewers.some(({ eye, look }) => {
    const x = at.x + 0.5 - eye.x, y = at.y + 0.5 - eye.y, z = at.z + 0.5 - eye.z, far = Math.hypot(x, y, z);
    return far < SIGHT && (x * look.x + y * look.y + z * look.z) / far > 0.5;
  });
}
const viewersIn = dimension => everyoneIn(dimension.id).map(player => ({ eye: player.getHeadLocation(), look: player.getViewDirection() }));

/** Je Dimension: „x,y,z“ -> [Stufe beim letzten Nachsehen, Stufen, die sie noch zurückfallen muss] */
const memory = new Map();
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;
/** Sieht rings um diese Stellen nach und nimmt zurück, was zu viel gewachsen ist. */
export function* tend(dimension, places, now) {
  const before = memory.get(dimension.id) ?? new Map(), next = new Map(), done = new Set();
  const types = now === "spring" ? [...CROPS, ...VANILLA_PLANTS.filter(id => !CROPS.includes(id))] : VANILLA_PLANTS, slow = new Set(VANILLA_PLANTS);
  for (const { x, z } of places) {
    const px = Math.floor(x / 16), pz = Math.floor(z / 16);
    for (let cx = px - REACH; cx <= px + REACH; cx++) {
      for (let cz = pz - REACH; cz <= pz + REACH; cz++) {
        const chunk = `${cx},${cz}`;
        if (done.has(chunk) || !isLoaded(dimension, cx * 16, cz * 16)) continue;
        done.add(chunk);
        yield;
        const plants = plantsIn(dimension, cx * 16, cz * 16, types);
        if (!plants.length) continue;
        let viewers = viewersIn(dimension), turn = 0;
        for (const at of plants) {
          if (++turn % 60 === 0) {
            yield;
            viewers = viewersIn(dimension);
          }
          const block = blockAt(dimension, at), key = keyOf(at);
          let stage = block && growth(block);
          if (stage === undefined) continue;
          let [last, owed] = before.get(key) ?? [stage, 0];
          if (stage < last) owed = 0; // geerntet und neu gesät
          else if (stage === last + 1 && slow.has(block.typeId) && rests(dimension, at, now)) owed++;
          if (owed && !watched(viewers, at)) {
            if (setGrowth(block, stage - owed)) stage -= owed;
            owed = 0;
          }
          if (now === "spring" && chance(SPRING) && changes(dimension, at) && setGrowth(block, stage + 1)) stage++;
          next.set(key, [stage, owed]);
        }
      }
    }
  }
  memory.set(dimension.id, next);
}
function plantsIn(dimension, x, z, includeTypes) {
  const { min, max } = dimension.heightRange;
  try {
    return [...dimension.getBlocks(new BlockVolume({ x, y: min, z }, { x: x + 15, y: max - 1, z: z + 15 }), { includeTypes }, true).getBlockLocationIterator()];
  } catch {
    return [];
  }
}
every(600, () => {
  const now = season(), places = new Map();
  for (const player of everyone()) {
    const { dimension } = player;
    if (!places.has(dimension.id)) places.set(dimension.id, { dimension, list: [] });
    places.get(dimension.id).list.push(player.location);
  }
  for (const id of memory.keys()) if (!places.has(id)) memory.delete(id);
  for (const { dimension, list } of places.values()) job(tend(dimension, list, now), "Felder");
}, "Felder");

// ------------------------------------------------------------------------------------------- Gedüngt
/** Diese Pflanze ist mit Absicht gewachsen: Das zählt ganz. */
function fed({ dimension, location }) {
  const block = blockAt(dimension, location), stage = block && growth(block);
  if (stage !== undefined) memory.get(dimension.id)?.set(keyOf(block.location), [stage, 0]);
}
on("plant_fed", fed);
world.afterEvents.playerInteractWithBlock.subscribe(guard("Gedüngt", ({ player, block, beforeItemStack }) => {
  if (beforeItemStack?.typeId !== "minecraft:bone_meal") return;
  const place = { dimension: player.dimension, location: block.location };
  soon(() => fed(place), "Gedüngt");
}));
