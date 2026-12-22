// Balken und Sterne aus den eigenen Zeichen (rp/font/glyph_E2.png).
import { CELLS, G } from "../data/craft_glyphs.js";
import { clamp } from "../core/vec.js";

/** So viele Felder hat ein Balken: passt auf jedes Handy. */
export const WIDTH = 24;

/** Ein Balken: `type(mitte, nummer)` nennt für jedes Feld die Art (empty, fair, good, best, fill, bad, mark, done), `pointer` steht bei 0 bis 1. */
export function bar(type, pointer, width = WIDTH) {
  let at = -1, part = 0;
  if (pointer !== undefined) {
    const place = clamp(pointer, 0, 0.9999) * width;
    at = Math.floor(place);
    part = 1 + Math.floor((place - at) * 4);
  }
  let out = "";
  for (let i = 0; i < width; i++) out += (CELLS[type((i + 0.5) / width, i)] ?? CELLS.empty)[i === at ? part : 0];
  return out;
}

/** Ein Füllstand von 0 bis 1. */
export const gauge = (value, width = WIDTH, full = "fill") => bar(place => (place <= value ? full : "empty"), undefined, width);

/** `n` von `of` Sternen. */
export const stars = (n, of) => G.star.repeat(n) + G.star_empty.repeat(Math.max(0, of - n));

/** Eine Zone um `middle`: innen `inner`, bis `half` „good“, bis `wide` „fair“ – jede mindestens so breit, dass ein Feld sie zeigt. */
export const zone = (middle, inner, half, wide, width = WIDTH) => place => {
  const off = Math.abs(place - middle), cell = 0.5 / width;
  return inner && off <= Math.max(inner, cell) ? "best" : off <= Math.max(half, cell) ? "good" : wide && off <= wide ? "fair" : "empty";
};
