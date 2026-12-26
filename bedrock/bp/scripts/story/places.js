// Orte: wo ein Bauwerk steht und welche ein Spieler schon gefunden hat (Seite „Orte“ der Chronik). Wo etwas liegt, weiß locate.js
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

/** Mitte eines Bauwerks, wie es `place_entered` nennt. */
export const middle = ({ place, center }) => center ?? (place && { x: place.x, y: place.y, z: place.z });

/** Was unter die Orte der Chronik gehört: was Java dort führt. Die Burgruinen der Oberwelt und die Spiegelhalle haben in keiner Liste einen Namen. */
const listed = id => !STORY.places || id in STORY.places;
/** Die Orte, die er entdeckt hat: [Art, x, z, Welt] … (bis Fassung 1.0.3 kam auch Namenloses in seine Liste) */
export const placesOf = player => own.of(player).places.filter(([id]) => listed(id));

/** Trägt ein Bauwerk in die Chronik eines Spielers ein (jede Art einmal); wahr, wenn es neu ist. */
export function enlist(player, place, { x, z }) {
  if (!listed(place)) return false;
  const mine = own.of(player);
  if (mine.places.some(entry => entry[0] === place)) return false;
  mine.places.push([place, Math.round(x), Math.round(z), player.dimension.id.replace("minecraft:", "").replace("kingdomsatwar:", "")]);
  own.touch(player);
  return true;
}

on("place_entered", data => {
  const { player, id } = data;
  const place = String(id).replace(/^.*:/, "");
  const where = middle(data) ?? player.location;
  const fresh = enlist(player, place, where);
  for (const fn of visits) fn(player, place, fresh, where, FIXED.has(place));
});
