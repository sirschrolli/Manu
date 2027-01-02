// Das Mammut (Mammoth): friedlich – doch wer eines angreift, den greift die ganze Herde an. Gezähmt wie ein Pferd, trägt es zwei Reiter und mit
// einer Truhe fünfzehn Stapel. Springen kann es nicht: Die Sprungtaste lässt es losstürmen, und was ihm an Feinden im Weg steht, trampelt es nieder.
import { world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { alive, health, hurt } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { every, guard, later, now } from "../../core/time.js";
import { chance, facing, norm, rand } from "../../core/vec.js";
import { isMonster, isTame, mayFight } from "../bond.js";
import { creature, creatureOf } from "../creatures.js";
import { onPress } from "../inputs.js";
import { isYoung } from "../pets.js";
import { passengers, ridingOn } from "../ride.js";
import { onTarget, outrage, targetOf } from "../targets.js";
import { grazes } from "../mounts.js";

const MAMMOTH = "kingdomsatwar:mammoth";
/** So lange dauert ein Ansturm, so lange ist danach Pause; so viel schneller trägt es; Schaden; so viele Feinde braucht der Fortschritt; so lange trifft
 *  ein Stoß noch nach, den einer erst wegsteckt. */
const TICKS = 20, PAUSE = 60, SPEED = 1.8, DAMAGE = 10, GOAL = 3, LATE = 14;
const rushing = new Map();

export const trumpet = mammoth => play(mammoth, "trumpet");
/** Der Boden bebt: Erdbrocken fliegen, ein dumpfer Schlag. */
function stomp(mammoth, at) {
  const ground = mammoth.dimension.getBlock({ ...at, y: at.y - 0.5 });
  if (ground && !ground.isAir) particle(mammoth.dimension, "block", { ...at, y: at.y + 0.2 }, { block: ground, count: 18, spread: 0.5, speed: 0.15 });
  sound(mammoth.dimension, "entity.mammoth.stomp", mammoth.location, { volume: 1.4, pitch: rand(0.85, 1) });
}
function fling(mammoth, foe, ahead = { x: 0, z: 0 }) {
  const away = norm({ x: foe.location.x - mammoth.location.x, y: 0, z: foe.location.z - mammoth.location.z });
  try {
    foe.applyKnockback({ x: (away.x * 0.9 + ahead.x * 0.6) * 1.4, z: (away.z * 0.9 + ahead.z * 0.6) * 1.4 }, 0.6);
  } catch {
    // unverrückbar
  }
}

/** Ein Ansturm. `push`: Der Schub kommt vom Script (sonst gibt ihn das Spiel des Reiters: minecraft:dash_action). */
export function stampede(mammoth, rider, push = false) {
  if (now() < (creatureOf(mammoth).rested ?? 0) || rushing.has(mammoth.id)) return false;
  creatureOf(mammoth).rested = now() + PAUSE;
  const ahead = facing(mammoth.getRotation().y), legs = mammoth.getComponent("minecraft:movement");
  legs?.setCurrentValue(legs.defaultValue * SPEED);
  rushing.set(mammoth.id, { mammoth, rider, left: TICKS, hit: new Set(), again: new Map(), legs });
  if (push) mammoth.applyImpulse({ x: ahead.x * 1.2, y: 0.08, z: ahead.z * 1.2 });
  pose(mammoth, "charge", true);
  play(mammoth, "stomp", { quiet: true });
  sound(mammoth.dimension, "entity.mammoth.trumpet", mammoth.location, { volume: 1.8, pitch: rand(0.9, 1) });
  // Es schnaubt, sobald es wieder kann (in Java zeigt das der Sprungbalken)
  if (rider) later(PAUSE, () => mammoth.isValid && passengers(mammoth).length && sound(mammoth.dimension, "entity.mammoth.ambient", mammoth.location, { volume: 0.8, pitch: 1.2 }), "Ansturm");
  return true;
}
/** Wer eben erst verwundet wurde (ein Zombie in der Sonne brennt), steckt den Stoß noch weg: Er bekommt ihn, sobald es geht – so lange merkt sich das Mammut ihn. */
function gore(rush, foe, ahead) {
  const { mammoth, rider } = rush, before = health(foe).currentValue;
  hurt(foe, DAMAGE, mammoth);
  if (alive(foe) && health(foe).currentValue > before - 2) return void rush.again.set(foe.id, foe);
  rush.again.delete(foe.id);
  rush.hit.add(foe.id);
  if (foe.isValid) {
    fling(mammoth, foe, ahead);
    stomp(mammoth, foe.location);
  }
  if (rush.hit.size >= GOAL && rider?.isValid) emit("feat", { player: rider, id: "adventure/mammoth_stampede" });
}
function trample(rush) {
  const { mammoth, rider } = rush;
  if (!mammoth.isValid) return void rushing.delete(rush.id);
  const ahead = facing(mammoth.getRotation().y), at = mammoth.location, front = { x: at.x + ahead.x * 1.6, y: at.y + 1, z: at.z + ahead.z * 1.6 };
  for (const [id, foe] of rush.again) {
    if (alive(foe)) gore(rush, foe, ahead);
    else rush.again.delete(id);
  }
  for (const foe of rush.left > 0 ? mammoth.dimension.getEntities({ location: front, maxDistance: 2.6 }) : []) {
    if (rush.hit.has(foe.id) || rush.again.has(foe.id) || foe.id === mammoth.id || foe.typeId === MAMMOTH || foe.typeId === "minecraft:player" || !alive(foe)) continue;
    if (!isMonster(foe) && creatureOf(mammoth).enemy !== foe.id || rider && !mayFight(mammoth, foe) && !isMonster(foe)) continue;
    gore(rush, foe, ahead);
  }
  if (rush.left > 0 && rush.left % 2 === 0) {
    const ground = mammoth.dimension.getBlock({ ...at, y: at.y - 0.5 });
    if (ground && !ground.isAir) particle(mammoth.dimension, "block", { x: at.x, y: at.y + 0.1, z: at.z }, { block: ground, count: 5, spread: 0.9, speed: 0.12 });
  }
  if (--rush.left === 0) {
    rush.legs?.resetToDefaultValue();
    if (!targetOf(mammoth)) pose(mammoth, "charge", false);
  }
  if (rush.left <= 0 && (!rush.again.size || rush.left < -LATE)) rushing.delete(mammoth.id);
}
every(1, () => {
  for (const [id, rush] of rushing) guard("Ansturm", trample)(Object.assign(rush, { id }));
}, "Ansturm");
onPress((player, button) => {
  const mammoth = button === "jump" && ridingOn(player);
  if (mammoth && mammoth.typeId === MAMMOTH && mammoth.hasComponent("minecraft:is_saddled") && passengers(mammoth)[0]?.id === player.id && mammoth.isOnGround) stampede(mammoth, player);
});

// ---- Die wilde Herde: Stoßzähne gesenkt, der Getroffene fliegt
onTarget(MAMMOTH, mammoth => {
  pose(mammoth, "charge", true);
  if (chance(0.5)) trumpet(mammoth);
});
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: mammoth, hitEntity: foe }) => {
  if (!mammoth.isValid || mammoth.typeId !== MAMMOTH || !foe?.isValid) return;
  play(mammoth, "stomp", { quiet: true });
  fling(mammoth, foe);
  stomp(mammoth, foe.location);
});
creature(MAMMOTH, {
  // (ging die Welt mitten in einem Ansturm zu, hätte es seinen Schwung für immer behalten)
  load({ pet: mammoth }) {
    mammoth.getComponent("minecraft:movement")?.resetToDefaultValue();
    pose(mammoth, "charge", false);
  },
  every: 20,
  hurt(state, event) {
    const foe = event.damageSource.damagingEntity;
    state.enemy = foe?.id;
    if (foe && foe.typeId !== MAMMOTH && !isTame(state.pet) && !state.pet.hasComponent("minecraft:is_tamed")) outrage(foe);
  },
  tick(state) {
    const { pet: mammoth } = state;
    if (targetOf(mammoth) || rushing.has(mammoth.id)) return;
    pose(mammoth, "charge", false);
    grazes(state);
    if (!isYoung(mammoth) && chance(20 / 4000)) trumpet(mammoth);
  },
});
