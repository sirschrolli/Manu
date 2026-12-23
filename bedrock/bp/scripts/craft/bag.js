// Was der Spieler bei sich hat: zählen, für ein Rezept einplanen, nehmen (leere Eimer, Flaschen und Schüsseln kommen zurück), Namen anzeigen.
import { GameMode, ItemStack } from "@minecraft/server";
import { hand } from "../core/coins.js";
import { itemName, t } from "../core/text.js";

export const creative = player => player.getGameMode() === GameMode.Creative;

/** Alle Plätze: Inventar und zweite Hand. */
export function slots(player) {
  const bag = player.getComponent("minecraft:inventory").container;
  const all = Array.from({ length: bag.size }, (_, i) => bag.getSlot(i));
  const off = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Offhand");
  return off ? [...all, off] : all;
}

/** Was da ist: [{ slot, stack, left }] – `left` zählt beim Planen herunter. */
export const stock = player => slots(player).filter(slot => slot.hasItem()).map(slot => {
  const stack = slot.getItem();
  return { slot, stack, left: stack.amount };
});

/**
 * Plant ein Rezept: needs = [{ items: [Kennungen] , count } oder { match(stack), count, pick }]. Gibt [{ slot, stack, count }] zurück oder `undefined`,
 * wenn etwas fehlt. `pick(liste)` wählt unter mehreren passenden (sonst das erste).
 */
export function plan(player, needs, have = stock(player)) {
  const takes = [];
  for (const need of needs) {
    let missing = need.count;
    while (missing > 0) {
      const fitting = have.filter(h => h.left > 0 && (need.match ? need.match(h.stack) : need.items.includes(h.stack.typeId)));
      const from = need.pick && fitting.length ? need.pick(fitting) : fitting[0];
      if (!from) return undefined;
      const count = Math.min(missing, from.left);
      from.left -= count;
      missing -= count;
      takes.push({ slot: from.slot, stack: from.stack, count });
    }
  }
  return takes;
}

export const countOf = (player, match) => stock(player).reduce((sum, h) => sum + (match(h.stack) ? h.stack.amount : 0), 0);

const LEFTOVER = {
  "minecraft:milk_bucket": "minecraft:bucket", "minecraft:water_bucket": "minecraft:bucket", "minecraft:lava_bucket": "minecraft:bucket", "minecraft:honey_bottle": "minecraft:glass_bottle",
  "minecraft:potion": "minecraft:glass_bottle", "minecraft:mushroom_stew": "minecraft:bowl", "minecraft:rabbit_stew": "minecraft:bowl", "minecraft:beetroot_soup": "minecraft:bowl",
  "kingdomsatwar:vinegar": "minecraft:glass_bottle",
};
/** Was von einer Zutat übrig bleibt (Eimer, Flasche, Schüssel). */
export function leftover(stack) {
  if (LEFTOVER[stack.typeId] || !stack.typeId.startsWith("kingdomsatwar:")) return LEFTOVER[stack.typeId];
  try {
    return stack.getComponent("minecraft:food")?.usingConvertsTo || undefined;
  } catch {
    return undefined;                              // das Spiel wirft, wenn nichts übrig bleibt
  }
}

/** Nimmt, was `plan` ausgesucht hat. */
export function consume(player, takes) {
  const back = new Map();
  for (const { slot, stack, count } of takes) {
    if (slot.amount <= count) slot.setItem(undefined);
    else slot.amount -= count;
    const rest = leftover(stack);
    if (rest) back.set(rest, (back.get(rest) ?? 0) + count);
  }
  for (const [id, count] of back) give(player, id, count);
}

/** Gibt einen Gegenstand (Kennung oder Stapel). */
export function give(player, what, count = 1) {
  if (typeof what !== "string") return hand(player, what);
  const size = new ItemStack(what).maxAmount;
  for (let left = count; left > 0; left -= size) hand(player, new ItemStack(what, Math.min(size, left)));
}

/** Nimmt aus der Haupthand (im Kreativmodus nichts). */
export function spend(player, count = 1) {
  if (creative(player)) return;
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand");
  if (!slot.hasItem()) return;
  if (slot.amount <= count) slot.setItem(undefined);
  else slot.amount -= count;
}

const names = new Map();
/** Name eines Gegenstands in der Sprache des Spielers, von der Mod oder von Minecraft. */
export function nameOf(id) {
  if (!id.includes(":")) id = `kingdomsatwar:${id}`;
  if (id.startsWith("kingdomsatwar:")) return itemName(id);
  if (!names.has(id)) names.set(id, new ItemStack(id).localizationKey);
  return t(names.get(id));
}
