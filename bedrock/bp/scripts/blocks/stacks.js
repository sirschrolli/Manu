// Was man auf sich selbst stapelt: zwei Stufen werden ein ganzer Block, Aschelagen wachsen bis acht, Muscheln liegen zu dritt.
//
//   stacking(item, block, face)  ->  { at, states }  oder nichts: Welcher Block sich ändert und wie
import { next } from "./ground.js";

const isSlab = id => id.startsWith("kingdomsatwar:") && id.endsWith("_slab");
const LAYERS = /^kingdomsatwar:(ash_layer|ash_snow)$/, SHELLS = /^kingdomsatwar:(cockle|scallop|whelk)_shells$/;

function more(b, id) {
  if (b?.typeId !== id) return undefined;
  const p = b.permutation;
  if (LAYERS.test(id)) {
    const n = p.getState("kaw:layers");
    return n < 8 ? { "kaw:layers": n + 1 } : undefined;
  }
  if (SHELLS.test(id)) {
    const n = p.getState("kaw:shells");
    return n < 3 ? { "kaw:shells": n + 1 } : undefined;
  }
  return undefined;
}

export function stacking(id, b, face) {
  const beside = next(b, face);
  if (isSlab(id)) {
    const half = b.typeId === id && !b.permutation.getState("kaw:double") && b.permutation.getState("minecraft:vertical_half");
    if (half && face === (half === "top" ? "Down" : "Up")) return { at: b, states: { "kaw:double": true } };
    return beside?.typeId === id && !beside.permutation.getState("kaw:double") ? { at: beside, states: { "kaw:double": true } } : undefined;
  }
  if (!LAYERS.test(id) && !SHELLS.test(id)) return undefined;
  const here = face === "Up" || SHELLS.test(id) ? more(b, id) : undefined;
  if (here) return { at: b, states: here };
  const there = more(beside, id);
  return there ? { at: beside, states: there } : undefined;
}
export const stackable = id => isSlab(id) || LAYERS.test(id) || SHELLS.test(id);
/** Wie es klingt, wenn man noch eins daraufsetzt (Kennung von Bedrock). */
export const placeSound = id => (LAYERS.test(id) ? "use.sand" : /_plank_slab$|shingle_slab$/.test(id) ? "use.wood" : "use.stone");
