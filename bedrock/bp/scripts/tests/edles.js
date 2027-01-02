// Bronze und Titan, Rubinklinge, Saphirspeer und sechs Schmuckstücke – was es nur in der Bedrock-Fassung gibt (tools/kaw/dazu_kampf.py, gear/gems.js).
import { ItemStack, ItemTypes, world } from "@minecraft/server";
import { hurt as strike } from "../core/combat.js";
import { mana, maxMana, setMana } from "../core/mana.js";
import { stat } from "../core/stats.js";
import { BLAST, raise, SHIELD, shieldOf } from "../gear/gems.js";
import { equip, unequip, worn } from "../hero/worn.js";
import { burns, life, round, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const own = name => `kingdomsatwar:${name}`;
const TOOLS = ["sword", "axe", "pickaxe", "shovel", "hoe"], PIECES = ["helmet", "chestplate", "leggings", "boots"];
const JEWELS = ["ruby_ring", "sapphire_ring", "ruby_amulet", "sapphire_amulet", "rune_bracelet", "dragon_tooth_necklace"];
const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

probe("Edles: Waffen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const all = [...["bronze", "titanium"].flatMap(set => [...TOOLS, ...PIECES].map(part => `${set}_${part}`)), "bronze_spear", "titanium_dagger", "ruby_blade", "sapphire_spear", ...JEWELS];
  equal(all.filter(name => !ItemTypes.get(own(name))), [], `alle ${all.length} Teile gibt es`);
  // Schaden je Hieb: Bronze zwischen Stein (6) und Eisen (7), Titan zwischen Eisen und Netherit
  for (const [name, want] of [["bronze_sword", 6.5], ["titanium_sword", 7.5], ["titanium_dagger", 5.5], ["bronze_axe", 5.5], ["titanium_axe", 7], ["ruby_blade", 8.5], ["bronze_spear", 3.5], ["sapphire_spear", 5]]) {
    const target = await s.dummy(name.endsWith("spear") ? 3 : 2.2);
    await s.hold(name);
    await s.face(target);
    const before = life(target);
    await act("attack", target.id);
    await wait(3);
    const lost = round(before - life(target));
    ok(Math.abs(lost - want) <= 0.3, `${name}: ${lost} statt ${want}`);
    if (name === "ruby_blade") ok(burns(target) > 20 && burns(target) <= 60, `Rubinklinge setzt kurz in Brand: ${burns(target)}`);
    await s.reset();
  }
  // Glutstoß: vor ihm brennt es und fliegt zurück, hinter ihm geschieht nichts
  const front = await s.dummy(3), side = await s.dummy(3, 1.6), back = await s.dummy(-2.5);
  await s.hold("ruby_blade");
  await s.face(front);
  const had = [front, side, back].map(life), stood = front.location.z;
  await act("use", 0);
  await act("stopUse");
  const rest = s.cooldown("ruby_blade");
  await wait(8);
  const lost = [front, side, back].map((e, i) => round(had[i] - life(e)));
  say("Glutstoß", lost, "brennt", burns(front), "Rest", rest, "zurück", round(front.location.z - stood), "Abnutzung", s.damageOf());
  ok(Math.abs(lost[0] - BLAST.damage) <= 1 && Math.abs(lost[1] - BLAST.damage) <= 1 && lost[2] === 0, `Glutstoß: ${lost}`);
  ok(burns(front) > 40 && front.location.z - stood > 0.5 && Math.abs(rest - BLAST.pause) <= 6, `Glutstoß: brennt ${burns(front)}, flog ${round(front.location.z - stood)}, ruht ${rest}`);
  await s.reset();
  // Bronze baut Eisen ab, Diamant nicht
  const spot = { x: at.x + 2, y: at.y, z: at.z + 1 }, manager = world.getLootTableManager();
  const drops = (block, tool) => (dimension.setBlockType(spot, block), manager.generateLootFromBlock(dimension.getBlock(spot), new ItemStack(own(tool)))?.length ?? 0);
  equal([drops("minecraft:iron_ore", "bronze_pickaxe"), drops("minecraft:diamond_ore", "bronze_pickaxe"), drops("minecraft:diamond_ore", "titanium_pickaxe")], [1, 0, 1], "Bronze schafft Eisen, erst Titan schafft Diamant");
  dimension.setBlockType(spot, "minecraft:air");
}, { seconds: 90 });

