// Der Takt der Siedlungen: Was einmal je Sekunde, alle paar Sekunden und jeden Morgen zu tun ist. Eine Siedlung läuft nur, solange ihr Banner geladen
// ist; was in der Zwischenzeit geschehen wäre, holt catchup.js nach.
import { every } from "../core/time.js";
import { checkBeds, settle } from "./beds.js";
import { GAP, catchUp, guard, ready } from "./catchup.js";
import { gatherStrays } from "./citizens.js";
import { settlers } from "./life.js";
import { checkRebels, newDay } from "./reign.js";
import { P, awake, now, save, towns } from "./state.js";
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

export { P };
