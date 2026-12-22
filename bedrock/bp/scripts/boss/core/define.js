// Bosse anmelden und die laufenden kennen. defineBoss(id, { … }) – alle Felder stehen in boss/README.md.
import { system, world } from "@minecraft/server";
import { kind } from "../../core/kinds.js";
import { report, soon } from "../../core/time.js";
import { Boss } from "./boss.js";

const definitions = new Map();
const running = new Map();

/** Der Boss zu einem Wesen (oder undefined). */
export const bossOf = entity => (entity?.isValid ? running.get(entity.id) : undefined);
export const allBosses = () => [...running.values()].filter(boss => boss.valid);
export const definitionOf = id => definitions.get(id);

function take(entity, fresh) {
  if (!entity.isValid || running.has(entity.id)) return running.get(entity.id);
  const def = definitions.get(entity.typeId);
  if (!def) return undefined;
  const boss = new Boss(entity, def);
  running.set(entity.id, boss);
  if (!boss.load()) {
    boss.home = { ...entity.location };
    if (fresh) def.onSpawn?.(boss);
    // aus dem Ei, per Befehl oder vom Bauwerk gesetzt: Drachen erwachen sofort, wer schlafen kann, schläft
    soon(() => {
      if (boss.valid && boss.state === "sleep" && !boss.held && def.start !== "sleep") boss.awaken();
    });
    boss.save();
  }
  return boss;
}

/** Meldet einen Boss an. */
export function defineBoss(id, def) {
  def.id = id;
  def.name ??= `entity.${id}.name`;
  def.attacks ??= [];
  definitions.set(id, def);
  kind(id, {
    every: 1,
    spawn: entity => take(entity, true),
    load: entity => take(entity, false),
    tick(entity) {
      const boss = running.get(entity.id) ?? take(entity, false);
      if (boss && !boss.gone && !boss.think()) running.delete(entity.id);
    },
  });
  return def;
}
world.afterEvents.entityRemove.subscribe(event => running.delete(event.removedEntityId));

/**
 * Ruft einen Boss herbei. `home`: sein Platz, `lair`: woran er gebunden ist (kommt in den Ansagen zurück), `awaken`: gleich erwachen (sonst schläft er,
 * wenn er das kann), `yaw`: Blickrichtung.
 */
export function summonBoss(id, dimension, at, { home = at, lair, awaken = true, yaw = Math.random() * 360, target } = {}) {
  let entity;
  try {
    entity = dimension.spawnEntity(id, at);
  } catch (error) {
    report(`Boss ${id}`, error);
    return undefined;
  }
  const boss = take(entity, true);
  if (!boss) return undefined;
  boss.held = true;
  boss.home = { ...home };
  boss.lair = lair;
  boss.yaw = boss.head = yaw;
  if (awaken) boss.awaken(home);
  if (target) boss.target = target;
  boss.save();
  return boss;
}

export const tick = () => system.currentTick;
