// In welchem Biom der Java-Mod steht ein Spieler? Nicht jedes ist in Bedrock ein eigenes: Eine eigene Welt darf dort nur eines haben, und um die Drachennester
// liegt keines. Darum gilt der Reihe nach:
//   1. ein Drachennest (world/places.js) -> sein Biom („ashlands“ um den Feuerdrachen …)
//   2. in den eigenen Welten die Gegend, die das Weltenthema nennt (Frage „land“ im Bus); solange es sie noch nicht kennt, die Hauptgegend der Welt
//   3. sonst das Biom, das Bedrock nennt
import { HOMES } from "../data/ambience.js";
import { ask } from "../core/bus.js";
import { placeOf } from "../world/places.js";

const LAIRS = { fire: "ashlands", ice: "frostbasin", earth: "rugged_wilds", nature: "ancient_grove", lightning: "storm_cliffs", water: "abyssal_grotto" };

/** Drachennest, in dem er steht, als Biom der Java-Mod („kingdomsatwar:ashlands“). */
export function lairOf(player) {
  const element = /^(\w+)_dragon_lair$/.exec(placeOf(player)?.kind ?? "")?.[1];
  return LAIRS[element] && `kingdomsatwar:${LAIRS[element]}`;
}

/** Kennung des Bioms wie in der Java-Mod; `biome`: das Biom von Bedrock an seinem Ort. */
export function landOf(player, biome) {
  const home = HOMES[biome.id];
  if (home) return `kingdomsatwar:${ask("land", { dimension: player.dimension.id, ...player.location }, undefined) ?? home}`;
  return lairOf(player) ?? biome.id;
}
