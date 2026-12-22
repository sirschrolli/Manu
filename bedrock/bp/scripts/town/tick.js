// Der Takt der Siedlungen: Was einmal je Sekunde, alle paar Sekunden und jeden Morgen zu tun ist. Eine Siedlung läuft nur, solange ihr Banner geladen
// ist; was in der Zwischenzeit geschehen wäre, holt catchup.js nach.
import { system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { checkBeds, settle } from "./beds.js";
import { GAP, catchUp, guard, ready } from "./catchup.js";
import { gatherStrays } from "./citizens.js";
import { settlers } from "./life.js";
import { checkRebels, newDay } from "./reign.js";
import { P, awake, dimensionOf, now, radius, ruled, save, towns } from "./state.js";
import { watch } from "./upkeep.js";

/** Weitere Arbeiten: [alle wie viele Sekunden, fn(town)] – andere Dateien der Siedlung melden sich hier an. */
export const chores = [];
export const chore = (seconds, fn) => chores.push([seconds, fn]);

let second = 0;
every(20, () => {
  second++;
  for (const town of towns()) {
    if (!town.up || !awake(town)) continue;
    const from = town.active || now(), gap = now() - from;
    if (gap > GAP) {
      if (!ready(town)) continue;                                         // erst müssen alle geladen sein
      catchUp(town, from, now());
    }
    town.active = now();
    if (second % 10 === 0) save();
    if (second % 10 === 7) watch(town);
    if (second % 5 === 0) {
      if (checkBeds(town)) settle(town);
      settlers(town);
      newDay(town);
      checkRebels(town);
    }
    if (second % 10 === 3) gatherStrays(town);
    if (second % 4 === 1) guard(town);
    for (const [seconds, fn] of chores) if (second % seconds === 0) fn(town);
  }
}, "Siedlungen");

// Ist ein Herr in seiner Siedlung, bleibt sie ganz geladen (sonst stünden am Handy die Leute am anderen Ende still)
const areas = new Set();
every(100, () => {
  const manager = world.tickingAreaManager;
  for (const town of towns()) {
    const name = `kaw_town_${town.id}`, r = Math.min(radius(town), 56), [x, , z] = town.banner;
    const near = town.up && everyone().some(p => p.isValid && p.dimension.id === dimensionOf(town).id && Math.hypot(p.location.x - x, p.location.z - z) < r + 24
      && ruled(p.id).includes(town));
    if (near && !areas.has(name)) {
      const options = { dimension: dimensionOf(town), from: { x: x - r, y: 0, z: z - r }, to: { x: x + r, y: 0, z: z + r } };
      areas.add(name);
      if (manager.hasTickingArea(name)) manager.removeTickingArea(name);
      if (manager.hasCapacity(options)) manager.createTickingArea(name, options).catch(() => areas.delete(name));
      else areas.delete(name);
    } else if (!near && areas.has(name)) {
      areas.delete(name);
      if (manager.hasTickingArea(name)) manager.removeTickingArea(name);
    }
  }
}, "Siedlungen laden");
// was eine frühere Sitzung geladen hielt, geht wieder zu
world.afterEvents.worldLoad.subscribe(() => system.runTimeout(() => {
  for (const area of world.tickingAreaManager.getAllTickingAreas()) if (area.identifier.startsWith("kaw_town_") && !areas.has(area.identifier)) world.tickingAreaManager.removeTickingArea(area.identifier);
}, 60));
export { P };
