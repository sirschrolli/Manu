// Beutestempel: Beutetabellen können in Bedrock nichts auswürfeln, was ein Gegenstand sich merkt. Darum steht dort in der ersten Beschreibungszeile
// ein unsichtbarer Stempel („§“ und Hexziffern von „kaw:…“), und sobald ein Spieler das Stück hat, wird er eingelöst:
//   card:<Welt>   ein noch unbekanntes Rezept      ench:<Gruppe>   eine Verzauberung der Mod      curse   ein Fluch
//   loot:<Tabelle>   ein Zettel: Hier liegt noch Beute aus einer Truhe von Minecraft (borrowed.js). Eingelöst wird er beim Öffnen der Truhe (treasure.js) –
//                    und erst hier, wenn ihn ein Trichter oder eine Explosion herausgeholt hat.
import { world } from "@minecraft/server";
import { hand } from "../core/coins.js";
import { luck } from "../core/effects.js";
import { single } from "../core/lore.js";
import { report } from "../core/time.js";
import { pick, randInt } from "../core/vec.js";
import { blueprint } from "../town/blueprint.js";
import { borrow, draw } from "./borrowed.js";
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
/** Die Tabelle, für die dieser Zettel steht („chests/buriedtreasure“), oder `undefined`. */
export function noteOn(stack) {
  if (stack?.typeId !== CARD) return undefined;
  const text = readStamp(stack.getRawLore()[0]);
  return text?.startsWith("loot:") ? text.slice(5) : undefined;
}
/** Tabellen, die Minecraft selbst gehören und die eine unserer Truhen (oder eine Mimik) unmittelbar nennt. */
const MINECRAFTS = /^chests\/(?:simple_dungeon|bastion_\w+)$/;
/** Was eine Truhentabelle hergibt, wenn ein Script sie zieht: ihre eigenen Stücke, dazu, was sie sich von Minecraft borgt. */
export function chestLoot(path, dimension, power = 0) {
  if (MINECRAFTS.test(path)) {
    const { loot, spare } = borrow(path, dimension, power);
    return loot.length ? loot : spare;
  }
  const found = [], spares = [];
  for (const stack of draw(path)) {
    const note = noteOn(stack);
    if (!note) {
      found.push(stack);
      continue;
    }
    const { loot, spare } = borrow(note, dimension, power);
    found.push(...loot);
    spares.push(...spare);
  }
  return found.length ? found : spares.slice(0, 1);
}
/** Ein Buch aus dem Kreativ-Inventar („book_dragonslayer_3“, tools/kaw/tomes.py). */
const SHELF = /^kingdomsatwar:book_(\w+)_(\d)$/;
/** Leer, weil es aus dem Kreativ-Inventar (oder von „/give“) kommt: Es schreibt sich selbst – ein Buch mit irgendeiner Verzauberung, eine Karte mit irgendeinem Rezept. */
export function filled(stack) {
  const [, id, level] = SHELF.exec(stack.typeId) ?? [];
  if (MAGIC[id]) return tome(id, Number(level));
  if (stack.typeId === TOME && !Object.keys(magicOf(stack)).length) {
    const id = pick(Object.keys(MAGIC));
    return tome(id, randInt(1, MAGIC[id].max));
  }
  if (stack.typeId === CARD && !dishOnCard(stack)) return recipeCard(pickRecipe(pick(["overworld", "nether", "end", "fae"])), stack.amount);
  return chosen(stack);
}
/** Stellvertreter im Kreativ-Inventar (tools/kaw/auswahl.py): „menu_card_goulash“ steht für die Karte mit diesem Rezept, „menu_plan_house_4“ für diesen Bauplan. */
const CHOSEN = /^kingdomsatwar:menu_(?:card_(\w+)|plan_(\w+)_(\d+))$/;
function chosen(stack) {
  const [found, dish, type, design] = CHOSEN.exec(stack.typeId) ?? [];
  return found && (dish ? recipeCard(dish) : blueprint(type, Number(design)));
}
world.afterEvents.playerInventoryItemChange.subscribe(({ player, itemStack, beforeItemStack, slot }) => {
  // Stempel und Verzaubertes gibt es nur an Einzelstücken und Rezeptkarten; wechselt nur die Abnutzung, war das Stück schon dran
  if (!itemStack || (itemStack.typeId !== CARD && (!single(itemStack) || beforeItemStack?.typeId === itemStack.typeId)) || !player.isValid) return;
  try {
    const place = player.getComponent("minecraft:inventory").container.getSlot(slot);
    if (!place.hasItem() || place.typeId !== itemStack.typeId) return;
    const stack = place.getItem(), note = noteOn(stack);
    if (note) {
      place.setItem();
      for (let i = 0; i < stack.amount; i++) for (const found of borrow(note, player.dimension, luck(player)).loot) hand(player, found);
      return;
    }
    const made = redeem(stack) ?? filled(stack);
    if (made) place.setItem(made);
    else if (single(stack) || stack.typeId === "minecraft:enchanted_book") firstSight(player, place, stack);
  } catch (error) {
    report("Stempel", error);
  }
});
