// Feldfrüchte: wie weit sie sind, sie wachsen lassen oder aufhalten (Jahreszeiten, Asche, Dünger).

const names = (space, list) => list.split(" ").map(name => `${space}:${name}`);
/** Kennungen aller Feldfrüchte: Sie reifen in acht Stufen (0–7), bei Minecraft und bei uns. */
export const CROPS = [...names("minecraft", "wheat carrots potatoes beetroot melon_stem pumpkin_stem torchflower_crop"),
  ...names("kingdomsatwar", "tomatoes cabbages onions barley hops grapes garlic_crop duskgrain shadow_tubers rice")];
const all = new Set(CROPS);
export const isCrop = id => all.has(id);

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
