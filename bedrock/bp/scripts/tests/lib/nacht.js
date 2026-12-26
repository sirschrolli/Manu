// Wie viele Bewohner kostet eine Nacht? Ein echtes Dorf in der erzeugten Welt, ein Spieler, dem nichts geschieht, eine ganze Nacht in wirklicher Länge, auf „Normal“ und
// mit allem, was von selbst erscheint. Danach wird gezählt, wer fehlt und wodurch. (Proben: tests/lang/dorf_nacht.js, dorf_nacht2.js, je rund 25 Minuten)
import { Difficulty, system, world } from "@minecraft/server";
import { everyBody } from "../../core/mind.js";
import { VILLAGER } from "../../town/villagers.js";
import { visit } from "./dorf.js";
import { rewind } from "./ereignisse.js";
import { probe } from "./probe.js";

const DAY = 24000, DUSK = 12500, DAWN = 23400, say = text => console.warn(`[KAW] ${text}`);
const short = id => id?.replace(/^.*:/, "") ?? "", count = list => Object.entries(list.reduce((sum, one) => ({ ...sum, [one]: (sum[one] ?? 0) + 1 }), {})).map(([name, n]) => `${name} ${n}`).join(", ") || "keine";

export const nightIn = kind => probe(`Nacht im Dorf: ${kind}`, async ({ ok, player, dimension, wait }) => {
  const { gameRules: rules } = world, before = { spawning: rules.doMobSpawning, cycle: rules.doDayLightCycle, hard: world.getDifficulty(), time: world.getAbsoluteTime() };
  world.setDifficulty(Difficulty.Normal);
  world.setAbsoluteTime(DAY * 30 + 6000);
  rules.doMobSpawning = false;
  const { me } = await player({ mode: "Creative" });
  try {
    const found = await visit(kind, me, wait, async place => {
      const { box } = place, here = { location: { x: place.x, y: place.y, z: place.z }, maxDistance: 90 };
      const folk = () => everyBody(VILLAGER).filter(({ entity }) => entity.isValid && entity.location.x > box.x0 - 30 && entity.location.x < box.x1 + 30 && entity.location.z > box.z0 - 30 && entity.location.z < box.z1 + 30);
      const near = family => dimension.getEntities({ ...here, families: [family] }), dead = [], monsters = [];
      world.setAbsoluteTime(DAY * 30 + DUSK);
      rules.doMobSpawning = rules.doDayLightCycle = true;
      const ids = new Set(folk().map(({ entity }) => entity.id)), guards = near("kaw_soldier").length, golems = near("irongolem").length, begun = system.currentTick;
      const deaths = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource: { cause, damagingEntity } }) => {
        if (deadEntity.dimension.id === dimension.id && /villager|swordsman|archer|golem/.test(deadEntity.typeId)) dead.push(`${short(deadEntity.typeId)} durch ${short(damagingEntity?.typeId) || cause}`);
      });
      for (let next = 0; world.getAbsoluteTime() % DAY < DAWN && system.currentTick - begun < 11500;) {
        me.teleport({ x: place.x + 0.5, y: place.y + 12, z: place.z + 0.5 });
        await wait(60);
        if (system.currentTick - begun < next) continue;
        next += 1500;
        monsters.push(near("monster").length);
      }
      world.afterEvents.entityDie.unsubscribe(deaths);
      const left = folk().filter(({ entity }) => ids.has(entity.id)).length, lost = ids.size - left;
      say(`NACHT ${kind}: abends ${ids.size} Bewohner, morgens ${left}: es fehlen ${lost}; untote Dorfbewohner ringsum ${dimension.getEntities({ ...here, type: "minecraft:zombie_villager_v2" }).length}; Wachen ${guards} -> ${near("kaw_soldier").length}, Golems ${golems} -> ${near("irongolem").length}`);
      say(`NACHT ${kind}: gefallen: ${count(dead)}; Ungeheuer im Umkreis (alle 75 s) ${monsters.join(" ")}, zuletzt ${count(near("monster").map(mob => short(mob.typeId)))}`);
      ok(ids.size >= 8, `${kind}: nur ${ids.size} Bewohner`);
      ok(lost <= 1, `${kind}: ${lost} von ${ids.size} Bewohnern überleben die Nacht nicht`);
    });
    ok(found, `${kind} fehlt`);
  } finally {
    [rules.doMobSpawning, rules.doDayLightCycle] = [before.spawning, before.cycle];
    world.setDifficulty(before.hard);
    await rewind(before.time, wait);
  }
}, { seconds: 800 });
