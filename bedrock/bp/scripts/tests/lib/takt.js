// Schreibt mit, wie schnell der Server gleich nach dem Start läuft (hundert Ticks sollen fünf Sekunden dauern), und lässt ihn in den ersten zwanzig Sekunden
// aufschreiben, welche Skripte rechnen (tools/profil.py). Einbinden genügt.
import { system, world } from "@minecraft/server";

const MOST = 20;
world.afterEvents.worldLoad.subscribe(() => {
  const start = Date.now();
  let ticks = 0, last = start, lines = 0, on = true;
  console.warn("[KAW] PROFIL AN Start");
  system.runInterval(() => {
    ticks++;
    const now = Date.now();
    if (on && now - start > 20000) {
      on = false;
      console.warn("[KAW] PROFIL AUS");
    }
    if (lines < MOST && (ticks % 100 === 0 || now - last > 10000)) {
      console.warn(`[KAW] TAKT ${ticks} Ticks nach ${((now - start) / 1000).toFixed(1)} s`);
      last = now;
      lines++;
    }
  }, 1);
});
