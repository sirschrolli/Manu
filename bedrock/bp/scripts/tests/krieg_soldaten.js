// Das Heer mit einem echten Spieler: ausheben, folgen, Befehle mit dem Stab, Pfeile gegen Rüstung, zwölf gegen zwölf. (Lager, Ausbildung und Söldner: krieg_lager.js)
import { ItemStack, system, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { shoot } from "../war/blows.js";
import { fullLife, life, load, stats } from "../war/fighter.js";
import { steps } from "../war/march.js";
import { dismiss, raise } from "../war/army/men.js";
import { setTarget } from "../war/army/brain.js";
import { FOLLOW, HOLD, PATROL, TYPE_IDS, TYPES, hirePrice, rankCost } from "../war/army/types.js";
import { levelFor, total } from "../war/army/veterancy.js";
import { menOf } from "../war/army/roster.js";
import { layout } from "../war/army/formation.js";

const say = (...x) => console.warn(`[KAW] Heer: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const far = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

probe("Heer: Regeln", async ({ ok, equal }) => {
  equal([total(5), total(10), total(20)], [270, 1305, 5610], "Stufen wie in Java");
  equal([levelFor(0), levelFor(269), levelFor(270), levelFor(99999)], [1, 4, 5, 20], "Stufe aus Erfahrung");
  equal(hirePrice("swordsman", 0, 1), 45, "Sold Schwertkämpfer");
  equal(hirePrice("knight", 0, 1), 180, "Sold Ritter (2 Gold 2 Silber)");
  equal(rankCost("knight", 1).coins, 126, "Elite kostet den ganzen Sold");
  equal(rankCost("knight", 4), undefined, "Legende ist der höchste Rang");
  ok(TYPE_IDS.length === 11 && TYPE_IDS.every(id => TYPES[id].health > 20), "elf Arten");
  equal(layout("ring", 8).length, 8, "Kreis");
});

probe("Heer: Befehle", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const spot = (x, z) => ({ x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 });
  const men = ["swordsman", "knight", "archer", "spearman", "shieldbearer", "field_surgeon"].map((type, i) => raise(me, type, dimension, spot(-3 + i, 4)));
  await wait(20);
  equal(menOf(me.id).length, 6, "sechs in der Stammrolle");
  ok(men.every(f => f.entity.isValid && f.entity.nameTag), "sechs Körper mit Namen");
  const equippable = me.getComponent("minecraft:equippable");
  equippable.setEquipment("Mainhand", new ItemStack("kingdomsatwar:command_baton"));
  // folgen: ans andere Ende laufen
  await act("goto", spot(-13, -13), 1);
  await wait(130);
  const follow = men.map(f => far(f.entity.location, me.location));
  ok(Math.max(...follow) < 9, `Gefolge zu weit weg: ${follow.map(n => n.toFixed(1))}`);
  // auf den Boden zeigen: Stellung halten
  await act("lookAt", { x: at.x - 4.5, y: at.y - 0.1, z: at.z - 6.5 });
  await wait(4);
  await act("use", equippable ? me.selectedSlotIndex : 0);
  await wait(100);
  const posts = men.map(f => (f.me.p ? far(f.entity.location, { x: f.me.p[0] + 0.5, z: f.me.p[2] + 0.5 }) : 99));
  ok(men.every(f => f.me.m === HOLD), `Stellung halten: ${men.map(f => f.me.m)}`);
  ok(Math.max(...posts) < 1.2, `nicht auf dem Posten: ${posts.map(n => n.toFixed(1))}`);
  // in den Himmel: folgen
  await act("lookAt", { x: me.location.x, y: at.y + 40, z: me.location.z + 3 });
  await wait(12);
  await act("use", me.selectedSlotIndex);
  await wait(6);
  ok(men.every(f => f.me.m === FOLLOW), `folgen: ${men.map(f => f.me.m)}`);
  // geduckt auf den Boden: Streife
  await act("sneak", true);
  await act("lookAt", { x: at.x - 6.5, y: at.y - 0.1, z: at.z - 8.5 });
  await wait(12);
  await act("use", me.selectedSlotIndex);
  await wait(6);
  await act("sneak", false);
  ok(men.every(f => f.me.m === PATROL), `Streife: ${men.map(f => f.me.m)}`);
  // auf einen Gegner: Angriff
  const foe = dimension.spawnEntity("minecraft:iron_golem", spot(2, -10));
  await wait(12);
  const { center } = foe.getAABB();
  await act("lookAt", center);
  await wait(4);
  await act("use", me.selectedSlotIndex);
  await wait(6);
  ok(men.filter(f => f.target?.id === foe.id).length >= 5, `Angriff: ${men.map(f => !!f.target)}`);
  foe.remove();
  // einen Soldaten antippen: Fenster
  equippable.setEquipment("Mainhand", undefined);
  answers(me, ["kaw.war.order.hold"]);
  men[0].entity.teleport({ x: me.location.x + 1.5, y: me.location.y, z: me.location.z });
  await wait(12);
  await act("interactEntity", men[0].entity.id);
  await wait(8);
  equal(men[0].me.m, HOLD, "Befehl aus dem Fenster");
  // eine Waffe geben
  equippable.setEquipment("Mainhand", new ItemStack("minecraft:diamond_sword"));
  const before = stats(men[0]).attack;
  await wait(8);
  await act("interactEntity", men[0].entity.id);
  await wait(8);
  equal(men[0].me.w?.id, "minecraft:diamond_sword", "nimmt das Schwert");
  equal(stats(men[0]).attack, before + 1, "schlägt damit härter zu");
  ok(!equippable.getEquipment("Mainhand"), "das Schwert ist aus der Hand");
  for (const f of men) if (f.entity.isValid) f.entity.remove();
  menOf(me.id).forEach(dismiss);
}, { seconds: 50 });

probe("Heer: Pfeile und Rüstung", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 3.5 } }), { me: rival } = await player({ at: { x: at.x + 6.5, y: at.y, z: at.z + 6.5 } });
  const archer = raise(rival, "archer", dimension, { x: at.x + 0.5, y: at.y, z: at.z + 4.5 }), life = () => me.getComponent("minecraft:health");
  // ein Pfeil mit acht Punkten, auf „schwer“ anderthalbmal so viel – weniger, was Rüstung und Widerstand abhalten
  const hit = async () => {
    life().resetToMaxValue();
    await wait(12);
    const full = life().currentValue;
    for (let i = 0; i < 6 && life().currentValue >= full; i++) {
      shoot(archer, me, { amount: 8, speed: 2.5, spread: 0 });
      await wait(10);
    }
    return full - life().currentValue;
  };
  const bare = await hit(), worn = me.getComponent("minecraft:equippable");
  for (const [slot, name] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) worn.setEquipment(slot, new ItemStack(`minecraft:iron_${name}`));
  const clad = await hit();
  me.addEffect("resistance", 400, { amplifier: 1, showParticles: false });
  const warded = await hit();
  console.warn(`[KAW] Heer: Pfeil ${bare.toFixed(1)}, in Eisen ${clad.toFixed(1)}, mit Widerstand ${warded.toFixed(1)}`);
  ok(bare > 6 && bare < 13 && clad < bare * 0.7 && clad > 1 && warded < clad * 0.75, `Pfeile: ${bare} ${clad} ${warded}`);
  for (const one of menOf(rival.id)) dismiss(one);
}, { seconds: 40 });

probe("Heer: Zwölf gegen zwölf", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 6, z: at.z - 13.5 } });
  const { me: other } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 13.5 } });
  const kinds = ["knight", "shieldbearer", "swordsman", "swordsman", "spearman", "spearman", "man_at_arms", "archer", "archer", "crossbowman", "captain", "field_surgeon"];
  const team = (lord, z) => kinds.map((type, i) => raise(lord, type, dimension, { x: at.x - 9 + i * 1.6, y: at.y, z: at.z + z }));
  world.gameRules.pvp = true;
  const a = team(me, -9), b = team(other, 9);
  await wait(20);
  Object.assign(load, { ticks: 0, ms: 0, most: 0 });
  [[a, b], [b, a]].forEach(([x, y]) => x.forEach((f, i) => setTarget(f, y[i].entity)));
  const start = system.currentTick, clock = Date.now();
  let left = [12, 12];
  while (system.currentTick - start < 900 && left[0] && left[1]) {
    await wait(20);
    left = [a, b].map(team => team.filter(f => f.entity.isValid).length);
  }
  const ticks = system.currentTick - start;
  say(`12 gegen 12: ${ticks} Ticks (${(ticks / 20).toFixed(0)} s), übrig ${left}, Denken ${(load.ms / load.ticks).toFixed(3)} ms je Tick (höchstens ${load.most}), Wirkliche Zeit ${Date.now() - clock} ms, Schritte ${JSON.stringify(steps)}`);
  say("Erfahrung", [...a, ...b].filter(f => f.entity.isValid).map(f => `${f.me.t} ${f.me.x} L${Math.round(life(f))}/${Math.round(fullLife(f))}`));
  ok(left[0] === 0 || left[1] === 0 || left[0] + left[1] < 14, `die Schlacht kommt nicht voran: ${left}`);
  ok([...a, ...b].some(f => f.me.x > 20), "niemand hat etwas gelernt");
  ok(load.ms / load.ticks < 1.5, `Denken kostet ${(load.ms / load.ticks).toFixed(2)} ms je Tick`);
  for (const lord of [me, other]) menOf(lord.id).forEach(dismiss);
}, { seconds: 60 });
