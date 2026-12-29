// Messung: Wie schnell bemerkt ein Zombie einen Spieler aus welcher Entfernung, und kommt er?
import { world } from "@minecraft/server";
import { fightOf } from "../mobs/fight.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const X = 420, Z = 300, LONG = 52, LEVELS = [150, 176, 202, 228];
probe("Zombies: aus der Ferne", async ({ ok, player, dimension, wait }) => {
  const queue = [];
  for (const id of ["zombie", "husk"]) for (const far of [16, 22, 28, 34, 42]) for (let i = 0; i < 2; i++) queue.push([id, far]);
  const lines = [];
  await withLoaded(dimension, { x0: X - 8, z0: Z - 8, x1: X + LONG + 8, z1: Z + 8 }, async () => {
    world.setTimeOfDay(18000);
    for (const y of LEVELS) {
      dimension.runCommand(`fill ${X - 4} ${y - 1} ${Z - 4} ${X + LONG} ${y} ${Z + 4} stone`);
      for (const z of [Z - 5, Z + 5]) dimension.runCommand(`fill ${X - 4} ${y + 1} ${z} ${X + LONG} ${y + 4} ${z} glass`);
    }
    await Promise.all(LEVELS.map(async (y, i) => {
      const { me } = await player({ name: `Fern${i}` });
      me.addEffect("resistance", 99999, { amplifier: 4, showParticles: false });
      while (queue.length) {
        const [id, far] = queue.shift();
        me.teleport({ x: X + 0.5 + far, y: y + 1, z: Z + 0.5 });
        await wait(8);
        const mob = dimension.spawnEntity(`minecraft:${id}`, { x: X + 0.5, y: y + 1, z: Z + 0.5 }, { spawnEvent: "minecraft:as_adult" }), f = fightOf(mob);
        f.setStyle({ temper: null, move: null, tempo: 1 });
        f.global = Infinity;
        let went = -1;
        const at = [];
        for (let t = 0; t < 280 && mob.isValid; t++) {
          await wait(1);
          if (went < 0 && mob.location.x - X > 1.6) went = t;
          if (t % 40 === 39) at.push(Math.round(mob.location.x - X));
        }
        lines.push(`${id} ${far}: geht nach ${went}, ${at.join(" ")}`);
        if (mob.isValid) mob.remove();
      }
    }));
    for (const line of lines.sort()) console.warn(`[KAW] FERN ${line}`);
    for (const y of LEVELS) dimension.runCommand(`fill ${X - 4} ${y - 1} ${Z - 5} ${X + LONG} ${y + 4} ${Z + 5} air`);
  }, "probe");
  ok(true);
}, { seconds: 200 });
