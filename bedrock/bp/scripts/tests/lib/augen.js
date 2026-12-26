// Augen für die Proben: schreibt alles ins Protokoll, was der Spieler zu lesen bekäme – jedes Fenster, jede Nachricht, jede Zeile, jeden Titel, einmal je
// Wortlaut. `tools/augen.py PROTOKOLL PAKET` macht daraus wieder die Texte, deutsch und englisch, und meldet, was auf einem Handy nicht passt.
//   open()               ab jetzt mitschreiben
//   scene("Das Dorf")    Überschrift: wo wir gerade sind
import { watchWindows } from "../../core/menu.js";
import { watchFields } from "../../core/screen.js";
import { join, watchTexts } from "../../core/text.js";

const PART = 2600;
const known = new Set();
let number = 0, where = "";
export const scene = name => void (where = name);
/** Schreibt etwas mit (jeden Wortlaut nur einmal, gleich an welcher Stelle er zuerst vorkam). */
export function note(kind, what) {
  const text = JSON.stringify({ k: kind, w: where, ...what }), same = JSON.stringify({ k: kind, ...what, w: undefined });
  if (known.has(same)) return;
  known.add(same);
  number++;
  const parts = Math.ceil(text.length / PART);
  for (let i = 0; i < parts; i++) console.warn(`[KAW] AUGE ${number} ${i + 1}/${parts} ${text.slice(i * PART, (i + 1) * PART)}`);
}
export function open() {
  watchWindows((player, window) => note("fenster", window));
  watchTexts((player, kind, text, more) => note(kind, { text, more }));
  // von den Feldern am Bildschirm nur, was übersetzt wird (nicht jede Zahl)
  watchFields((player, name, content) => {
    const text = typeof content === "string" ? content : join(...[content].flat());
    if (JSON.stringify(text).includes("translate")) note("feld", { feld: name, text });
  });
}
