// Leistung alles Lebendigen, Teil 1: zehn Gegner, eine Schlacht und jeder große Boss, je drei Spieler auf einem schwachen Server (ein Realm).
//   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_kampf … 1500
import { allBosses } from "../../boss/core/index.js";
import { raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { stage, steel } from "../lib/boss.js";
import { measure, phase, quiet } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

const BOSSES = ["fire_dragon_boss", "ice_dragon_boss", "lightning_dragon_boss", "nature_dragon_boss", "earth_dragon_boss", "water_dragon_boss", "shadow_dragon_boss", "world_eater", "schrolli", "kraken", "asteria",
  "miss_mystik", "anni_troll", "shattered_king", "noctua", "moth_queen", "glutschmied", "reef_colossus", "malleus", "wild_huntsman", "fire_mage", "nature_mage", "hour_warden", "quetzara", "star_weaver", "dungeon_master", "necromancer"];

probe("Lebendig: Kampf", async ({ ok, player, dimension, wait }) => {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place, people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Held${i + 1}`, at: { x: at.x + 6 * Math.cos(i * 2.1), y: at.y, z: at.z + 6 * Math.sin(i * 2.1) } })).me);
  const bodies = people.map(steel), back = () => people.forEach((me, i) => {
    bodies[i].heal();
    if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 28 || Math.abs(me.location.y - at.y) > 14) me.teleport({ x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) });
  });
  back();
  await wait(60);
  await measure("leer (drei Spieler)", { wait, profile: 6 });
  // zehn Gegner
  const foes = [], fill = kinds => {
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || foes[i].getComponent("minecraft:health")?.currentValue <= 0) foes.splice(i, 1);
    while (foes.length < 10) foes.push(dimension.spawnEntity(kinds[foes.length % kinds.length], { x: at.x + 12 * Math.cos(foes.length), y: at.y, z: at.z + 12 * Math.sin(foes.length) }));
  };
  const gone = () => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  for (const [name, kinds] of [["zehn Zombies", ["minecraft:zombie"]], ["zehn Räuber", ["kingdomsatwar:bandit", "kingdomsatwar:bandit", "kingdomsatwar:bandit_archer"]]]) {
    foes.length = 0;
    await measure(name, { wait, each: s => (back(), s % 3 === 0 && fill(kinds)) });
    gone();
    await wait(20);
  }
  // zehn Soldaten gegen zehn Räuber
  foes.length = 0;
  ["knight", "swordsman", "swordsman", "spearman", "lancer", "man_at_arms", "shieldbearer", "archer", "archer", "crossbowman"].forEach((type, i) => raise(people[0], type, dimension, { x: at.x - 7 + i * 1.5, y: at.y, z: at.z + 6 }, { rank: 2 }));
  await measure("Schlacht (zehn Soldaten, zehn Räuber)", { wait, each: s => (back(), s % 3 === 0 && fill(["kingdomsatwar:bandit", "kingdomsatwar:bandit", "kingdomsatwar:bandit_archer"])) });
  console.warn(`[KAW] am Ende stehen ${menOf(people[0].id).length} Soldaten`);
  gone();
  await wait(20);
  for (const name of BOSSES) {
    let e;
    try {
      e = dimension.spawnEntity(`kingdomsatwar:${name}`, at);
    } catch (error) {
      console.warn(`[KAW] ${name}: ${error}`);
      continue;
    }
    await wait(5);
    const boss = allBosses().find(b => b.entity.id === e.id);
    if (!boss) {
      e.isValid && e.remove();
      continue;
    }
    if (boss.state === "sleep") boss.awaken();
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    boss.phase = 3;                                            // so viel wie möglich
    await measure(`Boss ${name}`, { wait, seconds: 12, counting: 4, profile: 6, each: back });
    ok(boss.valid, `${name}: verschwand`);
    if (boss.valid) boss.leave();
    gone();
    await wait(30);
  }
  phase("Ende");
  place.clean();
}, { seconds: 1700 });
