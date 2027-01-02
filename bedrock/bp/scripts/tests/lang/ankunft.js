// Was bekommt ein Gerät je Sekunde zu tun – in einer Siedlung bei der Arbeit und in einer Schlacht?   TESTS=ankunft … 300
import { world } from "@minecraft/server";
import { setTarget } from "../../war/army/brain.js";
import { dismiss, raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { arrivals, listed } from "../lib/ankunft.js";
import { probe } from "../lib/probe.js";
import { clear } from "../lib/scene.js";
import { workingTown } from "../lib/siedlung.js";

const SECONDS = 30;
async function count(title, wait) {
  const load = arrivals();
  await wait(20 * SECONDS);
  const counts = load.take(), all = [...counts.values()].reduce((a, b) => a + b, 0);
  load.stop();
  console.warn(`[KAW] ANKUNFT ${title}: ${(all / SECONDS).toFixed(0)} Aufrufe je Sekunde`);
  for (let i = 0, list = [...counts].sort((a, b) => b[1] - a[1]); i < Math.min(48, list.length); i += 8) console.warn(`[KAW] ANKUNFT ${title} ${listed(new Map(list.slice(i, i + 8)), 8, SECONDS)}`);
}

probe("Ankunft Siedlung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), leave = await workingTown(me, dimension, at, wait);
  await count("Siedlung", wait);
  await leave();
  clear(dimension);
  ok(true, "gemessen");
}, { seconds: 150 });

probe("Ankunft Schlacht", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), { me: rival } = await player({ at: { x: at.x + 0.5, y: at.y + 1, z: at.z + 20.5 } });
  for (const lord of [me, rival]) lord.addEffect("resistance", 20000, { amplifier: 4 });
  world.gameRules.pvp = true;
  const kinds = ["knight", "shieldbearer", "swordsman", "spearman", "man_at_arms", "archer", "archer", "crossbowman", "captain", "lancer"];
  const [ours, theirs] = [[me, -11], [rival, 11]].map(([lord, z]) => Array.from({ length: 10 }, (_, i) => raise(lord, kinds[i % 10], dimension, { x: at.x - 15 + (i % 10) * 3, y: at.y, z: at.z + z })));
  ours.forEach((f, i) => setTarget(f, theirs[i].entity));
  theirs.forEach((f, i) => setTarget(f, ours[i].entity));
  await count("Schlacht 10 gegen 10", wait);
  for (const lord of [me, rival]) menOf(lord.id).forEach(dismiss);
  clear(dimension);
  ok(true, "gemessen");
}, { seconds: 150 });
