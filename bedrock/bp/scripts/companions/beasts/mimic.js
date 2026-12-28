// Die Mimik (Mimic): eine Truhe, die beißt. Sie steht still wie jede andere – bis jemand sie öffnen will oder zu lange neben ihr steht. Mit Gold
// wird sie zahm: Dann trägt sie 27 Gegenstände (antippen), wartet auf Ducken und Antippen als Truhe und beißt jeden Fremden, der hineingreift.
//
// Wo eine Truhe zur Mimik wird, trägt sie deren Beute im Bauch: `lie` stellt eine lauernde hin (in Bauwerken, mobs/beasts/lairs.js), `rise` eine, die gleich zuschnappt (die verfluchten
// Truhen der Dungeons). Die Beute fällt, wenn sie stirbt, und liegt in ihr, wenn sie zahm wird.
import { BlockPermutation, Difficulty, world } from "@minecraft/server";
import { pose } from "../../core/body.js";
import { ask, emit } from "../../core/bus.js";
import { alive, culprit, hurt } from "../../core/combat.js";
import { luck } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { actionbar, t, tell } from "../../core/text.js";
import { later, now, report } from "../../core/time.js";
import { chance, dist, facing, rand, randInt } from "../../core/vec.js";
import { chestLoot } from "../../craft/stamps.js";
import { feelings, isTame, owns } from "../bond.js";
import { creatureOf } from "../creatures.js";
import { FOLLOW, SIT, modeOf, order, pet, petOf } from "../pets.js";
import { forgetTarget, onTarget, targetOf } from "../targets.js";

const MIMIC = "kingdomsatwar:mimic", BELLY = "kaw:belly";
/** So lange (Ticks) muss jemand neben ihr stehen; so lange ohne Ziel, dann ist sie wieder eine Truhe. */
const LURE = 40, REST = 160, BITE = 6;

const awake = entity => entity.getProperty("kingdomsatwar:awake") === 1;
/** Der Deckel: 0 zu, 1 offen, 2 kaut, 3 einen Spalt (die Zungenspitze schaut heraus) – für so viele Ticks. */
function mouth(state, value, ticks) {
  const { pet: mimic } = state;
  mimic.setProperty("kingdomsatwar:mouth", value);
  const until = (state.mouth = now() + ticks);
  later(ticks, () => mimic.isValid && state.mouth === until && mimic.setProperty("kingdomsatwar:mouth", 0), "Deckel");
}

/** Setzt sich als Truhe hin: genau in die Mitte ihres Blocks, nach einer der vier Seiten gewandt. */
export function settle(state) {
  const { pet: mimic } = state, was = awake(mimic), yaw = Math.round(mimic.getRotation().y / 90) * 90, at = mimic.location;
  forgetTarget(mimic);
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

/** Eine verfluchte Truhe wird zur Mimik. `loot`: Pfad ihrer Beutetabelle. */
export function rise(dimension, at, { loot, yaw = 0, victim } = {}) {
  const mimic = dimension.spawnEntity(MIMIC, { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 }, { initialPersistence: true, initialRotation: yaw });
  const state = creatureOf(mimic);
  if (loot) mimic.setDynamicProperty(BELLY, loot);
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
/** Im friedlichen Spiel gibt es keine wilden: Dann steht dort wieder die Truhe, die sie war, mit ihrer Beute. */
function vanish(mimic) {
  const { dimension } = mimic, block = dimension.getBlock(mimic.location), stacks = block?.isAir ? belly(mimic) : [];
  if (stacks.length) {
    const side = ["south", "west", "north", "east"][((Math.round(mimic.getRotation().y / 90) % 4) + 4) % 4];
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
      if (!state.pet.isValid || state.risen || awake(state.pet)) return;
      state.pet.setRotation({ x: 0, y: state.faces ?? randInt(0, 3) * 90 });
      settle(state);
    }, "Mimik");
  },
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
    if (targetOf(mimic)) return void (state.idle = 0);
    state.idle = (state.idle ?? 0) + 5;
    // ohne Beute wird sie wieder zur Truhe – die zahme nur, wenn sie warten sollte
    const waits = isTame(mimic) ? modeOf(mimic) === SIT && state.idle >= 40 : state.idle >= REST;
    if (waits && mimic.isOnGround && !mimic.isInWater) settle(state);
    return undefined;
  },
  die({ pet: mimic }, event) {
    if (isTame(mimic)) return;
    const killer = culprit(event?.damageSource), power = killer?.isValid && killer.typeId === "minecraft:player" ? luck(killer) : 0;
    for (const stack of belly(mimic, power)) mimic.dimension.spawnItem(stack, { ...mimic.location, y: mimic.location.y + 0.5 });
  },
});
