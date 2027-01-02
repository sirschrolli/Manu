// Beiwerk für andere Proben: Es regnet und gewittert die ganze Zeit, dazu wechselt die Tageszeit alle zwei Minuten. Manches läuft nur bei Regen (die Angel fiel
// dort durch, weil sonst bei jeder Probe die Sonne scheint) – es zählen die Fehlerzeilen, nicht jedes rote Ergebnis.
//   DAZU=regen bash …/gesamt.sh 13      oder      DAZU=regen bash …/affe.sh
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";

const TIMES = [18000, 13500, 23800, 6000];
probe("Regen", async ({ ok }) => {
  let n = 0;
  const pour = () => {
    const over = world.getDimension("overworld");
    over.setWeather(n % 3 === 2 ? "Thunder" : "Rain", 12000);
    if (n % 12 === 0) world.setTimeOfDay(TIMES[(n / 12) % TIMES.length]);
    n++;
  };
  pour();
  system.runInterval(pour, 200);
  ok(true, "");
});
