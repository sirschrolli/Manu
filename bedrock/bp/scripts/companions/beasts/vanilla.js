// Zahme Tiere, die das Spiel selbst mitbringt (Wolf, Katze, Papagei, Pferd, Esel, Lama, Kamel …): Sie gehorchen, wie man es kennt, stehen aber wie alle
// anderen im Buch der Gefährten, damit ihr Herr sie wiederfindet und rufen kann. Zweierlei ist anders als sonst – wie in der Java-Mod: Sie sind schwerer zu
// zähmen (companions/taming.js; ein Wolf braucht zehn bis zwanzig Knochen, und jeder zählt). Und auch unser Fleisch und unser Fisch schmecken ihnen.
import { ItemStack, world } from "@minecraft/server";
import { hand as give } from "../../core/coins.js";
import { alive, heal, health } from "../../core/combat.js";
import { sound } from "../../core/fx.js";
import { all, kind } from "../../core/kinds.js";
import { actionbar, t } from "../../core/text.js";
import { later } from "../../core/time.js";
import { chance, randInt } from "../../core/vec.js";
import { feelings, nameOf } from "../bond.js";
import { consume, touch } from "../touch.js";
import { trusts, wins } from "../taming.js";

const WOLF = "minecraft:wolf", CAT = "minecraft:cat", NEED = "kaw:bones", GOT = "kaw:bones_fed";
/** So viele Knochen braucht ein Wolf mindestens und höchstens (bis 1.0.12 waren es fünf bis zehn; wer schon gefüttert ist, behält seine Zahl). */
export const BONES = [10, 20];
const tamed = pet => pet.hasComponent("minecraft:is_tamed");
const wild = pet => !!pet.getComponent("minecraft:tameable") && !tamed(pet);
function win(pet, player) {
  pet.getComponent("minecraft:tameable").tame(player);                       // das Spiel meldet es, das Buch der Gefährten trägt ihn ein
  feelings(pet, true);
  actionbar(player, "§a", t("message.kingdomsatwar.companion.tamed", nameOf(pet)));
}

/** Ein Knochen für einen wilden Wolf; beim letzten ist er zahm. */
export function giveBone(wolf, player) {
  if (!wild(wolf)) return;
  let need = wolf.getDynamicProperty(NEED);
  if (need === undefined) wolf.setDynamicProperty(NEED, (need = randInt(...BONES)));
  const got = (wolf.getDynamicProperty(GOT) ?? 0) + 1;
  wolf.setDynamicProperty(GOT, got);
  consume(player);
  sound(wolf.dimension, "random.eat", wolf.location, { volume: 0.7, pitch: 1.1 });
  if (got < need) {
    // (nach ein paar Knochen gäben die meisten auf: Dass jeder zählt, muss man lesen können)
    feelings(wolf, false);
    actionbar(player, "§e", t(got * 2 < need ? "kaw.begleiter.wolf.more" : "kaw.begleiter.wolf.soon"));
    return;
  }
  wolf.setDynamicProperty(NEED, undefined);
  wolf.setDynamicProperty(GOT, undefined);
  win(wolf, player);
}
touch(WOLF, [{
  name: "bone", when: ({ entity, item }) => item?.typeId === "minecraft:bone" && wild(entity) && !entity.hasComponent("minecraft:angry"),
  run: ({ entity, player, item }) => item?.typeId === "minecraft:bone" && giveBone(entity, player),
}]);

/**
 * Was ihnen von unserem Essen schmeckt (Java: wolf_food, cat_food), und wie viele Lebenspunkte es zurückgibt: dem Wolf das Doppelte dessen, wie es sättigt, der Katze
 * das Einfache. (Paaren lassen sie sich nur mit Minecrafts Futter, das bestimmt das Spiel.)
 */
