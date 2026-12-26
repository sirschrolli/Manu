// Beutestempel: Beutetabellen können in Bedrock nichts auswürfeln, was ein Gegenstand sich merkt. Darum steht dort in der ersten Beschreibungszeile
// ein unsichtbarer Stempel („§“ und Hexziffern von „kaw:…“), und sobald ein Spieler das Stück hat, wird er eingelöst:
//   card:<Welt>   ein noch unbekanntes Rezept      ench:<Gruppe>   eine Verzauberung der Mod      curse   ein Fluch
import { world } from "@minecraft/server";
import { single } from "../core/lore.js";
import { report } from "../core/time.js";
import { pick, randInt } from "../core/vec.js";
import { curse } from "./curses.js";
import { firstSight, MAGIC, randomTome, TOME, tome } from "./enchant.js";
import { dishOnCard, pickRecipe, recipeCard } from "./kitchen.js";
import { magicOf } from "./pieces.js";

const HEX = /^(?:§[0-9a-f])+$/;
/** Der Text eines Stempels oder `undefined`. */
export function readStamp(line) {
  const text = typeof line === "string" ? line : line?.text ?? (line?.rawtext?.length === 1 ? line.rawtext[0].text : undefined);
  if (!text || !HEX.test(text)) return undefined;
  const hex = text.replaceAll("§", ""), plain = hex.match(/../g)?.map(pair => String.fromCharCode(parseInt(pair, 16))).join("") ?? "";
  return plain.startsWith("kaw:") ? plain.slice(4) : undefined;
}
/** Schreibt einen Stempel (nur für Proben). */
export const stamp = text => [...`kaw:${text}`].map(c => c.charCodeAt(0).toString(16).padStart(2, "0").replace(/./g, "§$&")).join("");

/** Löst den Stempel eines Stücks ein und gibt zurück, was daraus wird (oder `undefined`, wenn keiner daran ist). */
export function redeem(stack) {
  const lore = stack.getRawLore(), text = lore.length ? readStamp(lore[0]) : undefined;
  if (!text) return undefined;
  const [what, detail] = text.split(":");
  stack.setLore(lore.slice(1));
  if (what === "card") return recipeCard(pickRecipe(detail), stack.amount);
  if (what === "ench") return randomTome(detail);
  if (what === "curse") return curse(stack);
  report("Stempel", `unbekannt: ${text}`);
  return stack;
}

const CARD = "kingdomsatwar:recipe_card";
/** Leer, weil es aus dem Kreativ-Inventar (oder von „/give“) kommt: Es schreibt sich selbst – ein Buch mit irgendeiner Verzauberung, eine Karte mit irgendeinem Rezept. */
export function filled(stack) {
  if (stack.typeId === TOME && !Object.keys(magicOf(stack)).length) {
    const id = pick(Object.keys(MAGIC));
    return tome(id, randInt(1, MAGIC[id].max));
  }
  if (stack.typeId === CARD && !dishOnCard(stack)) return recipeCard(pickRecipe(pick(["overworld", "nether", "end", "fae"])), stack.amount);
  return undefined;
}
world.afterEvents.playerInventoryItemChange.subscribe(({ player, itemStack, beforeItemStack, slot }) => {
  // Stempel und Verzaubertes gibt es nur an Einzelstücken und Rezeptkarten; wechselt nur die Abnutzung, war das Stück schon dran
  if (!itemStack || (itemStack.typeId !== CARD && (!single(itemStack) || beforeItemStack?.typeId === itemStack.typeId)) || !player.isValid) return;
  try {
    const place = player.getComponent("minecraft:inventory").container.getSlot(slot);
    if (!place.hasItem() || place.typeId !== itemStack.typeId) return;
    const stack = place.getItem(), made = redeem(stack) ?? filled(stack);
    if (made) place.setItem(made);
    else if (single(stack) || stack.typeId === "minecraft:enchanted_book") firstSight(player, place, stack);
  } catch (error) {
    report("Stempel", error);
  }
});
