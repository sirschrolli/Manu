// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
//   hubBody(player => [t("…")], { order: 10 })      Zeilen über den Einträgen (die Geschichte nennt dort Kapitel und nächstes Ziel); mit `tiles: true` nur neben
//                                                   den Kacheln, wo mehr Platz ist (laufende Aufträge, Jahreszeit)
// Gezeichnet liegen sie als Kacheln in Reihen: der Held, sein Abenteuer, sein Reich und der Rest (`ROWS`; auf der Kachel steht `tile`, wenn es das gibt, sonst
// `text`). Wer die einfachen Fenster hat, bekommt sie als Liste: Auf ein Handy passen etwa acht Knöpfe, am PC rollt das Mausrad – dort dürfen es ein paar mehr
// sein. Die Bücher (order 60 bis 69) liegen zusammen hinter einem Knopf, und was dann noch zu viel ist, hinter „Mehr …“.
import { world } from "@minecraft/server";
import { COLUMNS, FIRST_TILE, PAGES, ROWS as LEVELS } from "../data/windows.js";
import { onKeyboard } from "./device.js";
import { drawn, grid, homeward, list } from "./menu.js";
import { join, lines, t } from "./text.js";
import { guard, report, soon } from "./time.js";

const entries = [];

export function menuEntry(entry) {
  entries.push(entry);
  entries.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
}

const heads = [];
export function hubBody(fn, { order = 50, tiles = false } = {}) {
  heads.push({ fn, order, tiles });
  heads.sort((a, b) => a.order - b.order);
}
/** Die Absätze über oder neben den Einträgen, jeder eine Liste von Zeilen. */
const body = (player, all) => heads.filter(({ tiles }) => all || !tiles).map(({ fn }) => {
  try {
    return [fn(player) ?? []].flat();
  } catch (error) {
    report("Hauptmenü", error);
    return [];
  }
}).filter(part => part.length);

const MOST = { keyboard: 11, other: 8 }, BOOK = [60, 69], BOOKS_ICON = "textures/kaw/item/loose_book_icon", MORE_ICON = "textures/ui/permissions_custom_dots";
const isBook = ({ order = 100 }) => order >= BOOK[0] && order <= BOOK[1];
const shownTo = player => entries.filter(entry => {
  try {
    return entry.show ? entry.show(player) : true;
  } catch (error) {
    report("Hauptmenü", error);
    return false;
  }
});
/** Ein Eintrag als Knopf; von dort führt „Zurück“ wieder hierher (`home`). */
const button = (player, home) => ({ text, icon, run }) => ({ text: typeof text === "function" ? text(player) : text, icon, run: p => homeward(p, home, run) });
const back = { text: t("gui.back"), run: openHub };

/** Was vorn steht, und was hinter „Mehr …“ liegt. */
function sorted(player) {
  const shown = shownTo(player), all = shown.filter(entry => !isBook(entry));
  if (all.length < shown.length) all.push({ order: BOOK[0], text: t("kaw.hub.books"), icon: BOOKS_ICON, run: openBooks });
  all.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  const most = onKeyboard(player) ? MOST.keyboard : MOST.other;
  return [all, all.length > most ? all.splice(most - 1) : []];
}

/** In welcher Reihe der Kacheln ein Eintrag liegt: seine Nummer steht hier – oder er kommt in die letzte. */
const ROWS = [[10, 11, 11.5, 12], [0, 5, 22, 70], [20, 30, 40, 45]];
const given = (value, player) => (typeof value === "function" ? value(player) : value);
/** Spieler -> die Kachel, die er zuletzt gewählt hat: Kommt er zurück, steht mit dem Controller dort die Auswahl. */
const last = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => void last.delete(playerId));

function openTiles(player) {
  const cells = [], rest = [], shown = shownTo(player), books = shown.some(isBook);
  const place = (entry, row, column) => {
    const at = FIRST_TILE + row * COLUMNS + column;
    cells[at] = { text: given(entry.tile ?? entry.text, player), icon: entry.icon, run: p => (last.set(p.id, at), homeward(p, openHub, entry.run)) };
  };
  ROWS.forEach((orders, row) => {
    const mine = shown.filter(({ order }) => orders.includes(order));
    mine.slice(0, COLUMNS).forEach((entry, column) => place(entry, row, column));
    rest.push(...mine.slice(COLUMNS));
  });
  rest.push(...shown.filter(entry => !isBook(entry) && !ROWS.some(orders => orders.includes(entry.order))));
  if (books) rest.unshift({ text: t("kaw.hub.books"), icon: BOOKS_ICON, run: openBooks });
  const fits = rest.length <= COLUMNS ? rest : [...rest.slice(0, COLUMNS - 1), { text: t("kaw.hub.more"), icon: MORE_ICON, run: () => openRest(player, rest.slice(COLUMNS - 1)) }];
  fits.forEach((entry, column) => place(entry, LEVELS - 1, column));
  const [[head, ...first] = [], ...parts] = body(player, true), rows = [first, ...parts].filter(part => part.length).flatMap((part, i) => (i ? ["", ...part] : part));
  cells[FIRST_TILE + LEVELS * COLUMNS] = { text: head };
  cells[FIRST_TILE + LEVELS * COLUMNS + 1] = { text: join("§8", t("kaw.hub.tip")) };
  return grid(player, { page: PAGES.hub, title: t("kaw.hub.title"), body: rows.length ? lines(...rows) : t("kaw.hub.body"), cells, focus: last.get(player.id) ?? FIRST_TILE });
}
const openRest = (player, entries) => list(player, { title: t("kaw.hub.more"), entries: [...entries.map(button(player, p => openRest(p, entries))), back] });

export function openHub(player) {
  if (drawn(player)) return openTiles(player);
  const [all, more] = sorted(player), head = body(player).flat(), entries = all.map(button(player, openHub));
  if (more.length) entries.push({ text: t("kaw.hub.more"), icon: MORE_ICON, run: openMore });
  return list(player, { title: t("kaw.hub.title"), body: head.length ? lines(...head) : t("kaw.hub.body"), entries });
}
const openMore = player => list(player, { title: t("kaw.hub.more"), entries: [...sorted(player)[1].map(button(player, openMore)), back] });

/** Alles zum Nachschlagen: Fischbuch, Kochbuch, Sagen, Fortschritte, Kalender. */
export const openBooks = player => list(player, { title: t("kaw.hub.books"), body: t("kaw.hub.books.body"), entries: [...shownTo(player).filter(isBook).map(button(player, openBooks)), back] });

const BOOKS = new Set(["kingdomsatwar:chronicle"]);
world.afterEvents.itemUse.subscribe(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
