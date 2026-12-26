// Feuer unter dem Kessel – für Braukessel, Brennblase und Räucherkammer.
const HOT = new Set(["minecraft:fire", "minecraft:soul_fire", "minecraft:magma", "minecraft:lava", "minecraft:flowing_lava"]);
const CAMPFIRES = new Set(["minecraft:campfire", "minecraft:soul_campfire"]);

export const onCampfire = block => CAMPFIRES.has(block.below()?.typeId);
/** Brennt darunter ein Lagerfeuer? */
export function campfire(block) {
  const below = block.below();
  return CAMPFIRES.has(below?.typeId) && !below.permutation.getState("extinguished");
}
/** Steht Feuer, Glut oder Lava darunter? */
export const heated = block => campfire(block) || HOT.has(block.below()?.typeId);
