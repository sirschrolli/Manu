// Was kosten die Drachen, Nyxar und die Erzmagier im freien Kampf, und was ein Magier, der nur dasitzt? (Richtwert: höchstens 0,3 ms je Tick; Auswertung wie in leistung.js)
import { system } from "@minecraft/server";
import { allBosses } from "../boss/core/index.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const FIGHTS = ["fire_dragon_boss", "lightning_dragon_boss", "earth_dragon_boss", "shadow_dragon_boss", "ice_mage", "nature_mage", "water_mage"];

probe("Leistung Bosse", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 0, z: 400, size: 40 }), { at } = place;
  const { me } = await player({ at: { x: at.x + 14, y: at.y, z: at.z } }), body = steel(me);
  const measure = async (name, seconds) => {
    console.warn(`[KAW] PROFIL AN ${name}`);
    await wait(20);
    const from = Date.now(), tick = system.currentTick;
    for (let i = 0; i < seconds; i++) {
      await wait(20);
      body.heal();
      if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 30 || me.location.y < at.y - 3) me.teleport({ x: at.x + 12, y: at.y, z: at.z });
    }
    const rate = (system.currentTick - tick) / (Date.now() - from) * 1000;
    console.warn("[KAW] PROFIL AUS");
    await wait(30);
    ok(rate > 19, `${name}: ${rate.toFixed(1)} Ticks je Sekunde`);
    console.warn(`[KAW] LEISTUNG ${name}: ${rate.toFixed(1)} Ticks je Sekunde`);
  };
  const sitting = Array.from({ length: 6 }, (_, i) => dimension.spawnEntity("kingdomsatwar:fire_mage", { x: at.x - 30 + i, y: at.y, z: at.z + 30 }));
  sitting.forEach(e => e.setDynamicProperty("kaw:place", "probe"));               // (wie von einem Bauwerk gesetzt: Gerufene erwachten sofort)
  await wait(20);
  await measure("sechs schlafende Magier", 6);
  sitting.forEach(e => allBosses().find(b => b.entity.id === e.id)?.leave());
  for (const name of FIGHTS) {
    const e = dimension.spawnEntity(`kingdomsatwar:${name}`, at);
    await wait(5);
    const boss = allBosses().find(b => b.entity.id === e.id);
    if (boss.state === "sleep") boss.awaken();
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    boss.phase = 3;                                            // so viel wie möglich
    await measure(name, 14);
    if (boss.valid) boss.leave();
    await wait(20);
  }
  place.clean();
}, { seconds: 330 });