export const TREATS = {
  [WOLF]: { "kingdomsatwar:venison": 6, "kingdomsatwar:cooked_venison": 16, "kingdomsatwar:raw_sausage": 4, "kingdomsatwar:sausage": 14 },
  [CAT]: { "kingdomsatwar:fish_fillet_cooked": 6 },
};
/** Die im Spiel selbst würfeln, ob ein Bissen sie zähmt: Dem kommen wir zuvor. `odds`: Bis 1.0 (in Java) gelang einer von so vielen. */
const SNACKS = {
  [CAT]: { odds: 3, eats: "mob.cat.eat", food: ["cod", "salmon", "kingdomsatwar:fish_fillet_cooked"] },
  "minecraft:parrot": { odds: 10, eats: "mob.parrot.eat", food: ["wheat_seeds", "melon_seeds", "pumpkin_seeds", "beetroot_seeds", "torchflower_seeds", "pitcher_pod"] },
  "minecraft:nautilus": { odds: 3, eats: "mob.nautilus.eat", food: ["pufferfish", "pufferfish_bucket"], grown: true },
  "minecraft:zombie_nautilus": { odds: 3, eats: "mob.zombie_nautilus.eat", food: ["pufferfish", "pufferfish_bucket"], grown: true },
};
for (const one of Object.values(SNACKS)) one.food = new Set(one.food.map(id => (id.includes(":") ? id : `minecraft:${id}`)));
/** Zähmte ihn dieser Bissen vielleicht? */
const tempts = (pet, item) => !!SNACKS[pet.typeId]?.food.has(item?.typeId) && wild(pet) && !(SNACKS[pet.typeId].grown && pet.hasComponent("minecraft:is_baby"));
const hungry = pet => tamed(pet) && health(pet).currentValue < health(pet).effectiveMax;
export function treat(pet, player, item) {
  if (!alive(pet)) return;
  const points = TREATS[pet.typeId]?.[item?.typeId], woos = tempts(pet, item);
  if (!woos && !(points && hungry(pet))) return;
  consume(player);
  if (item.typeId === "minecraft:pufferfish_bucket" && player.getGameMode() !== "Creative") give(player, new ItemStack("minecraft:water_bucket"));
  sound(pet.dimension, woos ? SNACKS[pet.typeId].eats : "random.eat", pet.location, { volume: woos ? 1 : 0.7, pitch: woos ? 1 : 1.1 });
  if (!woos) return void (heal(pet, points), feelings(pet, true));
  if (wins(pet, player, SNACKS[pet.typeId].odds)) win(pet, player);
  else feelings(pet, false);
}
touch([WOLF, ...Object.keys(SNACKS)], [{
  // (im Kreativmodus würfelt das Spiel wie immer; nur unser Futter kennt es nicht)
  name: "treat", when: ({ entity, player, item }) => tempts(entity, item) && (player.getGameMode() !== "Creative" || item.typeId.startsWith("kingdomsatwar:")) ||!!TREATS[entity.typeId]?.[item?.typeId] && hungry(entity),
  run: ({ entity, player, item }) => treat(entity, player, item),
}]);

// ------------------------------------------------------------------------------------------- Ozelot und Wildkatze
// Zahm werden sie nie, aber sie verlieren die Scheu: Jeder dritte Fisch bringt sie näher, beim dritten Mal trauen sie einem. (Dem Spiel genügte das erste Mal, und danach fragt es nicht wieder.)
const OCELOT = "minecraft:ocelot", LYNX = "kingdomsatwar:wildcat", FISH = new Set(["minecraft:cod", "minecraft:salmon", "kingdomsatwar:fish_fillet_cooked"]), TRUST = 3, KNOWS = "kaw:trusts";
export const trusting = cat => (cat.typeId === LYNX ? cat.getProperty("kingdomsatwar:trusts") : cat.getDynamicProperty(KNOWS)) === true;
/** Ein Fisch für eine scheue Katze; wahr, wenn sie ihm jetzt traut. */
export function lure(cat, player) {
  consume(player);
  sound(cat.dimension, "mob.cat.eat", cat.location, { volume: 1 });
  const won = chance(1 / 3) && trusts(cat, player, TRUST);
  if (won) {
    if (cat.typeId === OCELOT) cat.setDynamicProperty(KNOWS, true);
    cat.triggerEvent(cat.typeId === OCELOT ? "minecraft:on_trust" : "kaw:trust");
  }
  feelings(cat, won);
  return won;
}
touch([OCELOT, LYNX], [{
  name: "treat", when: ({ entity, player, item }) => FISH.has(item?.typeId) && !trusting(entity) && player.getGameMode() !== "Creative",
  run: ({ entity, player, item }) => FISH.has(item?.typeId) && !trusting(entity) && lure(entity, player),
}]);
// Welche Wildkatze schon vertraute, ehe es gezählt wurde (bis 1.0.12), sieht man an ihrem Verhalten
const recall = cat => cat.isValid && cat.triggerEvent("kaw:recall");
kind(LYNX, { load: recall });
world.afterEvents.worldLoad.subscribe(() => later(40, () => all(LYNX).forEach(recall), "Wildkatzen"));
