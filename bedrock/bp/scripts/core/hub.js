// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
//   hubBody(player => [t("…")], { order: 10 })      Zeilen über den Einträgen (die Geschichte nennt dort Kapitel und nächstes Ziel); mit `tiles: true` nur neben
//                                                   den Kacheln, wo mehr Platz ist (laufende Aufträge, Jahreszeit)
// Gezeichnet liegen sie als Kacheln in Reihen: der Held, sein Abenteuer, sein Reich und der Rest (`ROWS`; auf der Kachel steht `tile`, wenn es das gibt, sonst
// `text`). Jede Kachel hat ihren festen Platz, denn die Tasten 1 bis 9 drücken sie: Wo `show` noch nein sagt, `faint(player)` aber ja, liegt sie blass da und
// erklärt sich; `filler: true` füllt nur eine Lücke. Wer die einfachen Fenster hat, bekommt eine Liste: Auf ein Handy passen etwa acht Knöpfe, am PC rollt das
// Mausrad – dort dürfen es ein paar mehr sein. Die Bücher (order 59.5 bis 69) liegen zusammen hinter einem Knopf, und was dann noch zu viel ist, hinter „Mehr …“.
import { world } from "@minecraft/server";
import { COLUMNS, FIRST_TILE, PAGES, ROWS as LEVELS } from "../data/windows.js";
import { onKeyboard } from "./device.js";
import { drawn, grid, homeward, list } from "./menu.js";
import { onUse } from "./press.js";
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

const MOST = { keyboard: 11, other: 8 }, BOOK = [59.5, 69], BOOKS_ICON = "textures/kaw/item/loose_book_block", MORE_ICON = "textures/ui/permissions_custom_dots";
const isBook = ({ order = 100 }) => order >= BOOK[0] && order <= BOOK[1];
const asked = (question, player) => {
  try {
    return question(player);
  } catch (error) {
    report("Hauptmenü", error);
    return false;
  }
};
const shows = (entry, player) => !entry.show || asked(entry.show, player);
const shownTo = player => entries.filter(entry => !entry.filler && shows(entry, player));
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

/** Die ersten drei Reihen der Kacheln: Nummern in der Folge ihrer Plätze (Fortschritte rücken einem Vampir vom letzten; sie stehen auch bei den Büchern). Alles
 *  andere kommt in die vierte; bleibt dort Platz, füllen ihn Kalender und Tasten. */
const ROWS = [[10, 11, 11.5, 12], [0, 5, 70, 22, 63], [20, 30, 45, 40]], FILL = [64, 94];
const given = (value, player) => (typeof value === "function" ? value(player) : value);
/** Spieler -> die Kachel, die er zuletzt gewählt hat: Kommt er zurück, steht mit dem Controller dort die Auswahl. */
const last = new Map();
const loaded = new Set();
world.afterEvents.playerLeave.subscribe(({ playerId }) => (last.delete(playerId), loaded.delete(playerId)));

function openTiles(player) {
  const cells = [], placed = new Set(), shown = entries.filter(entry => shows(entry, player) || entry.faint && asked(entry.faint, player));
  const place = (entry, row, column) => {
    const at = FIRST_TILE + row * COLUMNS + column, pale = entry.faint && !shows(entry, player);
    placed.add(entry);
    cells[at] = { text: given((pale ? entry.pale : undefined) ?? entry.tile ?? entry.text, player), icon: entry.icon, run: p => (last.set(p.id, at), homeward(p, openHub, entry.run)) };
  };
  const numbered = order => shown.filter(entry => entry.order === order);
  ROWS.forEach((orders, row) => orders.flatMap(numbered).slice(0, COLUMNS).forEach((entry, column) => place(entry, row, column)));
  const rest = shown.filter(entry => !placed.has(entry) && !isBook(entry) && !entry.filler);
  if (shown.some(isBook)) rest.push({ order: BOOK[0], text: t("kaw.hub.books"), icon: BOOKS_ICON, run: openBooks });
  rest.push(...FILL.flatMap(numbered).slice(0, Math.max(0, COLUMNS - rest.length)));
  rest.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  const fits = rest.length <= COLUMNS ? rest : [...rest.slice(0, COLUMNS - 1), { text: t("kaw.hub.more"), icon: MORE_ICON, run: () => openRest(player, rest.slice(COLUMNS - 1)) }];
  fits.forEach((entry, column) => place(entry, LEVELS - 1, column));
  const [[head, ...first] = [], ...parts] = body(player, true), rows = [first, ...parts].filter(part => part.length).flatMap((part, i) => (i ? ["", ...part] : part));
  cells[FIRST_TILE + LEVELS * COLUMNS] = { text: head };
  cells[FIRST_TILE + LEVELS * COLUMNS + 1] = { text: join("§8", t(onKeyboard(player) ? "kaw.hub.tip.keys" : "kaw.hub.tip")) };
  // Beim ersten Mal lädt das Gerät hinter den Kacheln schon die Bilder von Talentbaum und Zubehör
  const fresh = !loaded.has(player.id);
  loaded.add(player.id);
  return grid(player, { page: fresh ? PAGES.hub_first : PAGES.hub, title: t("kaw.hub.title"), body: rows.length ? lines(...rows) : t("kaw.hub.body"), cells, focus: last.get(player.id) ?? FIRST_TILE });
}
/** Welche Zahl im Hauptmenü welchen Eintrag öffnet: Map(order -> 1 bis 9), nur, was es für ihn gibt (die Seite „Tasten und Griffe“). */
export function numbersOf(player) {
  const shown = entries.filter(entry => shows(entry, player) || entry.faint && asked(entry.faint, player)), out = new Map();
  ROWS.forEach((orders, row) => orders.flatMap(order => shown.filter(entry => entry.order === order)).slice(0, COLUMNS).forEach(({ order }, column) => {
    if (row * COLUMNS + column < 9) out.set(order, row * COLUMNS + column + 1);
  }));
  return out;
}
/** Ein einzelner Eintrag als Kachel für ein anderes Fenster (das Heldenblatt); „Zurück“ führt von dort nach `home`. */
export function entryFor(player, order, home) {
  const entry = entries.find(one => one.order === order && shows(one, player));
  return entry && { text: given(entry.tile ?? entry.text, player), icon: entry.icon, run: p => homeward(p, home, entry.run) };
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
onUse(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
