// Probe: ruft jedes eigene Wesen einmal herbei, wartet kurz und meldet, was nicht klappt. Läuft nur in Paketen mit --proben.
import { system, world } from "@minecraft/server";
import { LOOKS } from "../data/looks.js";
import { KINDS } from "../data/kinds.js";
import { report } from "../core/time.js";

async function summonAll() {
  const dimension = world.getDimension("overworld");
  dimension.runCommand("gamerule domobspawning false");
  dimension.runCommand("tickingarea add circle 0 0 0 3 kaw_probe true");
  for (let i = 0; i < 60; i++) {
    await system.waitTicks(10);
    if (dimension.getBlock({ x: 0, y: 120, z: 0 })) break;
  }
  let good = 0;
  const bad = [];
  for (const id of KINDS) {
    try {
      const entity = dimension.spawnEntity(id, { x: 0.5, y: 120, z: 0.5 });
      const name = id.split(":")[1];
      if (LOOKS[name]) entity.setProperty("kingdomsatwar:look", LOOKS[name].length - 1);
      await system.waitTicks(1);
      if (entity.isValid) entity.remove();
      good++;
    } catch (error) {
      bad.push(`${id}: ${error}`);
    }
  }
  console.warn(`[KAW] PROBE Wesen: ${good} gut, ${bad.length} schlecht`);
  for (const line of bad.slice(0, 60)) console.error(`[KAW] PROBE ${line}`);
}

system.runTimeout(() => summonAll().catch(error => report("summonAll", error)), 60);
