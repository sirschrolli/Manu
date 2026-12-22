// Lesepulte: Ein Script kann kein Buch auf ein Pult legen. Was in Java dort aufgeschlagen liegt (Aldrics Tagebuch im Basislager, das Buch der Karten im Zelt
// der Wahrsagerin, die Aufzeichnungen der Magier), liest man darum, indem man das Pult antippt.
import { world } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { inside } from "./places.js";

const TITLES = { expedition: "book.kingdomsatwar.expedition.1.title", fortune_tent: "book.kingdomsatwar.tarot.title" };
/** Das Buch auf diesem Pult: { title, pages } – oder nichts. */
export function bookAt(dimension, { x, y, z }) {
  const place = inside(dimension, { x, y, z });
  if (!place) return undefined;
  for (const [i, part] of (place.spec.parts ?? [place.spec]).entries()) {
    for (const [a, b, c, found] of part.books ?? []) {
      const at = place.at([a, b, c], place.entry.h?.[i]);
      if (at.x !== x || at.y !== y || at.z !== z) continue;
      return { title: TITLES[place.kind] ? t(TITLES[place.kind]) : found.title, pages: found.pages.filter(page => page.translate || page.text || page.rawtext) };
    }
  }
  return undefined;
}
export function read(player, { title, pages }) {
  sound(player.dimension, "BOOK_PAGE_TURN", player.location, { volume: 1, pitch: 1 });
  return list(player, { title, body: lines(...pages.flatMap((page, i) => (i ? ["", page] : [page]))), entries: [{ text: t("gui.close"), run: () => undefined }] });
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Lesepult", ({ player, block, isFirstEvent }) => {
  if (!isFirstEvent || block.typeId !== "minecraft:lectern") return;
  const found = bookAt(block.dimension, block.location);
  if (found) soon(() => player.isValid && read(player, found), "Lesepult");
}));
