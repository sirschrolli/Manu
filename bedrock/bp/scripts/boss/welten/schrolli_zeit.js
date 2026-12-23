// „Die Zeit steht still“: Wer erstarrt ist, kann weder gehen noch springen, schwebt, wo er gerade war, und seine Schläge haben keine Kraft – umsehen kann
// er sich. Die Starre löst sich von selbst, auch wenn der Schöpfer fällt, das Wesen stirbt oder der Spieler sich abmeldet. (TimeFreeze)
import { InputPermissionCategory, system, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { every, guard } from "../../core/time.js";
import { give } from "../core/index.js";
import { drag } from "./common.js";

const MOVES = [InputPermissionCategory.LateralMovement, InputPermissionCategory.Jump], MARK = "kaw:zeit_steht";
/** Kennung -> { entity, until, locks } */
const held = new Map();
const isPlayer = e => e.typeId === "minecraft:player";
export const frozen = entity => held.has(entity.id);

export function freeze(entity, ticks) {
  if (!alive(entity)) return;
  const own = held.get(entity.id) ?? { entity, locks: [] };
  own.until = system.currentTick + ticks;
  held.set(entity.id, own);
  give(entity, "weakness", ticks, 9);
  give(entity, "slowness", ticks, 9);
  give(entity, "slow_falling", ticks + 10);
  if (isPlayer(entity) && !own.locks.length) {
    own.locks = MOVES.filter(kind => entity.inputPermissions.isPermissionCategoryEnabled(kind));
    for (const kind of own.locks) entity.inputPermissions.setPermissionCategory(kind, false);
    entity.setDynamicProperty(MARK, true);
  }
  drag(entity, { x: 0, y: 0, z: 0 });
}
export function thaw(entity) {
  const own = held.get(entity?.id);
  if (!own) return;
  held.delete(entity.id);
  if (!entity.isValid) return;
  for (const kind of own.locks) entity.inputPermissions.setPermissionCategory(kind, true);
  if (isPlayer(entity)) entity.setDynamicProperty(MARK, undefined);
  for (const id of ["weakness", "slowness", "slow_falling"]) entity.removeEffect(id);
}
every(1, () => {
  if (!held.size) return;
  for (const [id, { entity, until }] of held) {
    if (!entity.isValid) held.delete(id);
    else if (system.currentTick >= until || !alive(entity)) thaw(entity);
    else {
      const v = entity.getVelocity();
      if (Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z) > 0.01) drag(entity, { x: 0, y: 0, z: 0 });
    }
  }
}, "stillstehende Zeit");

// Mitten in der Starre abgemeldet, gestorben oder die Welt geschlossen: Beim nächsten Erscheinen ist er frei
world.afterEvents.playerSpawn.subscribe(guard("stillstehende Zeit", ({ player }) => {
  if (!player.isValid || !player.getDynamicProperty(MARK)) return;
  if (held.has(player.id)) return thaw(player);
  for (const kind of MOVES) player.inputPermissions.setPermissionCategory(kind, true);
  player.setDynamicProperty(MARK, undefined);
}));
