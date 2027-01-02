// Reparatur abschreiben (Java: enchant/CopyingRecipe): Ein Leeres verzaubertes Buch und sieben Erfahrungsfläschchen werden zu einem zweiten Buch mit Reparatur; das alte bleibt.
//
// In Java ist das ein Rezept an der Werkbank. Bedrocks Werkbank sieht nicht nach, WAS in einem verzauberten Buch steht: Sie nähme auch eines mit Schärfe und gäbe dafür Reparatur heraus.
// Darum benutzt man hier das leere Buch (auch an der Werkbank, wo man es aus Java erwartet). Das Fenster zeigt dieselben neun Felder; als Vorlage zählt nur ein Buch mit Reparatur und mit nichts
// sonst. Genommen wird erst, wenn alles da ist, und Nehmen und Geben geschehen im selben Augenblick.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { hand } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { drawn, grid, list } from "../core/menu.js";
import { onUse, stillHeld } from "../core/press.js";
import { actionbar, itemName, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { PAGES } from "../data/windows.js";
import { consume, countOf, nameOf, plan } from "./bag.js";
import { magicOf, vanillaAll } from "./pieces.js";

export const BLANK = "kingdomsatwar:blank_enchanted_book", BOOK = "minecraft:enchanted_book", FLASK = "minecraft:experience_bottle", FLASKS = 7;
const PICTURE = { [BLANK]: "textures/kaw/item/blank_enchanted_book", [BOOK]: "textures/items/book_enchanted", [FLASK]: "textures/items/experience_bottle" };
/** Die neun Felder der Werkbank: oben in der Mitte die Vorlage, darunter das leere Buch, ringsum die Fläschchen */
const FIELDS = [FLASK, BOOK, FLASK, FLASK, BLANK, FLASK, FLASK, FLASK, FLASK];

const spells = stack => [...Object.entries(vanillaAll(stack)), ...Object.entries(magicOf(stack))];
/** Ein Buch mit Reparatur und mit nichts sonst: Nur das lässt sich abschreiben. */
export const isOriginal = stack => stack?.typeId === BOOK && spells(stack).flat().join(" ") === "mending 1";
/** Reparatur steht darin, aber noch mehr */
const isMixed = stack => stack.typeId === BOOK && vanillaAll(stack).mending > 0 && !isOriginal(stack);
const owned = player => ({ [BOOK]: countOf(player, isOriginal), [BLANK]: countOf(player, ({ typeId }) => typeId === BLANK), [FLASK]: countOf(player, ({ typeId }) => typeId === FLASK) });

/** Das neue Buch: Reparatur und nichts sonst, auch nicht der Name oder die Amboss-Kosten des alten. */
function written() {
  const made = new ItemStack(BOOK);
  made.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("mending"), level: 1 });
  made.setDynamicProperty("kaw:seen", true);                               // (es ist nicht gefunden: Niemand legt noch etwas dazu, craft/enchant.js)
  return made;
}
/** Schreibt ab, wenn noch alles da ist: Leeres Buch und Fläschchen gehen, die Vorlage bleibt, das neue Buch kommt. */
export function copy(player) {
  const takes = owned(player)[BOOK] > 0 ? plan(player, [{ items: [BLANK], count: 1 }, { items: [FLASK], count: FLASKS }]) : undefined, made = takes && written();
  if (!isOriginal(made)) return false;
  consume(player, takes);
  hand(player, made);
  const { x, y, z } = player.location;
  sound(player.dimension, "block.enchanting_table.use", player.location, { volume: 0.8, pitch: 1.2 });
  particle(player.dimension, "enchant", { x, y: y + 1.6, z }, { count: 24, spread: { x: 0.5, y: 0.3, z: 0.5 }, speed: 0.6 });
  actionbar(player, "§b", t("kaw.copy.done"));
  return true;
}

/** Das Fenster: die neun Felder, was herauskommt, der Knopf. */
export function show(player) {
  const mine = owned(player), ready = mine[BOOK] > 0 && mine[BLANK] > 0 && mine[FLASK] >= FLASKS, title = t("kaw.copy.title"), run = () => copy(player);
  const book = join(nameOf(BOOK), ": ", t("enchantment.mending")), about = {
    [BOOK]: join("§f", book, "\n§7", t("kaw.copy.keeps")), [BLANK]: join("§f", itemName(BLANK)), [FLASK]: join("§f", nameOf(FLASK), "\n§7", t("kaw.copy.flasks", Math.min(FLASKS, mine[FLASK]), FLASKS)),
  };
  const hint = ready ? join("§a", t("kaw.copy.ready")) : join("§c", t(!mine[BOOK] && countOf(player, isMixed) ? "kaw.copy.mixed" : "kaw.copy.lacks"));
  if (!drawn(player)) {
    const line = (there, text) => join(there ? "§a✔ §r" : "§c✘ §r", text);
    return list(player, {
      title, body: lines(line(mine[BOOK] > 0, book), line(mine[BLANK] > 0, itemName(BLANK)), line(mine[FLASK] >= FLASKS, join(nameOf(FLASK), ` ${Math.min(FLASKS, mine[FLASK])}/${FLASKS}`)), "", hint),
      entries: ready ? [{ text: t("kaw.copy.write"), icon: PICTURE[BOOK], run }] : [],
    });
  }
  let flasks = 0;
  return grid(player, {
    page: PAGES.copy, title, body: "", focus: FIELDS.length + 1, cells: [
      ...FIELDS.map(id => {
        const there = id === FLASK ? ++flasks <= mine[FLASK] : mine[id] > 0;
        return { icon: PICTURE[id], ready: join(`§c§${there ? 0 : 2}§r`, about[id]) };          // (§2 dahinter: Das fehlt noch, roter Rand – tools/kaw/lock_ui.py)
      }),
      { icon: PICTURE[BOOK], text: join("§f", book) },
      ready ? { text: t("kaw.copy.write"), run } : undefined,
      { text: hint },
    ],
  });
}

onUse(guard("Abschreiben", ({ source, itemStack }) => void (itemStack?.typeId === BLANK && !stillHeld(source) && show(source))));
/** Mit dem leeren Buch in der Hand an die Werkbank geklickt (Proben rufen es selbst: Ein Probenspieler meldet das nie). */
export function atTable(event) {
  const { player, block, itemStack } = event;
  if (event.cancel || itemStack?.typeId !== BLANK || block.typeId !== "minecraft:crafting_table" || player.isSneaking) return;
  event.cancel = true;
  if (event.isFirstEvent) soon(() => player.isValid && show(player), "Abschreiben");
}
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Abschreiben: Werkbank", atTable));
