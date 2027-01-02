// Läuft eine Welt aus einer früheren Fassung mit der neuen flüssig weiter, auch ohne dass jemand etwas tut? (Wie umzug.js, aber ohne dessen Griffe in die Daten)
import { system } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import "../lib/takt.js";

probe("Umzug: Takt", async ({ ok, wait }) => {
  const from = Date.now();
  await wait(400);
  const pace = 400 / ((Date.now() - from) / 1000);
  ok(pace > 17, `${pace.toFixed(1)} Ticks je Sekunde`);
  console.warn(`[KAW] TAKT ruhig: ${pace.toFixed(1)} je Sekunde bei Tick ${system.currentTick}`);
}, { seconds: 120 });
