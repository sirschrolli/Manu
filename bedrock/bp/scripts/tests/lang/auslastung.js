// Wie viel rechnet der Server in verschiedenen Lagen? Die Probe spielt sie nacheinander durch und nennt sie im Protokoll; gemessen wird von außen
// (tools/auslastung.py).   LAST=1 TESTS=auslastung … 420     Zum Vergleich ohne Addon: /home/claude/werk/bau/nackt
import { system, world } from "@minecraft/server";
import { setTarget } from "../../war/army/brain.js";
import { dismiss, raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { probe } from "../lib/probe.js";
import { clear } from "../lib/scene.js";
import { workingTown } from "../lib/siedlung.js";
import { skipStart } from "../../story/start.js";

const phase = name => console.warn(`[KAW] PHASE ${name}`);
const start = me => {
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  me.runCommand("gamemode survival @s");
  me.addEffect("resistance", 24000, { amplifier: 5, showParticles: false });
};

probe("Auslastung", async ({ ok, player, dimension, at, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle true", "doweathercycle false"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(3000);
  phase("leer");
  await wait(400);
  const people = [];
  for (const [name, dx, dz] of [["Nord", 0.2, -1], ["Ost", 1, 0.2], ["Süd", -0.2, 1], ["West", -1, -0.2]]) people.push({ name, dx, dz, x: dx * 40, z: dz * 40 });
  const step = p => {
    const x = p.x + p.dx * 1.12, z = p.z + p.dz * 1.12;
    try {
      const top = dimension.getTopmostBlock({ x, z });
      if (top) p.me.teleport({ x, y: top.y + 1, z }), Object.assign(p, { x, z });
    } catch {
      // noch nicht geladen
    }
  };
  const [first, ...rest] = people;
  first.me = (await player({ name: first.name })).me;
  start(first.me);
  for (let i = 0; i < 260; i++) step(first), await wait(2);
  phase("einer steht");
  await wait(900);
  phase("einer rennt");
  for (let i = 0; i < 200; i++) step(first), await wait(4);
  for (const p of rest) {
    p.me = (await player({ name: p.name })).me;
    start(p.me);
  }
  phase("vier rennen");
  for (let i = 0; i < 300; i++) {
    for (const p of people) step(p);
    await wait(4);
  }
  phase("vier stehen");
  await wait(900);
  for (const p of rest) p.me.teleport({ x: at.x + 2, y: at.y + 1, z: at.z + 2 });
  first.me.teleport({ x: at.x, y: at.y + 1, z: at.z });
  await wait(100);
  const leave = await workingTown(first.me, dimension, at, wait);
  phase("Siedlung");
  await wait(800);
  await leave();
  clear(dimension);
  phase("Schlacht");
  world.gameRules.pvp = true;
  const rival = rest[0].me, kinds = ["knight", "shieldbearer", "swordsman", "spearman", "man_at_arms", "archer", "archer", "crossbowman", "captain", "lancer"];
  const [ours, theirs] = [[first.me, -11], [rival, 11]].map(([lord, z]) => Array.from({ length: 20 }, (_, i) => raise(lord, kinds[i % 10], dimension, { x: at.x - 15 + (i % 10) * 3, y: at.y, z: at.z + z + (i < 10 ? 0 : 2) })));
  ours.forEach((f, i) => f && theirs[i] && setTarget(f, theirs[i].entity));
  theirs.forEach((f, i) => f && ours[i] && setTarget(f, ours[i].entity));
  await wait(600);
  for (const lord of [first.me, rival]) menOf(lord.id).forEach(dismiss);
  clear(dimension);
  phase("Ende");
  await wait(100);
  ok(system.currentTick > 0, "gemessen");
}, { seconds: 560 });
