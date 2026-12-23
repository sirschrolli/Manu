// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
//   hubBody(player => t("…"))      eine Zeile über den Einträgen (die Geschichte nennt dort Kapitel und nächstes Ziel)
// Auf ein Handy passen etwa acht Knöpfe. Darum liegen die Bücher (order 60 bis 69) zusammen hinter einem Knopf, und was dann noch zu viel ist, hinter „Mehr …“.
import { world } from "@minecraft/server";
import { list } from "./menu.js";
import { lines, t } from "./text.js";
import { guard, report, soon } from "./time.js";

const entries = [];

export function menuEntry(entry) {
  entries.push(entry);
  entries.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
}

const heads = [];
export const hubBody = fn => void heads.push(fn);
const body = player => heads.flatMap(fn => {
  try {
    return fn(player) ?? [];
  } catch (error) {
    report("Hauptmenü", error);
    return [];
  }
});

const MOST = 8, BOOK = [60, 69];
const isBook = ({ order = 100 }) => order >= BOOK[0] && order <= BOOK[1];
const shownTo = player => entries.filter(entry => {
  try {
    return entry.show ? entry.show(player) : true;
  } catch (error) {
    report("Hauptmenü", error);
    return false;
  }
});
const button = player => ({ text, icon, run }) => ({ text: typeof text === "function" ? text(player) : text, icon, run });
const back = { text: t("gui.back"), run: openHub };

export function openHub(player) {
  const shown = shownTo(player), books = shown.filter(isBook);
  const all = shown.filter(entry => !isBook(entry));
  if (books.length) all.push({ order: BOOK[0], text: t("kaw.hub.books"), icon: "textures/kaw/item/loose_book_icon", run: openBooks });
  all.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  const more = all.length > MOST ? all.splice(MOST - 1) : [];
  if (more.length) all.push({ text: t("kaw.hub.more"), icon: "textures/ui/permissions_custom_dots", run: () => list(player, { title: t("kaw.hub.title"), entries: [...more.map(button(player)), back] }) });
  const head = body(player);
  return list(player, { title: t("kaw.hub.title"), body: head.length ? lines(...head) : t("kaw.hub.body"), entries: all.map(button(player)) });
}

/** Alles zum Nachschlagen: Fischbuch, Kochbuch, Sagen, Fortschritte, Kalender. */
export const openBooks = player => list(player, { title: t("kaw.hub.books"), body: t("kaw.hub.books.body"), entries: [...shownTo(player).filter(isBook).map(button(player)), back] });

const BOOKS = new Set(["kingdomsatwar:chronicle"]);
world.afterEvents.itemUse.subscribe(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
