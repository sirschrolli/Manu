// Schrift, die man lesen kann. Titel und Knöpfe eines Fensters sind in Bedrock hellgrau, die Fläche dahinter ist dunkelgrau (ui/server_form.json): Graue oder
// gelbe Schrift verschwindet auf dem Knopf, dunkelgraue auf der Fläche und im Chat. Darum weicht jede Farbe dort, wo man sie nicht lesen kann, auf den
// nächsten Ton aus, bei dem es geht – die Themen schreiben einfach, was sie meinen (grau: nebensächlich, grün: gut, rot: schlecht).
import { raw } from "./text.js";

const LIGHT = { 7: "8", h: "8", i: "8", f: "0", e: "n", 6: "n", g: "n", p: "n", v: "n", a: "2", s: "3", b: "t", w: "9", c: "4", d: "5" };
const DARK = { 8: "7", 0: "7", j: "7", 1: "w", 9: "w", t: "w", 2: "a", 3: "b", 4: "c", m: "c", 5: "d", u: "d", n: "v" };
const GROUNDS = { light: LIGHT, dark: DARK, chat: { 8: "7", 0: "7", j: "7", 1: "w", t: "w" } };
const PICTURE = /^(?:§.)*[\uE000-\uF8FF]/;

const shade = (text, map) => text.replace(/§(.)/g, (code, color, at) => {
  const wanted = map[color];
  if (!wanted) return code;
  // Unsere Bildzeichen färbt die Schriftfarbe ein: Vor ihnen bleibt sie, wie sie ist
  return PICTURE.test(text.slice(at + 2)) ? code : `§${wanted}`;
});

/** Derselbe Text mit Farben für seinen Grund: "light" (Titel und Knöpfe), "dark" (die Fläche dahinter) oder "chat" (Chat und Schrift über der Welt). */
export function ink(text, ground = "dark") {
  const map = GROUNDS[ground], flat = [];
  const walk = part => {
    if (Array.isArray(part.rawtext)) part.rawtext.forEach(walk);
    else if (part.text === undefined) flat.push(part.with?.rawtext ? { ...part, with: { rawtext: part.with.rawtext.map(value => ink(value, ground)) } } : part);
    else if (flat.at(-1)?.text !== undefined) flat[flat.length - 1] = { text: flat.at(-1).text + part.text };
    else flat.push({ text: part.text });
  };
  walk(raw(text));
  return { rawtext: flat.map(part => (part.text === undefined ? part : { text: shade(part.text, map) })) };
}
