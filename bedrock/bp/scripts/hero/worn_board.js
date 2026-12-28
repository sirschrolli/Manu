// Das Zubehör, wie es in Java aussieht (client/accessory/AccessoryScreen): der Held, um ihn seine elf Plätze, unten das Gepäck, rechts alle Wirkungen. Ein Klick auf ein Teil im Gepäck legt es an, einer
// auf ein getragenes legt es ab (dort: Umschalt und Klick). Gemalt in tools/kaw/boards_worn.py; für Finger und einfache Fenster: worn_view.js und worn_window.js.
import { board } from "../core/board.js";
import { join, lines, t } from "../core/text.js";
import { ACCESSORIES, STAT_KINDS } from "../data/accessories.js";
import { kindAt, pieces, silent, worn } from "./worn.js";
import { PLACES, kindName, packActions, pieceIcon, pieceName, statLine } from "./worn_window.js";

const A = (key, ...args) => t(`gui.kingdomsatwar.accessories.${key}`, ...args), CLOTHES = ["hood", "tabard", "cloak"];

/** Rechts: was die Kleidung zeigt und was alles zusammen bringt, Zeile für Zeile. */
function effects(player, own) {
  const sum = {}, out = [], dot = line => join("§7• ", line);
  if (silent(player)) out.push(join("§c", t("kaw.hero.worn.silent")));
  for (const spot of PLACES) if (own[spot] && CLOTHES.includes(kindAt(spot))) out.push(dot(join("§7", A("garment", pieceName(own[spot].id, "§7")))));
  for (const name of pieces(player)) for (const [stat, value] of Object.entries(ACCESSORIES[name]?.stats ?? {})) sum[stat] = (sum[stat] ?? 0) + value;
  for (const stat of Object.keys(STAT_KINDS)) if (Math.abs(sum[stat] ?? 0) > 1e-6) out.push(dot(statLine(stat, sum[stat])));
  return out.length ? lines(...out) : join("§7", A("none"));
}

/** `found`: was im Gepäck liegt ([{ id, kind, slot, count }]), `about(id, art, …Zeilen)`: der Hinweis dazu, `take(platz)`, `put(teil)`: ablegen und anlegen (zeigen danach dieselbe Ansicht). */
export function showWornBoard(player, { found, about, take, put, again, back, focus }) {
  const own = worn(player), wearing = Object.values(own).map(piece => piece.id), twice = wearing.some((id, i) => wearing.indexOf(id) !== i), slots = {};
  for (const spot of PLACES) {
    const piece = own[spot], kind = kindAt(spot), fits = found.filter(other => other.kind === kind);
    slots[`platz${spot}`] = piece ? { text: about(piece.id, kind, join("§a", t("kaw.hero.worn.click.off"))), icon: pieceIcon(piece.id), run: take(spot) } : {
      icon: `textures/kaw/gui/hero/slot/${kind}`,
      text: lines(join("§6", kindName(kind)), join("§7", t("kaw.hero.worn.empty")), ...(fits.length ? ["", join("§a", t("kaw.hero.worn.fits")), ...fits.slice(0, 6).map(other => pieceName(other.id))] : [])),
    };
  }
  found.slice(0, 36).forEach((piece, i) => {
    const same = wearing.includes(piece.id) && ACCESSORIES[piece.id.replace("kingdomsatwar:", "")];
    slots[`teil${i}`] = { text: about(piece.id, piece.kind, ...(same ? [join("§e", t("kaw.hero.worn.same"))] : []), join("§a", t("kaw.hero.worn.click.on"))), icon: pieceIcon(piece.id), run: put(piece, i) };
    if (piece.count > 1) slots[`teil${i}_zahl`] = String(piece.count);
  });
  const [open] = own[0] ? packActions.map(action => action(player)) : [];
  return board(player, "zubehoer", {
    title: A("title"), again, focus, quick: PLACES.map(spot => `platz${spot}`), slots: {
      ...slots, gepaeck: t("kaw.hero.worn.bag"), wirkungen: effects(player, own), hinweis: !open && A(twice ? "twice" : "once"), ...(open ? { rucksack: { run: open.run } } : {}), ...(back ? { zurueck: { text: t("kaw.hero.back"), run: back } } : {}),
    },
  });
}
