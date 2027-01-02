// Ein Wesen dieses Themas antippen. Zwei Wege führen hierher: das Ereignis des Spiels (Maus, Finger, Controller) und der Baustein „minecraft:interact“
// im Verhalten (Ereignis „kaw:touch“: Er lässt am Handy den Knopf erscheinen, und simulierte Spieler kennen nur ihn).
//
//   touch(["kingdomsatwar:knight"], ({ entity, player, item, sneaking }) => …)      wahr oder nichts: erledigt; false: das Spiel macht weiter
//   touch(ids, handler, { before: ({ … }) => bool })                              darf nur lesen: Ob uns dieses Antippen überhaupt angeht
import { system, world } from "@minecraft/server";
import { occupied } from "../core/press.js";
import { dist } from "../core/vec.js";
import { guard, report } from "../core/time.js";

/** Wer die Taste hält, meldet sich alle vier, fünf Ticks wieder. Das zählt einmal – sonst bliebe der eben Gefesselte gleich wieder stehen – und erst nach einer
 *  Sekunde noch einmal (so bessert man mit gehaltener Taste weiter aus). */
const HELD = 7, SECOND = 20;
/** „Wesen|Spieler“ -> { at: wann zuletzt angetippt, acted: wann zuletzt etwas geschah } */
const handlers = new Map(), last = new Map();
export function touch(ids, run, { before } = {}) {
  for (const id of [ids].flat()) {
    if (!handlers.has(id)) handlers.set(id, []);
    handlers.get(id).push({ run, before });
  }
}
export const handOf = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
/** Nimmt ein Stück aus der Hand (im Kreativmodus nicht). */
export function consume(player, n = 1) {
  if (player.getGameMode() === "Creative") return;
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  if (!slot?.hasItem()) return;
  if (slot.amount > n) slot.amount -= n;
  else slot.setItem(undefined);
}

function go(entity, player) {
  const now = system.currentTick, key = `${entity.id}|${player.id}`, before = last.get(key), holds = !!before && now - before.at < HELD && now - before.acted < SECOND;
  if (last.size > 200) last.clear();
  last.set(key, { at: now, acted: holds ? before.acted : now });
  if (holds || occupied(player)) return;
  system.run(() => {
    if (!entity.isValid || !player.isValid) return;
    const touched = { entity, player, item: handOf(player), sneaking: player.isSneaking };
    for (const { run } of handlers.get(entity.typeId) ?? []) {
      try {
        const result = run(touched);
        if (result instanceof Promise) result.catch(error => report(`Antippen ${entity.typeId}`, error));
        if (result !== false) return;
      } catch (error) {
        report(`Antippen ${entity.typeId}`, error);
        return;
      }
    }
  });
}
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Antippen", event => {
  const { target, player, itemStack: item } = event, list = target?.isValid && handlers.get(target.typeId);
  if (!list) return;
  if (list.every(({ before }) => before && !before({ entity: target, player, item, sneaking: player.isSneaking }))) return;
  event.cancel = true;
  go(target, player);
}));
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId !== "kaw:touch" || !entity.isValid || !handlers.has(entity.typeId)) return;
  const player = entity.dimension.getPlayers({ location: entity.location, maxDistance: 9 }).sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location))[0];
  if (player) go(entity, player);
});
