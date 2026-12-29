// Die Mimik (Mimic): eine Truhe, die beißt. Sie steht still wie jede andere – bis jemand sie öffnen will oder zu lange neben ihr steht. Mit Gold
// wird sie zahm: Dann trägt sie 27 Gegenstände (antippen), wartet auf Ducken und Antippen als Truhe und beißt jeden Fremden, der hineingreift.
//
// Wo eine Truhe zur Mimik wird, trägt sie deren Beute im Bauch: `lie` stellt eine lauernde hin (in Bauwerken, mobs/beasts/lairs.js), `rise` eine, die gleich zuschnappt (die verfluchten
// Truhen der Dungeons). Die Beute fällt, wenn sie stirbt, und liegt in ihr, wenn sie zahm wird. Wo die Truhe stand, ist ihr Platz: Nach der Jagd kehrt sie dorthin zurück und ist erst dort
// wieder eine Truhe (Java 1.1.6; vorher setzte sie sich hin, wo sie gerade war, auch mitten in einer Höhle).
import { BlockPermutation, Difficulty, world } from "@minecraft/server";
import { bodied, firm } from "../../blocks/ground.js";
import { pose } from "../../core/body.js";
import { ask, emit } from "../../core/bus.js";
import { alive, culprit, hurt } from "../../core/combat.js";
import { luck } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { actionbar, t, tell } from "../../core/text.js";
import { later, now, report } from "../../core/time.js";
import { chance, dist, facing, rand, randInt } from "../../core/vec.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { chestLoot } from "../../craft/stamps.js";
import { dungeonOf } from "../../dungeon/record.js";
import { noticed } from "../../mobs/beasts/unseen.js";
import { placeAt } from "../../world/places.js";
import { feelings, isTame, owns } from "../bond.js";
import { creatureOf } from "../creatures.js";
import { FOLLOW, SIT, modeOf, order, pet, petOf } from "../pets.js";
import { forgetTarget, onTarget, targetOf } from "../targets.js";

/** `BELLY`: die Beutetabelle der Truhe, die sie war; `DUNGEON`: dasselbe für eine aus einem Dungeon (dungeon/curses/chests.js); `HOME`: ihr Platz; `PLACED`: aus einem Ei oder Befehl. */
const MIMIC = "kingdomsatwar:mimic", BELLY = "kaw:belly", DUNGEON = "kaw:dungeon_truhe", HOME = "kaw:home", PLACED = "kaw:placed";
/** So lange (Ticks) muss jemand neben ihr stehen; so lange ohne Ziel, dann ist sie wieder eine Truhe; so lange sucht sie den Weg zu ihrem Platz, danach steht sie dort, sobald niemand hinsieht. */
const LURE = 40, REST = 160, STRAY = 200, BITE = 6;
/** So schnell geht sie zurück (Blöcke je Tick). */
const PACE = 0.19;

/** Ihr Platz: wo die Truhe stand, die sie ist, und nach welcher Seite sie sah, [x, y, z, Drehung]. Eine aus dem Ei hat keinen. */
export function homeOf(mimic) {
  const text = mimic.getDynamicProperty(HOME);
  return text && JSON.parse(text);
}
const dwell = (mimic, { x, y, z }, yaw) => mimic.setDynamicProperty(HOME, JSON.stringify([Math.floor(x), Math.floor(y), Math.floor(z), yaw]));

const awake = entity => entity.getProperty("kingdomsatwar:awake") === 1;
/** Der Deckel: 0 zu, 1 offen, 2 kaut, 3 einen Spalt (die Zungenspitze schaut heraus) – für so viele Ticks. */
function mouth(state, value, ticks) {
  const { pet: mimic } = state;
  mimic.setProperty("kingdomsatwar:mouth", value);
  const until = (state.mouth = now() + ticks);
  later(ticks, () => mimic.isValid && state.mouth === until && mimic.setProperty("kingdomsatwar:mouth", 0), "Deckel");
}

