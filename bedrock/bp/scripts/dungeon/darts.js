// Pfeile aus der Wand: Sie treffen wie eine Falle, nicht wie ein Schütze, und lassen sich nicht aufheben.
import { system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { plays } from "./record.js";

export const DIRS = { north: { x: 0, z: -1 }, south: { x: 0, z: 1 }, east: { x: 1, z: 0 }, west: { x: -1, z: 0 } };
const TAG = "kaw_trap_arrow", POISON = "kaw_giftpfeil";
/** Ein Pfeil von hier dorthin; `poison`: Wen er trifft, den vergiftet er wie ein Giftpfeil (fünfeinhalb Sekunden). */
export function dart(dimension, from, { x, z }, { speed = 1.8, spread = 1.5, rise = 0.03, poison = false } = {}) {
  if (!dimension.isChunkLoaded(from)) return undefined;
  const arrow = dimension.spawnEntity("minecraft:arrow", from);
  arrow.addTag(TAG);
  if (poison) arrow.addTag(POISON);
  arrow.getComponent("minecraft:projectile")?.shoot({ x: x * speed, y: rise, z: z * speed }, { uncertainty: spread });
  system.runTimeout(() => arrow.isValid && arrow.remove(), 60);
  return arrow;
}
world.afterEvents.projectileHitEntity.subscribe(event => {
  const { projectile } = event;
  if (!projectile?.isValid || !projectile.hasTag(TAG)) return;
  const victim = event.getEntityHit()?.entity;
  if (projectile.hasTag(POISON) && alive(victim) && (victim.typeId !== "minecraft:player" || plays(victim))) victim.addEffect("poison", 112);
  projectile.remove();
});