probe("Edles: Wasserschild und Rüstung", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  // Saphirspeer: Treffer geben Mana
  const target = await s.dummy(3);
  await s.hold("sapphire_spear");
  await s.face(target);
  setMana(me, 20);
  await act("attack", target.id);
  await wait(3);
  ok(mana(me) >= 23.9 && mana(me) <= 27, `Saphirspeer: Mana ${round(mana(me))} statt 24`);
  // Benutzen: Schild (auf „schwer“ trifft ein Schlag anderthalbmal so hart: erst messen)
  me.removeEffect("resistance");
  await wait(12);
  const hit = async (amount, cause = "entityAttack") => {
    const before = life(me);
    me.applyDamage(amount, cause === "fall" ? { cause } : { cause, damagingEntity: target });
    await wait(12);
    return round(before - life(me));
  };
  const plain = await hit(2);
  await act("use", 0);
  await wait(2);
  equal(shieldOf(me), SHIELD.holds, "Wasserschild steht");
  await act("stopUse");
  equal([await hit(2), round(shieldOf(me)), await hit(4), shieldOf(me)], [0, round(SHIELD.holds - plain), round(3 * plain - SHIELD.holds), 0], `Er fängt sechs Punkte ab (ein Schlag: ${plain})`);
  equal(raise(me), false, "Danach ruht er");
  await s.reset();
  // Titan: leicht und weiche Landung
  const slots = ["Head", "Chest", "Legs", "Feet"], wear = set => slots.forEach((slot, i) => s.put(slot, set && `${set}_${PIECES[i]}`));
  wear("titanium");
  await wait(4);
  equal([stat(me, "speed"), stat(me, "toughness"), stat(me, "safe_fall"), stat(me, "protection_fall")], [0.12, 2, 2, 0.5], "Titan: Werte des Satzes");
  me.removeEffect("resistance");
  await wait(12);
  const soft = await hit(8, "fall");
  wear();
  await wait(4);
  const hard = await hit(8, "fall");
  say("Sturz", soft, "ohne Titan", hard);
  ok(Math.abs(soft - (hard - 2) / 2) <= 0.5, `Titan: Sturz kostet ${soft} statt ${(hard - 2) / 2}`);
  wear("titanium");
  s.put("Head");
  await wait(4);
  equal([stat(me, "speed"), stat(me, "protection_fall")], [0.09, 0], "drei Teile: leichter, aber keine weiche Landung");
  wear();
  await s.reset();
}, { seconds: 60 });

probe("Edles: Schmuck", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const bag = me.getComponent("minecraft:inventory").container;
  const don = (...names) => {
    for (const place of Object.keys(worn(me))) unequip(me, Number(place));
    bag.clearAll();
    names.forEach((name, i) => (bag.setItem(i, new ItemStack(own(name))), equip(me, i)));
    bag.clearAll();
  };
  don();
  const full = maxMana(me);
  don("ruby_ring", "sapphire_ring", "ruby_amulet", "sapphire_amulet", "rune_bracelet");
  await wait(3);
  equal([stat(me, "melee"), stat(me, "burn"), maxMana(me) - full, stat(me, "health"), stat(me, "mana_regen"), stat(me, "magic")], [0.08, 0.25, 30, 4, 0.2, 0.06], "fünf Stücke, fünf Wirkungen");
  don("dragon_tooth_necklace");
  equal([stat(me, "dragon"), stat(me, "luck")], [0.08, 1], "Drachenzahnkette");
  // … und ein Drache spürt sie: 8 % mehr
  const lost = async type => {
    const foe = await s.dummy(6, 0, type), health = foe.getComponent("minecraft:health");
    await wait(25);                                  // ein Drache wächst erst zu seiner Größe
    health.setCurrentValue(health.effectiveMax);
    await wait(2);
    const before = life(foe), hit = strike(foe, 25, me);
    await wait(4);
    const out = before - life(foe);
    say(type, "Leben", before, "getroffen", hit, "verlor", round(out));
    foe.remove();
    return out;
  };
  const dragon = await lost("kingdomsatwar:fire_dragon"), cow = await lost("minecraft:cow");
  don();
  const bare = await lost("kingdomsatwar:fire_dragon");
  say("Drachenzahn", round(dragon), "ohne", round(bare), "Kuh", round(cow));
  ok(dragon / bare > 1.04 && dragon / bare < 1.12 && Math.abs(cow - 25) < 0.5, `Drachenzahn: ${round(dragon)} statt ${round(bare * 1.08)}, Kuh ${round(cow)}`);
  await s.reset();
}, { seconds: 60 });
