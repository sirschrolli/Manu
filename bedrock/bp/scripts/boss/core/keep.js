// Beute, die liegen bleibt: Bedrock lässt Gegenstände nach fünf Minuten verschwinden. Was hier abgelegt wird, wird vorher erneuert: Kostbares (`precious`:
// Siegelsplitter, das Herz der Schatten), bis es jemand aufhebt – es liegt auch wieder da, wenn Lava oder eine Explosion es verschlang –, alles andere fünfmal.
// So bleiben 25 Minuten (gezählt wird nur, solange die Gegend geladen ist), und was keiner will, liegt nicht für immer herum.
import { system, world } from "@minecraft/server";
import { several } from "../../core/several.js";
import { every, guard, report } from "../../core/time.js";

const KEY = "kaw:keep", AGAIN = "kaw:keep_again", ITEM = "minecraft:item", RENEW = 4800, MOST = 5;
/** Kennung des Wesens -> { entity, dimension, at, stack, precious, again: so oft schon erneuert, since } */
const kept = new Map();
const picked = new Map();

export function leave(dimension, stack, at, { precious = false, again = 0 } = {}) {
  try {
    const entity = dimension.spawnItem(stack, at);
    entity.clearVelocity();
    entity.setDynamicProperty(KEY, precious ? 2 : 1);
    if (again) entity.setDynamicProperty(AGAIN, again);
    kept.set(entity.id, { entity, dimension, at, stack, precious, again, since: system.currentTick });
    return entity;
  } catch (error) {
    report("Beute ablegen", error);
    return undefined;
  }
}

/** Räumt einen abgelegten Gegenstand weg, ohne dass er wiederkommt. */
export function clearItem(entity) {
  kept.delete(entity.id);
  if (entity.isValid) entity.remove();
}

const loaded = (dimension, at) => {
  try {
    return dimension.getBlock(at) !== undefined;
  } catch {
    return false;
  }
};

every(100, () => {
  const now = system.currentTick;
  for (const [id, item] of kept) {
    if (!item.entity.isValid) {
      if (!item.precious) kept.delete(id);
      continue;
    }
    item.at = item.entity.location;
    // (liegt es am Rand, wo das Land gerade nicht mitläuft, ließe es sich fortnehmen, aber nicht neu hinlegen: Dann beim nächsten Mal)
    if (now - item.since < RENEW || !loaded(item.dimension, item.at)) continue;
    kept.delete(id);
    if (!item.precious && item.again >= MOST) continue;                    // (ab hier räumt das Spiel auf)
    const stack = item.entity.getComponent(ITEM)?.itemStack ?? item.stack;
    item.entity.remove();
    leave(item.dimension, stack, item.at, { precious: item.precious, again: item.again + 1 });
  }
}, "Beute");

world.afterEvents.entityLoad.subscribe(guard("Beute geladen", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== ITEM || kept.has(entity.id)) return;
  const mark = entity.getDynamicProperty(KEY);
  if (mark) kept.set(entity.id, { entity, dimension: entity.dimension, at: entity.location, stack: entity.getComponent(ITEM)?.itemStack, precious: mark === 2, again: entity.getDynamicProperty(AGAIN) ?? 0,
    since: system.currentTick });
}));
world.afterEvents.entityItemPickup.subscribe(({ items }) => {
  for (const stack of several(items)) if (stack) picked.set(stack.typeId, system.currentTick);
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId, typeId }) => {
  const item = typeId === ITEM ? kept.get(removedEntityId) : undefined;
  if (!item) return;
  kept.delete(removedEntityId);
  if (!item.precious || !item.stack) return;
  system.runTimeout(() => {
    // aufgehoben, erneuert oder nur nicht mehr geladen? Dann ist alles gut
    if (system.currentTick - (picked.get(item.stack.typeId) ?? -99) < 8 || !loaded(item.dimension, item.at)) return;
    if ([...kept.values()].some(other => other.entity.isValid && other.stack?.typeId === item.stack.typeId && Math.hypot(other.at.x - item.at.x, other.at.z - item.at.z) < 2)) return;
    leave(item.dimension, item.stack, { ...item.at, y: item.at.y + 0.6 }, item);
  }, 3);
});
