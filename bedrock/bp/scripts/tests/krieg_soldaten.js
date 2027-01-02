// Das Heer mit einem echten Spieler: ausheben, folgen, Befehle mit dem Stab, Pfeile gegen Rüstung, zwölf gegen zwölf. (Lager, Ausbildung und Söldner: krieg_lager.js)
import { EnchantmentType, ItemStack, system, world } from "@minecraft/server";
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
import { gearOf, gearStack, handFor } from "../war/army/gear.js";
import { shotOf } from "../war/army/edge.js";
import { blade, spearBonus, strike as strikeWith } from "../war/fight.js";
import { ATTACK } from "../data/war.js";
import { setGrade } from "../craft/smith.js";
import { inscribe } from "../craft/runes.js";
import { enchant } from "../craft/enchant.js";
import { pack } from "../items/stack.js";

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
  // was sie in die Hand nehmen: Schwerter, Äxte, Speere und den Streitkolben – Schützen nur ihren Bogen, Ritter und Schildträger jeden Schild
  const takes = (type, id) => handFor(type, new ItemStack(id.includes(":") ? id : `kingdomsatwar:${id}`));
  const arms = ["abyssite_greatsword", "soul_scythe", "tide_anchor", "wind_key", "shepherd_crook", "sea_witch_staff", "keeper_maul", "minute_hand", "flame_whip", "phase_blade", "steel_halberd", "glut_spear", "labrys",
    "minecraft:mace", "minecraft:iron_axe", "minecraft:golden_sword", "minecraft:iron_spear"];
  equal(arms.filter(id => takes("swordsman", id) !== "w"), [], "nimmt jede Waffe");
  equal(["window_sword", "ember_fang", "miner_hammer", "knight_lance", "steel_buckler", "minecraft:trident", "minecraft:iron_pickaxe", "minecraft:bow"].filter(id => takes("swordsman", id)), [], "und nichts anderes");
  equal([takes("knight", "steel_buckler"), takes("shieldbearer", "minecraft:shield"), takes("archer", "rime_bow"), takes("archer", "steel_sword"), takes("crossbowman", "meteor_crossbow")], ["s", "s", "w", undefined, "w"], "Schilde und Bögen");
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
  // einen Soldaten geduckt antippen, irgendetwas in der Hand: Fenster (mit leerer Hand gibt es den nächsten Befehl: krieg_hand.js)
  equippable.setEquipment("Mainhand", new ItemStack("minecraft:torch"));
  me.isSneaking = true;
  answers(me, ["kaw.war.order.hold"]);
  men[0].entity.teleport({ x: me.location.x + 1.5, y: me.location.y, z: me.location.z });
  await wait(12);
  await act("interactEntity", men[0].entity.id);
  await wait(8);
  me.isSneaking = false;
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

