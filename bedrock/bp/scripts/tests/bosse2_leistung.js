// Was kosten die Bosse der Welten im freien Kampf? (Richtwert: höchstens 0,3 ms je Tick; Auswertung wie in leistung.js)
import { system } from "@minecraft/server";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { become } from "../boss/welten/schrolli.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

/** Name, Phase (so viel wie möglich), Gestalt. */
const FIGHTS = {
  a: [["reef_colossus", 3], ["moth_queen", 2], ["glutschmied", 2], ["asteria", 2], ["miss_mystik", 3], ["anni_troll", 2]],
  b: [["shattered_king", 3], ["world_eater", 4], ["kraken", 3], ["schrolli", 3, 1], ["schrolli", 3, 2], ["schrolli", 3, 3]],
};
for (const [part, fights] of Object.entries(FIGHTS)) probe(`bosse2_leistung_${part}`, async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 0, z: 400, size: 44 }), { at } = place;
  const { me } = await player({ at: { x: at.x + 12, y: at.y, z: at.z } }), body = steel(me);
  for (const [name, phase, form] of fights) {
    const boss = summonBoss(`kingdomsatwar:${name}`, dimension, at, { home: at, awaken: true }), label = name + (form ? `_${form}` : "");
    for (let i = 0; i < 80 && !boss.fighting; i++) await wait(5);
    if (form > 1) become(boss, form);
    boss.phase = phase;
    boss.data.keep = { ...boss.data.keep, v2: 1 };
    console.warn(`[KAW] PROFIL AN ${label}`);
    await wait(20);
    const from = Date.now(), tick = system.currentTick;
    for (let i = 0; i < 16; i++) {
      await wait(20);
      body.heal();
      if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 30 || me.location.y < at.y - 3 || me.location.y > at.y + 14) me.teleport({ x: at.x + 12, y: at.y, z: at.z });
    }
    const rate = (system.currentTick - tick) / (Date.now() - from) * 1000;
    console.warn("[KAW] PROFIL AUS");
    await wait(30);
    ok(rate > 19, `${label}: ${rate.toFixed(1)} Ticks je Sekunde`);
    console.warn(`[KAW] LEISTUNG ${label}: ${rate.toFixed(1)} Ticks je Sekunde, ${boss.data.hits ?? 0} Treffer`);
    if (boss.valid) boss.leave();
    await wait(20);
  }
  place.clean();
}, { seconds: 260 });
