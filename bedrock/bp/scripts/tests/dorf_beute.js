// Wen jagen die Ungeheuer der Nacht? In Java lassen Zombies, Plünderer und Räuber die Bewohner der Dörfer in Ruhe (sie sind keine „AbstractVillager“), die Bürger der
// eigenen Siedlung dagegen greifen sie an, sobald sie sie sehen (economy/town/TownEvents.java). Sonst stürbe jedes Dorf in ein paar Nächten aus.
import { Difficulty, world } from "@minecraft/server";
import { afterDamage } from "../core/damage.js";
import { clock, rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

const S = "kingdomsatwar:", HUNTERS = ["minecraft:zombie", "minecraft:husk", "minecraft:vindicator", `${S}bandit`], hits = [];
afterDamage("Probe: Beute", hit => void (hit.attacker?.isValid && hit.target?.isValid && hits.push({ by: hit.attacker.typeId, to: hit.target.id })));

probe("dorf_beute", async ({ ok, player, dimension, at, wait }) => {
  const time = world.getAbsoluteTime(), hard = world.getDifficulty();
  world.setDifficulty(Difficulty.Normal);
  await clock(17000, wait);
  await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  /** Sechs Leute, um sie herum je zwei von jeder Sorte Jäger, vierzig Sekunden: { hits: wer wie oft traf, lost } */
  const night = async (type, n) => {
    const folk = Array.from({ length: n }, (_, i) => dimension.spawnEntity(type, { x: at.x - 4 + i * 1.6, y: at.y, z: at.z + 0.5 }, { initialPersistence: true })), ids = new Set(folk.map(one => one.id));
    hits.length = 0;
    const hunters = HUNTERS.flatMap((kind, i) => [-1, 1].map(side => dimension.spawnEntity(kind, { x: at.x - 6 + i * 4, y: at.y, z: at.z + 0.5 + side * 9 }, { initialPersistence: true })));
    let lost = 0;
    for (let i = 0; i < 40; i++) {
      await wait(20);
      lost = folk.filter(one => !one.isValid).length;
      if (lost === n) break;
    }
    const by = {};
    for (const hit of hits) if (ids.has(hit.to)) by[hit.by.replace(/^.*:/, "")] = (by[hit.by.replace(/^.*:/, "")] ?? 0) + 1;
    for (const one of [...hunters, ...folk, ...dimension.getEntities({ type: "minecraft:zombie_villager_v2", location: at, maxDistance: 40 })]) if (one.isValid) one.remove();
    await wait(10);
    return { by, lost };
  };
  const village = await night(`${S}villager`, 6), town = await night(`${S}citizen`, 6);
  console.warn(`[KAW] BEUTE Dorfbewohner: ${village.lost} von 6 verloren, Treffer ${JSON.stringify(village.by)}; Bürger: ${town.lost} von 6 verloren, Treffer ${JSON.stringify(town.by)}`);
  ok(!village.lost && !Object.keys(village.by).length, `${village.lost} von 6 Dorfbewohnern verloren, Treffer ${JSON.stringify(village.by)}`);
  ok((town.by.zombie ?? 0) + (town.by.husk ?? 0) > 0, `die Bürger der eigenen Siedlung greift niemand mehr an: ${JSON.stringify(town.by)}`);
  await rewind(time, wait);
  world.setDifficulty(hard);
}, { seconds: 130 });
