// Was kosten die Skripte? Stellt Szenen auf, wie sie im Spiel vorkommen, und lässt den Server das Profil dazu mitschreiben (tools/bds.sh, profil.py).
// Zählt auch die Ticks je Sekunde. Auf einem Handy läuft all das auf einem Kern, der drei- bis fünfmal langsamer ist als der des Servers in der Cloud.
import { EntityTypes, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { workingTown } from "./lib/siedlung.js";

const spawn = (dimension, id, at, count, spread = 10) => {
  const out = [];
  for (let i = 0; i < count && EntityTypes.get(id); i++) {
    const a = (i / count) * Math.PI * 2, r = 3 + (i % 3) * (spread / 3);
    try {
      out.push(dimension.spawnEntity(id, { x: at.x + Math.cos(a) * r, y: at.y, z: at.z + Math.sin(a) * r }));
    } catch (error) {
      console.warn(`[KAW] ${id}: ${error}`);
    }
  }
  return out;
};

async function scene(name, seconds, wait) {
  await wait(40);
  console.warn(`[KAW] PROFIL AN ${name}`);
  await wait(40);
  const from = Date.now(), tick = system.currentTick;
  await wait(seconds * 20);
  const rate = ((system.currentTick - tick) / (Date.now() - from)) * 1000;
  console.warn("[KAW] PROFIL AUS");
  await wait(60);
  const count = {};
  for (const { typeId } of world.getDimension("overworld").getEntities()) count[typeId] = (count[typeId] ?? 0) + 1;
  const most = Object.entries(count).sort((a, b) => b[1] - a[1]);
  console.warn(`[KAW] LEISTUNG ${name}: ${rate.toFixed(1)} Ticks je Sekunde, ${most.reduce((n, [, c]) => n + c, 0)} Wesen: ${most.slice(0, 12).map(([id, c]) => `${c} ${id.replace(/^.*:/, "")}`).join(", ")}`);
  return rate;
}

probe("Leistung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  const clear = () => dimension.getEntities({ excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  ok(await scene("allein", 20, wait) > 19, "allein: unter 19 Ticks je Sekunde");

  spawn(dimension, "kingdomsatwar:villager", at, 12);
  spawn(dimension, "kingdomsatwar:citizen", at, 12);
  spawn(dimension, "minecraft:cow", at, 6);
  spawn(dimension, "minecraft:sheep", at, 6);
  ok(await scene("Dorf (24 Menschen, 12 Tiere)", 20, wait) > 19, "Dorf: unter 19 Ticks je Sekunde");
  clear();

  const leave = await workingTown(me, dimension, at, wait);
  ok(await scene("Siedlung (16 Bürger bei der Arbeit, Baustelle)", 20, wait) > 19, "Siedlung: unter 19 Ticks je Sekunde");
  await leave();
  clear();

  me.addEffect("resistance", 20000, { amplifier: 4 });
  spawn(dimension, "minecraft:zombie", at, 10, 14);
  spawn(dimension, "minecraft:skeleton", at, 6, 14);
  spawn(dimension, "minecraft:spider", at, 6, 14);
  spawn(dimension, "kingdomsatwar:bandit", at, 8, 14);
  ok(await scene("Nacht (30 Gegner)", 20, wait) > 19, "Nacht: unter 19 Ticks je Sekunde");
  clear();

  spawn(dimension, "kingdomsatwar:fire_dragon_boss", { ...at, x: at.x + 8 }, 1);
  ok(await scene("Boss (Pyrrhon)", 20, wait) > 19, "Boss: unter 19 Ticks je Sekunde");
  clear();
}, { seconds: 300 });
