// Gegenprobe zu gear/boats.js: Im Truhenboot liegt, was jemand auf eine Reise mitnimmt – ein volles Bündel, eine volle Shulkerkiste, ein voller Rucksack, das benannte Schwert, der Zauberstab.
// Es treibt nach dem Untergang oben, wird alle vier Minuten erneuert, und am Ende hebt er es auf: Ist dann noch alles darin?
import { EnchantmentType, ItemStack } from "@minecraft/server";
import { renew } from "../boss/core/keep.js";
import { SEAS } from "../gear/sea.js";
import { finish, openPack, sessionOf } from "../hero/backpack.js";
import { inside } from "../hero/pack_store.js";
import { withSpells } from "../magic/staff.js";
import { probe } from "./lib/probe.js";

const HERE = "minecraft:overworld", bagOf = holder => holder.getComponent("minecraft:inventory").container;
/** Alles, was ein Script an einem Stapel sehen kann. („kaw:seen“ schreibt craft/enchant.js an jedes verzauberte Stück, das jemand in die Tasche bekommt: Das ist kein Verlust.) */
function print(stack) {
  if (!stack) return "";
  const part = name => stack.getComponent(`minecraft:${name}`), bag = part("inventory")?.container;
  return JSON.stringify([stack.typeId, stack.amount, stack.nameTag, stack.getRawLore(), part("enchantable")?.getEnchantments().map(e => [e.type.id, e.level]), part("durability")?.damage,
    stack.getDynamicPropertyIds().filter(id => id !== "kaw:seen").sort().map(id => [id, stack.getDynamicProperty(id)]), bag && Array.from({ length: bag.size }, (_, i) => print(bag.getItem(i)))]);
}

probe("Prüfer: Reisegepäck im sinkenden Boot", async ({ ok, equal, player, dimension, at, wait }) => {
  const x = Math.floor(at.x) + 4, y = Math.floor(at.y), z = Math.floor(at.z) + 4;
  const fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  const items = () => dimension.getEntities({ type: "minecraft:item", location: { x: x + 4, y, z: z + 4 }, maxDistance: 14 });
  const { me, act } = await player({ at: { x: at.x - 6.5, y: at.y, z: at.z - 6.5 } }), hand = bagOf(me);
  items().forEach(item => item.remove());
  // sein Gepäck
  const sword = new ItemStack("minecraft:diamond_sword");
  sword.nameTag = "Morgenrot";
  sword.getComponent("minecraft:durability").damage = 321;
  sword.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
  const above = dimension.getBlock({ x: at.x, y: at.y + 6, z: at.z });
  above.setType("minecraft:blue_shulker_box");
  for (let i = 0; i < 27; i++) bagOf(above).setItem(i, i === 13 ? sword.clone() : new ItemStack("minecraft:iron_ingot", i + 1));
  const inBox = Array.from({ length: 27 }, (_, i) => print(bagOf(above).getItem(i))), shulker = above.getItemStack(1, true);
  above.setType("minecraft:air");
  const bundle = new ItemStack("minecraft:bundle");
  bagOf(bundle).addItem(new ItemStack("minecraft:emerald", 9));
  bagOf(bundle).addItem(new ItemStack("minecraft:gold_nugget", 5));
  hand.clearAll();
  me.selectedSlotIndex = 0;
  hand.setItem(0, new ItemStack("kingdomsatwar:backpack"));
  openPack(me);
  inside(sessionOf(me).entity).setItem(4, new ItemStack("minecraft:netherite_ingot", 11));
  finish(sessionOf(me));
  const pack = hand.getItem(0);
  hand.clearAll();
  // (Ein verzaubertes Schwert, das zum ersten Mal in einer Tasche liegt, bekommt manchmal noch eine unserer Verzauberungen dazu, wie in Java. Das soll vorher geschehen sein)
  const tried = [];
  for (let i = 0; i < 2; i++) {
    hand.setItem(0, i ? undefined : sword);
    await wait(12);
    if (!i) tried.push(hand.getItem(0));
  }
  const [mine] = tried;
  const goods = [mine, shulker, bundle, pack, withSpells({ fire: 2, nature: 1 }, 777), new ItemStack("minecraft:elytra"), new ItemStack("minecraft:ender_pearl", 16), new ItemStack("minecraft:diamond", 64)];
  const before = goods.map(print).sort();
  await wait(2);
  fill([x, y - 9, z], [x + 8, y - 1, z + 8], "stone");
  fill([x + 1, y - 8, z + 1], [x + 7, y - 1, z + 7], "water");
  await wait(10);
  try {
    const boat = dimension.spawnEntity("minecraft:chest_boat", { x: x + 4.5, y, z: z + 4.5 }), bag = bagOf(boat);
    goods.forEach((stack, i) => bag.setItem(i * 3, stack));
    equal(Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(Boolean).map(print).sort(), before, "im Boot");
    SEAS.add(HERE);
    for (let i = 0; i < 160 && boat.isValid; i++) await wait(1);
    ok(!boat.isValid, "es ist nicht untergegangen");
    SEAS.delete(HERE);
    await wait(30);
    const found = () => items().map(item => item.getComponent("minecraft:item").itemStack).filter(stack => !["minecraft:chest", "minecraft:stick"].includes(stack.typeId));
    equal(found().map(print).sort(), before, "was oben treibt");
    for (let i = 1; i <= 6; i++) {
      renew(1e9 * i);
      await wait(2);
    }
    await wait(20);
    equal(found().map(print).sort(), before, "nach einer halben Stunde");
    // er schwimmt hin und hebt es auf
    hand.clearAll();
    me.teleport({ x: x + 4.5, y: y - 0.6, z: z + 4.5 });
    for (let i = 0; i < 200 && found().length; i++) {
      const next = items()[0];
      if (next && i % 10 === 0) me.teleport({ x: next.location.x, y: next.location.y, z: next.location.z });
      await wait(1);
    }
    await wait(10);
    const mine = Array.from({ length: hand.size }, (_, i) => hand.getItem(i)).filter(stack => stack && !["minecraft:chest", "minecraft:stick", "kingdomsatwar:chronicle"].includes(stack.typeId));
    equal(mine.map(print).sort(), before, "in seiner Tasche");
    // Was man einem Stapel nicht ansieht, zeigt sich erst beim Öffnen: der Rucksack und die Shulkerkiste
    const slotOf = id => Array.from({ length: hand.size }, (_, i) => i).find(i => hand.getItem(i)?.typeId === id);
    const into = (id, slot) => {
      const old = slotOf(id), was = hand.getItem(slot), stack = hand.getItem(old);
      if (old === slot) return;
      hand.setItem(slot, stack);
      hand.setItem(old, was);
    };
    into("kingdomsatwar:backpack", 0);
    me.selectedSlotIndex = 0;
    me.teleport({ x: at.x - 6.5, y: at.y, z: at.z - 6.5 });
    await wait(4);
    openPack(me);
    const own = sessionOf(me), held = own && Array.from({ length: inside(own.entity).size }, (_, i) => inside(own.entity).getItem(i)).filter(Boolean).map(stack => [stack.typeId, stack.amount]);
    equal(held, [["minecraft:netherite_ingot", 11]], "im Rucksack");
    if (own) finish(own);
    into("minecraft:blue_shulker_box", 3);
    const spot = { x: at.x - 9, y: at.y, z: at.z - 7 };
    await act("useOnBlock", 3, { ...spot, y: spot.y - 1 }, "Up");
    await wait(6);
    const box = dimension.getBlock(spot);
    equal([box.typeId, box.typeId.includes("shulker") && Array.from({ length: 27 }, (_, i) => print(bagOf(box).getItem(i)))], ["minecraft:blue_shulker_box", inBox], "in der Shulkerkiste");
    ok(inBox.every(Boolean) && inBox[13].includes("Morgenrot"), "Gegenprobe: Sie war voll, ein Schwert darin");
    box.setType("minecraft:air");
  } finally {
    SEAS.delete(HERE);
    dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).forEach(item => item.remove());
    fill([x, y - 9, z], [x + 8, y - 2, z + 8], "air");
    fill([x, y - 1, z], [x + 8, y - 1, z + 8], "stone");
  }
}, { seconds: 60 });

