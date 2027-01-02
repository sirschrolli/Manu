// Das Zubehör als gezeichnetes Fenster (rp/ui/kaw_zubehoer.json, tools/kaw/worn_ui.py): der Held, um ihn seine elf Plätze, daneben das Gepäck nach Arten
// geordnet, rechts die Summe der Werte oder alles über das Teil unter der Maus. Ein Klick auf ein Teil im Gepäck legt es an, einer auf ein getragenes legt es ab –
// mehr gibt es nicht zu wissen: Danach steht dieselbe Ansicht wieder da, nur das Teil ist an seinem Platz. Leere Plätze sagen unter der Maus, was dafür da ist.
// Mit dem Finger wählt der erste Tipp aus, der Knopf rechts unten tut es dann. Wer die einfachen Fenster eingestellt hat, bekommt die Listen aus worn_window.js.
import { pictured } from "../core/board.js";
import { ask } from "../core/bus.js";
import { onGamepad, onTouch } from "../core/device.js";
import { menuEntry, openHub } from "../core/hub.js";
import { drawn, grid } from "../core/menu.js";
import { itemName, join, lines, t } from "../core/text.js";
import { ACCESSORIES } from "../data/accessories.js";
import { PAGES } from "../data/windows.js";
import { BAG_CELLS, FIRST_BAG, MORE, PIECES, ROOM, SINGLE } from "../data/worn_places.js";
import { plainly } from "./look.js";
import { heroEntry, openHero } from "./menu_window.js";
import { equip, kindAt, placesOf, silent, unequip, worn } from "./worn.js";
import { showWornBoard } from "./worn_board.js";
import { describe, inBag, kindName, openWorn, packActions, pieceIcon, pieceName, PLACES, sums } from "./worn_window.js";

const ICONS = "textures/kaw/gui/hero/";
const PLAIN = 0, [HEAD, BAG, BUTTON, PACK, TIP, BACK] = [0, 1, 2, 3, 4, 5].map(n => SINGLE + n);
/** Welches Fach des Gepäcks zu einer Art gehört (Rucksack und Kleidung teilen sich das letzte). */
const SHELF = { necklace: 0, ring: 1, bracelet: 2, belt: 3, back: 4, hood: 4, tabard: 4, cloak: 4 };
const RARITY = ["epic", "rare", "uncommon", "common"];
const bagOf = player => player.getComponent("minecraft:inventory").container;
const jewel = id => ACCESSORIES[id.replace("kingdomsatwar:", "")];

/** Was im Gepäck liegt: gleicher Schmuck einmal, mit Anzahl – immer in derselben Reihenfolge, damit beim Umhängen nichts springt. */
function stock(player) {
  const out = [];
  for (const piece of inBag(player)) {
    const same = jewel(piece.id) && out.find(other => other.id === piece.id);
    if (same) same.count++;
    else out.push({ ...piece, count: 1 });
  }
  const rank = ({ id }) => RARITY.indexOf(jewel(id)?.rarity ?? "common");
  return out.sort((a, b) => rank(a) - rank(b) || (a.id < b.id ? -1 : a.id > b.id ? 1 : a.slot - b.slot));
}

/** Alles über ein Teil: Name, Platz, Beschreibung, Werte – und was ein Klick täte. */
const about = (id, kind, ...more) => lines(join(pieceName(id, "§l"), "§r"), join("§7", kindName(kind)), ...describe(id), ...(more.length ? ["", ...more] : []));

/** `at.back`: wohin „Zurück“ führt; `at.place`, `at.slot`: was mit dem Finger gewählt ist (ein Platz, ein Teil im Gepäck); `at.cell`, `at.spot`: wo er zuletzt
 *  geklickt hat und an welchem Platz das Teil jetzt sitzt – dort steht mit dem Controller die Auswahl. */
