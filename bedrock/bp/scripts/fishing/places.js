// Der Angelplatz: Welt, Biom, Lebensräume und worin der Schwimmer treibt (W Wasser, L Lava, V Leere). Regeln: Java fishing/Habitat, FishSpecies.
import { badlands, beach, biomeOf, blossom, caveBiome, cold, darkWood, deepOcean, jungle, mountain, ocean, realmOf, savanna, shortBiome, swamp, warmSea } from "../craft/biomes.js";
import { lairAt } from "../ambience/land.js";
import { waterIn } from "./kinds.js";

const SEA_LEVEL = 63;
const LAVA = { crimson_forest: "lava_crimson", warped_forest: "lava_warped", soul_sand_valley: "lava_soul", basalt_deltas: "lava_basalt" };
const URMEER_DEEP = new Set(["urmeer_deep", "urmeer_trench", "urmeer_kelp_forest", "urmeer_pearl_grounds", "urmeer_glow_depths"]);

/** Die Lebensräume an einer Stelle (reine Rechnung, damit man sie prüfen kann). */
export function habitatsOf({ realm, biome, medium, y = 64, sky = true }) {
  const id = shortBiome(biome);
  if (medium === "L") return ["lava", ...(LAVA[id] ? [LAVA[id]] : []), ...(realm === "abyss" ? ["abyss"] : [])];
  if (medium === "V") return realm === "end" ? ["end"] : realm === "abyss" ? ["abyss", "void"] : ["void"];
  if (["fae", "shadow", "abyss", "void", "end"].includes(realm)) return [realm];
  if (realm === "urmeer") return ["salt", URMEER_DEEP.has(id) ? "deep" : "salt_warm"];
  if (ocean(biome) || beach(biome)) return ["salt", ...(deepOcean(biome) ? ["deep"] : []), ...(warmSea(biome) ? ["salt_warm"] : cold(biome) ? ["salt_cold"] : [])];
  const found = ["fresh"];
  if (id === "deep_dark") found.push("sculk");
  if (caveBiome(biome) || (y < SEA_LEVEL - 12 && !sky)) found.push("cave");
  if (swamp(biome)) found.push("swamp");
  if (jungle(biome)) found.push("fresh_warm");
  if (cold(biome)) found.push("fresh_cold");
  if (mountain(biome) || y > 100) found.push("mountain");
  if (badlands(biome) || savanna(biome) || id === "desert") found.push("dry");
  if (blossom(biome)) found.push("blossom");
  if (darkWood(biome)) found.push("dark");
  if (id === "mushroom_fields") found.push("mushroom");
  return found;
}

const open = (dimension, at) => {
  try {
    const top = dimension.getTopmostBlock({ x: at.x, z: at.z });
    return !top || top.y <= at.y + 0.5;
  } catch {
    return true;
  }
};
/** Das Gewässer an einer Stelle, wie es im Fischbuch steht: Um ein Drachennest ist es dessen eigenes Land (das Biom dort weiß nichts davon). */
export const waterAt = (dimension, at) => (realmOf(dimension) === "overworld" && lairAt(dimension, at)) || waterIn(biomeOf(dimension, at));
/** Der Platz des Schwimmers: { realm, biome (das Gewässer), medium, habitats, sky, dark }. */
export function spotOf(dimension, at, medium, deep = false) {
  const realm = realmOf(dimension), biome = biomeOf(dimension, at), sky = realm === "nether" ? false : open(dimension, at);
  return { realm, biome: waterAt(dimension, at), medium, deep, sky, habitats: habitatsOf({ realm, biome, medium, y: at.y, sky }) };
}

/** Schwimmt er auf offenem Wasser (fünf mal fünf, darüber nichts)? Nur dort treiben Truhen. */
export function openWater(dimension, at) {
  let wet = 0;
  const y = Math.floor(at.y - 0.3);
  for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) {
    const block = dimension.getBlock({ x: Math.floor(at.x) + dx, y, z: Math.floor(at.z) + dz });
    if (/water$/.test(block?.typeId ?? "") && block.above()?.isAir) wet++;
  }
  return wet >= 22;
}
