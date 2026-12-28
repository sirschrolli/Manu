// Der Planwagen (Java: siege/SiegeWagonEntity): ein Platz auf dem Kutschbock, vier hinten zwischen der Ladung, sechs Reihen Laderaum. Selbst fährt er nicht – ein
// Pferd zieht ihn an der Leine (tow.js). Je voller er ist, desto mehr Kisten, Fässer und Säcke stehen unter der Plane.
import { system, world } from "@minecraft/server";
import { particle, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { windowOpen } from "../../core/menu.js";
import { join } from "../../core/text.js";
import { guard, later } from "../../core/time.js";
import { K, S, engineOf, healthLine, nameOf, openEngine, riders, unload, vehicles } from "./engine.js";
import { SIEGE } from "./types.js";

const isWagon = g => g.type.id === "wagon";
export const cargo = g => g.entity.getComponent("minecraft:inventory")?.container;
export const used = g => {
  const hold = cargo(g);
  return hold ? hold.size - hold.emptySlotsCount : 0;
};
/** 0 leer, 1 bis ein Drittel, 2 bis zwei Drittel, 3 voll. */
export const level = (n, size) => (!n ? 0 : n * 3 <= size ? 1 : n * 3 <= size * 2 ? 2 : 3);
kind(SIEGE.wagon.entity, {
  every: 20,
  tick(entity) {
    const g = engineOf(entity), hold = g && cargo(g);
    if (!hold) return;
    const now = level(used(g), hold.size);
    if (g.cargo !== now) entity.setProperty("kingdomsatwar:cargo", (g.cargo = now));
  },
});
const inherited = vehicles.status;
vehicles.status = (g, rider) => {
  if (!isWagon(g)) return inherited(g, rider);
  if (rider) return join("§7", K("controls.wagon.rider"));
  return S("status.wagon", join("§6", nameOf(g), "§r"), used(g), cargo(g)?.size ?? 0, Math.max(0, riders(g).length - 1), healthLine(g));
};
// Der Laderaum geht auf (geduckt mit leerer Hand; wer aufsitzt: mit der Inventartaste) und wieder zu – das macht das Spiel, hier klappert nur die Klappe
const flap = (entity, id) => entity?.isValid && entity.typeId === SIEGE.wagon.entity && sound(entity.dimension, id, { ...entity.location, y: entity.location.y + 1 }, { volume: 0.8, pitch: 0.85 });
/** Spieler -> Tick, in dem ihm zuletzt ein Laderaum aufging; `asked`: in dem er zuletzt einen öffnen wollte */
const opened = new Map(), asked = new Map(), WAITS = 10;
world.afterEvents.entityContainerOpened.subscribe(({ entity, openSource }) => {
  if (openSource.entity) opened.set(openSource.entity.id, system.currentTick);
  flap(entity, "block.barrel.open");
});
world.afterEvents.entityContainerClosed.subscribe(({ entity }) => void flap(entity, "block.barrel.close"));
world.afterEvents.playerLeave.subscribe(({ playerId }) => [opened, asked].forEach(map => map.delete(playerId)));
/** Öffnet das Spiel den Laderaum nicht von selbst, bleibt der Griff nicht ohne Antwort: Dann kommt das Fenster des Wagens. */
export function holdOpen(player, entity) {
  const now = system.currentTick;
  if (now - (asked.get(player.id) ?? -100) < WAITS) return;
  asked.set(player.id, now);
  later(WAITS, () => {
    const g = player.isValid && entity.isValid && engineOf(entity);
    if (g && (opened.get(player.id) ?? -1) < now && !windowOpen(player)) openEngine(player, g);
  }, "Laderaum");
}
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Laderaum", ({ cancel, player, target, itemStack }) => {
  if (!cancel && !itemStack && target?.isValid && target.typeId === SIEGE.wagon.entity && player.isSneaking) holdOpen(player, target);
}));
// Zerlegt oder zerbrochen: Die Ladung fällt heraus
unload.push(g => {
  const hold = isWagon(g) && cargo(g);
  if (!hold) return;
  const { dimension, location: p } = g.entity;
  for (let i = 0; i < hold.size; i++) {
    const stack = hold.getItem(i);
    if (stack) dimension.spawnItem(stack, { x: p.x + Math.random() - 0.5, y: p.y + 1, z: p.z + Math.random() - 0.5 });
  }
  hold.clearAll();
  particle(dimension, "poof", { ...p, y: p.y + 1 }, { count: 8, spread: 0.6 });
});
