// Was aus den Büchern anderer Themen zu lesen ist, ohne dass sie es eigens ansagen: die Berufe der Bürger, eroberte Burgen, Vasallen und wer im
// eigenen Heer dient (wie `Meters` und `Collector` in Java).
import { answer } from "../core/bus.js";
import { count as workers, ownTown, ruled } from "../town/state.js";
import { menOf } from "../war/army/roster.js";
import { vassalsOf } from "../war/realm/lords.js";
import { conqueror, knownRealms } from "../war/realm/state.js";
import { grant } from "./engine.js";

answer("meter", ({ player, id }) => {
  if (id.startsWith("profession/")) return ruled(player.id).reduce((most, town) => Math.max(most, workers(town, id.slice(11))), 0);
  if (id === "castles") return knownRealms().filter(realm => conqueror(realm) === player.id).length;
  if (id !== "vassals") return undefined;
  const town = ownTown(player.id);
  return town ? vassalsOf(town.id).length : 0;
});

/** Heerschau: Jede Truppenart und jeder Rang im eigenen Heer zählt einmal. */
export function muster(player) {
  for (const { t: type, r: rank } of menOf(player.id)) {
    grant(player, `settlement/soldier_${type.replace(/^.*:/, "")}`, { amount: 0 });
    for (let i = 1; i <= rank; i++) grant(player, `settlement/rank_${i}`, { amount: 0 });
  }
}
