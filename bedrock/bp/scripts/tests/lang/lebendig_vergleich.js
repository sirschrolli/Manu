// Vorher und nachher auf demselben Rechner: dieselben Lagen, jede Fassung für sich (Ordner „reihe“, siehe tools/bds.sh). Drei Spieler: ein leerer Platz, ein Dorf im
// Winter am Tag, am Morgen (alle gehen zugleich zur Arbeit) und nachts, eine Burg, eine Belagerung, zehn Räuber gegen drei Magier, wie ein Boss erwacht und kämpft,
// eine Gruft voller Fallen und eine Nacht im Freien mit allem, was von selbst auftaucht.
//   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_vergleich … 900
import { ItemStack, world } from "@minecraft/server";
import { allBosses } from "../../boss/core/index.js";
import { travel, sendHome } from "../../dungeon/passage.js";
import { create, forget } from "../../dungeon/record.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { DungeonTheme } from "../../dungeon/theme.js";
import { waiting } from "../../dungeon/work.js";
import { castSpell, ORDER } from "../../magic/spells.js";
import { withLoaded } from "../../world/load.js";
import { raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { command, man, soldiersOn } from "../../war/siege/crew.js";
import { engineOf, loadFrom } from "../../war/siege/engine.js";
import { setUp } from "../../war/siege/kits.js";
import { SIEGE } from "../../war/siege/types.js";
import { stage, steel } from "../lib/boss.js";
import { until } from "../lib/dungeon.js";
import { measure, phase, quiet, resting } from "../lib/messung.js";
import { gather, stay } from "../lib/ortschaft.js";
import { probe } from "../lib/probe.js";

const CREW = ["engineer", "engineer", "engineer", "swordsman", "swordsman", "knight", "archer", "archer", "crossbowman", "shieldbearer", "spearman", "lancer"], WINTER = 24000 * 30;
const plain = { counting: 0, profile: 0 };

probe("Lebendig: Vergleich", async ({ ok, player, dimension, at: home, wait }) => {
  const people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Gast${i + 1}`, mode: "Creative" })).me);
  world.setAbsoluteTime(WINTER + 3000);
  await wait(100);
  console.warn(`[KAW] Bauhof ruht nach ${await resting(wait, 2400)} s`);
  await measure("leer", { wait, seconds: 20, ...plain });

  const village = await stay("village_timber", people, wait, async () => {
    await measure("Dorf am Tag", { wait, seconds: 25, counting: 5, profile: 0 });
    world.setAbsoluteTime(WINTER + 24000 + 18500);
    await wait(300);
    await measure("Dorf nachts", { wait, seconds: 15, ...plain });
    world.setAbsoluteTime(WINTER + 48000 + 900);
    await measure("Dorf am Morgen", { wait, seconds: 30, ...plain });
  });
  ok(village, "kein Dorf");
  const castle = await stay("realm_castle", people, wait, () => measure("Burg am Tag", { wait, seconds: 20, counting: 5, profile: 0 }));
  ok(castle, "keine Burg");

  // Belagerung und Boss auf einem Platz in der Luft, wo längst alles steht
  quiet(0, 400);
  for (const me of people) me.teleport({ x: 0.5, y: 236, z: 400.5 });
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place, bodies = people.map(steel), [me] = people;
  people.forEach((one, i) => (one.setGameMode("Survival"), one.teleport({ x: at.x - 6 + 6 * i, y: at.y, z: at.z - 22 })));
  console.warn(`[KAW] Bauhof ruht nach ${await resting(wait, 2400)} s`);
  const back = () => bodies.forEach(body => body.heal()), gone = () => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  dimension.runCommand(`fill ${at.x - 18.5} ${at.y} ${at.z + 11.5} ${at.x + 17.5} ${at.y + 8} ${at.z + 13.5} stone_bricks`);
  const engines = [["catapult", -14, -20], ["trebuchet", 8, -22], ["ballista", 14, -18], ["battering_ram", 0, -4]].map(([kind, x, z]) => setUp(dimension, { x: at.x + x, y: at.y, z: at.z + z }, SIEGE[kind], { owner: me.id }));
  const pack = me.getComponent("minecraft:inventory").container, foes = [];
  const tide = s => {
    back();
    if (s % 3) return;
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || foes[i].getComponent("minecraft:health")?.currentValue <= 0) foes.splice(i, 1);
    while (foes.length < 14) foes.push(dimension.spawnEntity(foes.length % 3 ? "kingdomsatwar:bandit" : "kingdomsatwar:bandit_archer", { x: at.x - 14 + foes.length * 2, y: at.y, z: at.z + 8 }));
    for (let i = menOf(me.id).length; i < 12; i++) raise(me, CREW[i], dimension, { x: at.x - 14 + i * 2, y: at.y, z: at.z - 12 }, { rank: 2 });
    pack.setItem(20, new ItemStack("kingdomsatwar:siege_stone", 32));
    pack.setItem(21, new ItemStack("kingdomsatwar:ballista_bolt", 32));
    engines.forEach((e, i) => {
      const g = engineOf(e);
      if (!g) return;
      if (g.type.ammo) loadFrom(g, me, 5);
      if (!soldiersOn(g).length) man(me, g);
      else command(me, g, { at: { x: at.x - 12 + i * 7, y: at.y + 2, z: at.z + 12 } });
    });
  };
  for (let s = 0; s < 8; s++) tide(s), await wait(20);
  await measure("Belagerung", { wait, seconds: 20, each: tide, ...plain });
  gone();
  await wait(20);

  // zehn Räuber, und jeder Spieler zaubert jede Sekunde etwas anderes
  foes.length = 0;
  await measure("Räuber gegen Magier", { wait, seconds: 20, counting: 6, profile: 0, each: s => {
    back();
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || foes[i].getComponent("minecraft:health")?.currentValue <= 0) foes.splice(i, 1);
    while (foes.length < 10) foes.push(dimension.spawnEntity(foes.length % 3 ? "kingdomsatwar:bandit" : "kingdomsatwar:bandit_archer", { x: at.x - 10 + foes.length * 2, y: at.y, z: at.z - 8 }));
    people.forEach((one, i) => {
      one.lookAtEntity?.(foes[(s + i) % 10]);
      castSpell(one, ORDER[(s + i) % ORDER.length], 3);
    });
  } });
  gone();
  await wait(20);

  const e = dimension.spawnEntity("kingdomsatwar:lightning_dragon_boss", at), circle = () => {
    back();
    people.forEach((one, i) => Math.hypot(one.location.x - at.x, one.location.z - at.z) > 26 && one.teleport({ x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) }));
  };
  circle();
  await wait(5);
  const boss = allBosses().find(b => b.entity.id === e.id);
  if (ok(boss, "kein Boss")) {
    if (boss.state === "sleep") boss.awaken();
    await measure("Blitzdrache erwacht", { wait, seconds: 8, each: back, ...plain });
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    boss.phase = 3;
    await measure("Blitzdrache kämpft", { wait, seconds: 20, counting: 10, profile: 0, each: circle });
    if (boss.valid) boss.leave();
  }
  gone();

  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.CAT_EYES], stage: 0 });
  await Promise.all(people.map(one => travel(one, dungeon, { d: dimension.id, ...home, yaw: 0 })));
  await until(() => !waiting(), 900);
  await measure("Gruft", { wait, seconds: 20, counting: 6, profile: 0, each: back, dimensions: [dungeon.dimension.id] });
  for (const one of people) sendHome(one, dungeon);
  await until(() => people.every(one => one.dimension.id === dimension.id), 300);
  forget(dungeon);
  place.clean();

  const spot = { x: 700, z: 700 };
  await withLoaded(dimension, { x0: spot.x - 72, z0: spot.z - 72, x1: spot.x + 72, z1: spot.z + 72 }, async () => {
    quiet(spot.x, spot.z);
    dimension.runCommand("gamerule domobspawning true");
    world.setAbsoluteTime(WINTER + 72000 + 14500);
    gather(people, spot.x, 100, spot.z);
    console.warn(`[KAW] Bauhof ruht nach ${await resting(wait, 2400)} s`);
    await wait(600);
    await measure("Nacht im Freien", { wait, seconds: 20, counting: 5, profile: 0, each: back });
    dimension.runCommand("gamerule domobspawning false");
  }, "town_probe");
  phase("Ende");
}, { seconds: 1100 });
