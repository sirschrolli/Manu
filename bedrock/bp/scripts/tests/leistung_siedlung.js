// Was kostet eine Siedlung bei der Arbeit?
import { clear, scene } from "./lib/scene.js";
import { probe } from "./lib/probe.js";
import { workingTown } from "./lib/siedlung.js";

probe("Leistung Siedlung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  const leave = await workingTown(me, dimension, at, wait);
  ok(await scene("Siedlung (16 Bürger bei der Arbeit, Baustelle)", 20, wait) > 19, "Siedlung: unter 19 Ticks je Sekunde");
  await leave();
  clear(dimension);
}, { seconds: 120 });
