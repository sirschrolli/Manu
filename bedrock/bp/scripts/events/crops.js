// Pflanzen, die in Stufen wachsen: wie weit sie sind, sie wachsen lassen oder aufhalten (Jahreszeiten, Härte der Welt, Asche, Dünger).
import { emit } from "../core/bus.js";

const names = (space, list) => list.split(" ").map(name => `${space}:${name}`);
const VANILLA = names("minecraft", "wheat carrots potatoes beetroot melon_stem pumpkin_stem torchflower_crop");
/** Kennungen aller Feldfrüchte: Sie reifen in acht Stufen (0–7), bei Minecraft und bei uns. */
export const CROPS = [...VANILLA, ...names("kingdomsatwar", "tomatoes cabbages onions barley hops grapes garlic_crop duskgrain shadow_tubers rice")];
const all = new Set(CROPS);
export const isCrop = id => all.has(id);

/** Was bei Minecraft sonst noch in Stufen wächst: Block -> höchste Stufe. (Zuckerrohr und Kaktus zählen bis fünfzehn und werden dann höher.) */
const AGED = { "minecraft:nether_wart": 3, "minecraft:cocoa": 2, "minecraft:reeds": 15, "minecraft:cactus": 15 };
/** Alles von Minecraft, was hier in Stufen wächst. */
export const VANILLA_PLANTS = [...VANILLA, ...Object.keys(AGED), "minecraft:sweet_berry_bush"];
const known = new Set([...CROPS, ...VANILLA_PLANTS]);
const STATE = id => (id in AGED ? "age" : id.startsWith("minecraft:") ? "growth" : "kaw:age");
const top = id => AGED[id] ?? (id === "minecraft:sweet_berry_bush" ? 3 : 7);

export const growth = block => (known.has(block.typeId) ? block.permutation.getState(STATE(block.typeId)) : undefined);
/** Setzt die Reife; falsch, wenn es diese Stufe nicht gibt. */
export function setGrowth(block, value) {
  const { typeId, permutation } = block;
  if (!known.has(typeId) || value < 0 || value > top(typeId)) return false;
  try {
    block.setPermutation(permutation.withState(STATE(typeId), value));
    return true;
  } catch {
    return false;
  }
}
/** Düngt: lässt sie um bis zu `steps` Stufen wachsen; wahr, wenn sie gewachsen ist. */
export function grow(block, steps = 1) {
  const now = growth(block);
  if (now === undefined) return false;
  for (let n = steps; n > 0; n--) {
    if (now + n > 7 || !setGrowth(block, now + n)) continue;
    emit("plant_fed", { dimension: block.dimension, location: block.location });
    return true;
  }
  return false;
}
