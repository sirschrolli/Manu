// Wechselnde Waren der Händler: jeder Platz für sich, und beim Schreiber liegt irgendwann jedes Buch, mit dem Händler handeln (Java: VillageTrades). Dazu die
// Fische: Sie nähren nach ihrer Seltenheit, und was in Lava lebt, verbrennt nicht (Java: FishSpecies).
import { ItemStack } from "@minecraft/server";
import { goods, label } from "../core/trade.js";
import { OFFERS, TRADERS } from "../data/town_trades.js";
import { magicOf } from "../craft/pieces.js";
import { extraFood } from "../fishing/eat.js";
import { COUNT, find, species } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { freshStock, TRADED } from "../town/fresh.js";
import { probe } from "./lib/probe.js";

const BOOK = "minecraft:enchanted_book", LEGACY = { binding: "binding_curse", vanishing: "vanishing_curse" };
/** Was wirklich auf dem Buch steht: { Verzauberung: Stufe } */
const written = stack => ({ ...magicOf(stack), ...Object.fromEntries((stack.getComponent("minecraft:enchantable")?.getEnchantments() ?? []).map(({ type, level }) => [LEGACY[type.id.replace("minecraft:", "")] ?? type.id.replace("minecraft:", ""), level])) });

probe("haendler_waren", async ({ ok, equal, wait }) => {
  equal(Object.keys(TRADED).length, 46, "womit Händler handeln (Java 47, den Schwungkraft-Hieb gibt es hier nicht)");
  // Jedes Buch ist echt: Es trägt genau die Verzauberung, die daransteht, in jeder Stufe
  const bad = [];
  for (const [id, most] of Object.entries(TRADED)) {
    for (let level = 1; level <= most; level++) {
      const ware = [BOOK, 1, { e: { [id]: level } }], stack = goods(ware), found = stack ? written(stack) : {};
      if (JSON.stringify(found) !== JSON.stringify({ [id]: level })) bad.push(`${id} ${level}: ${JSON.stringify(found)}`);
      if (!JSON.stringify(label(ware)).includes(id in magicOf(stack) ? "enchantment.kingdomsatwar" : "enchantment.")) bad.push(`${id}: ohne Namen`);
    }
  }
  equal(bad, [], "jedes Buch trägt, was daransteht");
  // Der Schreiber: vier Bücher (selten eins weniger, wenn er dasselbe zweimal zöge), nach vielen Pausen hatte er alle
  const seen = new Set(), stocks = new Set(), prices = [];
  let least = 4, wrong = 0;
  for (let seed = 1; seed <= 600; seed++) {
    const books = freshStock("villager/scribe", seed * 7919).filter(found => found.get?.[0] === BOOK);
    least = Math.min(least, books.length);
    stocks.add(JSON.stringify(books));
    for (const { get, pay } of books) {
      const [[id, level]] = Object.entries(get[2].e), twice = ["binding_curse", "vanishing_curse", "frost_walker", "mending"].includes(id) ? 2 : 1;
      seen.add(id);
      prices.push(pay);
      if (pay < Math.min(400, (20 + level * 25) * twice) || pay > Math.min(400, (20 + level * 40) * twice)) wrong++;
    }
    if (seed % 100 === 0) await wait(1);
  }
  equal([seen.size, wrong], [46, 0], `alle Bücher kommen vor, Preise wie in Java (${Math.min(...prices)} bis ${Math.max(...prices)} Bronze)`);
  ok(least >= 2 && stocks.size > 590, `${stocks.size} verschiedene Bestände in 600, mindestens ${least} Bücher`);
  equal(JSON.stringify(freshStock("villager/scribe", 42)), JSON.stringify(freshStock("villager/scribe", 42)), "bis zur Pause bleibt sein Angebot");
  // Alle anderen: gleich viele Plätze wie in Java, was immer daliegt, liegt immer da, und nichts Fremdes kommt hinzu
  const off = [];
  for (const [kind, rows] of Object.entries(TRADERS)) {
    if (kind === "villager/scribe" || kind.startsWith("umbrer/")) continue;
    const every = new Set(rows.flat().map(i => JSON.stringify([OFFERS[i][0] ?? null, OFFERS[i][2] ?? null])));
    for (let seed = 0; seed < 40; seed++) {
      const stock = freshStock(kind, seed * 104729 + 3);
      if (Math.abs(stock.length - rows[0].length) > (kind === "traveler/merchant" ? 1 : 0)) off.push(`${kind}: ${stock.length} statt ${rows[0].length}`);
      for (const found of stock) if (found.get?.[0] !== BOOK && !every.has(JSON.stringify([found.give ?? null, found.get ?? null]))) off.push(`${kind}: ${JSON.stringify(found)}`);
    }
  }
  equal(off.slice(0, 5), [], `${Object.keys(TRADERS).length} Händler führen, was sie in Java führen`);
}, { seconds: 60 });

