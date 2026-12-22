// Feldfrüchte: wie weit sie sind, sie wachsen lassen oder aufhalten (Jahreszeiten, Asche, Dünger).
import { BlockTypes } from "@minecraft/server";

/** Zustand, in dem Minecraft die Reife zählt, und ihr höchster Wert. */
const VANILLA = { wheat: 7, carrots: 7, potatoes: 7, beetroot: 7, melon_stem: 7, pumpkin_stem: 7, torchflower_crop: 7 };
export const isCrop = id => (id.startsWith("minecraft:") ? id.slice(10) in VANILLA : /^kingdomsatwar:.*_crop$/.test(id));
let kinds;
/** Kennungen aller Feldfrüchte (für die Suche nach ihnen). */
export const cropIds = () => (kinds ??= BlockTypes.getAll().map(type => type.id).filter(isCrop));

const STATE = id => (id.startsWith("minecraft:") ? "growth" : "kaw:age");
export const growth = block => (isCrop(block.typeId) ? block.permutation.getState(STATE(block.typeId)) : undefined);
/** Setzt die Reife; falsch, wenn es diese Stufe nicht gibt. */
export function setGrowth(block, value) {
  const { typeId, permutation } = block;
  if (!isCrop(typeId) || value < 0) return false;
  try {
    block.setPermutation(permutation.withState(STATE(typeId), value));
    return true;
  } catch {
    return false;
  }
}
/** Lässt sie um bis zu `steps` Stufen wachsen; wahr, wenn sie gewachsen ist. */
export function grow(block, steps = 1) {
  const now = growth(block);
  if (now === undefined) return false;
  for (let n = steps; n > 0; n--) if (now + n <= 7 && setGrowth(block, now + n)) return true;
  return false;
}
