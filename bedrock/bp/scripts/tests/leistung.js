// Was kosten die Skripte in den gewöhnlichsten Lagen? (Wie gemessen wird: lib/scene.js; weitere Szenen: leistung_*.js)
import { clear, scene, spawn } from "./lib/scene.js";
import { probe } from "./lib/probe.js";

probe("Leistung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  ok(await scene("allein", 20, wait) > 19, "allein: unter 19 Ticks je Sekunde");

  spawn(dimension, "kingdomsatwar:villager", at, 12);
  spawn(dimension, "kingdomsatwar:citizen", at, 12);
  spawn(dimension, "minecraft:cow", at, 6);
  spawn(dimension, "minecraft:sheep", at, 6);
  ok(await scene("Dorf (24 Menschen, 12 Tiere)", 20, wait) > 19, "Dorf: unter 19 Ticks je Sekunde");
  clear(dimension);

  me.addEffect("resistance", 20000, { amplifier: 4 });
  spawn(dimension, "minecraft:zombie", at, 10, 14);
  spawn(dimension, "minecraft:skeleton", at, 6, 14);
  spawn(dimension, "minecraft:spider", at, 6, 14);
  spawn(dimension, "kingdomsatwar:bandit", at, 8, 14);
  ok(await scene("Nacht (30 Gegner)", 20, wait) > 19, "Nacht: unter 19 Ticks je Sekunde");
  clear(dimension);

  spawn(dimension, "kingdomsatwar:fire_dragon_boss", { ...at, x: at.x + 8 }, 1);
  ok(await scene("Boss (Pyrrhon)", 20, wait) > 19, "Boss: unter 19 Ticks je Sekunde");
  clear(dimension);
}, { seconds: 240 });