/** Setzt sich als Truhe hin: genau in die Mitte ihres Blocks, nach einer der vier Seiten gewandt – oder an ihrem Platz, wie die Truhe dort stand. */
export function settle(state, home) {
  const { pet: mimic } = state, was = awake(mimic), yaw = home ? home[3] : Math.round(mimic.getRotation().y / 90) * 90, at = home ? { x: home[0], y: home[1], z: home[2] } : mimic.location;
  forgetTarget(mimic);
  stopWalk(mimic);
  mimic.triggerEvent(isTame(mimic) ? "kaw:be_sit" : "kaw:be_chest");
  pose(mimic, "legs", false);
  mimic.clearVelocity();
  mimic.teleport({ x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 }, { rotation: { x: 0, y: yaw } });
  if (was) sound(mimic.dimension, "random.chestclosed", at, { volume: 0.8, pitch: 0.75 });
  Object.assign(state, { lure: 0, idle: 0 });
}
/** Sie erwacht: Der Deckel springt auf, die Beine kommen hervor. */
export function wake(state, hunting = !isTame(state.pet)) {
  const { pet: mimic } = state;
  if (!awake(mimic)) {
    sound(mimic.dimension, "random.chestopen", mimic.location, { volume: 0.9, pitch: 0.6 });
    sound(mimic.dimension, "entity.mimic.roar", mimic.location, { volume: 1.2, pitch: rand(0.9, 1.1) });
    mouth(state, 1, 10);
  }
  mimic.triggerEvent(hunting ? "kaw:be_awake" : isTame(mimic) && modeOf(mimic) === FOLLOW ? "kaw:be_follow" : "kaw:be_calm");
  pose(mimic, "legs", true);
  Object.assign(state, { lure: 0, idle: 0 });
}
/** Sie schnappt zu (aus dem Stand). */
export function snap(state, victim) {
  const { pet: mimic } = state;
  mimic.lookAt(victim.location);
  mouth(state, 1, 5);
  if (!hurt(victim, BITE, mimic)) sound(mimic.dimension, "entity.mimic.chomp", mimic.location, { volume: 1.1, pitch: rand(0.9, 1.1) });   // (ein Treffer klingt von selbst: ambience/voices.js)
  if (victim.typeId === "minecraft:player") actionbar(victim, "§4", t("message.kingdomsatwar.dungeon.mimic"));
}

/** Könnte dort eine Truhe stehen: nichts im Weg, kein Wasser, fester Boden? (Nicht geladen: `undefined`.) */
function fits(dimension, at) {
  const block = dimension.getBlock(at);
  return block && !bodied(block) && !block.isLiquid && !block.isWaterlogged && firm(block.below(), "Up");
}
/** Die Plätze gleich daneben, die nächsten zuerst. */
const BESIDE = [-1, 0, 1].flatMap(y => [-3, -2, -1, 0, 1, 2, 3].flatMap(x => [-3, -2, -1, 0, 1, 2, 3].map(z => ({ x, y, z, far: Math.abs(x) + Math.abs(y) + Math.abs(z) }))))
  .filter(({ far }) => far > 0 && far <= 3).sort((a, b) => a.far - b.far);

/** Niemand mehr da, dem sie nachrennt: Sie geht an ihren Platz zurück. Findet sie nicht hin, steht sie dort, sobald niemand sie und den Platz sieht. Ohne Platz setzt sie sich hin, wo sie ist. */
function rest(state) {
  const { pet: mimic } = state, { dimension } = mimic, still = mimic.isOnGround && !mimic.isInWater;
  let home = homeOf(mimic);
  if (!home) return still ? settle(state) : undefined;
  const late = state.idle - REST, spot = { x: home[0], y: home[1], z: home[2] };
  if (late % 20 === 0 && fits(dimension, spot) === false) {
    // (dort hat inzwischen jemand gebaut oder gegraben: gleich daneben)
    const beside = BESIDE.map(({ x, y, z }) => ({ x: spot.x + x, y: spot.y + y, z: spot.z + z })).find(at => fits(dimension, at));
    if (!beside) return undefined;
    dwell(mimic, beside, home[3]);
    home = homeOf(mimic);
    Object.assign(spot, beside);
  }
  const goal = { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 };
  if (still && dist(mimic.location, goal) < 1) return settle(state, home);
  if (late >= STRAY && late % 20 === 0 && dimension.getBlock(spot) && !noticed(dimension, mimic.location) && !noticed(dimension, spot)) return settle(state, home);
  walkTo(mimic, goal, { speed: PACE, reach: 0.6 });
  return undefined;
}

/**
 * Eine, die von früher noch da ist. Aus den Höhlen, in denen sie bis 1.0.14 standen: fort. Eine von 1.0.15 oder 1.0.16 weiß noch nicht, wo ihre Truhe stand: In einem Bauwerk oder Dungeon ist
 * es dort, wo sie sitzt; in einem, das selbst eine Höhle ist, wird sie wieder die Truhe; anderswo ist sie jemandem nachgerannt und sitzen geblieben, auch die ist fort.
 */
export function judge(mimic) {
  if (!mimic.isValid || isTame(mimic) || homeOf(mimic) || mimic.nameTag || mimic.getDynamicProperty(PLACED)) return;
  const { dimension, location } = mimic, dungeon = mimic.getDynamicProperty(DUNGEON) && dungeonOf(mimic), place = mimic.getDynamicProperty(BELLY) && placeAt(dimension, location, 0);
  if (dungeon || place?.chests().length) dwell(mimic, location, Math.round(mimic.getRotation().y / 90) * 90);
  else if (place) vanish(mimic);
  else mimic.remove();
}

