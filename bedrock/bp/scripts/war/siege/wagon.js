// Der Planwagen (Java: siege/SiegeWagonEntity): ein Platz auf dem Kutschbock, vier hinten zwischen der Ladung, sechs Reihen Laderaum. Selbst fährt er nicht – ein
// Pferd zieht ihn an der Leine (tow.js). Je voller er ist, desto mehr Kisten, Fässer und Säcke stehen unter der Plane.
import { particle } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { join } from "../../core/text.js";
import { K, S, engineOf, healthLine, nameOf, riders, unload, vehicles } from "./engine.js";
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
