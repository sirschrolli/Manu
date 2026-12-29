// Wen etwas am Fleck hält: Hände aus dem Boden, ein Zombie, der auf ihm liegt. Springen kann er dann nicht, und vom Fleck kommt er kaum – oder gar nicht.
//
//   bind(victim, "Hände", { still: true })   hält ihn fest, bis `free(victim, "Hände")` ihn loslässt
//   bind(player, "Umgeworfen", { speed: -0.9 })
// (Meldet sich jemand ab, während er festhängt, gibt ihm core/effects.js beim Wiederkommen alle Tasten zurück.)
import { InputPermissionCategory as Input, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { setStats } from "../../core/stats.js";
import { guard } from "../../core/time.js";
import { pace } from "../pace.js";

const isPlayer = entity => entity.typeId === "minecraft:player";
/** Kennung des Spielers -> Map(Ursache -> { still }) */
const bound = new Map();

/** Wer am Boden liegt und auf Hilfe wartet, darf auch danach nicht springen (story/downed.js). */
function allow(player) {
  const causes = [...(bound.get(player.id)?.values() ?? [])];
  player.inputPermissions.setPermissionCategory(Input.LateralMovement, !causes.some(({ still }) => still));
  player.inputPermissions.setPermissionCategory(Input.Jump, !causes.length && !ask("downed", { player }));
}

export function bind(victim, cause, { speed = -1, still = false } = {}) {
  if (!victim.isValid) return;
  if (!isPlayer(victim)) return void pace(victim, cause, Math.max(0, 1 + speed));
  const own = bound.get(victim.id) ?? new Map();
  if (own.has(cause)) return;
  bound.set(victim.id, own.set(cause, { still }));
  setStats(victim, cause, { speed });
  allow(victim);
}
export function free(victim, cause) {
  if (!isPlayer(victim)) return void (victim.isValid && pace(victim, cause));
  const own = bound.get(victim.id);
  if (!own?.delete(cause)) return;
  if (!own.size) bound.delete(victim.id);
  if (!victim.isValid) return;
  setStats(victim, cause);
  allow(victim);
}
export const isBound = (victim, cause) => !!bound.get(victim.id)?.has(cause);
world.beforeEvents.playerLeave.subscribe(guard("Festgehalten", ({ player }) => void bound.delete(player.id)));
