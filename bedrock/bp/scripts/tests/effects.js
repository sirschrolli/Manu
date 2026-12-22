// Probe: eigene Wirkungen geben, wirken lassen, vergehen lassen.
import { apply, clear, give, left, level } from "../core/effects.js";
import { probe } from "./lib/probe.js";

probe("effects", async ({ ok, equal, dimension, at, wait }) => {
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 5.5, y: at.y, z: at.z + 5.5 });
  await wait(5);
  const has = id => !!cow.getEffect(id);
  ok(give(cow, "kingdomsatwar:stone_skin", 400, 1) && level(cow, "stone_skin") === 2 && has("resistance"), "Steinhaut kommt mit Resistenz");
  ok(!give(cow, "stone_skin", 100, 0) && level(cow, "stone_skin") === 2 && left(cow, "stone_skin") > 390, "eine schwächere ändert nichts");
  clear(cow, "stone_skin");
  ok(!level(cow, "stone_skin") && !has("resistance"), "Steinhaut geht samt Resistenz");
  ok(apply(cow, "minecraft:speed", 100, 0) && has("speed"), "Zustände von Minecraft gehen auch");
  const health = cow.getComponent("minecraft:health");
  const before = health.currentValue;
  give(cow, "bleeding", 50);
  await wait(70);
  equal(before - health.currentValue, 2, "Blutung nimmt ein halbes Herz je Sekunde");
  ok(!level(cow, "bleeding"), "und hört wieder auf");
  cow.addEffect("poison", 600);
  cow.addEffect("weakness", 600);
  give(cow, "purification", 200, 1);
  await wait(80);
  ok(!has("poison") && !has("weakness"), "Läuterung vertreibt Gift und Schwäche");
  cow.applyDamage(1000);
  await wait(2);
  ok(!level(cow, "purification"), "nach dem Tod ist nichts übrig");
});
