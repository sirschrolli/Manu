// Probe: eigene Wirkungen geben, wirken lassen, vergehen lassen. Läuft nur in Paketen mit --proben.
import { system, world } from "@minecraft/server";
import { apply, clear, give, left, level } from "../core/effects.js";
import { report } from "../core/time.js";

const check = (text, good) => (good ? console.warn(`[KAW] PROBE gut: ${text}`) : console.error(`[KAW] PROBE FALSCH: ${text}`));

async function run() {
  const dimension = world.getDimension("overworld");
  dimension.runCommand("tickingarea add circle 0 0 0 2 kaw_effects true");
  for (let i = 0; i < 60 && !dimension.getBlock({ x: 0, y: 100, z: 0 }); i++) await system.waitTicks(10);
  dimension.runCommand("fill -3 149 -3 3 149 3 stone");
  dimension.runCommand("fill -3 150 -3 3 153 3 air");
  const pig = dimension.spawnEntity("minecraft:cow", { x: 0.5, y: 150, z: 0.5 });
  const has = id => !!pig.getEffect(id);
  check("Steinhaut kommt mit Resistenz", give(pig, "kingdomsatwar:stone_skin", 400, 1) && level(pig, "stone_skin") === 2 && has("resistance"));
  check("eine schwächere ändert nichts", !give(pig, "stone_skin", 100, 0) && level(pig, "stone_skin") === 2 && left(pig, "stone_skin") > 390);
  clear(pig, "stone_skin");
  check("Steinhaut geht samt Resistenz", !level(pig, "stone_skin") && !has("resistance"));
  check("Zustände von Minecraft", apply(pig, "minecraft:speed", 100, 0) && has("speed"));
  const health = pig.getComponent("minecraft:health");
  const before = health.currentValue;
  give(pig, "bleeding", 50);
  await system.waitTicks(70);
  check(`Blutung nimmt ein halbes Herz je Sekunde (${before} -> ${health.currentValue})`, before - health.currentValue === 2 && !level(pig, "bleeding"));
  pig.addEffect("poison", 600);
  pig.addEffect("weakness", 600);
  give(pig, "purification", 200, 1);
  await system.waitTicks(80);
  check("Läuterung vertreibt Gift und Schwäche", !has("poison") && !has("weakness"));
  pig.applyDamage(1000);
  await system.waitTicks(2);
  check("nach dem Tod ist nichts übrig", !level(pig, "purification"));
}

system.runTimeout(() => run().catch(error => report("Probe Wirkungen", error)), 40);
