// Schrift, die man lesen kann. Titel und Knöpfe eines Fensters sind in Bedrock hellgrau, die Fläche dahinter ist dunkelgrau (ui/server_form.json): Graue oder
// gelbe Schrift verschwindet auf dem Knopf, dunkelgraue auf der Fläche und im Chat. Darum weicht jede Farbe dort, wo man sie nicht lesen kann, auf den
// nächsten Ton aus, bei dem es geht – die Themen schreiben einfach, was sie meinen (grau: nebensächlich, grün: gut, rot: schlecht).
import { letters, raw } from "./text.js";

const LIGHT = { 7: "8", h: "8", i: "8", f: "0", e: "n", 6: "n", g: "n", p: "n", v: "n", a: "2", s: "3", b: "t", w: "9", c: "4", d: "5" };
const DARK = { 8: "7", 0: "7", j: "7", 1: "w", 9: "w", t: "w", 2: "a", 3: "b", 4: "c", m: "c", 5: "d", u: "d", n: "v" };
const GROUNDS = { light: LIGHT, dark: DARK, chat: { 8: "7", 0: "7", j: "7", 1: "w", t: "w" } };
// Farbzeichen und dahinter unsere Bildzeichen (die Schriftfarbe färbt sie ein)
const CODES = /((?:§.)*)([\uE000-\uF8FF]+)|((?:§.)+)/g, FORMAT = /[lok]/;

/** Ein Stück Text in den Farben seines Grundes. `now` merkt sich über die Stücke hinweg, welche Farbe gerade gilt. Eine Farbe unmittelbar vor einem Bildzeichen ist
 *  Absicht (etwa auf der Karte der Reiche): Das Zeichen behält sie, die Schrift dahinter bekommt den lesbaren Ton. Auf hellem Grund ist die Grundschrift dunkel und
 *  färbte die Zeichen ein: Wo keine Farbe davorsteht, bekommen sie Weiß, danach gilt wieder die Farbe von vorher. */
const tint = (text, map, now) => text.replace(CODES, (all, before = "", signs, alone = "", at) => {
  let codes = "", own = false;
  for (const [, code] of (before + alone).matchAll(/§(.)/g)) {
    if (code === "r") [now.color, now.format, own] = ["", "", false];
    else if (FORMAT.test(code)) now.format += `§${code}`;
    else [now.color, own] = [`§${map[code] ?? code}`, true];
    codes += FORMAT.test(code) || code === "r" ? `§${code}` : now.color;
  }
  if (!signs) return codes;
  if (own) return `${all}${all.startsWith(codes) || /^\s*§[^lok]/.test(text.slice(at + all.length)) ? "" : now.color}`;
  return map === LIGHT ? `${codes}§f${signs}§r${now.color}${now.format}` : all;
});

/** Derselbe Text mit Farben für seinen Grund: "light" (Titel und Knöpfe), "dark" (die Fläche dahinter) oder "chat" (Chat und Schrift über der Welt). */
export function ink(text, ground = "dark", now = { color: "", format: "" }) {
  const map = GROUNDS[ground], flat = [];
  const walk = part => {
    if (Array.isArray(part.rawtext)) part.rawtext.forEach(walk);
    else if (part.text === undefined) flat.push(part);
    else if (flat.at(-1)?.text !== undefined) flat[flat.length - 1] = { text: flat.at(-1).text + part.text };
    else flat.push({ text: part.text });
  };
  walk(raw(text));
  return { rawtext: flat.map(part => {
    if (part.text !== undefined) return { text: tint(letters(part.text), map, now) };
    return part.with?.rawtext ? { ...part, with: { rawtext: part.with.rawtext.map(value => ink(value, ground, { ...now })) } } : part;
  }) };
}