/** Eine verfluchte Truhe wird zur Mimik. `loot`: Pfad ihrer Beutetabelle. */
export function rise(dimension, at, { loot, yaw = 0, victim } = {}) {
  const mimic = dimension.spawnEntity(MIMIC, { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 }, { initialPersistence: true, initialRotation: yaw });
  const state = creatureOf(mimic);
  if (loot) mimic.setDynamicProperty(BELLY, loot);
  dwell(mimic, at, yaw);
  state.risen = true;
  mimic.triggerEvent("kaw:be_kept");
  wake(state);
  if (victim) snap(state, victim);
  return mimic;
}

/** Stellt eine lauernde als Truhe hin, nach dieser Seite gewandt. `loot`: die Beutetabelle der Truhe, die dort stand („chests/site/crypt“). */
export function lie(dimension, at, yaw, loot) {
  const mimic = dimension.spawnEntity(MIMIC, at, { initialPersistence: true, initialRotation: yaw });
  creatureOf(mimic).faces = yaw;
  mimic.setDynamicProperty(BELLY, loot);
  dwell(mimic, at, yaw);
  mimic.triggerEvent("kaw:be_kept");
  return mimic;
}

/** Würfelt die Beute der Truhe, die sie war. */
function belly(mimic, power) {
  const loot = mimic.getDynamicProperty(BELLY);
  try {
    return loot ? chestLoot(loot.replace(/^loot_tables\/|\.json$/g, ""), mimic.dimension, power) : [];
  } catch (error) {
    report("Beute der Mimik", error);
    return [];
  }
}
/** Legt einer zahmen etwas in den Bauch; was nicht hineinpasst, spuckt sie aus. */
export function stow(mimic, stacks) {
  if (!mimic.isValid) return;
  const box = mimic.getComponent("minecraft:inventory")?.container;
  for (const stack of stacks) {
    const rest = box ? box.addItem(stack) : stack;
    if (rest) mimic.dimension.spawnItem(rest, mimic.location);
  }
}
/** Im friedlichen Spiel gibt es keine wilden: Dann steht an ihrem Platz wieder die Truhe, die sie war, mit ihrer Beute. */
function vanish(mimic) {
  const { dimension } = mimic, home = homeOf(mimic), there = home && dimension.getBlock({ x: home[0], y: home[1], z: home[2] });
  const block = there ?? dimension.getBlock(mimic.location), stacks = block?.isAir ? belly(mimic) : [];
  if (stacks.length) {
    const side = ["south", "west", "north", "east"][((Math.round((there ? home[3] : mimic.getRotation().y) / 90) % 4) + 4) % 4];
    block.setPermutation(BlockPermutation.resolve("minecraft:chest", { "minecraft:cardinal_direction": side }));
    const box = block.getComponent("minecraft:inventory").container;
    for (const stack of stacks.slice(0, box.size)) {
      let place = randInt(0, box.size - 1);
      while (box.getItem(place)) place = (place + 1) % box.size;
      box.setItem(place, stack);
    }
  }
  mimic.remove();
}

/** Wer den Talisman der Wahrheit trägt, sieht es zwischen Deckel und Kasten rot schimmern. */
function shimmer(mimic) {
  const front = facing(mimic.getRotation().y), seam = { x: mimic.location.x + front.x * 0.46, y: mimic.location.y + 0.57, z: mimic.location.z + front.z * 0.46 };
  for (const player of mimic.dimension.getPlayers({ location: mimic.location, maxDistance: 14 })) {
    if (ask("sees_truth", { player }, false)) player.spawnParticle("minecraft:redstone_wire_dust_particle", { ...seam, x: seam.x + rand(-0.2, 0.2) });
  }
}
/** Als Truhe: lauern und sich ab und zu verraten. */
function lurk(state) {
  const { pet: mimic } = state, at = mimic.location;
  const near = mimic.dimension.getPlayers({ location: at, maxDistance: 1.9 }).find(p => alive(p) && ["Survival", "Adventure"].includes(p.getGameMode()) && Math.abs(p.location.y - at.y) < 1.6);
  if (near && !(state.calm > now())) {
    state.lure = (state.lure ?? 0) + 5;
    if (state.lure >= LURE) {
      wake(state);
      return snap(state, near);
    }
  } else state.lure = Math.max(0, (state.lure ?? 0) - 10);
  if (state.age % 25 < 5) shimmer(mimic);
  if (now() < (state.peek ??= now() + randInt(100, 300))) return undefined;
  state.peek = now() + randInt(220, 480);
  if (mimic.dimension.getPlayers({ location: at, maxDistance: 10, closest: 1 }).length) {
    mouth(state, 3, 24);
    sound(mimic.dimension, "entity.mimic.creak", at, { volume: 0.35, pitch: rand(0.8, 0.95) });
  }
  return undefined;
}

