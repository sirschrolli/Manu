// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
//   hubBody(player => t("…"))      eine Zeile über den Einträgen (die Geschichte nennt dort Kapitel und nächstes Ziel)
// Auf ein Handy passen etwa acht Knöpfe, am PC rollt das Mausrad: dort dürfen es ein paar mehr sein. Die Bücher (order 60 bis 69) liegen zusammen hinter einem
// Knopf, und was dann noch zu viel ist, hinter „Mehr …“.
import { world } from "@minecraft/server";
import { onKeyboard } from "./device.js";
import { homeward, list } from "./menu.js";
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

const MOST = { keyboard: 11, other: 8 }, BOOK = [60, 69];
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
  if (all.length < shown.length) all.push({ order: BOOK[0], text: t("kaw.hub.books"), icon: "textures/kaw/item/loose_book_icon", run: openBooks });
  all.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
  const most = onKeyboard(player) ? MOST.keyboard : MOST.other;
  return [all, all.length > most ? all.splice(most - 1) : []];
}

export function openHub(player) {
  const [all, more] = sorted(player), head = body(player), entries = all.map(button(player, openHub));
  if (more.length) entries.push({ text: t("kaw.hub.more"), icon: "textures/ui/permissions_custom_dots", run: openMore });
  return list(player, { title: t("kaw.hub.title"), body: head.length ? lines(...head) : t("kaw.hub.body"), entries });
}
const openMore = player => list(player, { title: t("kaw.hub.more"), entries: [...sorted(player)[1].map(button(player, openMore)), back] });

/** Alles zum Nachschlagen: Fischbuch, Kochbuch, Sagen, Fortschritte, Kalender. */
export const openBooks = player => list(player, { title: t("kaw.hub.books"), body: t("kaw.hub.books.body"), entries: [...shownTo(player).filter(isBook).map(button(player, openBooks)), back] });

const BOOKS = new Set(["kingdomsatwar:chronicle"]);
world.afterEvents.itemUse.subscribe(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
