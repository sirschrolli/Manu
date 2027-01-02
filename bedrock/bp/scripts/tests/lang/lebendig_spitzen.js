// Leistung alles Lebendigen, Teil 4: die Augenblicke, in denen viel auf einmal geschieht – ein Boss erscheint, erwacht, gerät in Zorn, fällt; zwanzig Räuber
// auf einen Schlag; ein Stein trifft die Mauer. Gemessen wird der längste Tick danach und jeder Schritt der Skripte ab drei Millisekunden.
//   BETA=1 TESTS=lebendig_spitzen … 1200
import { allBosses } from "../../boss/core/index.js";
import { trail } from "../../core/time.js";
import { raise } from "../../war/army/men.js";
import { stage, steel } from "../lib/boss.js";
import { peak, quiet } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

const BOSSES = ["fire_dragon_boss", "ice_dragon_boss", "earth_dragon_boss", "water_dragon_boss", "shadow_dragon_boss", "world_eater", "schrolli", "kraken", "asteria", "miss_mystik", "anni_troll", "shattered_king", "moth_queen", "glutschmied", "reef_colossus",
  "wild_huntsman", "fire_mage", "nature_mage", "hour_warden", "quetzara", "star_weaver", "dungeon_master", "sea_witch", "robber_knight"];

probe("Lebendig: Spitzen", async ({ ok, player, dimension, wait }) => {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place, people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Held${i + 1}`, at: { x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) } })).me);
  const bodies = people.map(steel), back = () => people.forEach((me, i) => {
    bodies[i].heal();
    if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 28 || Math.abs(me.location.y - at.y) > 14) me.teleport({ x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) });
  });
  const gone = () => dimension.getEntities({ location: at, maxDistance: 90, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  await wait(100);
  await peak("nichts", wait, 60, () => {});
  await peak("zwanzig Räuber erscheinen", wait, 60, () => {
    for (let i = 0; i < 20; i++) dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x + 14 * Math.cos(i), y: at.y, z: at.z + 14 * Math.sin(i) });
  });
  await peak("zwanzig Räuber fallen", wait, 60, () => dimension.getEntities({ type: "kingdomsatwar:bandit" }).forEach(e => e.applyDamage(500, { cause: "entityAttack", damagingEntity: people[0] })));
  gone();
  await peak("zehn Soldaten treten an", wait, 60, () => {
    for (let i = 0; i < 10; i++) raise(people[0], ["knight", "archer", "swordsman", "lancer", "captain"][i % 5], dimension, { x: at.x - 7 + i * 1.5, y: at.y, z: at.z + 6 }, { rank: 2 });
  });
  gone();
  await wait(20);
  for (const name of BOSSES) {
    let boss;
    await peak(`${name} erscheint`, wait, 20, () => {
      const e = dimension.spawnEntity(`kingdomsatwar:${name}`, at);
      return () => (boss = allBosses().find(b => b.entity.id === e.id));
    });
    if (!boss?.valid) continue;
    await peak(`${name} erwacht`, wait, 50, () => boss.state === "sleep" && boss.awaken());
    for (let i = 0; i < 60 && !boss.fighting && boss.valid; i++) await wait(5);
    back();
    await peak(`${name} kämpft`, wait, 160, () => {});
    back();
    await peak(`${name} in Zorn`, wait, 80, () => boss.valid && boss.health.setCurrentValue(boss.health.effectiveMax * 0.28));
    back();
    if (boss.valid) boss.transition = 0;
    await peak(`${name} fällt`, wait, 200, () => boss.valid && boss.entity.applyDamage(1e6, { cause: "entityAttack", damagingEntity: people[0] }));
    if (boss.valid) boss.leave();
    gone();
    back();
    await wait(30);
  }
  ok(!trail.say, "gemessen");
  place.clean();
}, { seconds: 1500 });