probe("fische_naehren", async ({ ok, equal, player, dimension, at, wait }) => {
  // Alle 8.369 Arten: was der Gegenstand hergibt und was dazukommt, ist zusammen 2 und je Seltenheit 1 mehr (die von Hand benannten sagen es selbst)
  const wrong = [], given = new Map();
  let richer = 0;
  for (let i = 0; i < COUNT; i++) {
    const fish = species(i);
    if (fish.biome) {
      if (!given.has(fish.item)) given.set(fish.item, new ItemStack(fish.item));
      const stack = given.get(fish.item), all = (stack.getComponent("minecraft:food")?.nutrition ?? 0) + extraFood(stack, fish);
      if (fish.rarity) richer++;
      if (all !== 2 + fish.rarity) wrong.push(`${fish.id}: ${all} statt ${2 + fish.rarity}`);
    }
    if (i % 400 === 399) await wait(1);
  }
  equal(wrong.slice(0, 5), [], `${wrong.length} Arten nähren falsch`);
  equal(richer, 5333, "so viele nähren mehr als ein gewöhnlicher Fisch");
  // … und wirklich gegessen: eine legendäre Art füllt drei Keulen
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, hunger = me.getComponent("minecraft:player.hunger");
  let best;
  for (let i = 0; i < COUNT && !best; i++) if (species(i).rarity === 4 && species(i).biome && !species(i).effects.some(([id]) => id === "hunger" || id === "saturation")) best = species(i);
  const eaten = async fish => {
    bag.setItem(0, fishStack(fish.id));
    me.selectedSlotIndex = 0;
    hunger.setCurrentValue(4);
    await wait(4);
    const before = hunger.currentValue;
    await act("use", 0);
    await wait(42);
    await act("stopUse");
    return [hunger.currentValue - before, !bag.getItem(0)];
  };
  equal(await eaten(best), [6, true], `${best.id} füllt sechs Punkte`);
  const pike = new ItemStack(find("pike").item), { nutrition } = pike.getComponent("minecraft:food");
  equal(await eaten(find("pike")), [nutrition, true], "der Hecht füllt, was an ihm steht");
  // Lava: Was darin lebt, schwimmt auch als Gegenstand unversehrt, ein Bachfisch verbrennt
  const pool = { x: at.x + 5, y: at.y, z: at.z + 5 }, names = ["magma_carp", "crimson_snapper", "warp_fin", "soul_eel", "basalt_pike", "ember_ray", "inferno_king"];
  dimension.runCommand(`fill ${pool.x - 2} ${pool.y} ${pool.z - 2} ${pool.x + 2} ${pool.y + 1} ${pool.z + 2} glass`);
  dimension.runCommand(`fill ${pool.x - 1} ${pool.y} ${pool.z - 1} ${pool.x + 1} ${pool.y + 1} ${pool.z + 1} lava`);
  const drop = id => dimension.spawnItem(new ItemStack(`kingdomsatwar:fish_${id}`), { x: pool.x + 0.5, y: pool.y + 1, z: pool.z + 0.5 });
  const fish = names.map(drop), trout = drop("brook_trout");
  await wait(120);
  equal(names.filter((_, i) => !fish[i].isValid), [], "Lavafische verbrennen nicht");
  ok(!trout.isValid, "die Bachforelle schon");
  for (const e of fish) if (e.isValid) e.remove();
  dimension.runCommand(`fill ${pool.x - 2} ${pool.y} ${pool.z - 2} ${pool.x + 2} ${pool.y + 1} ${pool.z + 2} air`);
}, { seconds: 90 });
