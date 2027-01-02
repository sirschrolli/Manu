// Leistung alles Lebendigen, Teil 4: eine Feldschlacht zwanzig gegen zwanzig (mehr Kämpfer stehen in einer Gegend nie) und eine Belagerung mit allen
// Geräten, je drei Spieler auf einem schwachen Server.
//   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_belagerung … 500
import { ItemStack } from "@minecraft/server";
import { raise } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { load } from "../../war/fighter.js";
import { command, man, soldiersOn } from "../../war/siege/crew.js";
import { engineOf, loadFrom } from "../../war/siege/engine.js";
import { setUp } from "../../war/siege/kits.js";
import { SIEGE } from "../../war/siege/types.js";
import { stage, steel } from "../lib/boss.js";
import { measure, phase, quiet } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

const LINE = ["knight", "shieldbearer", "swordsman", "spearman", "man_at_arms", "archer", "archer", "crossbowman", "captain", "lancer"];
const CREW = ["engineer", "engineer", "engineer", "engineer", "swordsman", "swordsman", "swordsman", "knight", "archer", "archer", "crossbowman", "shieldbearer", "spearman", "man_at_arms", "lancer", "captain"];

probe("Lebendig: Belagerung", async ({ ok, player, dimension, wait }) => {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place, people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Feldherr${i + 1}`, at: { x: at.x - 6 + 6 * i, y: at.y, z: at.z - 22 } })).me);
  const bodies = people.map(steel), [me] = people, back = () => bodies.forEach(body => body.heal());
  const gone = () => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  const thinking = name => {
    console.warn(`[KAW] MESSUNG ${name}, Denken aller Kämpfer: ${(load.ms / Math.max(1, load.ticks)).toFixed(3)} ms je Tick, höchstens ${load.most} ms, ${(load.thinks / Math.max(1, load.ticks)).toFixed(1)} Köpfe je Tick`);
  };
  const fresh = () => Object.assign(load, { ticks: 0, ms: 0, most: 0, thinks: 0 });
  back();
  await wait(60);

  await measure("leer (drei Spieler)", { wait, profile: 0 });
  const foes = [], tidy = () => {
    for (let i = foes.length - 1; i >= 0; i--) if (!foes[i].isValid || foes[i].getComponent("minecraft:health")?.currentValue <= 0) foes.splice(i, 1);
  };
  const muster = (kinds, n, z) => {
    for (let i = menOf(me.id).length; i < n; i++) raise(me, kinds[i % kinds.length], dimension, { x: at.x - 15 + (i % 10) * 3, y: at.y, z: at.z + z - (i > 9 ? 3 : 0) }, { rank: 2 });
  };
  muster(LINE, 20, -9);
  await wait(40);
  await measure("zwanzig Soldaten in Ruhe", { wait, counting: 0, profile: 0 });
  const clash = () => {
    tidy();
    muster(LINE, 20, -9);
    while (foes.length < 20) foes.push(dimension.spawnEntity(foes.length % 3 ? "kingdomsatwar:bandit" : "kingdomsatwar:bandit_archer", { x: at.x - 15 + (foes.length % 10) * 3, y: at.y, z: at.z + 8 + (foes.length > 9 ? 3 : 0) }));
  };
  fresh();
  await measure("Feldschlacht (zwanzig Soldaten, zwanzig Räuber)", { wait, each: s => (back(), s % 3 === 0 && clash()) });
  thinking("Feldschlacht");
  gone();
  foes.length = 0;
  await wait(20);

  // eine Mauer mit Tor, dahinter und davor vierzehn Räuber, vor ihr sieben Geräte mit sechzehn Mann
  const wall = () => {
    dimension.runCommand(`fill ${at.x - 18} ${at.y} ${at.z + 12} ${at.x + 18} ${at.y + 8} ${at.z + 14} stone_bricks`);
    dimension.runCommand(`fill ${at.x - 2} ${at.y} ${at.z + 12} ${at.x + 2} ${at.y + 3} ${at.z + 14} oak_planks`);
  };
  wall();
  const engines = [["catapult", -14, -20], ["catapult", -7, -20], ["trebuchet", 8, -22], ["ballista", 14, -18], ["ballista", 18, -18], ["battering_ram", 0, -4], ["siege_tower", -10, -2]]
    .map(([kind, x, z]) => setUp(dimension, { x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 }, SIEGE[kind], { owner: me.id }));
  await wait(20);
  const pack = me.getComponent("minecraft:inventory").container;
  const supply = () => {
    pack.setItem(20, new ItemStack("kingdomsatwar:siege_stone", 32));
    pack.setItem(21, new ItemStack("kingdomsatwar:ballista_bolt", 32));
    for (const e of engines) {
      const g = engineOf(e);
      if (g?.type.ammo) loadFrom(g, me, 5);
    }
  };
  const tide = s => {
    back();
    if (s % 3) return;
    tidy();
    while (foes.length < 14) foes.push(dimension.spawnEntity(foes.length % 3 ? "kingdomsatwar:bandit" : "kingdomsatwar:bandit_archer", { x: at.x - 14 + foes.length * 2, y: at.y, z: at.z + (foes.length % 2 ? 9 : 18) }));
    for (let i = menOf(me.id).length; i < 16; i++) raise(me, CREW[i], dimension, { x: at.x - 14 + i * 2, y: at.y, z: at.z - 12 }, { rank: 2 });
    supply();
    engines.forEach((e, i) => {
      const g = engineOf(e);
      if (!g) return;
      if (!soldiersOn(g).length) man(me, g);
      else command(me, g, { at: { x: at.x + (i === 5 ? 0.5 : -14 + i * 5), y: at.y + 2, z: at.z + 12 } });
    });
    if (s % 12 === 9) wall();
  };
  for (let s = 0; s < 9; s++) {
    tide(s);
    await wait(20);
  }
  fresh();
  await measure("Belagerung (sieben Geräte, sechzehn Mann, vierzehn Räuber)", { wait, each: tide });
  thinking("Belagerung");
  console.warn(`[KAW] am Ende: ${menOf(me.id).length} Mann, bemannt ${engines.filter(e => e.isValid && soldiersOn(engineOf(e)).length).length} von ${engines.length} Geräten`);
  ok(engines.some(e => e.isValid && soldiersOn(engineOf(e)).length), "kein Gerät war bemannt");
  gone();
  phase("Ende");
  place.clean();
}, { seconds: 560 });
