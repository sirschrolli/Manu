// Küche: Rechenregeln, Rezeptkarten, ein ganzes Gericht am Herd (alle vier Minispiele), Essen mit Güte.
import { InputPermissionCategory, ItemStack } from "@minecraft/server";
import { openHub } from "../core/hub.js";
import { windowOpen } from "../core/menu.js";
import { free } from "../core/text.js";
import { answers, probe } from "./lib/probe.js";
import { bot } from "./lib/bot.js";
import { play, playing } from "../craft/play.js";
import { countOf, give, leftover, nameOf } from "../craft/bag.js";
import { dish, dishEffects, dishQuality, DISHES, dishStack, eaten, qualityOf, scoreOf } from "../craft/dishes.js";
import { dishOnCard, forgetRecipes, knows, recipeCard, showDish } from "../craft/kitchen.js";
import { chop, flip, heat, stir } from "../craft/games.js";

probe("kueche", async ({ ok, equal, player, dimension, at, wait }) => {
  equal([44, 45, 70, 90].map(qualityOf), [0, 1, 2, 3], "Güte aus Punkten");
  equal(scoreOf([60, 80], 4), 90, "Punkte: Schnitt und Fischzuschlag");
  equal(dishEffects([["speed", 1000, 0], ["luck", 100, 0]], 3), [["speed", 2000, 1], ["luck", 200, 0]], "meisterhaft: doppelt so lang, erste Wirkung stärker");
  equal(dishEffects([["speed", 1000, 1]], 3)[0][2], 1, "II bleibt II");

  const { me, act } = await player();
  // Stapeln und Namen
  equal(dishQuality(dishStack("goulash", 2)), 2, "Güte steht in der Beschreibung");
  give(me, dishStack("goulash", 2, 2));
  give(me, dishStack("goulash", 2, 1));
  give(me, dishStack("goulash", 0, 1));
  const bag = me.getComponent("minecraft:inventory").container;
  const amounts = Array.from({ length: 4 }, (_, i) => bag.getItem(i)?.amount ?? 0);
  equal(amounts, [3, 1, 0, 0], "gleiche Güte stapelt");
  console.warn(`[KAW] Namen ${JSON.stringify([nameOf("minecraft:potato"), nameOf("minecraft:bowl"), nameOf("minecraft:oak_planks"), nameOf("kingdomsatwar:onion")])} ${JSON.stringify(leftover(new ItemStack("kingdomsatwar:wine")) ?? null, leftover(new ItemStack("kingdomsatwar:onion")) ?? null)}`);
  bag.clearAll();

  // jedes Gericht einmal aufgeschlagen und in jeder Güte gegessen – auch die ohne Wirkung (Bauernbrot, Brotzeitplatte …)
  const broken = [];
  for (const [i, d] of DISHES.entries()) {
    try {
      answers(me, []);
      await showDish(me, undefined, d);
      for (const quality of [0, 1, 2, 3]) eaten(me, dishStack(d.id, quality));
    } catch (error) {
      broken.push(`${d.id}: ${error}`);
    }
    if (i % 20 === 19) await wait(1);
  }
  equal(broken, [], "jedes Gericht: Rezept lesen und essen");
  for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
  me.extinguishFire?.();
  await wait(5);

  // Rezeptkarte
  forgetRecipes();
  const id = "goulash", d = dish.get(id);
  equal(dishOnCard(recipeCard(id)), id, "Gericht auf der Karte");
  bag.setItem(0, recipeCard(id));
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(3);
  ok(knows(id), "Rezept gelernt");
  equal(countOf(me, s => s.typeId === "kingdomsatwar:recipe_card"), 0, "Karte verbraucht");

  // Kochbuch im Hauptmenü
  answers(me, ["kaw.hub.books", "kaw.cook.book", "kitchen.kingdomsatwar.world.overworld", "goulash"]);
  await openHub(me);

  // ein ganzes Gericht
  const block = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  block.setType(`kingdomsatwar:${{ stove: "kitchen_stove", oven: "bake_oven", board: "cutting_board" }[d.station]}`);
  await wait(2);
  for (const need of d.needs) give(me, need.items[0], need.count);
  bag.setItem(8, undefined);
  me.selectedSlotIndex = 8;
  answers(me, ["goulash", "cook"]);
  await act("lookAt", block.center());
  await act("interactBlock", block.location, "West");
  await wait(6);
  ok(playing(me), "Minispiel läuft");
  ok(block.permutation.getState("kaw:lit") === (d.station !== "board"), "das Feuer brennt");
  ok(!me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.LateralMovement), "beim Spielen steht er still");
  ok(windowOpen(me) && !free(me), "der Erzähler wartet, die Zeile gehört dem Spiel");
  await bot(me, wait);
  await wait(5);
  ok(!windowOpen(me), "danach darf der Erzähler wieder sprechen");
  const made = countOf(me, s => s.typeId === `kingdomsatwar:${id}`);
  equal(made, d.portions, "Portionen");
  equal(d.needs.map(n => countOf(me, s => n.items.includes(s.typeId))), d.needs.map(n => (n.items[0] === d.vessel ? 0 : 0)), "Zutaten verbraucht");

  // essen
  const slot = Array.from({ length: 36 }, (_, i) => i).find(i => bag.getItem(i)?.typeId === `kingdomsatwar:${id}`);
  const quality = dishQuality(bag.getItem(slot));
  bag.swapItems(slot, 0, bag);
  me.selectedSlotIndex = 0;
  me.getComponent("minecraft:player.hunger").setCurrentValue(4);
  await act("use", 0);
  await wait(45);
  await act("stopUse");
  const effect = me.getEffect(d.effects[0][0]);
  ok(effect && Math.abs(effect.duration - d.effects[0][1] * [1, 1.25, 1.5, 2][quality]) < 60, `Wirkung ${effect?.duration} bei Güte ${quality}`);
  equal(me.getComponent("minecraft:player.hunger").currentValue, Math.min(20, 4 + d.nutrition + quality), "Nährwert mit Güte");

  // jedes Spiel für sich
  for (const [name, game] of Object.entries({ stir, heat, flip, chop })) {
    let score;
    play(me, game(), { at: block.location, block }).then(result => (score = result ?? -1));
    await wait(2);
    const pace = await bot(me, wait);
    await wait(2);
    ok(score >= 60, `${name}: ${score} Punkte`);
    ok(pace < 9, `${name}: ${pace.toFixed(1)} Nachrichten je Sekunde`);
    console.warn(`[KAW] SPIEL ${name}: ${pace.toFixed(2)} Nachrichten je Sekunde, ${score} Punkte`);
  }
  // Aufhören mit Ducken, danach darf er wieder laufen
  let done;
  play(me, heat(), { at: block.location, block }).then(result => (done = result === undefined));
  await wait(5);
  await act("sneak", true);
  await wait(3);
  await act("sneak", false);
  ok(done && !playing(me), "Ducken hört auf");
  ok(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.LateralMovement) && me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Jump), "Laufen und Springen wieder frei");
  console.warn(`[KAW] ANZEIGE ${JSON.stringify(heat().draw({ t: 1 })).slice(0, 300)}`);
}, { seconds: 110 });
