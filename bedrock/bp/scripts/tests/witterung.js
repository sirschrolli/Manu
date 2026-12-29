// Witterung (mobs/scent.js; Zombies: tools/kaw/untote_minds.py): Die Monster von Minecraft bemerken einen Spieler aus doppelter Entfernung und gehen ihm entgegen – sofern sie ihn sehen.
import { world } from "@minecraft/server";
import { fightOf } from "../mobs/fight.js";
import { walking } from "../mobs/scent.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const X = 420, Z = 300, LONG = 52, LEVELS = [150, 176, 202, 228];
/** [Wesen, Abstand, was im Weg ist, kommt es?] */
const CASES = [["zombie", 42, "", true], ["skeleton", 29, "", true], ["creeper", 29, "Stufe", true], ["spider", 29, "", true], ["zombie", 34, "Wand", false], ["enderman", 30, "", false],
  ["vindicator", 21, "Stufe", true], ["skeleton", 27, "Graben", false], ["skeleton", 40, "fern", false], ["skeleton", 37, "Blutmond", true]];

probe("Witterung", async ({ ok, player, dimension, wait }) => {
  const time = world.getTimeOfDay(), queue = [...CASES], lines = [];
  await withLoaded(dimension, { x0: X - 8, z0: Z - 8, x1: X + LONG + 8, z1: Z + 8 }, async () => {
    world.setTimeOfDay(18000);
    for (const y of LEVELS) {
      dimension.runCommand(`fill ${X - 4} ${y - 1} ${Z - 4} ${X + LONG} ${y} ${Z + 4} stone`);
      for (const z of [Z - 5, Z + 5]) dimension.runCommand(`fill ${X - 4} ${y + 1} ${z} ${X + LONG} ${y + 4} ${z} glass`);
    }
    await Promise.all(LEVELS.map(async (y, i) => {
      const { me } = await player({ name: `Weit${i}` });
      me.addEffect("resistance", 99999, { amplifier: 4, showParticles: false });
      while (queue.length) {
        const [kind, far, thing, comes] = queue.shift(), at = { x: X + 0.5 + far, y: y + 1, z: Z + 0.5 }, mid = X + Math.round(far * 0.35);
        dimension.runCommand(`fill ${X - 4} ${y + 1} ${Z - 4} ${X + LONG} ${y + 4} ${Z + 4} air`);
        dimension.runCommand(`fill ${X - 4} ${y} ${Z - 4} ${X + LONG} ${y} ${Z + 4} stone`);
        if (thing === "Stufe") dimension.runCommand(`fill ${mid} ${y + 1} ${Z - 4} ${X + LONG} ${y + 1} ${Z + 4} stone`);
        if (thing === "Wand") dimension.runCommand(`fill ${mid} ${y + 1} ${Z - 4} ${mid} ${y + 4} ${Z + 4} stone`);
        if (thing === "Graben") dimension.runCommand(`fill ${mid} ${y - 1} ${Z - 4} ${mid + 2} ${y} ${Z + 4} air`);
        me.teleport(thing === "Stufe" ? { ...at, y: y + 2 } : at);
        await wait(8);
        const mob = dimension.spawnEntity(`minecraft:${kind}`, { x: X + 0.5, y: y + 1, z: Z + 0.5 }), fight = fightOf(mob);
        if (thing === "Blutmond") mob.addTag("kaw_blood_moon");
        fight?.setStyle({ temper: null, move: null, tempo: 1 });
        if (fight) fight.global = Infinity;
        let least = 99, led = false;
        // (wer zu weit weg ist, wird nur drei Sekunden beobachtet: Ein Gerippe schlendert auch von selbst einmal näher)
        for (let t = 0; t < (thing === "fern" ? 6 : 26) && mob.isValid && least > 8; t++) {
          await wait(10);
          if (!mob.isValid) break;
          led ||= walking(mob);
          least = Math.min(least, Math.hypot(mob.location.x - me.location.x, mob.location.z - me.location.z));
        }
        lines.push(`${kind} ${far}${thing && ` ${thing}`}: bis ${least.toFixed(1)}${led ? ", geführt" : ""}`);
        // (Zombies wittern seit 2.0 von selbst so weit und finden ihren Weg allein; sie sind nur langsam)
        const well = kind === "zombie" ? (comes ? least < far - 12 : least > far - 8) && !led : comes ? led && least < Math.min(17, far - 8) : !led || thing === "Graben" && least > 14;
        ok(well, `${lines.at(-1)} (soll ${comes ? "kommen" : "bleiben"})`);
        if (mob.isValid) mob.remove();
        for (const e of dimension.getEntities({ location: me.location, maxDistance: 60, excludeTypes: ["minecraft:player"] })) if (Math.abs(e.location.y - y) < 8) e.remove();
      }
    }));
    for (const line of lines) console.warn(`[KAW] WITTERT ${line}`);
    for (const y of LEVELS) dimension.runCommand(`fill ${X - 4} ${y - 1} ${Z - 5} ${X + LONG} ${y + 4} ${Z + 5} air`);
  }, "probe");
  world.setTimeOfDay(time);
}, { seconds: 90 });
