// Das Trüffelschwein (TrufflePig): schnüffelt unter Bäumen nach Trüffeln. Wild frisst es sie selbst, zahm überlässt es sie seinem Herrn.
// Trüffel wachsen nur an der Wurzel eines Baums – im Gras, in der Erde, im Podsol oder im Moos; zurück bleibt Wurzelerde.
import { BlockTypes, BlockVolume, ItemStack, world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { particle, sound } from "../../core/fx.js";
import { gameTime } from "../../core/clock.js";
import { every, guard } from "../../core/time.js";
import { chance, dist, facing, flat, pick, rand } from "../../core/vec.js";
import { changed, stopWalk, walkTo } from "../../core/walk.js";
import { isTame, presentOwner } from "../bond.js";
import { SIT, busy, isYoung, modeOf, pet, resume } from "../pets.js";

const PIG = "kingdomsatwar:truffle_pig";
const RANGE = 10, DIG = 50, NEXT = "kaw:truffle";
const SOIL = /^minecraft:(dirt|coarse_dirt|grass_block|podzol|mycelium|moss_block|pale_moss_block|mud|farmland)$/;
const wait = (state, ticks) => state.pet.setDynamicProperty(NEXT, gameTime() + Math.round(ticks));
/** Wer gerade zu einem Baum läuft oder gräbt. */
const hunts = new Map();

let logs;
/** Alle Baumstämme, auch die eigenen. */
const LOGS = () => (logs ??= BlockTypes.getAll().map(type => type.id).filter(id => /_log$/.test(id)));

/** Hängt über dem Stamm Laub (ein Baum, kein Haus aus Stämmen)? */
function crowned(trunk) {
  let block = trunk;
  for (let i = 0; i < 14; i++) {
    block = block.above();
    if (!block) return false;
    if (/leaves/.test(block.typeId)) return true;
    if (!block.isAir && !/_log$/.test(block.typeId)) return false;
  }
  return false;
}
/** Erde neben der Wurzel eines Baums, über der Platz ist. */
export function isTruffleGround(ground) {
  if (!ground || !SOIL.test(ground.typeId)) return false;
  const above = ground.above();
  if (!above || !above.isAir && !/grass|fern|flower|mushroom|leaf_litter|bush/.test(above.typeId)) return false;
  return [above.north(), above.south(), above.east(), above.west()].some(trunk => trunk && /_log$/.test(trunk.typeId) && SOIL.test(trunk.below()?.typeId ?? "") && crowned(trunk));
}
/** Eine Stelle für die nächste Trüffel in der Nähe. Die Stämme findet das Spiel selbst, geprüft wird nur an ihren Wurzeln. */
export function findSpot(pig) {
  const { dimension } = pig, at = pig.location, box = new BlockVolume({ x: at.x - RANGE, y: at.y - 3, z: at.z - RANGE }, { x: at.x + RANGE, y: at.y + 4, z: at.z + RANGE });
  const spots = [];
  for (const p of dimension.getBlocks(box, { includeTypes: LOGS() }, true).getBlockLocationIterator()) {
    const root = dimension.getBlock(p)?.below();
    if (!root || !SOIL.test(root.typeId)) continue;
    for (const ground of [root.north(), root.south(), root.east(), root.west()]) if (isTruffleGround(ground)) spots.push(ground.location);
    if (spots.length > 24) break;
  }
  return spots.length ? pick(spots) : undefined;
}

export function hunt(state) {
  const { pet: pig } = state, spot = findSpot(pig);
  if (!spot) return void wait(state, 400);                                   // hier wächst nichts: in einer Weile noch einmal suchen
  busy(state);
  hunts.set(pig.id, { state, spot, time: 0, dig: 0 });
  play(pig, "sniff");
}
function end(task, ticks) {
  const { state } = task;
  hunts.delete(state.id);
  if (!state.pet.isValid) return;
  stopWalk(state.pet);
  pose(state.pet, "dig", false);
  if (ticks) wait(state, ticks);
  resume(state);
}

/** Die Trüffel ist gefunden. */
function unearth(state, spot) {
  const { pet: pig } = state, { dimension } = pig, tame = isTame(pig), top = { x: spot.x + 0.5, y: spot.y + 1.1, z: spot.z + 0.5 };
  particle(dimension, "block", top, { block: "minecraft:dirt", count: 20, spread: 0.3, speed: 0.08 });
  sound(dimension, "dig.gravel", top, { volume: 1 });
  if (world.gameRules.mobGriefing) dimension.setBlockType(spot, "minecraft:dirt_with_roots");
  changed(dimension, spot);
  play(pig, "found");                                                        // (samt seinem Laut: data/voices.js)
  if (tame) {
    const item = dimension.spawnItem(new ItemStack("kingdomsatwar:truffle", chance(1 / 6) ? 2 : 1), top);
    item.applyImpulse({ x: rand(-0.05, 0.05), y: 0.2, z: rand(-0.05, 0.05) });
    const owner = presentOwner(pig);
    if (owner && dist(owner.location, pig.location) < 32) emit("feat", { player: owner, id: "adventure/truffle_find" });
  } else sound(dimension, "random.eat", pig.location, { volume: 0.8 });
  return tame ? rand(2400, 4800) : rand(4000, 8000);
}

every(2, () => {
  for (const task of hunts.values()) guard("Trüffelsuche", step)(task);
}, "Trüffelsuche");
function step(task) {
  const { state, spot } = task, { pet: pig } = state;
  if (!pig.isValid) return void hunts.delete(state.id);
  if (isTame(pig) && modeOf(pig) === SIT) return void end(task, 300);
  task.time += 2;
  const goal = { x: spot.x + 0.5, y: spot.y + 1, z: spot.z + 0.5 };
  if (!task.dig) {
    const way = walkTo(pig, goal, { speed: 0.13, reach: 1.1 });
    if (way === "there" || way === "lost" && flat(pig.location, goal) < 2.5) {
      stopWalk(pig);
      task.dig = 1;
      pose(pig, "dig", true);
      pig.lookAt(goal);
    } else if (way === "lost" || task.time > 400) end(task, 300);
    return;
  }
  task.dig += 2;
  if (task.dig % 12 === 3) sound(pig.dimension, "entity.truffle_pig.dig", pig.location, { volume: 0.8, pitch: rand(0.9, 1.1) });
  if (task.dig % 6 === 1) {
    const ahead = facing(pig.getRotation().y);
    particle(pig.dimension, "block", { x: pig.location.x + ahead.x * 0.9, y: pig.location.y + 0.1, z: pig.location.z + ahead.z * 0.9 }, { block: "minecraft:dirt", count: 4, spread: 0.2, speed: 0.1 });
  }
  if (task.dig < DIG) return;
  end(task, isTruffleGround(pig.dimension.getBlock(spot)) ? unearth(state, spot) : 200);
}

pet(PIG, {
  food: ["minecraft:brown_mushroom"], chance: 3, heal: 2, rest: "sit", sits: false, hint: "kaw.begleiter.truffle_pig.hint", every: 20,
  eats: state => sound(state.pet.dimension, "mob.pig.say", state.pet.location, { volume: 1, pitch: 1.05 }),
  spawn: (state, cause) => cause !== "Born" && wait(state, rand(600, 1800)),
  // Ging sein Land fort, während es grub, weiß niemand mehr davon: Es lässt den Baum und geht wieder seiner Wege
  load(state) {
    pose(state.pet, "dig", false);
    resume(state);
  },
  tick(state) {
    const { pet: pig } = state;
    if (hunts.has(pig.id) || isYoung(pig) || isTame(pig) && modeOf(pig) === SIT) return;
    if (chance(20 / 280)) {                                                  // ab und zu hebt es den Rüssel
      play(pig, "sniff");
      return;
    }
    if (pig.isOnGround && gameTime() >= (pig.getDynamicProperty(NEXT) ?? 0)) hunt(state);
  },
});
