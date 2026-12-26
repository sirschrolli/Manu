// Spielzeit: zählt nur, solange die Welt läuft, und überlebt das Speichern – anders als `system.currentTick` (beginnt mit jedem Laden neu) und
// die Tageszeit (kann stillstehen). Für alles, was über das Ausloggen hinaus ruht oder wirkt: `ready = gameTime() + 6000`.
import { system, world } from "@minecraft/server";
import { book } from "./store.js";
import { every } from "./time.js";

const clock = book("kaw:clock", () => ({ t: 0 }));
let start;          // gespeicherte Zeit beim Laden, umgerechnet auf Tick null

/** Ticks seit dem Anfang der Welt (nur gelaufene). Erst nach dem Laden der Welt aufrufen. */
export function gameTime() {
  start ??= clock.data.t - system.currentTick;
  return start + system.currentTick;
}

every(100, () => {
  clock.data.t = gameTime();
  clock.touch();
}, "Spielzeit");
world.afterEvents.worldLoad.subscribe(() => void gameTime());
