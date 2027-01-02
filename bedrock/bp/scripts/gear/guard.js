// Augenblicke, in denen einem Spieler nichts geschieht: beim Phasen, beim Zeitsprung, nach dem Zurückspulen. (`invulnerableTime` in Java.)
import { system } from "@minecraft/server";
import { onDamage } from "../core/damage.js";

/** Kennung -> Tick, bis zu dem nichts trifft */
const until = new Map();
export function guardFor(entity, ticks) {
  until.set(entity.id, Math.max(until.get(entity.id) ?? 0, system.currentTick + ticks));
}
export const guarded = entity => (until.get(entity.id) ?? 0) > system.currentTick;

/** Was auch einen Unverwundbaren trifft. */
const FATE = new Set(["void", "selfDestruct", "override"]);
onDamage("unverwundbar", 200, hit => {
  if (!until.size) return;
  const end = until.get(hit.target.id);
  if (end === undefined) return;
  if (end <= hit.now) until.delete(hit.target.id);
  else if (!FATE.has(hit.cause)) hit.cancel = true;
});