export function showWorn(player, options = {}) {
  if (!drawn(player)) return openWorn(player, options.back ?? openHero);
  return (pictured(player) ? wornBoard : wornPage)(player, options);
}
/** Mit Maus oder Controller: das Fenster wie in Java (worn_board.js). `focus`: Dort steht mit dem Controller die Auswahl – sie folgt dem Teil. */
function wornBoard(player, { back = openHero, focus } = {}) {
  const again = at => showWorn(player, { back, focus: at });
  return showWornBoard(player, {
    found: stock(player), about, focus: focus ?? "platz0", again: () => again(), back: () => back(player), take: spot => () => (unequip(player, spot), again(`platz${spot}`)),
    put: ({ slot, id }, i) => () => {
      const here = bagOf(player).getItem(slot)?.typeId === id ? slot : jewel(id) && inBag(player).find(piece => piece.id === id)?.slot;
      if (here !== undefined) equip(player, here);
      const spot = PLACES.find(one => worn(player)[one]?.id === id);
      return again(spot === undefined ? `teil${i}` : `platz${spot}`);
    },
  });
}
export function wornPage(player, { back = openHero, place, slot: picked, cell, spot: sits } = {}) {
  const own = worn(player), touch = onTouch(player), found = stock(player), cells = [];
  const again = more => wornPage(player, { back, ...more }), pad = onGamepad(player);
  const how = (key, ...args) => (touch ? [] : [join("§a", t(`kaw.hero.worn.${pad ? "press" : "click"}.${key}`, ...args))]);
  const take = spot => () => (unequip(player, spot), again({ cell: PIECES + spot }));
  // Während das Fenster offen stand, kann sich im Gepäck etwas bewegt haben: Dann liegt das Teil auf einem anderen Platz – oder gar nicht mehr da
  const put = ({ slot, id }, at) => () => {
    const bag = bagOf(player), here = bag.getItem(slot)?.typeId === id ? slot : jewel(id) && inBag(player).find(piece => piece.id === id)?.slot;
    if (here !== undefined) equip(player, here);
    return again({ cell: at, spot: PLACES.find(spot => worn(player)[spot]?.id === id) });
  };

  cells[PLAIN] = plainly(player, again);
  cells[BACK] = { text: join("§e", t("kaw.hero.back")), run: () => back(player) };
  for (const spot of PLACES) {
    const piece = own[spot], kind = kindAt(spot), fits = found.filter(other => other.kind === kind);
    cells[PIECES + spot] = piece ? { text: about(piece.id, kind, ...how("off")), icon: pieceIcon(piece.id), run: touch ? () => again({ place: spot }) : take(spot) } : {
      icon: `${ICONS}slot/${kind}`,
      text: lines(join("§f§l", kindName(kind), "§r"), join("§7", t("kaw.hero.worn.empty")), "",
        ...(fits.length ? [join("§a", t("kaw.hero.worn.fits")), ...fits.slice(0, 8).map(other => pieceName(other.id))] : [join("§7", t("kaw.hero.worn.nothing"))])),
    };
  }
  const left = [0, 0, 0, 0, 0];
  for (const [kind, room] of Object.entries(ROOM)) {
    const mine = found.filter(piece => piece.kind === kind), places = placesOf(kind);
    const full = places.every(spot => own[spot]) && own[places[0]], wearing = Object.values(own).map(piece => piece.id);
    mine.slice(0, room.length).forEach((piece, i) => {
      const notes = [
        ...(piece.count > 1 ? [join("§7", t("kaw.hero.worn.pieces", piece.count))] : []),
        ...(jewel(piece.id) && wearing.includes(piece.id) ? [join("§e", t("kaw.hero.worn.same"))] : []),
        ...(full ? how("swap", itemName(full.id)) : how("on")),
      ];
      cells[FIRST_BAG + room[i]] = { text: about(piece.id, kind, ...notes), icon: pieceIcon(piece.id), run: touch ? () => again({ slot: piece.slot }) : put(piece, FIRST_BAG + room[i]) };
    });
    left[SHELF[kind]] += Math.max(0, mine.length - room.length);
  }
  left.forEach((n, i) => void (cells[MORE + i] = { text: n ? `§7+${n}` : "" }));
  cells[BAG] = { text: join("§6§l", t("kaw.hero.worn.bag"), "§r") };
  const chosen = touch && found.find(piece => piece.slot === picked), held = touch && place !== undefined && own[place];
  const [open] = own[placesOf("back")[0]] ? packActions.map(action => action(player)) : [];
  // unten rechts ist Platz für eines: was mit dem gewählten Teil geschieht, den Rucksack – oder einen Hinweis
  if (chosen) cells[BUTTON] = { text: t("kaw.hero.worn.wear"), run: put(chosen) };
  else if (held) cells[BUTTON] = { text: t("kaw.hero.worn.take_off"), run: take(place) };
  else if (open) cells[PACK] = { text: open.text, run: open.run };
  else cells[TIP] = { text: join("§7", t(touch || pad ? "kaw.hero.worn.tip" : "kaw.hero.worn.click.tip")) };
  const count = Object.keys(own).length;
  cells[HEAD] = { text: join("§7", t("kaw.hero.worn.count", count, PLACES.length)) };
  cells.length = FIRST_BAG + BAG_CELLS;                                                // jeder Platz der Zeichnung bekommt seinen Knopf, auch die leeren
  const body = chosen ? about(chosen.id, chosen.kind) : held ? about(held.id, kindAt(place)) : count || silent(player) ? sums(player) : join("§7", t("kaw.hero.worn.none"));
  const focus = cells[cell]?.text ? cell : PIECES + (sits ?? 0);
  return grid(player, { page: PAGES.worn, title: join("§6§l", t("gui.kingdomsatwar.accessories.title"), "§r"), body, cells, focus });
}

const tileText = player => lines(t("gui.kingdomsatwar.accessories.title"), `§7${Object.keys(worn(player)).length}/${PLACES.length}`);
heroEntry({
  order: 30, text: join("§l", t("gui.kingdomsatwar.accessories.title")), icon: `${ICONS}slot/ring`, run: p => showWorn(p),
  info: player => join("§8", t("kaw.hero.worn.count", Object.keys(worn(player)).length, PLACES.length)), tile: tileText,
});
menuEntry({
  order: 11.5, text: join("§l", t("gui.kingdomsatwar.accessories.title")),
  tile: tileText, icon: `${ICONS}slot/ring`, show: player => !ask("waiting", { player }, false),
  run: player => showWorn(player, { back: openHub }),
});
