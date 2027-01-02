// Tränke: trinken, werfen, Wolke. Rückstoß mit und ohne Standfestigkeit.
import { ItemStack } from "@minecraft/server";
import { clear, give, level, left } from "../core/effects.js";
import { probe } from "./lib/probe.js";
import { inscribe } from "../craft/runes.js";
import { enchant } from "../craft/enchant.js";
import { refit } from "../craft/gear.js";

probe("traenke", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:potion_stone_skin"));
  await act("use", 0);
  await wait(40);
  await act("stopUse");
  ok(level(me, "stone_skin") === 1 && left(me, "stone_skin") > 1000, `Steinhaut ${level(me, "stone_skin")} ${left(me, "stone_skin")}`);
  equal(bag.getItem(0)?.typeId, "minecraft:glass_bottle", "leere Flasche bleibt");
  const cow = dimension.spawnEntity("minecraft:cow", { x: 0.5, y: 120, z: 4.5 });
  cow.addEffect("slowness", 400, { amplifier: 10 });
  bag.setItem(0, new ItemStack("kingdomsatwar:splash_potion_ember_skin"));
  await act("lookAt", { x: 0.5, y: 120.3, z: 4.5 });
  await act("use", 0);
  await wait(30);
  ok(level(cow, "ember_skin") === 1 && !bag.getItem(0), "Wurftrank trifft die Kuh und ist fort");
  bag.setItem(0, new ItemStack("kingdomsatwar:lingering_potion_star_stride"));
  await act("lookAt", { x: 0.5, y: 119, z: 3 });
  await act("use", 0);
  await wait(40);
  ok(level(cow, "star_stride") >= 1, "Wolke wirkt auf die Kuh");
  cow.remove();

  // Rückstoß (ohne die Steinhaut von eben: Sie hält selbst ein Viertel davon ab)
  clear(me);
  const thrown = async gear => {
    me.clearVelocity?.();
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
    me.getComponent("minecraft:equippable").setEquipment("Chest", gear);
    refit(me);                                                         // was ein Script anlegt, meldet das Spiel nicht
    const foe = dimension.spawnEntity("minecraft:cow", { x: 0.5, y: 120, z: 3.2 });
    me.addEffect("resistance", 200, { amplifier: 3 });
    await wait(15);
    const from = { ...me.location };
    me.applyDamage(4, { cause: "entityAttack", damagingEntity: foe });
    await wait(14);
    const far = Math.hypot(me.location.x - from.x, me.location.z - from.z);
    foe.remove();
    await wait(4);
    return far;
  };
  const free = await thrown(undefined), held = await thrown(enchant(inscribe(new ItemStack("minecraft:iron_chestplate"), "uruz"), "steadfast", 3));
  console.warn(`[KAW] RÜCKSTOSS ohne ${free.toFixed(2)}, mit 55 % ${held.toFixed(2)}`);
  ok(free > 1.9 && Math.abs(held - 0.8) < 0.2, `Standfest: ${free} -> ${held} (in Java 2,1 -> 0,8)`);
  give(me, "stone_skin", 400);
  const stone = await thrown(undefined);
  ok(Math.abs(stone / free - 0.75) < 0.12, `Steinhaut: ein Viertel weniger Rückstoß: ${free} -> ${stone}`);
}, { seconds: 80 });
