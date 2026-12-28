// Was man isst und trinkt: Güte der Gerichte, Sterne der Getränke, Wirkungen, der Rausch. Regeln wie in der Java-Mod (kitchen/DishQuality,
// kitchen/Dish, brewing/BrewQuality, brewing/Drinks, item/ChaosFood).
import { ItemStack, system, world } from "@minecraft/server";
import { DISHES as WRITTEN } from "../data/recipes_kitchen.js";
import { DRINKS } from "../data/recipes_brewery.js";
import { TITLES } from "../data/recipes_titles.js";
import { G } from "../data/craft_glyphs.js";
import { apply } from "../core/effects.js";
import { emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { item } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { playerBook } from "../core/store.js";
import { actionbar, decimal, german, join, t } from "../core/text.js";
import { guard, later, soon } from "../core/time.js";
import { pick } from "../core/vec.js";
import { mark } from "./marks.js";
import { effectText } from "./names.js";

/** Alle Gerichte. Brot und Kekse wirken nicht – in der Tabelle fehlt ihnen das Feld, hier haben alle jedes. */
export const DISHES = WRITTEN.map(d => ({ effects: [], ...d }));
export const dish = new Map(DISHES.map(d => [d.id, d]));

// ------------------------------------------------------------------------------------------- Güte der Gerichte
/** Einfach, gut, köstlich, meisterhaft: mehr Nährwert, sättigender, länger, und meisterhaft wirkt die erste Wirkung eine Stufe stärker (nur I auf II). */
export const QUALITY = [
  { key: "simple", color: "§7", nutrition: 0, saturation: 1, duration: 1, amplifier: 0 },
  { key: "good", color: "§a", nutrition: 1, saturation: 1.15, duration: 1.25, amplifier: 0 },
  { key: "delicious", color: "§6", nutrition: 2, saturation: 1.3, duration: 1.5, amplifier: 0 },
  { key: "masterful", color: "§d", nutrition: 3, saturation: 1.5, duration: 2, amplifier: 1 },
];
/** Zuschlag für den seltensten Fisch im Gericht. */
export const FISH_BONUS = [0, 4, 8, 12, 20];

export const qualityOf = score => (score >= 90 ? 3 : score >= 70 ? 2 : score >= 45 ? 1 : 0);
/** Punkte eines Kochgangs: der Schnitt der Spiele (je 0 bis 100) und der Fischzuschlag. */
export const scoreOf = (games, rarity) => (games.length ? Math.round(games.reduce((a, b) => a + Math.max(0, Math.min(100, b)), 0) / games.length) : 0) + (rarity === undefined ? 0 : FISH_BONUS[rarity]);

export const qualityName = quality => t(`kitchen.kingdomsatwar.quality.${QUALITY[quality].key}`);
const MARK = /^kitchen\.kingdomsatwar\.quality\.(\w+)$/;

/** Die Güte eines Gerichts (0 bis 3) steht in seiner Beschreibung. */
export function dishQuality(stack) {
  const found = mark(stack, MARK)?.found[1];
  return found ? Math.max(0, QUALITY.findIndex(q => q.key === found)) : 0;
}

/** Die Wirkungen eines Gerichts in dieser Güte: [Kennung, Ticks, Stufe]. */
export const dishEffects = (effects, quality) => effects.map(([id, ticks, amplifier], i) => [id, Math.round(ticks * QUALITY[quality].duration),
  i ? amplifier : Math.min(Math.max(amplifier, 1), amplifier + QUALITY[quality].amplifier)]);

/** Nährwert und Sättigung in dieser Güte. */
const filling = (d, quality) => {
  const nutrition = d.nutrition + QUALITY[quality].nutrition;
  return [nutrition, nutrition * Math.min(1.6, d.saturation * QUALITY[quality].saturation) * 2];
};

/**
 * Ein Gericht, das besser als einfach ist, sieht aus wie in Java: Der Name leuchtet in der Farbe der Güte, darunter stehen sie und ihre Sterne, was es so bewirkt, wie sehr es sättigt und was es ist. (Ein eigener
 * Name verdrängt die festen Zeilen am Gegenstand, darum steht hier alles.) Übersetzen kann das Spiel ihn nicht: Er steht in der Sprache dessen, der es bekommt, sonst in der des Ersten, der da ist.
 */
function dress(stack, quality, player) {
  const id = stack.typeId.slice(14), d = dish.get(id), { color } = QUALITY[quality], [de, en, rows = 0] = TITLES[id] ?? [], [nutrition, saturation] = filling(d, quality);
  if (de) stack.nameTag = `§r${color}${german(player ?? everyone()[0]) ? de : en}`;
  stack.setLore([
    join(color, qualityName(quality), " §6", G.star.repeat(quality)),
    ...dishEffects(d.effects, quality).map(effect => join("§9 ", effectText(effect))),
    // (mehr als 20 Sättigung kann niemand haben)
    join("§2", t("kitchen.kingdomsatwar.tooltip.food", nutrition, decimal(Math.min(20, saturation), 1))),
    ...Array.from({ length: rows }, (_, i) => join("§7", t(`kaw.dish.about.${id}.${i + 1}`))),
  ]);
  return stack;
}
export function dishStack(id, quality, count = 1, player = undefined) {
  const stack = new ItemStack(`kingdomsatwar:${id}`, count);
  return quality ? dress(stack, quality, player) : stack;
}
/** Trägt dieses Gericht noch den Namen, den es in der Küche bekam (und keinen vom Amboss)? */
export const plainlyNamed = stack => !stack.nameTag || dishQuality(stack) > 0 && !!TITLES[stack.typeId.slice(14)]?.includes(stack.nameTag.slice(4));
/** Ein Gericht, das nur noch seine Zeilen hat (aus der Auslage des Markts, aus einer früheren Fassung), bekommt seinen Namen in Farbe wieder. */
export function titled(stack, player) {
  const quality = stack.nameTag || !BASE.has(stack.typeId) ? 0 : dishQuality(stack);
  return quality ? dress(stack, quality, player) : stack;
}

/** Mehr Nährwert und Sättigung, als im Gegenstand steht. Satter als hungrig kann keiner sein, und die Grenze zieht das Spiel erst im nächsten Tick nach. */
export function feed(player, nutrition, saturation) {
  const hunger = player.getComponent("minecraft:player.hunger");
  if (hunger && nutrition > 0) hunger.setCurrentValue(Math.min(hunger.effectiveMax, hunger.currentValue + nutrition));
  if (saturation <= 0) return;
  later(2, () => {
    const full = player.isValid ? player.getComponent("minecraft:player.saturation") : undefined;
    if (full) full.setCurrentValue(Math.min(full.effectiveMax, hunger.currentValue, full.currentValue + saturation));
  }, "Sättigung");
}

// ------------------------------------------------------------------------------------------- Sterne der Getränke
const STARS = /^kaw\.brew\.stars\.(\d)$/;
/** So lange wirkt ein Getränk mit ein bis fünf Sternen (fünf wirken dazu eine Stufe stärker); ohne Angabe sind es drei. */
export const STAR_TIME = [0, 0.5, 0.75, 1, 1.5, 2];
export const starsOf = stack => Number(mark(stack, STARS)?.found[1] ?? 3);
export const drinkEffects = (id, stars) => (DRINKS[id]?.effects ?? []).map(([effect, ticks, amplifier], i) => [effect, Math.round(ticks * STAR_TIME[stars]), amplifier + (stars === 5 && i === 0 ? 1 : 0)]);
export const starLine = stars => join("§6", G.star.repeat(stars), G.star_empty.repeat(5 - stars), "§r§7 ", t(`kaw.brew.stars.${stars}`));

export function drinkStack(id, stars, count = 1) {
  const stack = new ItemStack(id, count);
  stack.setLore([starLine(stars)]);
  return stack;
}

// ------------------------------------------------------------------------------------------- Der Rausch
/** Bier hebt den Pegel um 1, Wein um 2, ein Brand um 4; alle 600 Ticks sinkt er um 1. */
const tipsy = playerBook("kaw:tipsy", () => ({ level: 0, at: 0 }));
export function tipsyLevel(player) {
  const { level, at } = tipsy.of(player);
  return Math.max(0, level - Math.max(0, gameTime() - at) / 600);
}
function setTipsy(player, level) {
  Object.assign(tipsy.of(player), { level, at: gameTime() });
  tipsy.touch(player);
}

export function drank(player, strength) {
  const level = tipsyLevel(player) + strength;
  setTipsy(player, level);
  if (level >= 3) apply(player, "nausea", level >= 10 ? 600 : level >= 6 ? 400 : 160);
  if (level >= 6) apply(player, "slowness", 600, level >= 10 ? 1 : 0);
  if (level >= 10) {
    apply(player, "weakness", 1200);
    apply(player, "blindness", 60);
  }
  if (level >= 14) apply(player, "poison", 120);
  const stage = level >= 14 ? "poisoned" : level >= 10 ? "wasted" : level >= 6 ? "drunk" : level >= 3 ? "tipsy" : undefined;
  if (stage) actionbar(player, level >= 10 ? "§c" : "§6", t(`message.kingdomsatwar.tipsy.${stage}`));
  return level;
}

/** Der Rollmops gegen den Kater. */
export function sober(player, by = 6) {
  const before = tipsyLevel(player);
  setTipsy(player, Math.max(0, before - by));
  let eased = false;
  for (const id of ["nausea", "slowness", "weakness", "blindness"]) if (player.getEffect(id)) eased = player.removeEffect(id) || eased;
  if (before >= 1 || eased) actionbar(player, "§a", t("message.kingdomsatwar.tipsy.cured"));
  if (before >= 6) emit("hangover", { player });
}

// ------------------------------------------------------------------------------------------- Chaosbohnen: jedes Mal anders
const GOOD = [["speed", 200, 1], ["haste", 200, 1], ["jump_boost", 200, 1], ["regeneration", 100, 0], ["resistance", 200, 0], ["strength", 200, 0], ["night_vision", 400, 0], ["slow_falling", 200, 0]];
const BAD = [["nausea", 160, 0], ["slowness", 200, 0], ["mining_fatigue", 200, 0], ["hunger", 200, 0], ["levitation", 40, 0], ["glowing", 300, 0]];
const STEW = [["speed", 1800, 0], ["haste", 1800, 0], ["jump_boost", 1800, 0], ["regeneration", 300, 0], ["resistance", 1800, 0], ["strength", 1800, 0], ["night_vision", 1800, 0],
  ["fire_resistance", 1800, 0], ["water_breathing", 1800, 0], ["slow_falling", 1800, 0], ["absorption", 1200, 0], ["luck", 1800, 0]];
export const chaos = stew => pick(stew ? STEW : Math.random() < 2 / 3 ? GOOD : BAD);

// ------------------------------------------------------------------------------------------- Essen
const BASE = new Map(DISHES.map(d => [`kingdomsatwar:${d.id}`, d]));
const SPECIAL = {
  "kingdomsatwar:chaos_beans": player => apply(player, ...chaos(false)),
  "kingdomsatwar:chaos_bean_stew": player => apply(player, ...chaos(true)),
  "kingdomsatwar:rollmops": player => sober(player),
};

/** Alles, was geschieht, wenn jemand `stack` gegessen oder getrunken hat (Hunger und leere Schüssel macht das Spiel selbst). */
export function eaten(player, stack, effects = []) {
  const id = stack.typeId, made = BASE.get(id), drink = DRINKS[id];
  let given = effects;
  if (made) {
    const quality = dishQuality(stack), [nutrition, saturation] = filling(made, quality);
    given = dishEffects(made.effects, quality);
    // (was in einem einfachen steckt, gibt schon das Spiel)
    if (quality) feed(player, nutrition - made.nutrition, saturation - made.nutrition * made.saturation * 2);
  } else if (drink) given = drinkEffects(id, starsOf(stack));
  for (const [effect, ticks, amplifier] of given) apply(player, effect, ticks, amplifier);
  if (drink) drank(player, drink.strength);
  SPECIAL[id]?.(player);
  emit("eaten", { player, id, quality: made ? dishQuality(stack) : undefined });
}

/** Beide Wege melden denselben Bissen: der Baustein (hat die Wirkungen dabei) und das Ereignis (kommt auch, wo der Baustein fehlt). */
const last = new Map();
function finish(player, stack, effects) {
  const before = last.get(player.id);
  if (before && system.currentTick - before.at <= 2 && before.id === stack.typeId) return;
  last.set(player.id, { at: system.currentTick, id: stack.typeId });
  eaten(player, stack, effects);
}
item("kingdomsatwar:eat", {
  onConsume({ itemStack, source }, { params }) {
    if (source?.typeId === "minecraft:player" && itemStack) finish(source, itemStack, params?.effects);
  },
});
world.afterEvents.itemCompleteUse.subscribe(guard("Essen", ({ source, itemStack }) => {
  const id = itemStack?.typeId;
  if (BASE.has(id) || SPECIAL[id] || DRINKS[id]) finish(source, itemStack);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => last.delete(playerId));

// Gerichte aus der Zeit, als nur die Güte daranstand: Sobald sich im Gepäck eines rührt, sieht es aus wie die neuen (und passt wieder mit ihnen auf einen Stapel)
world.afterEvents.playerInventoryItemChange.subscribe(guard("Gericht", ({ player, slot, itemStack }) => {
  if (!itemStack || itemStack.nameTag || !TITLES[itemStack.typeId.slice(14)] || !BASE.has(itemStack.typeId) || !dishQuality(itemStack)) return;
  soon(() => {
    const bag = player.isValid && player.getComponent("minecraft:inventory")?.container, now = bag && bag.getItem(slot);
    if (now && !now.nameTag && now.typeId === itemStack.typeId) bag.setItem(slot, titled(now, player));
  }, "Gericht");
}));
