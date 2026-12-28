// Die Chronik als Buch (tools/kaw/book_ui.py): Verzeichnis, Siegel, aufgeschlagenes Kapitel und Lesezeichen – und ihre Formulardaten fürs Nachzeichnen
// (tools/fenster.py PAKET PROTOKOLL ZIEL).
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { BOOK, PAGES } from "../data/windows.js";
import { openChronicle } from "../story/chronicle.js";
import { PARTS } from "../story/chapters.js";
import { setChapter } from "../story/admin.js";
import { silence } from "../story/narrator.js";
import { resetPlayer, resetWorld, setLair, seal } from "../story/state.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

probe("Chronik als Buch", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ name: "Leserin" });
  await wait(40);
  open();
  pretendDevice(me, "KeyboardAndMouse");
  const seen = [];
  let press = () => undefined;
  decides(me, window => {
    seen.push(window);
    return press(window);
  });
  /** Schlägt die Chronik auf; `path`: was darin nacheinander gedrückt wird (Nummern der Plätze). */
  const read = async (title, ...path) => {
    scene(title);
    seen.length = 0;
    press = () => path.shift();
    await openChronicle(me);
    await wait(2);
    return seen.at(-1);
  };
  const has = (window, at, ...keys) => keys.filter(key => !JSON.stringify(window.buttons[at]?.ready ?? window.buttons[at]?.text ?? "").includes(key));
  const rows = window => window.buttons.slice(BOOK.chapters, BOOK.chapters + PARTS.length);

  // --- das erste Kapitel: zwei Seiten sind offen, neun noch verborgen
  setChapter(me, "kingdom");
  let book = await read("Kapitel I");
  equal(book.page, PAGES.book, "ein Buch");
  equal(rows(book).map(({ icon }) => icon.replace(/^.*chronik_/, "")), ["haken", "pfeil", ...Array(9).fill("schloss")], "Haken, Pfeil, neun Schlösser");
  equal(rows(book).filter(({ run }) => run).length, 1, "aufschlagen kann man nur den Prolog");
  equal(has(book, BOOK.goals, "chronicle.kingdomsatwar.goals", "goal.town", "goal.recruit"), [], "die Ziele");
  equal([has(book, BOOK.title, "chapter.kingdomsatwar.kingdom"), JSON.stringify(book.body).includes("chronicle.kingdomsatwar.kingdom.text")], [[], true], "Überschrift und Erzählung");
  ok(book.buttons.slice(BOOK.tabs).filter(({ run }) => run).length >= 4, "Wegweiser, Orte, Bosse, Hilfe");

  // --- den Prolog aufschlagen: keine Ziele, und das Kapitel, in dem man ist, lässt sich wieder öffnen
  book = await read("Prolog", BOOK.chapters);
  equal(seen.length, 2, "ein Klick, eine andere Seite");
  equal([book.buttons[BOOK.goals]?.text, !!book.buttons[BOOK.chapters].run, !!book.buttons[BOOK.chapters + 1].run], [undefined, false, true], "Prolog ohne Ziele");

  // --- mitten bei den Drachen: zwei befreit und eingesetzt, einer erwacht
  setChapter(me, "dragon_3");
  setLair("lightning", { phase: 1 });
  silence(me);
  book = await read("Die sechs Drachen");
  equal(rows(book).map(({ icon }) => icon.replace(/^.*chronik_/, "")), [...Array(3).fill("haken"), "pfeil", ...Array(7).fill("schloss")], "bei den Drachen");
  equal(book.buttons.slice(BOOK.signs, BOOK.signs + 6).map(({ icon }) => !icon.endsWith("_aus")), ["fire", "lightning", "nature", "ice", "water", "earth"].map(element => seal.data.inserted.includes(element)), "die Zeichen des Siegels leuchten");
  equal(has(book, BOOK.goals, "goal.defeat", "goal.insert", "boss.kingdomsatwar.fire", "dragon.awake", "dragon.inserted"), [], "jeder Drache mit seinem Stand");

  // --- ein Lesezeichen führt hinaus, „Zurück“ dort wieder ins Buch
  const places = book.buttons.findIndex(({ text }) => JSON.stringify(text ?? "").includes("kaw.story.places"));
  await read("Orte", places, "kaw.story.back");
  equal(seen.map(({ page }) => page === PAGES.book), [true, false, true], "Buch, Orte, Buch");

  // --- am Ende der Geschichte: alles offen, das Siegel gebrochen
  setChapter(me, "end");
  silence(me);
  book = await read("Epilog");
  equal([rows(book).filter(({ run }) => run).length, book.buttons.slice(BOOK.signs, BOOK.signs + 6).every(({ icon }) => !icon.endsWith("_aus"))], [10, true], "alles steht offen");
  equal(has(book, BOOK.seal, "seal.broken"), [], "das Siegel ist gebrochen");
  await read("Ein altes Kapitel", BOOK.chapters + 6);

  // --- mit dem Finger bleibt es bei der Liste
  pretendDevice(me, "Touch");
  book = await read("Mit dem Finger");
  ok(book.page !== PAGES.book, "mit dem Finger eine Liste");
  resetPlayer(me);
  resetWorld();
  silence(me);
}, { seconds: 40 });
