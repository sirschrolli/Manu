// Der Takt der Siedlungen: Was einmal je Sekunde, alle paar Sekunden und jeden Morgen zu tun ist. Eine Siedlung läuft nur, solange ihr Banner geladen
// ist; was in der Zwischenzeit geschehen wäre, holt catchup.js nach.
import { system } from "@minecraft/server";
import { every, guard as shield } from "../core/time.js";
import { checkBeds, settle } from "./beds.js";
import { GAP, catchUp, guard, ready } from "./catchup.js";
import { gatherStrays, recover } from "./citizens.js";
import { settlers } from "./life.js";
import { checkRebels, newDay } from "./reign.js";
import { P, awake, now, save, towns } from "./state.js";
import { watch } from "./upkeep.js";

/** Weitere Arbeiten: [alle wie viele Sekunden, fn(town)] – andere Dateien der Siedlung melden sich hier an. */
export const chores = [];
export const chore = (seconds, fn) => chores.push([seconds, shield("Siedlung", fn)]);

/** Siedlung -> in welchem Tick dieses Laufs sie zuletzt lief. Eben noch? Dann ist nur die Uhr gesprungen (jemand schlief, ein Zeitbefehl), und niemand hat etwas verpasst. */
const seen = new Map(), PRESENT = 100;
/** Für Proben: als käme man gerade erst zurück. */
export const absent = town => void seen.delete(town.id);

let second = 0;
/** Eine Sekunde im Leben einer Siedlung. (Jede in ihrer eigenen Hülle: Geht in der einen etwas schief, laufen die anderen weiter.) */
const pulse = shield("Siedlung", town => {
  const from = town.active || now(), gap = now() - from;
  if (gap > GAP && !(system.currentTick - seen.get(town.id) <= PRESENT)) {
    if (!ready(town)) return;                                             // erst müssen alle geladen sein
    catchUp(town, from, now());
  }
  seen.set(town.id, system.currentTick);
  town.active = now();
  if (second % 10 === 0) save();
  if (second % 10 === 7) watch(town);
  if (second % 5 === 0) {
    if (checkBeds(town)) settle(town);
    settlers(town);
    newDay(town);
    checkRebels(town);
    recover(town);
  }
  if (second % 10 === 3) gatherStrays(town);
  if (second % 4 === 1) guard(town);
  for (const [seconds, fn] of chores) if (second % seconds === 0) fn(town);
});
every(20, () => {
  second++;
  for (const town of towns()) if (town.up && awake(town)) pulse(town);
}, "Siedlungen");

export { P };
