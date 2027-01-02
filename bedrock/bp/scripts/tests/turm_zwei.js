// Zu zweit in den Saal eines Erzmagiers, beide im selben Augenblick – und niemand sonst hält den Turm geladen (tests/turm.js hält ihn fest): Es gibt genau einen Kampf, nach dem Sieg
// bleibt der Saal leer, nach einer Niederlage sitzt genau einer wieder da. Und aus einem Spielstand, in dem schon zwei im Saal sitzen, wird auch nur ein Kampf.
// (Nutzer, 27.12.2026: „Wenn man zeitgleich in einen Bosskampf gezogen wird, hat man 2 mal den Bosskampf, und die Bosse respawnen unendlich.“)
import { system, world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, fightOf, fights, summonBoss, withArea } from "../boss/core/index.js";
import { hurt } from "../core/combat.js";
import { steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const ELEMENT = "fire", ID = `kingdomsatwar:${ELEMENT}_mage`, HOME = { x: 2600.5, y: 151, z: 2600.5 };

probe("Turm zu zweit", async ({ ok, equal, player, dimension, wait }) => {
  if (!world.structureManager.get(`kaw:arena/arcane_sphere_${ELEMENT}_0`)) return console.warn("[KAW] PROBE Turm zu zweit übersprungen: Die Bühnen fehlen im Paket");
  const pair = [(await player({ name: "Anna" })).me, (await player({ name: "Bert" })).me], bodies = pair.map(steel);
  const floor = { x: Math.floor(HOME.x), y: HOME.y - 1, z: Math.floor(HOME.z) }, fill = block => dimension.runCommand(`fill ${floor.x - 15} ${floor.y} ${floor.z - 15} ${floor.x + 15} ${floor.y} ${floor.z + 15} ${block}`);
  const sitting = () => dimension.getEntities({ type: ID, location: HOME, maxDistance: 24 });
  /** Beide stehen am Rand (sie allein halten die Gegend geladen), dann treten sie zugleich vor ihn hin. */
  const edge = () => pair.forEach((me, i) => me.teleport({ x: HOME.x + 14, y: HOME.y, z: HOME.z + 2 * i }));
  const step = () => pair.forEach((me, i) => me.teleport({ x: HOME.x + 4 - 8 * i, y: HOME.y, z: HOME.z + 3 }));
  const seat = (dx = 0) => summonBoss(ID, dimension, { ...HOME, x: HOME.x + dx }, { home: { ...HOME, x: HOME.x + dx }, yaw: 0, awaken: false });
  /** Tritt ein und sieht zu: { most: so viele Kämpfe zugleich, bosses: so viele Erzmagier in der Sphäre, gone: nach so vielen Ticks war der Turm entladen } */
  const enter = async () => {
    step();
    let most = 0, bosses = 0, left, gone;
    for (let t = 0; t < 400; t++) {
      await wait(1);
      most = Math.max(most, fights().length);
      bosses = Math.max(bosses, allBosses().filter(b => b.id === ID && arenaWorld(b.dimension)).length);
      if (left === undefined && pair.every(me => arenaWorld(me.dimension))) left = t;
      if (left !== undefined && gone === undefined && !loaded()) gone = t - left;
      if (left !== undefined && t > left + 120) break;
    }
    return { most, bosses, gone };
  };
  const loaded = () => {
    try {
      return !!dimension.getBlock(floor);
    } catch {
      return false;
    }
  };
  const win = async () => {
    const boss = bossIn(fightOf(pair[0]) ?? {});
    for (let i = 0; i < 60 && boss && !boss.fighting; i++) await wait(5);
    for (let i = 0; i < 30 && boss?.valid && boss.state !== "dying"; i++) {
      hurt(boss.entity, 1e5, pair[0]);
      await wait(12);
    }
    for (let i = 0; i < 160 && pair.some(me => fightOf(me)); i++) await wait(5);
  };
  try {
    pair.forEach((me, i) => me.teleport({ x: HOME.x + 14, y: HOME.y + 1, z: HOME.z + 2 * i }));
    await withArea(dimension, HOME, 24, async () => fill("stone"));
    edge();
    await wait(60);
    seat();
    await wait(20);
    equal(sitting().length, 1, "vorher sitzt einer im Saal");

    const first = await enter();
    console.warn(`[KAW] Turm zu zweit: Der leere Turm war nach ${first.gone ?? "über 120"} Ticks entladen`);
    equal([first.most, first.bosses], [1, 1], "Kämpfe und Erzmagier, wenn beide zugleich eintreten");
    equal(new Set(pair.map(me => fightOf(me)?.id)).size, 1, "beide im selben Kampf");
    bodies.forEach(body => body.heal());
    await win();
    ok(pair.every(me => me.dimension.id === dimension.id && !fightOf(me)), `nach dem Sieg nicht daheim (${pair.map(me => me.dimension.id)})`);
    let again = 0;
    for (let t = 0; t < 240; t += 4) {
      await wait(4);
      again = Math.max(again, fights().length);
    }
    equal([again, sitting().length], [0, 0], "zwölf Sekunden nach dem Sieg: neue Kämpfe, Erzmagier im Saal");

    // sie unterliegen: Er sitzt wieder da, und zwar einer
    edge();
    await wait(20);
    seat();
    await wait(20);
    const second = await enter();
    equal([second.most, second.bosses], [1, 1], "zweiter Kampf");
    const fight = fightOf(pair[0]);
    // (niemand steht mehr: verloren; ein Probenspieler, der die Welt in eine Gegend hinein wechselt, die nicht geladen ist, lädt danach um sich herum nichts mehr)
    const away = { x: 0.5, y: 140, z: 0.5 };
    await withArea(dimension, away, 24, async () => {
      pair.forEach(me => me.teleport(away, { dimension }));
      await wait(20);
    });
    for (let i = 0; i < 160 && fights().includes(fight); i++) await wait(5);
    for (let i = 0; i < 60 && fights().length; i++) await wait(5);
    await wait(100);
    await withArea(dimension, HOME, 24, async () => {
      edge();
      await wait(20);
    });
    await wait(80);
    equal(sitting().length, 1, "nach einer Niederlage sitzt genau einer im Saal");

    // ein alter Spielstand: Zwei sitzen da
    seat(0.6);
    await wait(10);
    equal(sitting().length, 2, "zwei im Saal (wie bis 1.0.8 möglich)");
    const third = await enter();
    equal([third.most, third.bosses], [1, 1], "aus zweien im Saal wird ein Kampf");
    await win();
    await wait(120);
    equal([fights().length, sitting().length], [0, 0], "und danach ist Ruhe");
  } finally {
    for (const boss of allBosses()) if (boss.id === ID) boss.leave();
    edge();
    await system.waitTicks(20);
    fill("air");
  }
}, { seconds: 240 });