probe("Prüfer: zwei Boote, ein Strudel, ein Spieler im Weg", async ({ ok, equal, player, dimension, at, wait }) => {
  // Er schwimmt genau dort, wo das Boot zerbricht: Was er dabei gleich aufhebt, zählt einmal
  const x = Math.floor(at.x) + 4, y = Math.floor(at.y), z = Math.floor(at.z) + 4, fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  const { me } = await player({ at: { x: at.x - 6.5, y: at.y, z: at.z - 6.5 } }), hand = bagOf(me);
  hand.clearAll();
  fill([x, y - 9, z], [x + 8, y - 1, z + 8], "stone");
  fill([x + 1, y - 8, z + 1], [x + 7, y - 1, z + 7], "water");
  await wait(10);
  const lying = () => dimension.getEntities({ type: "minecraft:item", location: { x: x + 4, y, z: z + 4 }, maxDistance: 16 }).map(item => item.getComponent("minecraft:item").itemStack);
  const sum = id => [...lying(), ...Array.from({ length: hand.size }, (_, i) => hand.getItem(i))].reduce((n, stack) => n + (stack?.typeId === id ? stack.amount : 0), 0);
  try {
    const boats = [2.5, 6].map(dx => dimension.spawnEntity("minecraft:chest_boat", { x: x + dx, y, z: z + 4.5 }));
    boats.forEach((boat, k) => {
      for (let i = 0; i < 27; i++) bagOf(boat).setItem(i, new ItemStack(k ? "minecraft:gold_ingot" : "minecraft:iron_ingot", 64));
    });
    SEAS.add(HERE);
    for (let i = 0; i < 170 && boats.some(boat => boat.isValid); i++) {
      if (i === 40) me.teleport({ x: x + 4.5, y: y - 0.8, z: z + 4.5 });
      await wait(1);
    }
    SEAS.delete(HERE);
    ok(boats.every(boat => !boat.isValid), "beide sind untergegangen");
    for (let i = 0; i < 8; i++) {
      renew(1e9 * (i + 1));
      await wait(6);
      me.teleport({ x: x + 1.5 + (i * 13 % 6), y: y - 0.8, z: z + 1.5 + (i * 7 % 6) });
    }
    await wait(40);
    equal([sum("minecraft:iron_ingot"), sum("minecraft:gold_ingot"), sum("minecraft:chest"), sum("minecraft:stick")], [27 * 64, 27 * 64, 2, 6], "nichts fort und nichts doppelt, obwohl er schon einsammelt");
  } finally {
    SEAS.delete(HERE);
    dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).forEach(item => item.remove());
    fill([x, y - 9, z], [x + 8, y - 2, z + 8], "air");
    fill([x, y - 1, z], [x + 8, y - 1, z + 8], "stone");
  }
}, { seconds: 60 });
