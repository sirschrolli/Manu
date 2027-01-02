// Spielleiter-Einträge des Handwerks: Rezepte lernen, Werkstätten bekommen, Lager, Wettbewerb.
import { world } from "@minecraft/server";
import { openAdmin } from "../core/admin.js";
import { ask } from "../core/bus.js";
import { all } from "../core/kinds.js";
import { countOf, give } from "../craft/bag.js";
import { packUp } from "../craft/campfire.js";
import { forgetRecipes, knows } from "../craft/kitchen.js";
import { contests } from "../fishing/contest.js";
import { answers, probe } from "./lib/probe.js";

probe("Handwerk: Spielleiter", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  answers(me, ["kaw.craft.admin.recipes"]);
  await openAdmin(me);
  ok(knows("royal_fish_feast") && knows("goulash"), "alle Rezepte gelernt");
  forgetRecipes();
  const bag = me.getComponent("minecraft:inventory").container;
  for (const [kit, block] of [["kitchen", "kitchen_stove"], ["brewery", "still"], ["smithy", "rune_forge"], ["tailor", "glass_bench"], ["angler", "kraken_fishing_rod"], ["trapper", "animal_trap"]]) {
    bag.clearAll();
    answers(me, ["kaw.craft.admin.workshop", `kaw.craft.admin.kit.${kit}`]);
    await openAdmin(me);
    ok(countOf(me, stack => stack.typeId === `kingdomsatwar:${block}`) > 0, `${kit}: ${block}`);
  }
  bag.clearAll();
  // was andere Themen über den Bus bekommen
  const asked = [ask("recipe_card", { dish: "goulash" }), ask("recipe_card", { realm: "nether" }), ask("tome", { id: "owl_eye" }), ask("tome", { group: "arcane" }), ask("dish", { id: "goulash", quality: 3 }),
    ask("drink", { id: "ale", stars: 5, count: 2 }), ask("fish", { id: "pike", count: 3 })];
  equal(asked.map(stack => stack?.typeId.replace("kingdomsatwar:", "")), ["recipe_card", "recipe_card", "enchanted_tome", "enchanted_tome", "goulash", "ale", "fish_pike"], "fertige Gegenstände für Händler");
  give(me, "kingdomsatwar:fish_bag");
  give(me, ask("fish", { id: "pike", count: 3 }));
  equal([ask("fish_bag", { player: me })?.price, ask("upgrade_fish_bag", { player: me }), ask("fish_bag", { player: me })?.level, ask("take_fish", { player: me, rarity: 1, count: 2 })], [12, true, 1, true], "Beutel und Fische für den Fischer");
  bag.clearAll();
  // am hellen Tag: Einer, der von selbst käme, packte gleich wieder ein – der vom Spielleiter bleibt
  dimension.runCommand("fill -16 119 -16 16 119 16 grass_block");
  me.teleport({ x: at.x - 13.5, y: at.y, z: at.z - 13.5 });            // aus der Ecke liegt fast die ganze Platte in seiner Reichweite
  await wait(2);
  world.setTimeOfDay(3000);
  answers(me, ["kaw.craft.admin.wanderer"]);
  await openAdmin(me);
  await wait(45);
  const [wanderer] = all("kingdomsatwar:wanderer");
  equal([!!wanderer, wanderer?.getProperty("kingdomsatwar:rest")], [true, 2], "der Wanderer sitzt am Feuer, auch am Tag");
  if (wanderer) packUp(wanderer);
  answers(me, ["kaw.craft.admin.contest"]);
  await openAdmin(me);
  equal(contests().length, 1, "Wettbewerb eröffnet");
  answers(me, ["kaw.craft.admin.contest.end"]);
  await openAdmin(me);
  equal(contests().length, 0, "… und wieder beendet");
  world.setTimeOfDay(1000);
}, { seconds: 40 });
