// Der einzige Ort, an dem dieses Thema andere Themen berührt: die Siedlung (town/api.js), die Bauwerke (world/) und die Drachen (companions/).
// Alles vorsichtig: Fehlt eines davon, läuft der Krieg trotzdem – ohne Siedlung folgt das Heer eben seinem Herrn.
import { awake, buildings, contains, countItem, dimensionOf, eat, garrison, ownTown, pantry, radius, ruled, rules, rulersOnline, save, spotIn, storeAll, takeItem, tier, townAt, towns } from "../town/api.js";
import { addReputation, discount, reputation } from "../town/api.js";
import { defend, enemyRule } from "../companions/dragon/war.js";

const works = fn => typeof fn === "function";
const safe = (fn, fallback) => (...args) => (works(fn) ? fn(...args) : fallback);

// ------------------------------------------------------------------------------------------------ Siedlung
/** Die Siedlung, in der dieser Spieler etwas zu sagen hat (die eigene zuerst). */
export const townOf = playerId => (works(ruled) ? ruled(playerId).find(town => town.up) : undefined);
export const ownTownOf = safe(ownTown);
export const allTowns = safe(towns, []);
export const townHere = safe(townAt);
export const townContains = safe(contains, false);
export const townRadius = safe(radius, 0);
export const townTier = safe(tier, 0);
export const townAwake = safe(awake, false);
export const townDimension = safe(dimensionOf);
export const townRules = safe(rules, false);
export const lordsOnline = safe(rulersOnline, []);
export const townSaved = safe(save);
export const townBuildings = safe(buildings, []);
export const townSpot = safe(spotIn);
export const townPantry = safe(pantry, 0);
export const townEat = safe(eat, 0);
export const townStore = safe(storeAll, undefined);
export const townCount = safe(countItem, 0);
export const townTake = safe(takeItem, 0);
export const hasTowns = works(ruled);
/** Zahl der Kasernen in der Siedlung eines Herrn. */
export const barracks = playerId => {
  const town = townOf(playerId);
  return town ? townBuildings(town, "barracks").length : 0;
};
/** Wie viele Soldaten in einer Siedlung mitessen und wer sie verteidigt, sagt das Heer (army/garrison.js). */
export function offerGarrison(count, answerAlarm) {
  if (!garrison || Array.isArray(garrison)) return;
  garrison.count = count;
  garrison.defend = answerAlarm;
}

export const giveReputation = safe(addReputation);
export const reputationOf = safe(reputation, 0);
export const discountOf = safe(discount, 0);

// ------------------------------------------------------------------------------------------------ Drachen
export const dragonsDefend = safe(defend, 0);
export const dragonFoes = safe(enemyRule);
