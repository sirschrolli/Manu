// Brauerei und Vorrat: Kessel über dem Lagerfeuer, Gärfass, Brennblase, Räucherkammer, Käse, Rausch – auch das Nachrechnen nach dem Laden.
import { ItemStack, Potions } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { boil, distill, evaluate, mustStack, waterBottle } from "../craft/brewery.js";
import { countOf } from "../craft/bag.js";
import { drank, starsOf, tipsyLevel } from "../craft/dishes.js";
import { mark } from "../craft/marks.js";
import { memory } from "../craft/station.js";
import { hanging, smokeTicks } from "../craft/larder.js";

probe("brauerei", async ({ ok, equal, player, dimension, at, wait }) => {
  const ale = { "kingdomsatwar:barley": 4, "kingdomsatwar:hops": 1 };
  equal(evaluate({ ing: ale, cook: 900, stars: -1 }), { kind: "ale", stars: 5 }, "genau richtig");
  equal(evaluate({ ing: { ...ale, "kingdomsatwar:barley": 6 }, cook: 900, stars: -1 }).stars, 3, "zwei Gerste zu viel");
  equal([400, 600, 1300, 1700, 2400].map(cook => evaluate({ ing: ale, cook, stars: -1 }).stars), [2, 4, 4, 3, 0], "Kochzeit");
  equal(evaluate({ ing: { "minecraft:wheat": 1 }, cook: 900, stars: -1 }), { stars: 0 }, "falsche Zutaten");
  const kettle = { ing: ale, cook: 100, stars: -1 };
  boil(kettle, 90000, true);
  equal(kettle.cook, 900, "wer fort ist, dem kocht nichts über");
  const pot = { in: [5, 2, 3], out: [], progress: 0 };
  equal([distill(pot, 700), pot.out, pot.in, pot.progress], [1, [4], [3], 0], "Brand aus zwei Getränken");

  equal([hanging([]), hanging(["minecraft:beef"]), hanging(["minecraft:cod", "minecraft:cod", "minecraft:stick"]), hanging(["minecraft:porkchop", ...Array(6).fill("kingdomsatwar:smoked_ham")])], [[0, 0], [1, 10], [2, 2], [4, 6]], "was an den Haken zu sehen ist");

  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const put = (slot, id, n = 1) => bag.setItem(slot, typeof id === "string" ? new ItemStack(id, n) : id);
  const FREE = 7;                                                      // eine leere Hand: Auf dem letzten Platz liegt die Chronik
  const tap = async (block, slot) => {
    me.selectedSlotIndex = slot;
    await act("lookAt", block.center());
    await act("interactBlock", block.location, "West");
    await wait(4);
  };
  const place = (dx, dy, id) => {
    const block = dimension.getBlock({ x: at.x + dx, y: at.y + dy, z: at.z });
    block.setType(id);
    return block;
  };
  const later = (block, key, ticks) => {
    const value = memory(block).get(key);
    memory(block).set(key, typeof value === "number" ? value - ticks : { ...value, last: value.last - ticks });
  };

  // Kessel
  place(2, 0, "minecraft:campfire");
  const brew = place(2, 1, "kingdomsatwar:brew_kettle");
  await wait(25);
  ok(brew.permutation.getState("kaw:low"), "sitzt tief auf dem Lagerfeuer");
  put(0, "minecraft:water_bucket");
  await tap(brew, 0);
  equal([brew.permutation.getState("kaw:level"), bag.getItem(0)?.typeId], [3, "minecraft:bucket"], "Wasser hinein");
  put(0, "kingdomsatwar:barley", 5);
  put(1, "kingdomsatwar:hops", 1);
  await tap(brew, 0);
  equal([memory(brew).get("kettle").ing, bag.getItem(0)?.amount], [{ "kingdomsatwar:barley": 1 }, 4], "eine Zutat aus der Hand");
  answers(me, ["pour_out"]);
  await tap(brew, FREE);
  equal(brew.permutation.getState("kaw:level"), 0, "ausgekippt");
  put(3, Potions.resolve("minecraft:water", "Consume"));               // eine Wasserflasche: eine Portion, die Flasche kommt zurück
  equal([waterBottle(bag.getItem(3)), waterBottle(Potions.resolve("minecraft:awkward", "Consume")), waterBottle(new ItemStack("minecraft:glass_bottle"))], [true, false, false], "nur Wasser gilt als Wasserflasche");
  await tap(brew, 3);
  equal([brew.permutation.getState("kaw:level"), countOf(me, s => s.typeId === "minecraft:potion"), countOf(me, s => s.typeId === "minecraft:glass_bottle")], [1, 0, 1], "eine Flasche Wasser hinein");
  answers(me, ["pour_out"]);
  await tap(brew, FREE);
  put(2, "minecraft:water_bucket");
  await tap(brew, 2);
  put(8, "minecraft:stick");
  answers(me, ["brew_must_ale"]);
  await tap(brew, 8);                                                  // auch mit etwas in der Hand, das nicht hineingehört
  equal([memory(brew).get("kettle").ing, brew.permutation.getState("kaw:liquid")], [ale, "ale"], "alles auf einmal aus dem Rezeptfenster");
  await wait(45);
  const cooked = memory(brew).get("kettle").cook;
  ok(cooked >= 20 && cooked <= 60, `kocht (${cooked} Ticks)`);
  later(brew, "kettle", 3000);
  await wait(25);
  equal(memory(brew).get("kettle").cook >= 900 && memory(brew).get("kettle").cook < 930, true, "nach dem Laden gar, nicht verkocht");
  put(3, "minecraft:glass_bottle", 3);
  for (let i = 0; i < 3; i++) await tap(brew, 3);
  equal([countOf(me, s => s.typeId === "kingdomsatwar:brew_must_ale"), brew.permutation.getState("kaw:level")], [3, 0], "drei Flaschen Bierwürze");
  const slot = Array.from({ length: 36 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === "kingdomsatwar:brew_must_ale");
  equal([bag.getItem(slot).amount, starsOf(bag.getItem(slot))], [3, 5], "gestapelt, fünf Sterne");

  // Gärfass
  const barrel = place(4, 0, "kingdomsatwar:fermenting_barrel");
  await wait(25);
  const cask = barrel.getComponent("minecraft:inventory").container;
  cask.setItem(0, bag.getItem(slot));
  bag.setItem(slot, undefined);
  cask.setItem(1, mustStack(undefined, 0, 2));
  cask.setItem(2, new ItemStack("kingdomsatwar:wine", 2));
  await wait(105);
  later(barrel, "last", 12000);
  await wait(25);
  equal(mark(cask.getItem(0), /brew\.fermenting$/)?.args, ["50"], "halb gegoren");
  later(barrel, "last", 12000);
  await wait(25);
  equal([0, 1].map(i => [cask.getItem(i).typeId, cask.getItem(i).amount]), [["kingdomsatwar:ale", 3], ["kingdomsatwar:vinegar", 2]], "Bier und Essig");
  equal(starsOf(cask.getItem(0)), 5, "das Bier behält seine Sterne");
  later(barrel, "last", 96000);
  await wait(25);
  equal(starsOf(cask.getItem(2)), 5, "Wein nachgereift");
  const beer = cask.getItem(0);
  cask.setItem(0, undefined);

  // Brennblase
  place(6, 0, "minecraft:campfire");
  const still = place(6, 1, "kingdomsatwar:still");
  await wait(25);
  beer.amount = 2;
  bag.setItem(0, beer);
  await tap(still, 0);
  await tap(still, 0);
  equal(memory(still).get("still").in, [5, 5], "zwei Bier hinein");
  await wait(25);
  ok(still.permutation.getState("kaw:running"), "sie brennt");
  later(still, "still", 600);
  await wait(25);
  put(1, "minecraft:glass_bottle");
  await tap(still, 1);
  equal(countOf(me, s => s.typeId === "kingdomsatwar:grain_spirit"), 1, "ein Kornbrand");

  // Räucherkammer
  place(8, 0, "minecraft:campfire");
  const smoker = place(8, 1, "kingdomsatwar:smokehouse");
  await wait(25);
  const hooks = smoker.getComponent("minecraft:inventory").container;
  hooks.setItem(0, new ItemStack("minecraft:beef", 4));
  await wait(25);
  ok(smoker.permutation.getState("kaw:smoking"), "es raucht");
  equal([smoker.permutation.getState("kaw:hang"), smoker.permutation.getState("kaw:goods")], [1, 10], "rohes Rindfleisch hängt am Haken");
  later(smoker, "last", smokeTicks(4));
  await wait(25);
  equal([hooks.getItem(0).typeId, hooks.getItem(0).amount], ["kingdomsatwar:smoked_meat", 4], "Rauchfleisch");
  equal(smoker.permutation.getState("kaw:goods"), 5, "man sieht, dass es fertig ist");

  // Trichter: oben und seitlich hinein, nur was sich räuchern lässt; unter dem Fass heraus, was fertig ist
  const bagOf = block => block.getComponent("minecraft:inventory").container, amount = (box, id) => Array.from({ length: box.size }, (_, i) => box.getItem(i)).reduce((n, s) => n + (s?.typeId === id ? s.amount : 0), 0);
  const above = place(8, 2, "minecraft:hopper"), beside = place(9, 1, "minecraft:hopper"), away = place(7, 1, "minecraft:hopper");
  beside.setPermutation(beside.permutation.withState("facing_direction", 4));
  away.setPermutation(away.permutation.withState("facing_direction", 4));                               // zeigt von der Kammer weg
  bagOf(above).setItem(0, new ItemStack("minecraft:leather", 2));
  bagOf(above).setItem(1, new ItemStack("minecraft:porkchop", 2));
  bagOf(beside).setItem(0, new ItemStack("minecraft:cod", 1));
  bagOf(away).setItem(0, new ItemStack("minecraft:salmon", 1));
  const low = place(-4, 0, "minecraft:hopper"), high = place(-4, 1, "kingdomsatwar:fermenting_barrel");
  bagOf(high).setItem(0, mustStack("ale", 3, 1));
  bagOf(high).setItem(1, new ItemStack("kingdomsatwar:ale", 2));
  await wait(65);
  equal([amount(hooks, "minecraft:porkchop"), amount(hooks, "minecraft:cod"), amount(hooks, "minecraft:leather"), amount(hooks, "minecraft:salmon")], [2, 1, 0, 0], "Trichter hängen nur ein, was sich räuchern lässt");
  equal([amount(bagOf(above), "minecraft:leather"), amount(bagOf(above), "minecraft:porkchop"), amount(bagOf(beside), "minecraft:cod")], [2, 0, 0], "aus dem Trichter genommen");
  equal([amount(bagOf(low), "kingdomsatwar:ale"), amount(bagOf(high), "kingdomsatwar:ale"), amount(bagOf(high), "kingdomsatwar:brew_must_ale")], [2, 0, 1], "unten kommt nur Fertiges heraus");
  for (const block of [above, beside, away, low, high]) block.setType("minecraft:air");
  // im selben Augenblick durch etwas anderes ersetzt: Die Station rührt den fremden Block nicht an
  for (const [i, id] of ["smokehouse", "brew_kettle", "still", "kitchen_stove", "snare"].entries()) {
    place(-6, i, `kingdomsatwar:${id}`);
    place(-6, i, "minecraft:stone");
  }
  await wait(30);
  equal([0, 1, 2, 3, 4].map(i => dimension.getBlock({ x: at.x - 6, y: at.y + i, z: at.z }).typeId), Array(5).fill("minecraft:stone"), "ersetzt, ehe die Station etwas tun konnte");
  for (let i = 0; i < 5; i++) place(-6, i, "minecraft:air");

  // Käse
  const cheese = place(-2, 0, "kingdomsatwar:cheese_wheel");
  const hunger = me.getComponent("minecraft:player.hunger");
  hunger.setCurrentValue(5);
  await tap(cheese, FREE);
  equal([hunger.currentValue, cheese.permutation.getState("kaw:servings_eaten")], [8, 1], "ein Stück Käse");
  for (let i = 0; i < 3; i++) await tap(cheese, FREE);
  equal(cheese.typeId, "minecraft:air", "aufgegessen");

  // Rausch
  bag.setItem(0, cask.getItem(2));
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(45);
  await act("stopUse");
  const heals = me.getEffect("regeneration");
  ok(heals && heals.amplifier === 1 && heals.duration > 400, `Wein mit fünf Sternen: ${heals?.amplifier} ${heals?.duration}`);
  ok(Math.abs(tipsyLevel(me) - 2) < 0.2, `Pegel ${tipsyLevel(me)}`);
  drank(me, 4);
  ok(me.getEffect("nausea") && me.getEffect("slowness") || tipsyLevel(me) < 6, "betrunken");
}, { seconds: 100 });
