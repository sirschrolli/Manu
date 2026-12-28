// Fragt man einen Stapel, den niemand festhält, gleich nach einem Bauteil (`bag.getItem(0).getComponent(…).damage`), räumt der Skriptrechner ihn weg, ehe das Bauteil antwortet. Gemessen auf 1.26.71:
// Die Abnutzung wirft dann „Failed to get property“, die Wartezeit „Failed to call function“ – und beim Fach eines Bündels stürzte der ganze Server ab (28.12.2026; darum fragt diese Probe
// danach nicht mehr). Der Nährwert eines eigenen Gerichts kam auf diese Weise immer als 0 an (behoben: town/storage.js, war/food.js halten den Stapel jetzt fest).
// Verzauberungen antworten dagegen auch so; danach fragen im Spiel boss/core/reward.js, boss/core/sky.js, core/armor.js und core/window.js. Hier steht, dass die Zahlen stimmen.
import { EnchantmentType, ItemStack } from "@minecraft/server";
import { looting } from "../boss/core/reward.js";
import { warded } from "../core/armor.js";
import { nutrition as meal } from "../town/storage.js";
import { carried, takeCarried } from "../war/army/provisions.js";
import { nutrition as ration } from "../war/food.js";
import { probe } from "./lib/probe.js";

const enchanted = (id, name, level) => {
  const stack = new ItemStack(id);
  stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType(name), level });
  return stack;
};
const ask = fn => {
  try {
    return fn() ?? "nichts";
  } catch (error) {
    return `${error}`.slice(0, 70);
  }
};

probe("Prüfer: flüchtige Stapel", async ({ equal, player, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, gear = me.getComponent("minecraft:equippable");
  bag.clearAll();
  bag.setItem(0, enchanted("minecraft:diamond_sword", "looting", 2));
  gear.setEquipment("Chest", enchanted("minecraft:diamond_chestplate", "protection", 4));
  me.selectedSlotIndex = 0;
  await wait(6);
  equal(ask(() => looting(me)), 2, "Plünderung in der Hand (boss/core/reward.js)");
  equal(ask(() => Math.round(warded(me, "entityAttack") * 100)), 84, "Schutz IV am Harnisch hält sechzehn von hundert ab (core/armor.js)");
  const magic = gear.getEquipment("Chest")?.getComponent("minecraft:enchantable");
  const waste = Array.from({ length: 300 }, (_, i) => new ItemStack("minecraft:dirt", 1 + i % 64)).length;
  equal([ask(() => magic?.getEnchantment("protection")?.level), waste], [4, 300], "auch, wenn dazwischen dreihundert andere Stapel kommen");
}, { seconds: 40 });

// Java (TownFood, Merkmal unfit_food): Rohe Fische aus dem Angelbuch isst weder die Siedlung noch das Heer – „das Filet schon“, und die Gerichte aus Fisch zählen wie jedes andere Essen.
const FOODS = [["minecraft:bread", 5], ["minecraft:cooked_beef", 8], ["minecraft:golden_carrot", 0], ["kingdomsatwar:tomato", 3], ["kingdomsatwar:fish_carp", 0], ["kingdomsatwar:fish_frost_emperor", 0],
  ["kingdomsatwar:fish_angel_1", 0], ["kingdomsatwar:fish_fillet_cooked", 6], ["kingdomsatwar:fish_cakes", 5], ["kingdomsatwar:fish_pie", 9], ["kingdomsatwar:fish_in_sea_lettuce", 10]];
probe("Prüfer: roher Fisch ist kein Proviant", async ({ equal, player, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, wanted = FOODS.map(([, n]) => n);
  equal(FOODS.map(([id]) => ration(id)), wanted, "Nährwert für das Heer (war/food.js)");
  equal(FOODS.map(([id]) => meal(id)), wanted, "Nährwert für die Siedlung (town/storage.js)");
  bag.clearAll();
  const put = [["kingdomsatwar:fish_frost_emperor", 1], ["kingdomsatwar:fish_carp", 5], ["minecraft:bread", 5]];
  put.forEach(([id, n], i) => bag.setItem(i, new ItemStack(id, n)));
  await wait(2);
  equal(carried(me), 25, "was der Spieler an Proviant bei sich hat: fünf Brote");
  equal(takeCarried(me, 12), 15, "zwei Rationen kosten drei Brote");
  equal(put.map(([id], i) => (bag.getItem(i)?.typeId === id ? bag.getItem(i).amount : 0)), [1, 5, 2], "die Fische bleiben in der Tasche");
  bag.clearAll();
}, { seconds: 40 });
