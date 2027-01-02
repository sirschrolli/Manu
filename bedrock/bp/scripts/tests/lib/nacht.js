// Wie viele Bewohner kostet eine Nacht? Ein echtes Dorf in der erzeugten Welt, ein Spieler, dem nichts geschieht, auf „Schwer“ (so steht es in der Java-Mod immer) und mit allem, was von selbst erscheint:
// der Abend, eine ganze Nacht (doppelt so schnell) und der Morgen in wirklicher Länge – da gehen alle hinaus, wo die Ungeheuer der Nacht noch stehen. Danach wird
// gezählt, wer fehlt, wann und wodurch. (Proben: tests/lang/dorf_nacht.js, dorf_nacht2.js, je rund 20 Minuten)
import { Difficulty, system, world } from "@minecraft/server";
import { afterDamage } from "../../core/damage.js";
import { everyBody } from "../../core/mind.js";
import { openSky } from "../../core/sky.js";
import { lamplit } from "../../mobs/spots.js";
import { VILLAGER } from "../../town/villagers.js";
import { visit } from "./dorf.js";
import { rewind } from "./ereignisse.js";
import { probe } from "./probe.js";

const DAY = 24000, DUSK = 11500, LATE = 13000, EARLY = 22500, MORNING = 27000, say = text => console.warn(`[KAW] ${text}`);
const short = id => id?.replace(/^.*:/, "") ?? "", count = list => Object.entries(list.reduce((sum, one) => ({ ...sum, [one]: (sum[one] ?? 0) + 1 }), {})).map(([name, n]) => `${name} ${n}`).join(", ") || "keine";

/** Wer den Eisenwächter und die Wachen trifft: { "Eisenwächter durch zombie": [Treffer, Schaden] } */
let blows;
afterDamage("Probe: Nacht im Dorf", ({ target, attacker, amount }) => {
  if (!blows || !target?.isValid) return;
  const who = target.typeId === "minecraft:iron_golem" ? "Eisenwächter" : /:(swordsman|archer)$/.test(target.typeId) ? "Wache" : undefined;
  if (!who) return;
  const own = (blows[`${who} durch ${short(attacker?.isValid ? attacker.typeId : "") || "anderes"}`] ??= [0, 0]);
  own[0]++;
  own[1] = Math.round((own[1] + amount) * 10) / 10;
});

