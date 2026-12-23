// Pfeile aus der Wand: Sie treffen wie eine Falle, nicht wie ein Schütze, und lassen sich nicht aufheben.
import { system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { guard } from "../core/time.js";
import { plays } from "./record.js";

export const DIRS = { north: { x: 0, z: -1 }, south: { x: 0, z: 1 }, east: { x: 1, z: 0 }, west: { x: -1, z: 0 } };
const TAG = "kaw_trap_arrow";
/** Kennungen der Pfeile, die gerade fliegen -> vergiften sie? (Hat einer getroffen, ist er schon fort, wenn das Spiel es meldet: Nur seine Kennung bleibt.) */
const flying = new Map();
/** Ein Pfeil von hier dorthin; `poison`: Wen er trifft, den vergiftet er wie ein Giftpfeil (fünfeinhalb Sekunden). */
export function dart(dimension, from, { x, z }, { speed = 1.8, spread = 1.5, rise = 0.03, poison = false } = {}) {
  if (!dimension.isChunkLoaded(from)) return undefined;
  const arrow = dimension.spawnEntity("minecraft:arrow", from);
  arrow.addTag(TAG);
  flying.set(arrow.id, poison);
  arrow.getComponent("minecraft:projectile")?.shoot({ x: x * speed, y: rise, z: z * speed }, { uncertainty: spread });
  const { id } = arrow;
  system.runTimeout(() => {
    flying.delete(id);
    if (arrow.isValid) arrow.remove();
  }, 60);
  return arrow;
}
world.afterEvents.projectileHitEntity.subscribe(guard("Pfeil aus der Wand", event => {
  const { projectile } = event, poison = flying.get(projectile?.id);
  if (poison === undefined) return;
  flying.delete(projectile.id);
  const victim = event.getEntityHit()?.entity;
  if (poison && alive(victim) && (victim.typeId !== "minecraft:player" || plays(victim))) victim.addEffect("poison", 112);
  if (projectile.isValid) projectile.remove();
}));
