// Berittener Kampf (Java: knight/MountedCombat):
//   Reiterhieb      ein Hieb aus dem Sattel – Schwert, Axt, Keule, keine Lanze, die sticht – trifft mit dem Schwung des Rosses: ab einem flotten Trab härter,
//                   im vollen Galopp bis anderthalbfach
//   Aus dem Sattel  wen eine eingelegte Lanze (oder ein Speer) vom Pferd hebt, der taumelt kurz
//   Splitter        trifft die Ritterlanze mit voller Wucht, splittert Holz
import { system } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { alive, effect } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { mountBelow } from "../../core/riding.js";
import { later } from "../../core/time.js";
import { couched, isSpear, mountOf, speedOf } from "./couch.js";

export const RIDE_SPEED = 4, MAX_BONUS = 0.5, SPLINTER = 14, STAGGER = 40;
/** So viel härter trifft ein Hieb bei diesem Tempo des Rosses (Blöcke je Sekunde). */
export const rideFactor = speed => (speed < RIDE_SPEED ? 1 : 1 + Math.min(MAX_BONUS, (speed - 2) / 22));

/** Holzsplitter fliegen: ein harter Stoß der Lanze. */
export function splinter(dimension, at) {
  particle(dimension, "block", at, { block: "minecraft:oak_planks", count: 16, spread: 0.25, speed: 0.22 });
  sound(dimension, "mob.zombie.woodbreak", at, { volume: 0.35, pitch: 1.6 });
}

const lately = new Map();
onDamage("Reiterhieb", 30, hit => {
  const { attacker, target } = hit;
  if (!hit.melee || hit.scripted || attacker.typeId !== "minecraft:player" || !mountOf(attacker)) return;
  if (isSpear(hit.weapon)) {
    // hebt die Lanze ihn aus dem Sattel? Das Spiel entscheidet es gleich nach dem Treffer
    if (couched(attacker) >= 0 && mountBelow(target)) lately.set(target.id, { attacker, until: system.currentTick + 2 }), later(1, () => fallen(target), "Aus dem Sattel");
    return;
  }
  const factor = rideFactor(speedOf(attacker));
  if (factor <= 1) return;
  hit.amount *= factor;
  hit.ridden = true;
});
function fallen(target) {
  const own = lately.get(target.id);
  lately.delete(target.id);
  if (!own || !target.isValid || mountBelow(target)) return;
  if (alive(target)) {
    effect(target, "slowness", STAGGER, 2);
    effect(target, "weakness", STAGGER, 0);
  }
  if (own.attacker.isValid) emit("feat", { player: own.attacker, id: "kingdoms/unhorse" });
}
afterDamage("Reiterhieb", hit => {
  const { attacker, target } = hit;
  if (attacker?.typeId !== "minecraft:player" || !target.isValid || !mountOf(attacker)) return;
  const p = target.location, spot = { x: p.x, y: p.y + 1.1, z: p.z };
  if (isSpear(hit.weapon)) {
    if (hit.amount >= SPLINTER && couched(attacker) >= 0) splinter(target.dimension, spot);
  } else if (hit.melee && !hit.scripted && speedOf(attacker) >= RIDE_SPEED) {
    // (in Java gilt der Reiterhieb als kritischer Treffer: Man sieht und hört ihn so)
    particle(target.dimension, "crit", spot, { count: 10, spread: 0.3, speed: 0.25 });
    sound(target.dimension, "game.player.attack.critical", spot, { volume: 1 });
  }
});
