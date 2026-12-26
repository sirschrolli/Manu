// Welt und Biom einer Stelle, so genannt wie in der Java-Fassung – Fische, Fallen und Fischbuch gehen danach.
import { JAVA_BIOMES } from "../data/craft_biomes.js";
import { ask } from "../core/bus.js";

/** overworld, nether, end, fae, shadow, abyss, void, urmeer */
export function realmOf(dimension) {
  const id = dimension.id.replace(/^\w+:/, "");
  if (id === "overworld" || id === "nether") return id;
  if (id === "the_end") return "end";
  return ["fae", "shadow", "abyss", "void", "urmeer"].find(name => id.includes(name)) ?? "overworld";
}

const END = ["end_highlands", "end_midlands", "end_barrens", "small_end_islands"];
/** Das Biom mit seinem Namen aus Java („minecraft:snowy_plains“, „kingdomsatwar:mist_moor“); leer, wenn die Stelle nicht geladen ist. */
export function biomeOf(dimension, at) {
  let id;
  try {
    id = dimension.getBiome(at)?.id;
  } catch {
    return "";
  }
  if (!id) return "";
  const [space, name] = id.includes(":") ? id.split(":") : ["minecraft", id];
  // (eine eigene Welt ist auf Bedrock ein einziges Biom; ihre Gegenden kennt worlds/settle.js)
  if (space !== "minecraft") return `${space}:${ask("land", { dimension: dimension.id, x: at.x, y: at.y, z: at.z }, undefined) ?? name}`;
  // Bedrock kennt im End nur ein Biom: Draußen wechseln sich die vier von Java in Feldern von 96 Blöcken ab
  if (name === "the_end" && Math.hypot(at.x, at.z) > 700) {
    const x = Math.floor(at.x / 96), z = Math.floor(at.z / 96), h = Math.imul(x * 73856093 ^ z * 19349663, 0x5bd1e995) >>> 16;
    return `minecraft:${END[h % 4]}`;
  }
  return `minecraft:${JAVA_BIOMES[name] ?? name}`;
}

const short = biome => biome.replace(/^\w+:/, "");
const set = names => {
  const all = new Set(names.split(" "));
  return biome => all.has(short(biome));
};
export const snowy = set("snowy_plains ice_spikes snowy_taiga snowy_beach grove snowy_slopes jagged_peaks frozen_peaks frozen_river frozen_ocean deep_frozen_ocean frost_peaks");
export const cold = biome => snowy(biome) || set("taiga old_growth_pine_taiga old_growth_spruce_taiga stony_shore cold_ocean deep_cold_ocean")(biome);
export const ocean = biome => /ocean$/.test(biome);
export const deepOcean = biome => /^deep_.*ocean$/.test(short(biome));
export const beach = set("beach snowy_beach storm_coast coral_coast");
export const warmSea = set("warm_ocean lukewarm_ocean deep_lukewarm_ocean coral_coast");
export const swamp = set("swamp mangrove_swamp mist_moor");
export const jungle = set("jungle bamboo_jungle sparse_jungle");
export const mountain = set("meadow frozen_peaks jagged_peaks stony_peaks snowy_slopes cherry_grove windswept_hills windswept_forest windswept_gravelly_hills frost_peaks rock_gorges");
export const badlands = set("badlands eroded_badlands wooded_badlands");
export const savanna = set("savanna savanna_plateau windswept_savanna");
export const desert = set("desert ash_fields dragon_graveyard");
export const taiga = set("taiga old_growth_pine_taiga old_growth_spruce_taiga snowy_taiga");
export const blossom = set("cherry_grove meadow flower_forest sunflower_plains royal_meadows wisteria_vale");
export const darkWood = set("dark_forest pale_garden");
export const caveBiome = set("deep_dark lush_caves dripstone_caves sulfur_caves");
export { short as shortBiome };
