// Räuber und Piraten mit einer Klinge werfen ab und zu ein Messer (Java: knight/ThrowKnifeGoal): auf fünf bis vierzehn Blöcke, alle paar Sekunden, auf
// höherer Schwierigkeit genauer. Aufheben lassen sich ihre Messer nicht.
import { Difficulty, system, world } from "@minecraft/server";
import { sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { later } from "../../core/time.js";
import { rand, randInt } from "../../core/vec.js";
import { foeOf } from "../../mobs/foes.js";
import { gesture } from "../blows.js";
import { captiveOf } from "./captive.js";

const S = "kingdomsatwar:", NEAR = 5, FAR = 14, SPEED = 1.9;
const ready = new Map(), AIM = { [Difficulty.Easy]: 7, [Difficulty.Normal]: 4, [Difficulty.Hard]: 1.5 };

/** Wirft ein Messer nach ihm. */
export function throwKnife(mob, target) {
  const from = mob.getHeadLocation(), to = target.getAABB().center, dx = to.x - from.x, dz = to.z - from.z, flat = Math.hypot(dx, dz), dy = to.y - from.y + 0.1 + flat * 0.06, k = SPEED / (Math.hypot(flat, dy) || 1);
  const knife = mob.dimension.spawnEntity(`${S}thrown_knife`, { x: from.x + dx / (flat || 1) * 0.5, y: from.y - 0.1, z: from.z + dz / (flat || 1) * 0.5 }), projectile = knife.getComponent("minecraft:projectile");
  projectile.owner = mob;
  projectile.shoot({ x: dx * k, y: dy * k, z: dz * k }, { uncertainty: AIM[world.getDifficulty()] ?? 4 });
  gesture(mob, "throw");
  sound(mob.dimension, "mob.witch.throw", mob.location, { volume: 0.8, pitch: rand(0.9, 1.1) });
  later(160, () => knife.isValid && knife.remove(), "Messer");
  return knife;
}
// Ging der Letzte, ehe es wieder fort war, kommt es mit dem Land aus dem Speicher zurück, und niemand räumt es mehr weg. (Die der Spieler tragen ein Merkmal und bleiben: items/shots.js)
kind(`${S}thrown_knife`, { load: knife => !knife.getProperty(`${S}stuck`) && knife.remove() });
kind(["bandit", "bandit_captain", "pirate", "pirate_captain"].map(name => S + name), {
  every: 12,
  tick(mob) {
    const now = system.currentTick, at = ready.get(mob.id);
    if (at === undefined) {
      if (ready.size > 300) ready.clear();
      return void ready.set(mob.id, now + randInt(40, 120));
    }
    if (now < at || Math.random() > 0.65 || captiveOf(mob)) return;
    const foe = foeOf(mob, FAR, { sure: true }), far = foe && Math.hypot(foe.location.x - mob.location.x, foe.location.z - mob.location.z);
    if (!foe || far < NEAR || far > FAR) return;
    throwKnife(mob, foe);
    ready.set(mob.id, now + randInt(90, 170));
  },
});
