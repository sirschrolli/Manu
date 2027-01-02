// Die eigenen Zeichen der Geschichte (Zeichenseite E5, gemalt in tools/kaw/story.py). Davor steht immer Weiß, damit sie ihre Farben behalten.
import { ELEMENTS } from "./chapters.js";

const glyph = n => `§f${String.fromCodePoint(0xe500 + n)}§r`;
export const DONE = glyph(0), OPEN = glyph(1), LOCK = glyph(2), HERE = glyph(3), CHECK = glyph(4);
export const PIN = glyph(5), SKULL = glyph(6), COIN = glyph(7), STAR = glyph(8), HEART = glyph(9), CROWN = glyph(10), BOOK = glyph(11), BROKEN = glyph(12);
/** Zeichen eines Elements, leuchtend oder grau. */
export const element = (name, lit) => glyph((lit ? 0x10 : 0x20) + ELEMENTS.indexOf(name));
/** Pfeil in eine von acht Richtungen; 0 = geradeaus, dann im Uhrzeigersinn. */
export const arrow = turn => glyph(0x30 + ((Math.round(turn) % 8) + 8) % 8);
/** Ein Balken aus Kästchen (zehn, wenn nichts anderes dasteht): gold = Fortschritt, red = Leben, amber = ablaufende Zeit, green = Hilfe. */
const FULL = { gold: 0x38, red: 0x3b, amber: 0x3d, green: 0x3f };
export const bar = (share, cells = 10, color = "gold") => "§f" + Array.from({ length: cells }, (_, i) =>
  String.fromCodePoint(0xe500 + (share >= (i + 1) / cells - 1e-9 ? FULL[color] : share > i / cells + 0.02 ? FULL[color] + 1 : 0x3a))).join("");
