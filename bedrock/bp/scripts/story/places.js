// Orte: wo ein Bauwerk steht und welche ein Spieler schon gefunden hat (Seite „Orte“ der Chronik). Wo etwas liegt, wissen die Bauwerke
// (`ask("locate", { id, from, dimension })`); was ein Spieler einmal betreten hat, merkt sich die Geschichte selbst.
import { ask, on } from "../core/bus.js";
import { t } from "../core/text.js";
import { STORY } from "../data/story.js";
import { own, seal } from "./state.js";

/** Große Ziele der Geschichte stehen für alle fest, sobald jemand dort war. */
const FIXED = new Set(["seal_circle", "shadow_citadel", "void_throne", "world_eater_hoard"]);

export const placeName = id => t(`place.kingdomsatwar.${(STORY.places ?? {})[id] ?? id}`);

/** Lage des nächsten Bauwerks dieser Art ({ x, y, z, dimension }) oder nichts. */
export function locate(id, from, dimension) {
  if (id === "seal_circle" && seal.data.center) return { ...seal.data.center, dimension: "minecraft:overworld" };
  const known = seal.data.lairs[id.replace(/_dragon_lair$/, "")]?.center;
  if (known) return { ...known, dimension: "minecraft:overworld" };
  return ask("locate", { id, from, dimension });
}

const visits = [];
/** `visited((player, id, first, where) => …)` läuft, wenn ein Spieler ein Bauwerk betritt. */
export const visited = fn => visits.push(fn);

on("place_entered", ({ player, id, center }) => {
  const place = String(id).replace(/^.*:/, "");
  const mine = own.of(player);
  const old = mine.places.find(entry => entry[0] === place);
  const where = center ?? player.location;
  if (!old) {
    mine.places.push([place, Math.round(where.x), Math.round(where.z), player.dimension.id.replace("minecraft:", "").replace("kingdomsatwar:", "")]);
    own.touch(player);
  }
  for (const fn of visits) fn(player, place, !old, where, FIXED.has(place));
});
