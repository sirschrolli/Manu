// Der Schneeleopard (SnowLeopardEntity): scheu, jagt Ziegen und Hasen. Beute beschleicht er geduckt, aus drei bis sieben Blöcken springt er sie an;
// danach frisst er und ist eine Weile satt. Zahm folgt er, legt sich auf Befehl hin und kämpft mit demselben Sprung an der Seite seines Herrn.
import { play, pose } from "../../core/body.js";
import { gameTime } from "../../core/clock.js";
import { alive, heal, health, hurt, push } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { every, later, now, report } from "../../core/time.js";
import { chance, dist, flat, rand, randInt, yawTo } from "../../core/vec.js";
import { isTame } from "../bond.js";
import { creatureOf, intruder } from "../creatures.js";
import { SIT, isYoung, modeOf, pet } from "../pets.js";
import { forgetTarget, onTarget, targetOf } from "../targets.js";
import { world } from "@minecraft/server";

const LEOPARD = "kingdomsatwar:snow_leopard";
const NEAR = 3, FAR = 7, PAUSE = [70, 100], FULL = 3600, HUNGER = "kaw:hungry_at";
/** Wer gerade springt oder ein Ziel hat (nur sie rechnen jeden Tick). */
const hunters = new Map();

const isPrey = foe => ["minecraft:goat", "minecraft:rabbit"].includes(foe.typeId);
onTarget(LEOPARD, (leopard, foe) => {
  const state = creatureOf(leopard);
  if (isTame(leopard) && modeOf(leopard) === SIT || state.eats > now()) return;
  rise(state);
  hunters.set(leopard.id, { state, foe, stalk: false, leap: 0 });
  state.leaped ??= 0;
});

/** Der Sprung: ein Satz auf das Ziel, der unterwegs trifft – mit anderthalbfacher Wucht. */
function pounce(hunter, foe) {
  const { pet: leopard } = hunter.state, from = leopard.location, to = foe.location, far = flat(from, to);
  if (far < 0.01) return;
  const speed = 0.42 + far * 0.085, v = leopard.getVelocity();
  leopard.setRotation({ x: 0, y: yawTo(from, to) });
  leopard.applyImpulse({ x: (to.x - from.x) / far * speed - v.x, y: 0.42 + Math.max(0, to.y - from.y) * 0.12 - v.y, z: (to.z - from.z) / far * speed - v.z });
  Object.assign(hunter, { leap: 1, hit: false });
  hunter.state.leaped = now() + rand(...PAUSE);
  crouch(hunter, false);
  play(leopard, "pounce");
}
function crouch(hunter, on) {
  if (hunter.stalk === on) return;
  hunter.stalk = on;
  pose(hunter.state.pet, "stalk", on);
  const speed = hunter.state.pet.getComponent("minecraft:movement");
  speed?.setCurrentValue(speed.defaultValue * (on ? 0.55 : 1));
}
function stop(hunter) {
  if (hunter.state.pet.isValid) crouch(hunter, false);
  hunters.delete(hunter.state.id);
}

every(1, () => {
  for (const hunter of hunters.values()) {
    const { pet: leopard } = hunter.state;
    if (!leopard.isValid || !alive(leopard)) {
      hunters.delete(hunter.state.id);
      continue;
    }
    try {
      const foe = targetOf(leopard);
      if (!foe || isTame(leopard) && modeOf(leopard) === SIT) {
        stop(hunter);
        continue;
      }
      if (hunter.leap) {
        hunter.leap++;
        if (!hunter.hit && dist(leopard.location, foe.location) < leopard.getAABB().extent.x + foe.getAABB().extent.x + 0.6) {
          hunter.hit = true;
          play(leopard, "swipe", { quiet: true });
          hurt(foe, 8, leopard);
          push(foe, leopard.location, 0.6, 0.25);
        }
        if (hunter.leap > 4 && leopard.isOnGround || hunter.leap > 40) hunter.leap = 0;
        continue;
      }
      const far = flat(leopard.location, foe.location);
      if (far >= NEAR && far <= FAR && leopard.isOnGround && now() >= hunter.state.leaped && Math.abs(foe.location.y - leopard.location.y) < 3) pounce(hunter, foe);
      else crouch(hunter, !isTame(leopard) && foe.typeId !== "minecraft:player" && far > FAR);
    } catch (error) {
      report("Schneeleopard", error);
      hunters.delete(hunter.state.id);
    }
  }
}, "Schneeleoparden");
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: leopard }) => {
  if (leopard.isValid && leopard.typeId === LEOPARD) play(leopard, "swipe", { quiet: true });
});

/** Die Beute: fressen, satt sein. */
world.afterEvents.entityDie.subscribe(({ damageSource, deadEntity }) => {
  const leopard = damageSource.damagingEntity;
  if (!leopard?.isValid || leopard.typeId !== LEOPARD || isTame(leopard) || !deadEntity.isValid || !isPrey(deadEntity)) return;
  const state = creatureOf(leopard);
  leopard.setDynamicProperty(HUNGER, gameTime() + randInt(FULL, FULL * 2));
  leopard.triggerEvent("kaw:full");
  leopard.triggerEvent("kaw:halt");
  forgetTarget(leopard);
  state.hungry = false;
  state.eats = now() + 70;
  heal(leopard, health(leopard).effectiveMax, { plain: true });
  play(leopard, "eat");
  particle(leopard.dimension, "happy_villager", { ...leopard.location, y: leopard.location.y + 0.5 }, { count: 6, spread: 0.4 });
  later(70, () => leopard.isValid && leopard.triggerEvent("kaw:go"), "Fressen");
});

/** Liegen und wieder aufstehen (wild: von sich aus). */
function rise(state) {
  if (!state.rests) return;
  state.rests = 0;
  pose(state.pet, "lie", false);
  state.pet.triggerEvent("kaw:go");
}
pet(LEOPARD, {
  // (ging die Welt zu, während er sich anschlich, schliche er sonst weiter, bis er wieder jagt)
  load({ pet: leopard }) {
    leopard.getComponent("minecraft:movement")?.resetToDefaultValue();
    pose(leopard, "stalk", false);
  },
  food: ["minecraft:mutton", "minecraft:rabbit", "kingdomsatwar:venison"], chance: 3, heal: 4, rest: "lie", hint: "kaw.begleiter.snow_leopard.hint", every: 20,
  eats: state => sound(state.pet.dimension, "entity.snow_leopard.eat", state.pet.location, { volume: 0.8 }),
  spawn: state => state.pet.setDynamicProperty(HUNGER, gameTime() + randInt(600, 3000)),
  hurt: state => rise(state),
  tick(state) {
    const { pet: leopard } = state;
    if (isTame(leopard)) {
      if (modeOf(leopard) === SIT && chance(20 / 280)) sound(leopard.dimension, "entity.snow_leopard.purr", leopard.location, { volume: 0.8 });
      return;
    }
    if (isYoung(leopard)) return;
    const hungry = gameTime() >= (leopard.getDynamicProperty(HUNGER) ?? 0);
    if (hungry !== !!state.hungry) {
      state.hungry = hungry;
      leopard.triggerEvent(hungry ? "kaw:hungry" : "kaw:full");
    }
    if (state.rests) {
      state.rests -= 20;
      if (state.rests <= 0 || intruder(leopard, 6)) rise(state);
    } else if (!hunters.has(leopard.id) && !(state.eats > now()) && leopard.isOnGround && chance(20 / 600) && !intruder(leopard, 6)) {
      state.rests = randInt(300, 900);
      leopard.triggerEvent("kaw:halt");
      pose(leopard, "lie", true);
    }
  },
});
