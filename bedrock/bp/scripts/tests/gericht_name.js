// Ein gelungenes Gericht sieht aus wie in Java (kitchen/DishItem): Der Name leuchtet in der Farbe der Güte, darunter stehen die Werte, die dafür gelten. Gerichte aus früheren Fassungen bekommen ihren
// Namen, sobald sie sich im Gepäck rühren, und der Markt nimmt sie und gibt sie so wieder her.
import { ItemStack } from "@minecraft/server";
import { german, join } from "../core/text.js";
import { DISHES, dishQuality, dishStack, qualityName } from "../craft/dishes.js";
import { G } from "../data/craft_glyphs.js";
import { TITLES } from "../data/recipes_titles.js";
import { shelfOf, stackOf } from "../town/market.js";
import { probe } from "./lib/probe.js";

probe("gericht_name", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, title = TITLES.goulash[german(me) ? 0 : 1], lore = stack => JSON.stringify(stack?.getRawLore() ?? "");
  const best = dishStack("goulash", 3, 2, me), text = lore(best);
  equal([best.nameTag, dishStack("goulash", 1, 1, me).nameTag, dishStack("goulash", 0).nameTag], [`§r§d${title}`, `§r§a${title}`, undefined], "der Name in der Farbe der Güte, ein einfaches heißt wie immer");
  ok(["quality.masterful", G.star.repeat(3), "potion.damageBoost", " II", "(2:00)", "tooltip.food", "\"14\"", "\"20\"", "kaw.dish.about.goulash.1"].every(part => text.includes(part)), `Güte, Stärke II für zwei Minuten, Nährwert 14, Sättigung 20: ${text}`);
  equal(dishQuality(best), 3, "die Güte ist noch zu lesen");
  const bare = DISHES.filter(({ id }) => !TITLES[id]?.[0] || !TITLES[id][1] || !(TITLES[id][2] > 0)).map(({ id }) => id);
  equal(bare, [], "jedes Gericht hat Namen und Beschreibung");

  // Eines von früher: nur die Güte und wie viel länger es wirkt
  bag.clearAll();
  const old = new ItemStack("kingdomsatwar:goulash", 3);
  old.setLore([join("§6", "★★ ", qualityName(2))]);
  bag.setItem(0, old);
  await wait(4);
  const now = bag.getItem(0);
  equal([now?.nameTag, now?.amount, now?.isStackableWith(dishStack("goulash", 2, 1, me))], [`§r§6${title}`, 3, true], "es sieht aus wie die neuen und passt mit ihnen auf einen Stapel");
  const own = dishStack("goulash", 2, 1, me);
  own.nameTag = "Omas Gulasch";
  bag.setItem(1, own);
  await wait(4);
  equal(bag.getItem(1)?.nameTag, "Omas Gulasch", "wer es am Amboss benannt hat, behält seinen Namen");

  // Der Markt
  const shelf = shelfOf(best), back = shelf && stackOf(shelf, 2);
  equal([shelf?.n, back?.nameTag, back?.isStackableWith(best)], [2, best.nameTag, true], "der Markt nimmt es und gibt es so zurück");
  equal(shelfOf(own), undefined, "ein eigens benanntes nimmt er nicht");
  bag.clearAll();
});
