// Hilfen für Proben mit Siedlungen: gründen, Lager füllen, Gebäude sofort hinstellen, eine ganze arbeitende Siedlung.
import { ItemStack, world } from "@minecraft/server";
import { job } from "../../core/time.js";
import { citizensOf, spawnCitizen } from "../../town/citizens.js";
import { startSite } from "../../town/sites.js";
import { addTown, removeTown, today } from "../../town/state.js";
import { chests, stirred } from "../../town/storage.js";
import { finishNow } from "../../town/work.js";

export function newTown(me, dimension, banner, name = "Probe") {
  dimension.getBlock(banner).setType("kingdomsatwar:town_banner");
  return addTown({ owner: me.id, ownerName: me.name, name, dim: dimension.id, banner: [banner.x, banner.y, banner.z] });
}

/** Ein Fass des Lagers mit Inhalt: [["oak_planks", 64], …] */
export function storage(town, dimension, at, goods) {
  const barrel = dimension.getBlock(at);
  barrel.setType("minecraft:barrel");
  for (const [id, n] of goods) barrel.getComponent("minecraft:inventory").container.addItem(new ItemStack(id.includes(":") ? id : `minecraft:${id}`, n));
  chests(town, true);                                                     // (sonst fiele das neue Fass erst nach zehn Sekunden auf)
  stirred(town);
  return barrel;
}

/** Baut ein Gebäude sofort und gibt es zurück. */
export async function raise(town, b, wait) {
  const site = startSite(town, b);
  job(finishNow(town, site));
  for (let i = 0; i < 600 && town.sites.includes(site); i++) await wait(1);
  return town.buildings.at(-1);
}

/** Löst eine Siedlung auf, samt ihren Leuten. */
export function endTown(town) {
  for (const body of citizensOf(town)) body.entity.remove();
  removeTown(town.id);
}

/** Eine Siedlung mit elf Gebäuden, einer Baustelle und sechzehn Leuten bei der Arbeit; gibt zurück, womit man sie wieder auflöst. */
export async function workingTown(me, dimension, at, wait) {
  world.setTimeOfDay(1500);
  dimension.runCommand(`fill ${at.x - 36} ${at.y - 1} ${at.z - 36} ${at.x + 36} ${at.y - 1} ${at.z + 36} stone`);
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [...Array(6).fill(["oak_log", 64]), ...Array(9).fill(["cobblestone", 64]), ["iron_ingot", 40], ["raw_iron", 32], ["coal", 16], ["bread", 64], ["bread", 64]]);
  const place = [-27, -9, 9, 27], types = [["field", 0], ["field", 1], ["field", 3], ["lumber_hut", 1], ["lumber_hut", 3], ["mine", 1], ["mine", 1], ["smithy", 1], ["market", 1], ["tavern", 1], ["glassworks", 1]];
  for (let i = 0; i < types.length; i++) {
    const [type, d] = types[i];
    await raise(town, { type, d, r: i % 4, at: [at.x + place[i % 4], at.y, at.z + place[Math.floor(i / 4)]] }, wait);
  }
  startSite(town, { type: "house", d: 8, r: 0, at: [at.x + 27, at.y, at.z + 9] });
  for (const id of ["builder", "builder", "farmer", "farmer", "farmer", "lumberjack", "lumberjack", "miner", "miner", "miner", "miner", "smith", "merchant", "merchant", "innkeeper", "glassblower"]) {
    const p = spawnCitizen(town, id);
    if (p) p.fed = today();
    await wait(2);
  }
  console.warn(`[KAW] Siedlung: ${town.buildings.length} Gebäude, ${town.people.length} Leute, ${town.people.filter(p => p.work).length} mit Werkstatt`);
  await wait(200);
  return async () => {
    endTown(town);
    dimension.runCommand(`fill ${at.x - 36} ${at.y - 1} ${at.z - 36} ${at.x + 36} ${at.y - 1} ${at.z + 36} air`);
    for (let y = at.y - 14; y < at.y + 24; y += 5) dimension.runCommand(`fill ${at.x - 40} ${y} ${at.z - 40} ${at.x + 40} ${Math.min(y + 4, at.y + 24)} ${at.z + 40} air`);
    dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
    await wait(10);
  };
}
