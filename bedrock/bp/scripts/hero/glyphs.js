// Kleine Bilder mitten im Text (Zeichenseite rp/font/glyph_E3.png, gezeichnet von tools/kaw/hero_art.py – dieselbe Reihenfolge wie dort).
const NAMES = ["skull", "crown", "jewel", "badge", "mana", "heart", "lock", "dot_full", "dot_open", "dot_locked", "sword", "armor", "star", "gold_full", "gold_half", "gold_empty",
  "blue_full", "blue_half", "blue_empty", "arrow", "plus", "pack"];
/** `G.skull`, `G.crown` … */
export const G = Object.fromEntries(NAMES.map((name, i) => [name, String.fromCharCode(0xE300 + i)]));

/** Ein Balken aus Zeichen, `share` von 0 bis 1 gefüllt; `kind`: "gold" oder "blue". */
export function glyphBar(share, length = 8, kind = "gold") {
  const halves = Math.round(Math.max(0, Math.min(1, share)) * length * 2);
  return Array.from({ length }, (_, i) => G[`${kind}_${halves >= 2 * i + 2 ? "full" : halves === 2 * i + 1 ? "half" : "empty"}`]).join("");
}
