// Leistung alles Lebendigen, Teil 2: drei Spieler stehen in einem Dorf, in einer Burg und im Dungeon, und eine Nacht mit natürlichem Auftauchen, auf einem
// schwachen Server (ein Realm).   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_orte … 1500
import { system, world } from "@minecraft/server";
import { travel, sendHome } from "../../dungeon/passage.js";
import { create, forget } from "../../dungeon/record.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { DungeonTheme } from "../../dungeon/theme.js";
import { tally } from "../../core/walk.js";
import { waiting } from "../../dungeon/work.js";
import { until } from "../lib/dungeon.js";
import { withLoaded } from "../../world/load.js";
import { measure, phase } from "../lib/messung.js";
import { gather, stay } from "../lib/ortschaft.js";
import { probe } from "../lib/probe.js";

probe("Lebendig: Orte", async ({ ok, player, dimension, at, wait }) => {
  const people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Gast${i + 1}`, mode: "Creative" })).me);
  world.setAbsoluteTime(24000 * 30 + 3000);
  await wait(60);
  await measure("leer (drei Spieler)", { wait, profile: 6 });
  for (const [name, kind] of [["Dorf", "village_timber"], ["Burg", "realm_castle"]]) {
    const found = await stay(kind, people, wait, async () => {
      const before = { ...tally }, since = system.currentTick;
      await measure(`${name}, am Tag`, { wait, seconds: 25, counting: 10, profile: 12 });
      const took = (system.currentTick - since) / 20;
      console.warn(`[KAW] MESSUNG ${name}, Wege je Sekunde: ${Object.keys(before).map(key => `${key} ${((tally[key] - before[key]) / took).toFixed(2)}`).join(", ")}`);
      world.setAbsoluteTime(24000 * 31 + 18500);
      await wait(200);
      await measure(`${name}, nachts`, { wait, seconds: 15 });
      world.setAbsoluteTime(24000 * 32 + 3000);
    });
    ok(found, `${kind}: nicht gefunden`);
  }
  phase("Ende");
}, { seconds: 1700 });

probe("Lebendig: Dungeon und Nacht", async ({ ok, player, dimension, at, wait }) => {
  const people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Gast${i + 4}`, mode: "Creative" })).me);
  // Dungeon
  gather(people, at.x, at.y, at.z);
  people.forEach(me => me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }));
  await wait(40);
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.CAT_EYES], stage: 0 });
  await Promise.all(people.map(me => travel(me, dungeon, { d: dimension.id, ...me.location, yaw: 0 })));
  if (ok(people.every(me => dungeon.contains(me)), "im Dungeon nicht angekommen")) {
    for (const me of people) me.runCommand("gamemode survival @s"), me.addEffect("resistance", 20000, { amplifier: 5, showParticles: false });
    await until(() => !waiting(), 900);
    await measure("Dungeon", { wait, seconds: 20, counting: 8, profile: 10, dimensions: [dungeon.dimension.id] });
    for (const me of people) sendHome(me, dungeon);
    await until(() => people.every(me => me.dimension.id === dimension.id), 300);
  }
  forget(dungeon);
  // eine Nacht im Freien: alles, was von selbst auftaucht
  const spot = { x: 700, z: 700 };
  await withLoaded(dimension, { x0: spot.x - 72, z0: spot.z - 72, x1: spot.x + 72, z1: spot.z + 72 }, async () => {
    dimension.runCommand("gamerule domobspawning true");
    world.setAbsoluteTime(24000 * 33 + 14500);
    for (const me of people) me.runCommand("gamemode survival @s"), me.addEffect("resistance", 20000, { amplifier: 5, showParticles: false });
    gather(people, spot.x, 100, spot.z);
    await wait(100);
    gather(people, spot.x, 100, spot.z);
    await measure("Nacht, gleich zu Beginn", { wait, seconds: 15, profile: 0 });
    await wait(1200);
    world.setAbsoluteTime(24000 * 33 + 18000);
    await measure("Nacht, nach einer Minute", { wait, seconds: 25, counting: 10, profile: 12 });
    dimension.runCommand("gamerule domobspawning false");
  }, "nacht_probe");
  phase("Ende");
}, { seconds: 900 });
