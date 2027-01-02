// Der Weg in die großen Kampfwelten und zurück, zu zweit: wie lange es dunkel ist, ob die Reisetafel da ist, ob beide auf festem Boden stehen, solange der Boss
// noch nicht erwacht ist, und ob sie danach wieder an ihrem Platz sind. (docs/abdeckung/gegenprobe_welten.md)
import { system, world } from "@minecraft/server";
import { bossIn, endArena, inArena, startArena, summonBoss } from "../boss/core/index.js";
import { marked } from "../core/screen.js";
import { isFirm } from "../world/ground.js";
import { probe } from "./lib/probe.js";

const seconds = ticks => (ticks === undefined ? "nie" : `${(ticks / 20).toFixed(1)} s`);

probe("Reise in die Kampfwelten", async ({ ok, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/creation_0_0")) return console.warn("[KAW] PROBE Reise in die Kampfwelten übersprungen: Die Bühnen fehlen im Paket");
  const pair = [await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } }), await player({ at: { x: at.x - 2.5, y: at.y, z: at.z + 0.5 } })].map(p => p.me);
  const enemy = (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true });
  for (const [k, name] of ["throne_realm", "world_maw", "creation"].entries()) {
    for (const visit of [1, 2]) {
      const from = pair.map(me => ({ ...me.location })), begin = system.currentTick, seen = pair.map(() => ({}));
      const watch = system.runInterval(() => pair.forEach((me, i) => {
        const own = seen[i];
        if (me.dimension.id !== `kingdomsatwar:${name}`) return void (own.card ??= marked(me, "kaw:titel"));
        own.gone ??= system.currentTick - begin;
        const { x, y, z } = me.location, below = me.dimension.getBlock({ x, y: y - 0.3, z });
        if (me.isOnGround && below && isFirm(below)) own.stand ??= system.currentTick - begin;
      }), 1);
      const fight = await startArena({ world: name, stage: "0", dimension, focus: at, lair: { probe: 20 + 3 * visit + k }, players: pair, boss: enemy });
      const took = system.currentTick - begin;
      await wait(10);
      system.clearRun(watch);
      const cards = seen.filter(own => JSON.stringify(own.card)?.includes(name)).length;
      console.warn(`[KAW] ${name} ${visit}. Mal: drüben nach ${seen.map(own => seconds(own.gone))}, Boden nach ${seen.map(own => seconds(own.stand))}, Boss erwacht nach ${seconds(took)}, Tafel bei ${cards}, danach noch ${pair.filter(me => marked(me, "kaw:titel")).length}`);
      if (!ok(fight, `${name}: kein Kampf`)) continue;
      ok(pair.every(me => inArena(me, fight)) && seen.every(own => own.stand !== undefined), `${name}: nicht beide stehen dort`);
      ok(seen.every(own => own.gone < 24 || own.card), `${name}: keine Tafel auf dem Weg`);
      ok(bossIn(fight)?.state === "awakening", `${name}: der Boss erwacht nicht (${bossIn(fight)?.state})`);
      const back = system.currentTick;
      await endArena(fight, true);
      for (let i = 0; i < 200 && pair.some(me => me.dimension.id !== dimension.id); i++) await wait(1);
      const home = system.currentTick - back;
      await wait(30);
      const far = pair.map((me, i) => Math.hypot(me.location.x - from[i].x, me.location.y - from[i].y, me.location.z - from[i].z));
      console.warn(`[KAW] ${name} zurück nach ${seconds(home)}, ${far.map(v => v.toFixed(1))} vom alten Platz`);
      ok(pair.every(me => me.dimension.id === dimension.id) && far.every(v => v < 2), `${name}: nicht zurück am alten Platz (${far})`);
    }
  }
}, { seconds: 200 });
