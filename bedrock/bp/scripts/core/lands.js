// Die Landschaften der Oberwelt tragen eigene Namen, damit Minecraft dort keine Standard-Bauwerke hinsetzt (tools/kaw/lands.py): Wo „minecraft:plains“
// entstünde, steht „kingdomsatwar:mc_plains“, sonst genau gleich. In Chunks von früher steht noch der alte Name. Kein Script soll beide kennen müssen –
// darum übersetzt diese Datei die zwei Fragen, die es gibt: `getBiome` antwortet immer mit dem Namen von Minecraft, und wer mit
// `calculateClosestBiomeFromSeed` nach „minecraft:plains“ sucht, findet die Ebene.
import { BiomeTypes, Dimension } from "@minecraft/server";

const OURS = "kingdomsatwar:mc_", THEIRS = "minecraft:";
const twins = new Map(), wanted = new Map();

function translated(biome) {
  let twin = twins.get(biome.id);
  if (!twin) twins.set(biome.id, (twin = { id: THEIRS + biome.id.slice(OURS.length), getTags: () => biome.getTags() }));
  return twin;
}

const { getBiome, calculateClosestBiomeFromSeed } = Dimension.prototype;
Dimension.prototype.getBiome = function (at) {
  const biome = getBiome.call(this, at);
  return biome?.id.startsWith(OURS) ? translated(biome) : biome;
};

/** Der wahre Name des Bioms an dieser Stelle (nur Proben fragen danach) */
export const written = (dimension, at) => getBiome.call(dimension, at)?.id;

/** Unter welchem Namen der Erzeuger dieses Biom kennt */
function real(id) {
  if (!id.startsWith(THEIRS)) return id;
  let name = wanted.get(id);
  if (!name) wanted.set(id, (name = BiomeTypes.get(OURS + id.slice(THEIRS.length)) ? OURS + id.slice(THEIRS.length) : id));
  return name;
}
Dimension.prototype.calculateClosestBiomeFromSeed = function (from, biome, options) {
  return calculateClosestBiomeFromSeed.call(this, from, typeof biome === "string" ? real(biome) : biome, options);
};
/** Ist dieses Stück Land mit unseren Landschaften entstanden? Nur in älterem stehen noch Minecrafts Dörfer und Tempel. (undefined: nicht geladen) */
export function isNewLand(dimension, at) {
  try {
    return getBiome.call(dimension, at)?.id.startsWith("kingdomsatwar:");
  } catch {
    return undefined;
  }
}
