// Das Zubehör als gezeichnetes Fenster (rp/ui/kaw_zubehoer.json, tools/kaw/worn_ui.py): der Held, um ihn seine elf Plätze, daneben, was im Gepäck liegt,
// rechts die Summe der Werte oder alles über das Teil unter der Maus. Ein Klick auf ein Teil im Gepäck legt es an, einer auf einen vollen Platz legt ab, einer
// auf einen leeren zeigt nur, was dafür da ist. Mit dem Finger wählt der erste Tipp aus, der Knopf unter dem Gepäck tut es dann.
// Wer die einfachen Fenster eingestellt hat, bekommt die Listen aus worn_window.js.
import { onTouch } from "../core/device.js";
import { grid } from "../core/menu.js";
import { itemName, join, lines, t } from "../core/text.js";
import { BAG_CELLS, FIRST_BAG, MARK, PIECES, RIMS, SINGLE } from "../data/worn_places.js";
import { heroEntry, openHero } from "./menu_window.js";
import { setting } from "./settings.js";
import { equip, kindAt, placesOf, silent, unequip, worn } from "./worn.js";
import { describe, inBag, kindName, openWorn, packActions, pieceIcon, pieceName, PLACES, sums } from "./worn_window.js";

const ICONS = "textures/kaw/gui/hero/", TAKEN = "textures/kaw/gui/fenster/platz_voll", CHOSEN = "textures/kaw/gui/fenster/platz_wahl";
const BACK = 0, [HEAD, BAG, BUTTON, PACK, TIP] = [0, 1, 2, 3, 4].map(n => SINGLE + n);
const bagOf = player => player.getComponent("minecraft:inventory").container;

/** Alles über ein Teil: Name, Platz, Beschreibung, Werte – und was ein Klick täte. */
const about = (id, kind, ...more) => lines(join(pieceName(id, "§l"), "§r"), join("§7", kindName(kind)), ...describe(id), ...(more.length ? ["", join(...more)] : []));

/** `at.place`: ein gewählter Platz (dann zeigt das Gepäck nur, was dorthin passt); `at.slot`: ein mit dem Finger gewähltes Teil im Gepäck. */
export function showWorn(player, { place, slot: picked } = {}) {
  if (setting(player, "plain")) return openWorn(player);
  const own = worn(player), touch = onTouch(player), wanted = place === undefined ? undefined : kindAt(place), found = inBag(player, wanted), cells = [];
  const again = more => showWorn(player, more), how = (key, ...args) => (touch ? [] : ["§a", t(`kaw.hero.worn.click.${key}`, ...args)]);
  const take = spot => () => (unequip(player, spot), again());
  // nur, wenn dort noch dasselbe liegt: Während das Fenster offen stand, kann sich im Gepäck etwas bewegt haben
  const put = ({ slot, id }) => () => (bagOf(player).getItem(slot)?.typeId === id && equip(player, slot, place), again());

  cells[BACK] = { text: join("§e", t("kaw.hero.back")), run: () => openHero(player) };
  for (const spot of PLACES) {
    const piece = own[spot], kind = kindAt(spot);
    cells[PIECES + spot] = piece
      ? { text: about(piece.id, kind, ...how("off")), icon: pieceIcon(piece.id), run: touch ? () => again({ place: spot }) : take(spot) }
      : { text: lines(join("§f§l", kindName(kind), "§r"), join("§7", t("kaw.hero.worn.empty")), "", join("§7", t(inBag(player, kind).length ? "kaw.hero.worn.click.show" : "kaw.hero.worn.nothing"))),
        icon: `${ICONS}slot/${kind}`, run: () => again({ place: spot === place ? undefined : spot }) };
    cells[RIMS + spot] = { icon: spot === place ? CHOSEN : piece ? TAKEN : undefined };
  }
  found.slice(0, BAG_CELLS).forEach((piece, i) => {
    const places = placesOf(piece.kind), full = places.every(spot => own[spot]) && own[places[0]];
    cells[FIRST_BAG + i] = {
      text: about(piece.id, piece.kind, ...(full ? how("swap", itemName(full.id)) : how("on"))), icon: pieceIcon(piece.id),
      run: touch ? () => again({ place, slot: piece.slot }) : put(piece),
    };
  });
  cells[BAG] = { text: lines(join("§6§l", t("kaw.hero.worn.bag"), "§r"), join("§7", wanted ? t("kaw.hero.worn.bag.for", kindName(wanted)) : t("kaw.hero.worn.bag.n", found.length))) };
  const chosen = touch && found.find(piece => piece.slot === picked), held = touch && place !== undefined && own[place];
  if (chosen) cells[BUTTON] = { text: t("kaw.hero.worn.wear"), run: put(chosen) };
  else if (held) cells[BUTTON] = { text: t("kaw.hero.worn.take_off"), run: take(place) };
  else if (wanted) cells[BUTTON] = { text: t("kaw.hero.worn.bag.all"), run: () => again() };
  const [open] = own[placesOf("back")[0]] ? packActions.map(action => action(player)) : [];
  if (open) cells[PACK] = { text: open.text, run: open.run };
  const count = Object.keys(own).length;
  cells[HEAD] = { text: join("§7", t("kaw.hero.worn.count", count, PLACES.length)) };
  cells[TIP] = { text: join("§7", t(touch ? "kaw.hero.worn.tip" : "kaw.hero.worn.click.tip")) };
  const body = chosen ? about(chosen.id, chosen.kind) : held ? about(held.id, wanted) : count ? sums(player) : join("§7", t("kaw.hero.worn.none"));
  return grid(player, { mark: MARK, title: join("§6§l", t("gui.kingdomsatwar.accessories.title"), "§r"), body, cells });
}

heroEntry({
  order: 30, text: join("§l", t("gui.kingdomsatwar.accessories.title")), icon: `${ICONS}slot/ring`, run: p => showWorn(p),
  info: player => join("§8", t("kaw.hero.worn.count", Object.keys(worn(player)).length, PLACES.length)),
});
