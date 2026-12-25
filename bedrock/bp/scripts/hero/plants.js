// Pflanzen: was reif ist, was wächst, welcher Setzling zu welchem Stamm gehört.
import { BlockTypes } from "@minecraft/server";
import { emit } from "../core/bus.js";

/** Feldfrüchte von Minecraft: Block -> [Zustand, reif ab, Same oder Setzling] */
const CROPS = {
  "minecraft:wheat": ["growth", 7, "minecraft:wheat_seeds"], "minecraft:carrots": ["growth", 7, "minecraft:carrot"], "minecraft:potatoes": ["growth", 7, "minecraft:potato"],
  "minecraft:beetroot": ["growth", 7, "minecraft:beetroot_seeds"], "minecraft:nether_wart": ["age", 3, "minecraft:nether_wart"], "minecraft:cocoa": ["age", 2, "minecraft:cocoa_beans"],
};
/** Wächst weiter, wird aber nicht geerntet wie ein Feld. */
const GROWS = { "minecraft:melon_stem": ["growth", 7], "minecraft:pumpkin_stem": ["growth", 7], "minecraft:sweet_berry_bush": ["growth", 3] };
/** Die Felder der Mod (in Java eine „CropBlock“): Block -> [reif ab, was man dafür sät]. Alles andere mit „kaw:age“ erntet man anders oder gar nicht:
 *  Sträucher pflückt man, Ranken wachsen einfach weiter, und Asche und Lavakruste sind keine Pflanzen. */
const FIELDS = {
  tomatoes: [7, "tomato_seeds"], cabbages: [7, "cabbage_seeds"], onions: [7, "onion"], barley: [7, "barley_seeds"], hops: [7, "hops"], grapes: [7, "grapes"], garlic_crop: [7, "garlic"],
  rice: [7, "rice"], shadow_tubers: [7, "shadow_tuber"], duskgrain: [7, "duskgrain_seeds"], ember_peppers: [3, "ember_pepper"],
};
const OWN = "kingdomsatwar:", SHRUB = /_bush$|_plant$|_patch$|_squash_vine$/;

/** { state, age, ripe, seed } einer Feldfrucht oder `undefined`. */
export function crop(permutation) {
  const id = permutation.type.id, known = CROPS[id];
  if (known) return { state: known[0], age: permutation.getState(known[0]), ripe: known[1], seed: known[2] };
  const field = id.startsWith(OWN) ? FIELDS[id.slice(OWN.length)] : undefined;
  return field && { state: "kaw:age", age: permutation.getState("kaw:age"), ripe: field[0], seed: OWN + field[1] };
}
export const ripe = permutation => {
  const found = crop(permutation);
  return !!found && found.age >= found.ripe;
};
/** Was Knochenmehl außer den Feldfrüchten noch wachsen lässt: Stiele und Sträucher. */
function shoot(permutation) {
  const id = permutation.type.id, stem = GROWS[id];
  if (stem) return { state: stem[0], age: permutation.getState(stem[0]), ripe: stem[1] };
  const age = id.startsWith(OWN) && SHRUB.test(id) ? permutation.getState("kaw:age") : undefined;
  return age === undefined ? undefined : { state: "kaw:age", age, ripe: 3 };
}

/** Lässt eine Pflanze um eine Stufe wachsen; `false`, wenn es keine ist oder sie schon reif ist. */
export function growOne(block) {
  const { permutation } = block, found = crop(permutation) ?? shoot(permutation);
  if (!found || found.age >= found.ripe) return false;
  block.setPermutation(permutation.withState(found.state, found.age + 1));
  emit("plant_fed", { dimension: block.dimension, location: block.location });
  return true;
}
/** Dieselbe Pflanze, frisch gesät. */
export const young = permutation => permutation.withState(crop(permutation).state, 0);

// ------------------------------------------------------------------------------------------------ Bäume
export const isLog = id => /(_log|_wood|_stem|_hyphae)$/.test(id) && !/(mushroom|melon|pumpkin)_stem$/.test(id);
export const isLeaf = block => /leaves|_wart_block$|shroomlight/.test(block.typeId) && !/pumpkin/.test(block.typeId);
/** Gewachsenes Laub (kein gesetztes)? */
export const wildLeaf = block => isLeaf(block) && !(block.permutation.getState("persistent_bit") ?? block.permutation.getState("kaw:persistent") ?? false);

/** Der Setzling zu einem Stamm: oak_log -> oak_sapling, die Mangrove keimt als Keimling, Karmesin als Pilz. */
export function saplingOf(id) {
  const [space, path] = id.split(":"), wood = path.replace("stripped_", "").replace(/(_log|_wood|_stem|_hyphae)$/, "");
  const names = [`${wood}_sapling`, `${wood}_propagule`, `${wood}_fungus`].map(name => `${space}:${name}`);
  return names.find(name => BlockTypes.get(name));
}
/** Natürlicher Boden: Gras, Erde, Moos, Myzel, Schlamm. */
export const natural = block => !!block && (block.hasTag("dirt") || block.hasTag("grass") || /(grass_block|dirt|podzol|mycelium|moss_block|mud|nylium)$/.test(block.typeId));