world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: mimic }) => {
  if (mimic.isValid && mimic.typeId === MIMIC) mouth(creatureOf(mimic), 1, 5);
});
onTarget(MIMIC);

pet(MIMIC, {
  food: ["minecraft:gold_ingot"], chance: 3, heal: 8, sits: false, every: 5,
  rules: [
    { name: "command", when: ({ entity, player, sneaking }) => sneaking && owns(player, entity), run: ({ entity, player }) => order(petOf(entity), modeOf(entity) === SIT ? FOLLOW : SIT, player) },
    // ihr Herr greift hinein: Das macht das Spiel selbst (minecraft:inventory)
    { name: "stranger", when: ({ entity, player }) => isTame(entity) && !owns(player, entity), run: ({ entity, player }) => {
      wake(petOf(entity), false);
      snap(petOf(entity), player);
    } },
    { name: "open", when: ({ entity }) => !isTame(entity) && !awake(entity), run({ entity, player }) {
      const state = petOf(entity);
      if (state.calm > now() || awake(entity)) return;
      wake(state);
      snap(state, player);
    } },
  ],
  tap: false,
  eats(state) {
    state.calm = now() + 60;
    state.lure = 0;
    mouth(state, 2, 30);
    sound(state.pet.dimension, "entity.mimic.munch", state.pet.location, { volume: 1, pitch: rand(0.9, 1.1) });
    particle(state.pet.dimension, "wax_on", { ...state.pet.location, y: state.pet.location.y + 0.8 }, { count: 6, spread: 0.4 });
  },
  healed: state => feelings(state.pet, true),
  order: (state, mode) => {
    state.pet.setProperty("kingdomsatwar:mode", mode);
    if (mode === SIT) settle(state);
    else wake(state, false);
  },
  tamed({ pet: mimic }, player) {
    const stacks = belly(mimic, luck(player));
    mimic.setDynamicProperty(BELLY, undefined);
    mimic.setDynamicProperty(HOME, undefined);
    if (stacks.length) later(2, () => stow(mimic, stacks), "Beute der Mimik");            // (den Platz dafür hat sie erst, sobald sie zahm ist)
    emit("mimic_tamed", { mimic, player });
  },
  welcome(state, player) {
    emit("feat", { player, id: "adventure/mimic_tame" });
    tell(player, "§a", t("message.kingdomsatwar.mimic.tamed"));
    actionbar(player, "§7", t("kaw.begleiter.mimic.hint"));
  },
  spawn(state) {
    later(1, () => {
      const { pet: mimic } = state;
      if (!mimic.isValid) return;
      if (!homeOf(mimic) && !isTame(mimic)) {                                  // (aus einem Ei oder Befehl: Die hat jemand mit Absicht hingestellt, sie bleibt)
        mimic.setDynamicProperty(PLACED, true);
        mimic.triggerEvent("kaw:be_placed");
      }
      if (state.risen || awake(mimic)) return;
      mimic.setRotation({ x: 0, y: state.faces ?? randInt(0, 3) * 90 });
      settle(state);
    }, "Mimik");
  },
  load: ({ pet: mimic }) => later(2, () => judge(mimic), "Mimik von früher"),
  hurt(state, event) {
    const { pet: mimic } = state;
    if (!alive(mimic) || awake(mimic)) return;
    wake(state);
    const foe = event.damageSource.damagingEntity;
    if (foe && foe.typeId !== MIMIC) state.idle = 0;
  },
  tick(state) {
    const { pet: mimic } = state;
    if (!isTame(mimic) && world.getDifficulty() === Difficulty.Peaceful) return vanish(mimic);
    if (!awake(mimic)) return isTame(mimic) ? undefined : lurk(state);
    if (targetOf(mimic)) {
      if (state.idle >= REST) stopWalk(mimic);
      return void (state.idle = 0);
    }
    state.idle = (state.idle ?? 0) + 5;
    // ohne Beute wird sie wieder zur Truhe – die zahme nur, wenn sie warten sollte
    if (!isTame(mimic)) return state.idle >= REST ? rest(state) : undefined;
    if (modeOf(mimic) === SIT && state.idle >= 40 && mimic.isOnGround && !mimic.isInWater) settle(state);
    return undefined;
  },
  die({ pet: mimic }, event) {
    if (isTame(mimic)) return;
    const killer = culprit(event?.damageSource), power = killer?.isValid && killer.typeId === "minecraft:player" ? luck(killer) : 0;
    for (const stack of belly(mimic, power)) mimic.dimension.spawnItem(stack, { ...mimic.location, y: mimic.location.y + 0.5 });
  },
});
