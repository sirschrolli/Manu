// Beute, die liegen bleibt: Bedrock lässt Gegenstände nach fünf Minuten verschwinden. Was hier abgelegt wird, wird vorher erneuert: Kostbares (`precious`:
// Siegelsplitter, das Herz der Schatten), bis es jemand aufhebt – es liegt auch wieder da, wenn Lava oder eine Explosion es verschlang –, alles andere fünfmal.
// So bleiben 25 Minuten (gezählt wird nur, solange die Gegend geladen ist), und was keiner will, liegt nicht für immer herum. Was jemandem gehört (`lasting`: die
// Truhe eines gesunkenen Boots), bleibt, bis es fort ist – ohne wiederzukommen: Ein Trichter holte es sonst immer von Neuem. Und es kann treiben (`afloat`: auf
// dieser Höhe): In Bedrock ginge es sonst unter (gemessen: drei Blöcke in zwei Sekunden).
import { system, world } from "@minecraft/server";
import { several } from "../../core/several.js";
import { every, guard, report } from "../../core/time.js";
import { clamp } from "../../core/vec.js";

const KEY = "kaw:keep", AGAIN = "kaw:keep_again", AFLOAT = "kaw:keep_afloat", ITEM = "minecraft:item", RENEW = 4800, MOST = 5;
/** Kennung des Wesens -> { entity, dimension, at, stack, precious, lasting, afloat, again: so oft schon erneuert, since } */
const kept = new Map();
const picked = new Map();

/** `quiet`: Geht es dort gerade nicht (das Land steht still), ist es kein Fehler. */
export function leave(dimension, stack, at, { precious = false, lasting = false, afloat, again = 0, quiet = false } = {}) {
  try {
    const entity = dimension.spawnItem(stack, at);
    entity.clearVelocity();
    entity.setDynamicProperty(KEY, precious ? 2 : lasting ? 3 : 1);
    if (again) entity.setDynamicProperty(AGAIN, again);
    if (afloat !== undefined) entity.setDynamicProperty(AFLOAT, afloat);
    kept.set(entity.id, { entity, dimension, at, stack, precious, lasting, afloat, again, since: system.currentTick });
    return entity;
  } catch (error) {
    if (!quiet) report("Beute ablegen", error);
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

/** Erneuert, was lange genug liegt (`now`: Proben spulen vor). */
export function renew(now = system.currentTick) {
  for (const [id, item] of [...kept]) {                                  // (was dabei dazukommt, ist frisch)
    if (!item.entity.isValid) {
      if (!item.precious) kept.delete(id);
      continue;
    }
    item.at = item.entity.location;
    if (now - item.since < RENEW) continue;
    if (!item.precious && !item.lasting && item.again >= MOST) {           // (ab hier räumt das Spiel auf)
      kept.delete(id);
      continue;
    }
    // Erst das neue, dann das alte fort: Sind alle weit weg, ist das Land vielleicht noch da, steht aber still, und dort lässt sich nichts ablegen. Dann altert auch nichts – es bleibt
    // liegen und kommt später dran. (Bis 1.0.9 war es danach fort, auch ein Siegelsplitter)
    const stack = item.entity.getComponent(ITEM)?.itemStack ?? item.stack;
    if (!leave(item.dimension, stack, item.at, { ...item, again: item.again + 1, quiet: true })) continue;
    kept.delete(id);
    item.entity.remove();
  }
}
every(100, () => renew(), "Beute");
/** Hält oben, was treiben soll: Es hebt und senkt sich sacht um seine Höhe. */
every(2, () => {
  for (const { entity, afloat } of kept.values()) {
    if (afloat === undefined || !entity.isValid || !entity.isInWater) continue;
    entity.applyImpulse({ x: 0, y: clamp((afloat - entity.location.y) * 0.2, -0.03, 0.12) - entity.getVelocity().y, z: 0 });
  }
}, "Treibgut");

world.afterEvents.entityLoad.subscribe(guard("Beute geladen", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== ITEM || kept.has(entity.id)) return;
  const mark = entity.getDynamicProperty(KEY);
  if (mark) kept.set(entity.id, { entity, dimension: entity.dimension, at: entity.location, stack: entity.getComponent(ITEM)?.itemStack, precious: mark === 2, lasting: mark === 3, again: entity.getDynamicProperty(AGAIN) ?? 0,
    afloat: entity.getDynamicProperty(AFLOAT), since: system.currentTick });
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
