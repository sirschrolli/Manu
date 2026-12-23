// Pflanzen: was reif ist, was wächst, welcher Setzling zu welchem Stamm gehört.
import { BlockPermutation, BlockTypes } from "@minecraft/server";
import { emit } from "../core/bus.js";

/** Feldfrüchte: Block -> [Zustand, reif ab, Same oder Setzling] – die der Mod haben alle „kaw:age“. */
const CROPS = {
  "minecraft:wheat": ["growth", 7, "minecraft:wheat_seeds"], "minecraft:carrots": ["growth", 7, "minecraft:carrot"], "minecraft:potatoes": ["growth", 7, "minecraft:potato"],
  "minecraft:beetroot": ["growth", 7, "minecraft:beetroot_seeds"], "minecraft:nether_wart": ["age", 3, "minecraft:nether_wart"], "minecraft:cocoa": ["age", 2, "minecraft:cocoa_beans"],
};
/** Wächst weiter, wird aber nicht geerntet wie ein Feld. */
const GROWS = { "minecraft:melon_stem": ["growth", 7], "minecraft:pumpkin_stem": ["growth", 7], "minecraft:sweet_berry_bush": ["growth", 3] };
/** Unter den Pflanzen der Mod mit acht Stufen sind auch Ranken – die zählen in Java nicht als Feldfrucht. */
const VINES = /(_vines|giant_kelp|wildfire)$/;

/** { state, age, ripe, seed } einer Feldfrucht oder `undefined`. */
export function crop(permutation) {
  const id = permutation.type.id, known = CROPS[id];
  if (known) return { state: known[0], age: permutation.getState(known[0]), ripe: known[1], seed: known[2] };
  if (!id.startsWith("kingdomsatwar:") || VINES.test(id)) return undefined;
  const age = permutation.getState("kaw:age");
  return age === undefined ? undefined : { state: "kaw:age", age, ripe: BlockTypes.get(id) && highest(id), seed: undefined };
}
const tops = new Map();
/** Die höchste Stufe einer Pflanze der Mod (3 oder 7). */
function highest(id) {
  if (!tops.has(id)) {
    let top = 0;
    for (const age of [3, 7]) {
      try {
        BlockPermutation.resolve(id, { "kaw:age": age });
        top = age;
      } catch {
        // so weit wächst sie nicht
      }
    }
    tops.set(id, top);
  }
  return tops.get(id);
}
export const ripe = permutation => {
  const found = crop(permutation);
  return !!found && found.age >= found.ripe;
};

/** Lässt eine Pflanze um eine Stufe wachsen; `false`, wenn es keine ist oder sie schon reif ist. */
export function growOne(block) {
  const { permutation } = block, stem = GROWS[permutation.type.id];
  const found = stem ? { state: stem[0], age: permutation.getState(stem[0]), ripe: stem[1] } : crop(permutation);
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
