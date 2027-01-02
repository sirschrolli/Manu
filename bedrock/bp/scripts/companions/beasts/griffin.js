// Der Greif (GriffinEntity): kreist über den Bergen, stößt aus der Höhe auf Hasen und Hühner, ruht aufrecht auf den Felsen und warnt mit einem
// Schrei, wer ihm zu nahe kommt. Gewonnen wird er geduckt mit rohem Fleisch. Mit Sattel trägt er seinen Herrn in die Lüfte (companions/ride.js) –
// und im Sturzflug schlägt er mit den Fängen, was unter ihm ist.
import { ItemStack, world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { alive, hurt, push } from "../../core/combat.js";
import { sound } from "../../core/fx.js";
import { actionbar, t } from "../../core/text.js";
import { now } from "../../core/time.js";
import { chance, clamp, dist, facing, flat, len, norm, rand, randInt } from "../../core/vec.js";
import { isFoe, isTame, mayFight, nameOf, note, ownerId, ownerName, owns } from "../bond.js";
import { bird, birdOrder, land, perch, takeOff, wake } from "../birds.js";
import { creatureOf, intruder } from "../creatures.js";
import { keys, touches } from "../inputs.js";
import { FOLLOW, isYoung, modeOf, pet, petOf } from "../pets.js";
import { flyingMount, mountOf, mountUp, passengers, resume as resumeRide } from "../ride.js";
import { onFight } from "../targets.js";
import { consume } from "../touch.js";
import { forgetFlight, groundAt, seldom, steer } from "../wings.js";

const GRIFFIN = "kingdomsatwar:griffin", HUNGER = "kaw:hungry_at";
/** Nach einer Beute jagt er so lange nicht; so hoch klettert er vor dem Stoß; so lange braucht er danach. */
const FULL = 4800, CLIMB = 9, RECOVER = 34, CLAWS = 6, WEIGHT = 1.25;
const PREY = ["minecraft:rabbit", "minecraft:chicken", "minecraft:armadillo"];
const isPrey = foe => PREY.includes(foe.typeId);
const saddledUp = entity => entity.hasComponent("minecraft:is_saddled");
const wings = (griffin, volume = 1.2) => sound(griffin.dimension, "entity.griffin.wings", griffin.location, { volume, pitch: rand(0.9, 1.1) });

bird(GRIFFIN, {
  cruise: 0.5, radius: 20, height: 16, air: [600, 1200], ground: [900, 2400], turn: 8, follow: 6, flight: 14, landing: 3.2, circle: 4, flee: 0, rest: "rest",
  flap: ["entity.griffin.wings", 1.2], cry: "screech",
  spot: (id, block) => (block.isLiquid ? undefined : /stone|andesite|granite|diorite|deepslate|snow|gravel|calcite/.test(id) ? 2 : /grass|dirt|podzol|moss/.test(id) ? 0 : undefined),
  busy: state => !!state.eats || !!state.rests,
  task: state => (state.prey ? strike(state) : false),
  landed(state) {
    if (!state.hungry) return;                                               // mit der Beute gelandet: fressen, Kopf tief
    Object.assign(state, { hungry: false, eats: 70 });
    state.pet.triggerEvent("kaw:be_sit");
    play(state.pet, "eat");
  },
});

// ------------------------------------------------------------------------------------------- Aus der Luft zuschlagen
/** Nimmt sich jemanden vor. */
function hunt(state, foe) {
  const { pet: griffin } = state;
  if (state.prey?.id === foe.id || passengers(griffin).length || isYoung(griffin)) return;
  if (isTame(griffin) && (modeOf(griffin) !== FOLLOW || !mayFight(griffin, foe))) return;
  // Gegner dicht vor ihm bekommen die Krallen, alle anderen schlägt er aus der Luft
  if (!state.air && !isPrey(foe) && dist(foe.location, griffin.location) < 5) return void swipe(state, foe);
  Object.assign(state, { prey: foe, strike: { phase: "climb", ticks: 0, all: 0, a: Math.atan2(griffin.location.z - foe.location.z, griffin.location.x - foe.location.x) } });
  getUp(state);
  if (!state.air) takeOff(state, 0.5);
}
function swipe(state, foe) {
  if (now() < (state.swipe ?? 0)) return;
  state.swipe = now() + 20;
  play(state.pet, "swipe");
  state.pet.lookAt(foe.location);
  hurt(foe, CLAWS, state.pet);
}
/** Der Stoß trifft mit seinem ganzen Gewicht, der Getroffene fliegt davon. */
function talons(griffin, foe, damage) {
  play(griffin, "strike");
  hurt(foe, damage, griffin);                                                // (der Klang des Hiebs kommt von selbst: ambience/voices.js)
  push(foe, griffin.location, 0.9, 0.35);
}
function strike(state) {
  const { pet: griffin, prey: foe, strike: s } = state;
  if (!alive(foe) || foe.dimension.id !== griffin.dimension.id || dist(foe.location, griffin.location) > 48 || (s.all += 1) > 1200 || foe.typeId === "minecraft:player" && !["Survival", "Adventure"].includes(foe.getGameMode())) {
    state.prey = undefined;
    state.anchor = { ...griffin.location };
    state.circle = undefined;
    return false;
  }
  s.ticks++;
  const at = griffin.location, to = foe.location, phase = name => Object.assign(s, { phase: name, ticks: 0 });
  if (s.phase === "climb") {
    s.a += 0.07;
    const x = to.x + Math.cos(s.a) * 5, z = to.z + Math.sin(s.a) * 5;
    steer(griffin, state, { x, y: Math.max(to.y + CLIMB, seldom(state, "climb", 5, () => groundAt(griffin.dimension, { x, y: at.y, z })) + 4), z }, 0.6, { turn: 10, slow: 3 });
    if (s.ticks > 30 && at.y - to.y > 5) {
      phase("dive");
      play(griffin, "screech");
    }
  } else if (s.phase === "dive") {
    const middle = { x: to.x, y: to.y + foe.getAABB().extent.y, z: to.z };
    steer(griffin, state, middle, 1.3, { turn: 18, slow: 1.5, lowest: 0.7, direct: 16, ease: 0.22 });
    const hit = dist(at, middle) < griffin.getAABB().extent.x + foe.getAABB().extent.x + 0.9;
    if (hit) talons(griffin, foe, CLAWS * WEIGHT);
    if (hit || s.ticks > 60) {
      state.v = { x: state.v.x * 0.6, y: 0.45, z: state.v.z * 0.6 };
      wings(griffin, 1.4);
      phase("recover");
      if (hit && !alive(foe) && isPrey(foe)) feast(state);
    }
  } else {
    const away = flat(at, to) < 0.1 ? facing(griffin.getRotation().y) : norm({ x: at.x - to.x, y: 0, z: at.z - to.z });
    steer(griffin, state, { x: at.x + away.x * 6, y: to.y + 8, z: at.z + away.z * 6 }, 0.6, { turn: 10 });
    if (s.ticks > RECOVER) {
      phase("climb");
      s.a = Math.atan2(at.z - to.z, at.x - to.x);
    }
  }
  return true;
}
/** Die Beute ist geschlagen: landen und fressen. */
function feast(state) {
  state.prey = undefined;
  state.airBudget = 0;
  state.hungry = true;
  state.pet.setDynamicProperty(HUNGER, gameTime() + randInt(FULL, FULL * 2));
}
world.afterEvents.entityDie.subscribe(({ damageSource, deadEntity }) => {
  const griffin = damageSource.damagingEntity;
  if (griffin?.isValid && griffin.typeId === GRIFFIN && !isTame(griffin) && deadEntity.isValid && isPrey(deadEntity)) feast(creatureOf(griffin));
});
onFight((player, foe) => {
  for (const griffin of player.dimension.getEntities({ location: player.location, maxDistance: 32, type: GRIFFIN })) if (ownerId(griffin) === player.id && griffin.id !== foe.id) hunt(creatureOf(griffin), foe);
});

// ------------------------------------------------------------------------------------------- Ruhen
function getUp(state) {
  if (!state.rests) return;
  state.rests = 0;
  pose(state.pet, "rest", false);
  if (!state.air && !isTame(state.pet)) state.pet.triggerEvent("kaw:be_wild");
}

// ------------------------------------------------------------------------------------------- Zähmen, Sattel, Aufsitzen
function dropSaddle(state) {
  const { pet: griffin } = state;
  griffin.triggerEvent("kaw:saddle_off");
  griffin.dimension.spawnItem(new ItemStack("minecraft:saddle"), { ...griffin.location, y: griffin.location.y + 1.2 });
  sound(griffin.dimension, "mob.sheep.shear", griffin.location, { volume: 1, pitch: 0.9 });
}
pet(GRIFFIN, {
  food: ["minecraft:rabbit", "minecraft:chicken"], chance: 6, heal: 6, rest: "rest", hint: "kaw.begleiter.griffin.hint", every: 10,
  order: (state, mode) => {
    if (passengers(state.pet).length) return;
    state.prey = undefined;
    birdOrder(state, mode);
  },
  eats: state => play(state.pet, "eat", { quiet: true, stop: "query.anim_time > 1.2" }) && sound(state.pet.dimension, "random.eat", state.pet.location, { volume: 0.9, pitch: 0.7 }),
  // Wen er gerade angreift, von dem nimmt er nichts
  refuses(state, player) {
    if (state.prey?.id !== player.id) return false;
    play(state.pet, "screech");
    return true;
  },
  shy(state, player) {
    getUp(state);
    play(state.pet, "screech");
    takeOff(state, 0.5);
    actionbar(player, "§7", t("message.kingdomsatwar.griffin.shy"));
  },
  rules: [
    {
      name: "saddle", when: ({ entity, player, item }) => item?.typeId === "minecraft:saddle" && owns(player, entity) && !saddledUp(entity),
      run({ entity, player, item }) {
        if (item?.typeId !== "minecraft:saddle" || saddledUp(entity)) return;
        if (isYoung(entity)) return void actionbar(player, "§7", t("message.kingdomsatwar.griffin.too_young", nameOf(entity)));
        consume(player);
        entity.triggerEvent("kaw:saddle_on");
        sound(entity.dimension, "mob.horse.leather", entity.location, { volume: 1 });
      },
    },
    { name: "shear", when: ({ entity, player, item }) => item?.typeId === "minecraft:shears" && owns(player, entity) && saddledUp(entity) && !passengers(entity).length, run: ({ entity }) => saddledUp(entity) && dropSaddle(petOf(entity)) },
    { // aufsitzen: gesattelt und nicht geduckt
      name: "mount", when: ({ entity, player, sneaking, item }) => owns(player, entity) && saddledUp(entity) && !sneaking && !passengers(entity).length && !["minecraft:name_tag", "minecraft:lead", "minecraft:rabbit", "minecraft:chicken"].includes(item?.typeId),
      run: ({ entity, player }) => mountUp(entity, player),
    },
  ],
  load(state) {
    if (passengers(state.pet).length) resumeRide(state.pet);
    else wake(state);
  },
  spawn: state => state.pet.setDynamicProperty(HUNGER, gameTime() + randInt(600, 3000)),
  hurt(state, event) {
    const { pet: griffin } = state, foe = event.damageSource.damagingEntity;
    if (!alive(griffin)) return;
    getUp(state);
    if (foe?.isValid && alive(foe) && foe.typeId !== GRIFFIN && ownerId(griffin) !== foe.id) hunt(state, foe);
  },
  tick(state, owner) {
    const { pet: griffin } = state;
    if (passengers(griffin).length) return;
    if (state.eats > 0) {
      state.eats -= 10;
      if (state.eats <= 0) {
        state.eats = 0;
        griffin.triggerEvent(isTame(griffin) ? "kaw:be_follow" : "kaw:be_wild");
      }
      return;
    }
    if (!state.air && !isTame(griffin) && !isYoung(griffin)) {
      if (state.rests) {
        state.rests -= 10;
        const near = intruder(griffin, 7);
        if (near) {
          griffin.lookAt(near.location);
          play(griffin, "screech");
        }
        if (near || state.rests <= 0) getUp(state);
        return;
      }
      if (gameTime() >= (griffin.getDynamicProperty(HUNGER) ?? 0) && chance(0.2)) {
        const prey = griffin.dimension.getEntities({ location: griffin.location, maxDistance: 32 }).find(e => isPrey(e) && alive(e));
        if (prey) return void hunt(state, prey);
      }
      if (griffin.isOnGround && chance(10 / 300) && !intruder(griffin, 7)) {
        state.rests = randInt(300, 1200);
        griffin.triggerEvent("kaw:be_sit");
        griffin.setProperty("kingdomsatwar:mode", 2);
        pose(griffin, "rest", true);
        return;
      }
    }
    perch(state, owner);
  },
  die: state => saddledUp(state.pet) && dropSaddle(state),
});

// ------------------------------------------------------------------------------------------- Reiten
/** Im Sturzflug: Die Fänge treffen, was unter ihm ist – Ungeheuer, Beute und wer den Reiter angegriffen hat. */
function diving(griffin, rider, mount) {
  const v = griffin.getVelocity(), speed = len(v);
  if (v.y > -0.45 || speed < 0.75 || mount.flight < (mount.talons ?? 0)) return;
  const at = griffin.location, foe = griffin.dimension.getEntities({ location: { x: at.x + v.x, y: at.y + v.y, z: at.z + v.z }, maxDistance: 3 })
    .find(e => e.id !== griffin.id && e.id !== rider.id && alive(e) && (isFoe(e) || isPrey(e) || mount.enemy === e.id) && mayFight(griffin, e));
  if (!foe) return;
  mount.talons = mount.flight + 16;
  talons(griffin, foe, CLAWS * WEIGHT * clamp(speed / 0.75, 1, 1.6));
  emit("feat", { player: rider, id: "adventure/griffin_dive" });
}
onFight((player, foe) => {
  const mount = [...player.dimension.getEntities({ location: player.location, maxDistance: 4, type: GRIFFIN })].map(mountOf).find(m => m?.rider.id === player.id);
  if (mount) mount.enemy = foe.id;
});

flyingMount(GRIFFIN, {
  flap: "kaw.entity.griffin.wings",
  may: (griffin, player) => owns(player, griffin),
  refuse: (griffin, player) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(griffin), ownerName(griffin))),
  canFly: griffin => !isYoung(griffin),
  size: () => 0.6,
  speed: () => 0.1,                                                          // gut zwanzig Blöcke je Sekunde wie in Java
  lage(griffin, lage) {
    const state = petOf(griffin);
    if (state.lage === lage) return;
    state.lage = lage;
    griffin.triggerEvent(`kaw:be_${lage}`);
    pose(griffin, "fly", lage !== "ridden");
  },
  on(griffin, player) {
    const state = petOf(griffin);
    Object.assign(state, { prey: undefined, rests: 0, lage: undefined });
    if (state.air) land(state);
    pose(griffin, "ridden", true);
    pose(griffin, "rest", false);
    griffin.setProperty("kingdomsatwar:mode", FOLLOW);
    note(griffin, FOLLOW);
    actionbar(player, t(touches(player) ? "kaw.begleiter.griffin.ride_hint_touch" : "kaw.begleiter.griffin.ride_hint"));
  },
  off(griffin, player, air) {
    const state = petOf(griffin);
    pose(griffin, "ridden", false);
    pose(griffin, "fly", false);
    state.lage = undefined;
    state.air = false;
    forgetFlight(state);
    griffin.triggerEvent("kaw:be_follow");
    if (air) takeOff(state, 0.1);
  },
  tick(griffin, rider, mount) {
    if (!mount.air) return;
    // Ohne Eingabe trägt ihn die Luft nur langsam hinab, gut einen Block je Sekunde – so landet er auch von selbst
    const key = keys(rider);
    if (!key.jump && !key.sneak && Math.hypot(key.forward, key.strafe) < 0.1 && griffin.getVelocity().y > -0.055) griffin.applyImpulse({ x: 0, y: -0.012, z: 0 });
    diving(griffin, rider, mount);
    if (mount.flight % 20 === 0 && !mount.high && griffin.location.y - groundAt(griffin.dimension, griffin.location) >= 30) {
      mount.high = true;
      emit("feat", { player: rider, id: "adventure/griffin_flight" });
    }
    if (mount.flight % 26 === 0 && griffin.getVelocity().y > -0.1) wings(griffin, 0.8);
  },
});
export { hunt };
