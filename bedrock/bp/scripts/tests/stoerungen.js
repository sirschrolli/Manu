// Was Bosse aushalten müssen, ohne dass etwas übrig bleibt oder doppelt da ist: mehrere Spieler an einem verlassenen Nest, ein Doppelgänger aus dem Speicher,
// Requisiten eines Angriffs, wenn die Welt mittendrin schließt, zwei Inseln, die zugleich geschnitten werden.
import { BlockVolume, world } from "@minecraft/server";
import { allBosses, endArena, startArena, summonBoss, withArea } from "../boss/core/index.js";
import { allLairs, lairFound } from "../boss/lairs.js";
import { read, write } from "../core/store.js";
import { steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const ID = "kingdomsatwar:fire_dragon_boss", KEY = "kaw:boss";

probe("nest_zu_viert", async ({ ok, player, dimension, at, wait }) => {
  for (let i = 0; i < 4; i++) await player({ at: { x: at.x + 2 * i + 0.5, y: at.y, z: at.z + 0.5 } });
  // ein Nest vierzig Blöcke weiter, dessen Drache verschwunden ist (wach, aber keiner da)
  const lair = lairFound(dimension, { x: at.x + 40, y: at.y - 7, z: at.z }, "fire"), missing = () => allLairs().find(l => l.c === lair.c)?.missing ?? 0;
  Object.assign(lair, { phase: 1, missing: 0 });
  await wait(100);
  const n = missing();
  ok(n >= 8 && n <= 12, `in fünf Sekunden zählt es ${n}-mal statt zehnmal`);
  lair.phase = 2;                                                          // (besiegt: Es warnt und weckt in den nächsten Proben niemanden)
}, { seconds: 60 });

probe("zwilling", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 14.5 }, mode: "Creative" });
  const lair = { nest: "probe", element: "fire" }, first = summonBoss("kingdomsatwar:gorrak", dimension, { x: at.x - 8, y: at.y, z: at.z }, { lair, awaken: false });
  // So kommt einer aus dem Speicher: Er trägt schon alles bei sich, bevor das Gerüst ihn sieht
  const late = nest => {
    const entity = dimension.spawnEntity("kingdomsatwar:gorrak", { x: at.x + 8, y: at.y, z: at.z });
    write(entity, KEY, { ...read(first.entity, KEY), lair: nest });
    return entity;
  };
  const twin = late(lair);
  await wait(20);
  ok(first.valid && !twin.isValid, `im selben Nest bleibt genau einer (${first.valid}, ${twin.isValid})`);
  const other = late({ nest: "anderswo", element: "fire" });
  await wait(20);
  ok(first.valid && other.isValid, `aus einem anderen Nest darf er bleiben (${first.valid}, ${other.isValid})`);
  // Ein Diener steht gleich im Speicher seines Herrn
  first.summon("kingdomsatwar:vineling", { x: at.x - 6, y: at.y, z: at.z + 3 });
  await wait(5);
  ok(read(first.entity, KEY).minions?.length === 1, "der Diener ist nicht gespeichert");
  for (const boss of allBosses()) boss.leave();
  me.setGameMode("Survival");
}, { seconds: 60 });

probe("unterbrochen", async ({ ok, equal, player, dimension, at, wait }) => {
  await player();
  const far = { x: at.x + 600, y: at.y, z: at.z }, props = ["clock_gear", "clock_pendulum", "wind_vortex", "master_die", "monster_shot", "warden_shard", "glutklumpen"].map(name => `kingdomsatwar:${name}`);
  const there = () => dimension.getEntities({ location: far, maxDistance: 40 }).map(e => e.typeId).filter(id => props.includes(id) || id === "minecraft:armor_stand").sort();
  let bodies;
  await withArea(dimension, far, 24, async () => {
    dimension.fillBlocks(new BlockVolume({ x: far.x - 10, y: far.y - 1, z: far.z - 10 }, { x: far.x + 10, y: far.y - 1, z: far.z + 10 }), "minecraft:stone");
    bodies = [...props, "minecraft:armor_stand"].map((id, i) => dimension.spawnEntity(id, { x: far.x - 7 + i * 2, y: far.y + 0.2, z: far.z }));
    await wait(5);
    ok(bodies.filter(e => e.isValid).length >= 6, `stehen da: ${there()}`);
  });
  for (let i = 0; i < 60 && bodies.some(e => e.isValid); i++) await wait(10);
  if (!ok(!bodies.some(e => e.isValid), "die Gegend wird nicht entladen")) return;
  await withArea(dimension, far, 24, async () => {
    await wait(40);
    equal(there(), ["minecraft:armor_stand"], "nach dem Laden steht nur noch die Rüstungspuppe da");
    for (const e of dimension.getEntities({ location: far, maxDistance: 40 })) e.remove();
    dimension.fillBlocks(new BlockVolume({ x: far.x - 10, y: far.y - 1, z: far.z - 10 }, { x: far.x + 10, y: far.y - 1, z: far.z + 10 }), "minecraft:air");
  });
}, { seconds: 90 });

probe("zwei_inseln", async ({ ok, equal, player, dimension, at, wait }) => {
  // zwei Horte aus verschiedenem Stein; an beiden beginnt im selben Augenblick ein Kampf
  const kinds = ["minecraft:deepslate", "minecraft:sandstone"], fill = (c, block) => dimension.fillBlocks(new BlockVolume({ x: c.x - 15, y: c.y - 12, z: c.z - 15 }, { x: c.x + 15, y: c.y - 1, z: c.z + 15 }), block);
  const spots = [-1, 1].map(k => ({ x: at.x + 26 * k, y: at.y + 24, z: at.z }));
  spots.forEach((c, i) => fill(c, kinds[i]));
  const people = [];
  for (const c of spots) {
    const { me } = await player({ at: { x: c.x + 3.5, y: c.y, z: c.z + 0.5 } });
    steel(me).heal();
    people.push(me);
  }
  const fights = await Promise.all(spots.map((c, i) => startArena({ world: "moon_stage", island: { radius: 14, below: 10, above: 6, salt: 3 + i }, dimension, focus: c, lair: { probe: `insel ${i}` }, players: [people[i]],
    boss: (d, p) => summonBoss(ID, d, p, { home: p }) })));
  if (!ok(fights.every(Boolean), "nicht beide Kämpfe beginnen")) return;
  await wait(10);
  const there = world.getDimension("kingdomsatwar:moon_stage"), found = fights.map(({ center: c }) => {
    const count = {};
    for (let x = -14; x <= 14; x++) for (let z = -14; z <= 14; z++) if (x * x + z * z <= 64) for (const y of [-1, -2]) {      // (weiter außen ist der Rand zerklüftet)
      const id = there.getBlock({ x: c.x + x, y: c.y + y, z: c.z + z })?.typeId ?? "nicht geladen";
      count[id] = (count[id] ?? 0) + 1;
    }
    return count;
  });
  equal(found.map(count => Object.keys(count)), kinds.map(id => [id]), `jede Insel ist ganz und aus ihrem eigenen Stein (${JSON.stringify(found)})`);
  for (const fight of fights) await endArena(fight, false);
  await wait(10);
  equal(people.map(me => me.dimension.id), ["minecraft:overworld", "minecraft:overworld"], "danach sind beide daheim");
  spots.forEach(c => fill(c, "minecraft:air"));
}, { seconds: 90 });