probe("Heer: geschmiedete Waffen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), equippable = me.getComponent("minecraft:equippable"), bag = me.getComponent("minecraft:inventory").container;
  const knight = raise(me, "knight", dimension, { x: at.x + 1.5, y: at.y, z: at.z + 0.5 });
  // ein Schwert mit allem, was die Mod kennt: Güte, Rune, eigene und gewöhnliche Verzauberungen, ein Name
  const sword = new ItemStack("kingdomsatwar:steel_sword");
  sword.nameTag = "Morgenrot";
  sword.getComponent("minecraft:enchantable").addEnchantments([{ type: new EnchantmentType("sharpness"), level: 3 }, { type: new EnchantmentType("fire_aspect"), level: 1 }]);
  sword.getComponent("minecraft:durability").damage = 7;
  enchant(inscribe(setGrade(sword, 4), "kenaz"), "lifesteal", 2);
  me.selectedSlotIndex = 0;
  bag.setItem(0, sword);
  await wait(4);
  const keep = ({ own, ...rest }) => JSON.stringify([rest, ["kaw:forge", "kaw:rune", "kaw:ench"].map(key => own?.[key])]), all = keep(pack(bag.getItem(0))), before = stats(knight).attack;
  await act("interactEntity", knight.entity.id);
  await wait(8);
  ok(!bag.getItem(0) && knight.me.w?.name === "Morgenrot", "er nimmt es");
  equal(stats(knight).attack - before, ATTACK["kingdomsatwar:steel_sword"] - ATTACK[TYPES.knight.main] + 2.5, "die Güte schlägt mit");
  // was die Verzauberungen dazugeben: Schärfe III 2,75, gegen Untote die Rune noch einmal 2
  const husk = dimension.spawnEntity("minecraft:husk", { x: at.x + 1.5, y: at.y, z: at.z + 2.5 }), cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 4.5, y: at.y, z: at.z + 4.5 });
  equal([blade.sharpen(knight, cow, 10), blade.sharpen(knight, husk, 10)], [12.75, 14.75], "Schärfe und Rune");
  knight.entity.getComponent("minecraft:health").setCurrentValue(20);
  const life = husk.getComponent("minecraft:health"), full = life.currentValue;
  let hit = false;
  for (let i = 0; i < 10 && !hit; i++) (hit = strikeWith(knight, husk)), await wait(2);
  ok(hit && life.currentValue < full, `er trifft (${full} -> ${husk.isValid && life.currentValue})`);
  ok(!husk.isValid || husk.getComponent("minecraft:onfire"), "der Getroffene brennt");
  ok(knight.entity.getComponent("minecraft:health").currentValue > 20, "und er selbst erholt sich");
  if (husk.isValid) husk.remove();
  cow.remove();
  // zurück kommt genau dieses Schwert
  equippable.setEquipment("Mainhand", new ItemStack("minecraft:torch"));
  me.isSneaking = true;
  answers(me, ["kaw.war.order.gear"]);
  await wait(8);
  await act("interactEntity", knight.entity.id);
  await wait(10);
  me.isSneaking = false;
  const back = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(stack => stack?.typeId === "kingdomsatwar:steel_sword");
  equal(back && keep(pack(back)), all, "zurück kommt genau dieses Schwert");
  // so standen Waffen bis Fassung 1.0.4 in den Spielständen
  equal(pack(gearStack({ id: "minecraft:iron_sword", name: "Alt", ench: { sharpness: 2 }, dmg: 5 })), { id: "minecraft:iron_sword", name: "Alt", damage: 5, magic: [["sharpness", 2]] }, "alte Einträge bleiben lesbar");
  // ein Speerträger mit Schwert sticht nicht mehr
  const spearman = raise(me, "spearman", dimension, { x: at.x - 2.5, y: at.y, z: at.z + 0.5 }), horse = dimension.spawnEntity("minecraft:horse", { x: at.x - 2.5, y: at.y, z: at.z + 3.5 });
  const lance = spearBonus(spearman, horse);
  spearman.me.w = gearOf(new ItemStack("minecraft:iron_sword"));
  equal([lance, spearBonus(spearman, horse)], [1.75, 1], "der Zuschlag gegen Reiter gilt nur mit Speer");
  horse.remove();
  // Bogen: Stärke, Flamme und Schlag; Armbrust: Schnellladen und Durchschuss
  const bow = new ItemStack("minecraft:bow"), crossbow = new ItemStack("minecraft:crossbow"), magic = (stack, list) => (stack.getComponent("minecraft:enchantable").addEnchantments(Object.entries(list).map(([id, level]) => ({ type: new EnchantmentType(id), level }))), gearOf(stack));
  equal(shotOf({ w: magic(bow, { power: 5, flame: 1, punch: 2 }) }), { bow: 4 + 1.7 * 3.75, bolt: 8, quick: 0, more: { fire: 5, punch: 2, pierce: 0 } }, "Bogen");
  equal(shotOf({ w: magic(crossbow, { quick_charge: 3, piercing: 2 }) }), { bow: 4, bolt: 8, quick: 15, more: { fire: 0, punch: 0, pierce: 2 } }, "Armbrust");
  // ein Bolzen mit Durchschuss trifft auch, wer dahinter steht
  const row = [3, 6].map(z => dimension.spawnEntity("minecraft:husk", { x: at.x + 0.5, y: at.y, z: at.z + z + 3 }));
  for (const e of row) e.addEffect("slowness", 400, { amplifier: 10, showParticles: false });
  await wait(10);
  // (erst jetzt: Die Härte der Welt verdoppelt ihr Leben einen Augenblick nach dem Erscheinen)
  const lives = row.map(e => e.getComponent("minecraft:health").currentValue);
  for (let i = 0; i < 8 && row.some((e, n) => e.isValid && e.getComponent("minecraft:health").currentValue >= lives[n]); i++) {
    shoot(knight, row[0], { amount: 6, speed: 2.6, spread: 0, height: 0.6, from: { x: at.x + 0.5, y: at.y + 1.4, z: at.z + 1.5 }, more: { fire: 5, punch: 0, pierce: 1 } });
    await wait(12);
  }
  equal(row.map((e, n) => !e.isValid || e.getComponent("minecraft:health").currentValue < lives[n]), [true, true], "Durchschuss");
  for (const e of row) if (e.isValid) e.remove();
  for (const one of menOf(me.id)) dismiss(one);
  bag.clearAll();
}, { seconds: 60 });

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