export const nightIn = kind => probe(`Nacht im Dorf: ${kind}`, async ({ ok, player, dimension, wait }) => {
  const { gameRules: rules } = world, before = { spawning: rules.doMobSpawning, cycle: rules.doDayLightCycle, hard: world.getDifficulty(), time: world.getAbsoluteTime() };
  world.setDifficulty(Difficulty.Hard);
  world.setAbsoluteTime(DAY * 30 + 6000);
  rules.doMobSpawning = false;
  const { me } = await player({ mode: "Creative" });
  try {
    const found = await visit(kind, me, wait, async place => {
      const { box } = place, here = { location: { x: place.x, y: place.y, z: place.z }, maxDistance: 90 };
      const folk = () => everyBody(VILLAGER).filter(({ entity }) => entity.isValid && entity.location.x > box.x0 - 30 && entity.location.x < box.x1 + 30 && entity.location.z > box.z0 - 30 && entity.location.z < box.z1 + 30);
      const near = family => dimension.getEntities({ ...here, families: [family] }), dead = [], monsters = [], within = ({ x, z }) => x > box.x0 - 4 && x < box.x1 + 4 && z > box.z0 - 4 && z < box.z1 + 4;
      world.setAbsoluteTime(DAY * 30 + DUSK);
      rules.doMobSpawning = rules.doDayLightCycle = true;
      const ids = new Set(folk().map(({ entity }) => entity.id)), guards = near("kaw_soldier").length, golems = near("irongolem").length, begun = system.currentTick;
      const deaths = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource: { cause, damagingEntity } }) => {
        if (deadEntity.dimension.id === dimension.id && /villager|swordsman|archer|golem/.test(deadEntity.typeId)) dead.push(`${short(deadEntity.typeId)} durch ${short(damagingEntity?.typeId) || cause} um ${Math.floor(world.getAbsoluteTime() % DAY / 1000)}000`);
      });
      // Wo erscheinen die Ungeheuer der Nacht? In Java nur, wo kein Block leuchtet (Blocklicht 0). „vertrieben“: Das Licht des Dorfs hat sie gleich wieder verscheucht (mobs/lamplight.js)
      const born = { vertrieben: 0 }, kinds = [], outside = [];
      const births = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
        if (cause !== "Spawned" || !entity.isValid || entity.dimension.id !== dimension.id || !entity.matches({ families: ["monster"] })) return;
        const { x, y, z } = entity.location, id = short(entity.typeId), lit = lamplit(dimension, entity.location), open = openSky(dimension, entity.location), deep = (dimension.getTopmostBlock({ x: Math.floor(x), z: Math.floor(z) })?.y ?? 0) + 1 - y;
        if (Math.hypot(x - place.x, z - place.z) > 90 || y < place.y - 12) return;
        const inside = within({ x, z });
        system.runTimeout(() => {
          if (!entity.isValid) return void born.vertrieben++;
          const where = `${inside ? "Dorf" : "Land"} ${Math.hypot(x - place.x, z - place.z) <= 44 ? "nah" : "fern"} ${open ? "frei" : deep <= 8 ? "Dach" : "tief"}${lit ? ", im Licht" : ""}`;
          born[where] = (born[where] ?? 0) + 1;
          if (inside && open) kinds.push(id);
        }, 5);
      });
      blows = {};
      const time = () => world.getAbsoluteTime() - DAY * 30, haste = system.runInterval(() => time() > LATE && time() < EARLY && world.setAbsoluteTime(world.getAbsoluteTime() + 1), 1);
      for (let next = 0; time() < MORNING && system.currentTick - begun < 13000;) {
        me.teleport({ x: place.x + 0.5, y: place.y + 12, z: place.z + 0.5 });
        await wait(60);
        if (system.currentTick - begun < next) continue;
        next += 1500;
        monsters.push(near("monster").length);
        const open = near("monster").filter(mob => openSky(dimension, mob.location)).map(mob => mob.location);
        outside.push([open.length, open.filter(({ x, z }) => Math.hypot(x - place.x, z - place.z) <= 44).length, open.filter(within).length].join("/"));
      }
      system.clearRun(haste);
      world.afterEvents.entityDie.unsubscribe(deaths);
      world.afterEvents.entitySpawn.unsubscribe(births);
      const left = folk().filter(({ entity }) => ids.has(entity.id)).length, lost = ids.size - left;
      say(`NACHT ${kind}: abends ${ids.size} Bewohner, morgens ${left}: es fehlen ${lost}; untote Dorfbewohner ringsum ${dimension.getEntities({ ...here, type: "minecraft:zombie_villager_v2" }).length}; Wachen ${guards} -> ${near("kaw_soldier").length}, Golems ${golems} -> ${near("irongolem").length}`);
      say(`NACHT ${kind}: gefallen: ${count(dead)}; Ungeheuer im Umkreis (alle 75 s) ${monsters.join(" ")}, zuletzt ${count(near("monster").map(mob => short(mob.typeId)))}`);
      say(`NACHT ${kind}: von selbst erschienen: ${JSON.stringify(born)}; im Dorf unter freiem Himmel ${count(kinds)}; Ungeheuer unter freiem Himmel (alle 75 s: bis 90 Blöcke/bis 44/im Dorf) ${outside.join(" ")}`);
      say(`NACHT ${kind}: Treffer [Zahl, Schaden] ${JSON.stringify(blows)}; Eisenwächter jetzt ${near("irongolem").map(one => Math.round(one.getComponent("minecraft:health")?.currentValue ?? 0)).join(" ") || "tot"}`);
      blows = undefined;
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
