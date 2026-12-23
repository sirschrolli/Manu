// Wer reitet wie schnell, und wer hat die Lanze eingelegt? Eingelegt wird wie bei jedem Speer von Minecraft: Benutzen gedrückt halten (am Handy lange
// drücken). Zielen, Anlauf und den gewöhnlichen Treffer macht das Spiel – hier steht nur, was Turnier, Stechpuppe und Reiterhieb darüber wissen müssen.
//
//   couched(player)    seit wie vielen Ticks er die Lanze (oder einen Speer) eingelegt hat; −1: gar nicht
//   speedOf(player)    wie schnell ihn sein Reittier trägt, in Blöcken je Sekunde (zu Fuß: null)
//   mountOf(player)    das Pferd, Kamel oder Ross unter ihm
import { system, world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { mountBelow } from "../../core/riding.js";
import { every } from "../../core/time.js";

const held = new Map(), rides = new Map();
export const isSpear = stack => !!stack && (stack.hasTag("minecraft:is_spear") || stack.typeId.startsWith("kingdomsatwar:") && /_lance$|_spear$/.test(stack.typeId));
const end = ({ source }) => void held.delete(source.id);
world.afterEvents.itemStartUse.subscribe(({ source, itemStack }) => {
  if (isSpear(itemStack)) held.set(source.id, { id: itemStack.typeId, since: system.currentTick });
});
world.afterEvents.itemReleaseUse.subscribe(end);
world.afterEvents.itemStopUse.subscribe(end);
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  held.delete(playerId);
  rides.delete(playerId);
});
export const mainhand = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
export function couched(player) {
  const own = held.get(player.id);
  if (!own) return -1;
  if (mainhand(player)?.typeId === own.id) return system.currentTick - own.since;
  held.delete(player.id);
  return -1;
}
/** Nur für Proben. */
export const pretendCouched = (player, id) => void (id ? held.set(player.id, { id, since: system.currentTick - 20 }) : held.delete(player.id));

const HORSES = /horse$|donkey|mule|camel|mammoth|elk/;
export function mountOf(player) {
  const mount = mountBelow(player);
  return mount?.isValid && HORSES.test(mount.typeId) ? mount : undefined;
}
// Die Stelle des Reittiers alle zwei Ticks; gemessen wird über sechs, damit ein verspätetes Paket nicht als Stillstand oder Sprung zählt
every(2, () => {
  for (const player of everyone()) {
    const mount = mountOf(player);
    if (!mount) {
      if (rides.size) rides.delete(player.id);
      continue;
    }
    const own = rides.get(player.id), at = mount.location, last = own?.path[own.path.length - 1];
    // versetzt worden (oder gerade aufgesessen): Das war kein Galopp
    if (own?.id !== mount.id || Math.hypot(at.x - last.x, at.z - last.z) > 4) rides.set(player.id, { id: mount.id, path: [at] });
    else if (own.path.push(at) > 4) own.path.shift();
  }
}, "Reittempo");
export function speedOf(player) {
  const path = rides.get(player.id)?.path;
  if (!path || path.length < 2) return 0;
  const a = path[0], b = path[path.length - 1];
  return Math.hypot(b.x - a.x, b.z - a.z) / ((path.length - 1) * 2) * 20;
}
