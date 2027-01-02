// Was kosten kämpfende Mini-Bosse und Hüter? (Richtwert: höchstens 0,3 ms je Tick; Auswertung wie in leistung.js)
import { system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { allBosses } from "../boss/core/index.js";

const SCENES = { a: ["gorrak", "necromancer", "brood_mother", "stone_keeper", "sea_witch", "soul_shepherd", "star_weaver", "hour_warden"], b: ["robber_knight", "dungeon_master", "ignara", "phasmor", "sordin", "ventor", "quetzara"] };

for (const [part, scenes] of Object.entries(SCENES)) probe(`bosse3_leistung_${part}`, async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 26 }), { at } = place;
  const { me } = await player({ at: { x: at.x + 6, y: at.y, z: at.z } });
  const body = steel(me);
  for (const name of scenes) {
    let e;
    try {
      e = dimension.spawnEntity(`kingdomsatwar:${name}`, at);
    } catch {
      continue;
    }
    await wait(5);
    const boss = allBosses().find(b => b.entity.id === e.id);
    if (!boss) {
      e.remove();
      continue;
    }
    if (boss.state === "sleep") boss.awaken();
    for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
    body.heal();
    console.warn(`[KAW] PROFIL AN ${name}`);
    await wait(40);
    const from = Date.now(), tick = system.currentTick;
    for (let i = 0; i < 20; i++) {
      await wait(20);
      body.heal();
      if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 18) me.teleport({ x: at.x + 6, y: at.y, z: at.z });
    }
    const rate = (system.currentTick - tick) / (Date.now() - from) * 1000;
    console.warn("[KAW] PROFIL AUS");
    await wait(40);
    ok(rate > 19, `${name}: ${rate.toFixed(1)} Ticks je Sekunde`);
    console.warn(`[KAW] LEISTUNG ${name}: ${rate.toFixed(1)} Ticks je Sekunde, ${world.getDimension("overworld").getEntities().length} Wesen`);
    if (boss.valid) boss.leave();
    await wait(20);
  }
  place.clean();
}, { seconds: 300 });
