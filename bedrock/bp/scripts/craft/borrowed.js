// Geborgte Beute: Einige unserer Truhen – Gezeitenschrein, Sternwarte, Räuberlager, Hortfeste … – enthalten in Java zusätzlich, was in der Truhe des Bauwerks von
// Minecraft lag, an dessen Stelle sie stehen. Java dünnt diese Beute beim ersten Öffnen aus wie jede andere (loot/LeanLootModifier); eine Beutetabelle in Bedrock
// kann das nicht. Darum liegt in so einer Truhe nur ein gestempelter Zettel („loot:chests/buriedtreasure“, tools/kaw/loot.py); wer sie zum ersten Mal öffnet, für
// den würfelt `borrow` aus, was wirklich darin ist (treasure.js).
//
// Den Zettel gibt es nur in Truhen, die noch niemand geöffnet hat: Was einmal offen war – auch vor diesem Stand –, rührt hier niemand mehr an.
//
// Vorsicht: Eine Karte zu einem Bauwerk von Minecraft darf hier niemand auswürfeln. Das Spiel sucht das Ziel sofort, findet nichts und steht so lange still – nach
// einem Herrenhaus 16 bis 34 Sekunden. Die fünf Tabellen, die solche Karten verteilen, sind darum durch eigene ersetzt (tools/kaw/strewn.py, tests/karten.js).
import { ItemStack, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { pick } from "../core/vec.js";
import { JEWELS, LEAN } from "../data/loot.js";
import { worldOf } from "../world/places.js";
import { pickRecipe, recipeCard } from "./kitchen.js";

/** Funde der Welt (RealmJewelLootModifier) und Rezeptkarten, ganz selten eine Legende (RecipeCardLootModifier). */
export const JEWEL = 0.03, CARD = 0.12, LEGEND = 0.004;

/** Um welchen Anteil Glück die Kargheit mildert: 4 Glück ein Drittel, 8 die Hälfte. */
export const share = luck => (luck > 0 ? luck / (luck + 8) : 0);

/** Was man für den Fortgang braucht, nimmt niemand weg (LeanLootModifier.needed). */
const NEEDED = /^minecraft:(?:heart_of_the_sea|netherite_upgrade_smithing_template|(?:ominous_)?trial_key)$/;
/** Kostbares (LeanLootModifier.valuable), soweit es nicht schon daran zu erkennen ist, dass es sich abnutzt oder verzaubert ist. */
const PRECIOUS = new RegExp(`^minecraft:(?:${["diamond", "emerald", "gold_ingot", "(?:gold|diamond|emerald)_block", "netherite_(?:scrap|ingot)", "enchanted_book", "(?:enchanted_)?golden_apple",
  "experience_bottle", "filled_map", "\\w+_smithing_template", "\\w+_banner_pattern", "music_disc_\\w+", "disc_fragment_5", "echo_shard", "recovery_compass", "goat_horn", "nautilus_shell", "heavy_core",
  "ominous_bottle", "\\w+_(?:skull|head|pottery_sherd)", "totem_of_undying", "beacon", "conduit", "dragon_breath", "nether_star"].join("|")})$`);
export const needed = stack => NEEDED.test(stack.typeId);
export const valuable = stack => PRECIOUS.test(stack.typeId) || stack.hasComponent("minecraft:durability") || (stack.getComponent("minecraft:enchantable")?.getEnchantments().length ?? 0) > 0;

/** Was von diesen Stapeln in einer Truhe liegen bleibt: Einer fällt ganz weg, ein kostbarer noch öfter, die übrigen schrumpfen. `power`: das Glück dessen, der sie öffnet. */
export function lean(stacks, power = 0, random = Math.random) {
  const mild = share(power), kept = [];
  for (const stack of stacks) {
    if (!needed(stack)) {
      if (random() < (valuable(stack) ? LEAN.precious : LEAN.drop) * (1 - mild)) continue;
      if (stack.amount > 1) stack.amount = Math.max(1, Math.round(stack.amount * (LEAN.keep + (1 - LEAN.keep) * mild)));
    }
    kept.push(stack);
  }
  return kept;
}
/** Ganz leer bleibt keine Truhe: das Bescheidenste, und zwar nur eins davon. */
function least(stacks) {
  const found = (stacks.find(stack => !valuable(stack)) ?? stacks[0])?.clone();
  if (found) found.amount = 1;
  return found ? [found] : [];
}

/** Minecrafts Stück in unserer Welt: Den alten Kompass gibt es nicht mehr, es ist ein Wegkompass; eine Karte zu Minecrafts Bauwerken führte ins Leere. */
export function ours(stack) {
  if (stack.typeId === "minecraft:compass") return new ItemStack("kingdomsatwar:waystone_compass", stack.amount);
  return stack.typeId === "minecraft:filled_map" ? undefined : stack;
}

/** Zieht einmal aus einer Tabelle, ungekürzt; [], wenn es sie nicht gibt. */
export function draw(path) {
  const tables = world.getLootTableManager(), table = tables.getLootTable(path);
  return (table && tables.generateLootFromTable(table)) ?? [];
}

const KITCHENS = { urmeer: "sea", void: "any" };
/** Was in jeder Truhe dieser Welt dazukommen kann, ungekürzt: ein Schmuckstück, das es nur hier gibt, und eine Rezeptkarte. In den Dungeons nichts. */
export function finds(dimension, random = Math.random) {
  const realm = worldOf(dimension), found = [];
  if (!realm) return found;
  if (random() < JEWEL && JEWELS[realm]?.length) found.push(new ItemStack(pick(JEWELS[realm])));
  if (random() < LEGEND) found.push(recipeCard(pickRecipe("legend")));
  else if (random() < CARD) found.push(recipeCard(pickRecipe(KITCHENS[realm] ?? realm)));
  return found;
}

/**
 * Was von Minecrafts Beute in einer unserer Truhen liegt: { loot, spare }. `spare` läge darin, wenn sonst gar nichts übrig bliebe – ob die Truhe leer ist, weiß
 * nur, wer sie füllt.
 */
export function thin(stacks, dimension, power = 0) {
  const all = stacks.map(ours).filter(Boolean), spare = least(all);
  return { loot: [...lean(all, power), ...finds(dimension)], spare };
}
/** Dasselbe, frisch gezogen aus einer Tabelle von Minecraft („chests/buriedtreasure“). */
export function borrow(path, dimension, power = 0) {
  const all = draw(path);
  if (!all.length) report("Geborgte Beute", `${path} gibt nichts her`);
  return thin(all, dimension, power);
}
