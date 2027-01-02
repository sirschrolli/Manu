// Was kostet eine Schlacht? Zwei Spieler führen je zwanzig Soldaten gegeneinander.
import { world } from "@minecraft/server";
import { setTarget } from "../war/army/brain.js";
import { dismiss, raise } from "../war/army/men.js";
import { menOf } from "../war/army/roster.js";
import { load } from "../war/fighter.js";
import { steps } from "../war/march.js";
import { clear, scene } from "./lib/scene.js";
import { probe } from "./lib/probe.js";

probe("Leistung Schlacht", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  const { me: rival } = await player({ at: { x: at.x + 0.5, y: at.y + 1, z: at.z + 20.5 } });
  for (const lord of [me, rival]) lord.addEffect("resistance", 20000, { amplifier: 4 });
  world.gameRules.pvp = true;
  const kinds = ["knight", "shieldbearer", "swordsman", "spearman", "man_at_arms", "archer", "archer", "crossbowman", "captain", "lancer"];
  const [ours, theirs] = [[me, -11], [rival, 11]].map(([lord, z]) => Array.from({ length: 20 }, (_, i) => raise(lord, kinds[i % 10], dimension, { x: at.x - 15 + (i % 10) * 3, y: at.y, z: at.z + z + (i > 9 ? Math.sign(z) * 3 : 0) }, { rank: 2 })));
  ours.forEach((f, i) => setTarget(f, theirs[i].entity));
  theirs.forEach((f, i) => setTarget(f, ours[i].entity));
  Object.assign(load, { ticks: 0, ms: 0, most: 0, thinks: 0 });
  Object.assign(steps, { direct: 0, path: 0, stuck: 0 });
  ok(await scene("Schlacht (20 gegen 20)", 20, wait) > 19, "Schlacht: unter 19 Ticks je Sekunde");
  console.warn(`[KAW] Schlacht: Denken ${(load.ms / load.ticks).toFixed(3)} ms je Tick (höchstens ${load.most}), ${(load.thinks / load.ticks).toFixed(1)} Köpfe je Tick, Schritte ${JSON.stringify(steps)}, übrig ${[me, rival].map(lord => menOf(lord.id).length)}`);
  for (const lord of [me, rival]) menOf(lord.id).forEach(dismiss);
  clear(dimension);
}, { seconds: 120 });
