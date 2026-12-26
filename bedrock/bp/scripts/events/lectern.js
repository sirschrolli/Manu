// Lesepulte: Ein Script kann kein Buch auf ein Pult legen. Was in Java dort aufgeschlagen liegt (Aldrics Tagebuch im Basislager, das Buch der Karten im Zelt
// der Wahrsagerin, die Aufzeichnungen der Magier), liest man darum, indem man das Pult antippt.
import { world } from "@minecraft/server";
import { TAROT } from "../data/events.js";
import { sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { join, lines, para, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { inside } from "./places.js";

/** Eine Zahl in römischen Ziffern, wie sie auf den Karten steht. */
export function roman(n) {
  let text = "";
  for (const [value, sign] of [[10, "X"], [9, "IX"], [5, "V"], [4, "IV"], [1, "I"]]) for (; n >= value; n -= value) text += sign;
  return text;
}
/** Seiten, die im Verzeichnis der Bauwerke fehlen, weil Java sie erst zusammensetzt: was die zwölf Karten bedeuten. */
const MORE = {
  fortune_tent: () => TAROT.map(({ id, number, blessing }) => lines(join("§l", `${roman(number)} `, t(`tarot.kingdomsatwar.${id}`), "§r"), join(blessing ? "§2" : "§4", t(`tarot.kingdomsatwar.${id}.effect`), "§r"))),
};
const TITLES = { expedition: "book.kingdomsatwar.expedition.1.title", fortune_tent: "book.kingdomsatwar.tarot.title" };
/** Das Buch auf diesem Pult: { title, pages } – oder nichts. */
export function bookAt(dimension, { x, y, z }) {
  const place = inside(dimension, { x, y, z });
  if (!place) return undefined;
  for (const [i, part] of (place.spec.parts ?? [place.spec]).entries()) {
    for (const [a, b, c, found] of part.books ?? []) {
      const at = place.at([a, b, c], place.entry.h?.[i]);
      if (at.x !== x || at.y !== y || at.z !== z) continue;
      return { title: TITLES[place.kind] ? t(TITLES[place.kind]) : found.title, pages: [...found.pages.filter(page => page.translate || page.text || page.rawtext), ...(MORE[place.kind]?.() ?? [])] };
    }
  }
  return undefined;
}
export function read(player, { title, pages }) {
  sound(player.dimension, "BOOK_PAGE_TURN", player.location, { volume: 1, pitch: 1 });
  const text = pages.map(page => (page.translate && !page.with ? para(page.translate) : page));
  return list(player, { title, body: lines(...text.flatMap((page, i) => (i ? ["", page] : [page]))), entries: [{ text: t("gui.close"), run: () => undefined }] });
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Lesepult", ({ player, block, isFirstEvent }) => {
  if (!isFirstEvent || block.typeId !== "minecraft:lectern") return;
  const found = bookAt(block.dimension, block.location);
  if (found) soon(() => player.isValid && read(player, found), "Lesepult");
}));
