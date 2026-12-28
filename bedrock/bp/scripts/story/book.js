// Die Chronik als aufgeschlagenes Buch, wie `ChronicleScreen` in Java (gezeichnet von tools/kaw/book_ui.py): links das Verzeichnis der Kapitel und das Siegel, rechts das
// aufgeschlagene Kapitel, am Rand die Lesezeichen. Hier steht nur, was wohin kommt; was die Seiten sagen, weiß chronicle.js.
import { ink } from "../core/ink.js";
import { grid } from "../core/menu.js";
import { join, lines, suited } from "../core/text.js";
import { BOOK, PAGES } from "../data/windows.js";

/** So viele Lesezeichen haben Platz. */
export const TABS = BOOK.most;
const HOME = "textures/kaw/gui/fenster/", MARKS = { done: "chronik_haken", active: "chronik_pfeil", locked: "chronik_schloss" };
/** Vorn im Text steht, was für ein Platz es ist (book_ui.py, `row`): eine Seite zum Aufschlagen, die aufgeschlagene, eine verborgene; sonst bloßer Text. */
const OPENS = "§a§0", HERE = "§c§1", HIDDEN = "§c§2", WORDS = "§c§0";
/** Farben, die den Tinten in Java am nächsten kommen: statt Schwarz die braune Tinte des Buchs (die Grundfarbe seiner Schrift), das ruhigere Grün, das dunkle Rot. */
const INKS = { "§0": "§r", "§2": "§q", "§4": "§m" };
/** Ein Text in den Tinten des Buchs. */
function written(player, sign, text) {
  const { rawtext } = ink(suited(player, text), "light");
  return { rawtext: [{ text: `${sign}§r` }, ...rawtext.map(part => (part.text === undefined ? part : { text: part.text.replace(/§[024]/g, code => INKS[code]) }))] };
}

/**
 * chapters: { name, state (done, active, locked), here (aufgeschlagen), run }   signs: { element, lit }   seal: der Satz darunter
 * label, title, goals (Zeilen, bei Prolog und Epilog keine), tale: die rechte Seite   tabs: { text, info, icon, run }   back: wohin „Zurück“ führt
 */
export function openBook(player, { head, chapters, signs, seal, label, title, goals, tale, tabs, back }) {
  const cells = [], put = (at, sign, text, icon, run) => void (cells[at] = { ready: written(player, sign, text), text, icon, run });
  chapters.forEach(({ name, state, here, run }, i) => put(BOOK.chapters + i, here ? HERE : run ? OPENS : HIDDEN, here ? join("§m", name) : run ? name : "§8· · ·", HOME + MARKS[state], here ? undefined : run));
  signs.forEach(({ element, lit }, i) => void (cells[BOOK.signs + i] = { text: "", icon: `${HOME}chronik_${element}${lit ? "" : "_aus"}` }));
  put(BOOK.seal, WORDS, seal);
  put(BOOK.label, WORDS, label);
  put(BOOK.title, WORDS, join("§l", title));
  if (goals.length) put(BOOK.goals, WORDS, lines(...goals));
  tabs.slice(0, TABS).forEach(({ text, info, icon, run }, i) => put(BOOK.tabs + i, OPENS, info === undefined ? text : join("§l", text, "§r\n", info), icon, run));
  cells.length = BOOK.count;
  return grid(player, { page: PAGES.book, title: join("§l", head), body: tale, cells, way: back, quick: true });
}
