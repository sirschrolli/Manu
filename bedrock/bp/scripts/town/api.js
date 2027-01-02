// Was andere Themen von der Siedlung brauchen (Erklärung oben in index.js).
export { awake, contains, dimensionOf, ownTown, radius, ruled, rules, rulersOnline, save, tier, town, townAt, towns } from "./state.js";
export { countItem, eat, nearestChest, pantry, stock, store, storeAll, take, takeItem } from "./storage.js";
export { bodyOfPerson, citizensOf, dismiss, spawnCitizen } from "./citizens.js";
export { garrison, raiseAlarm, alarm, callAlarm } from "./life.js";
export { bounds, planOf, spot } from "./plans.js";
export { addReputation, discount, discounted, points as reputation, rank } from "./reputation.js";
export const people = town => town.people;
import { bounds, planOf, spot } from "./plans.js";
import { having } from "./state.js";
/** Fertige Gebäude einer Art. */
export const buildings = (town, type) => (type ? having(town, type) : town.buildings);
/** Eine Stelle eines Gebäudes in der Welt: „work“, „chest“, „door“, „beds“, „marks“ oder ein Anker („anvil“, „furnace“ …). */
export function spotIn(b, name) {
  const p = planOf(b), local = p?.[name] ?? p?.at[name];
  if (!local) return undefined;
  return Array.isArray(local[0]) ? local.map(l => spot(b, l)) : spot(b, local);
}

// Fragen anderer Themen (Liste: core/bus.js)
import { answer } from "../core/bus.js";
import { spare } from "../world/oldworld.js";
import { crown } from "./coronation.js";
import { points, rank, rankName } from "./reputation.js";
import { beds, capacity, contains, dimensionOf, ownTown, person, ruled, rules, tier, town as townById, towns } from "./state.js";
import { HAMLET } from "./types.js";
answer("town", ({ player }) => {
  const town = ruled(player.id)[0];
  return town && { id: town.id, name: town.name, tier: tier(town) + 1, residents: town.people.length, beds: beds(town).length, capacity: capacity(town), buildings: town.buildings.length, crowned: town.crowned,
    coRulers: town.rulers.length, center: { x: town.banner[0], y: town.banner[1], z: town.banner[2] }, dimension: town.dim, lord: town.owner === player.id, mood: town.rule.mood };
});
// An Festtagen schmückt sich auch die eigene Siedlung, rings um ihr Banner – ab fünf Bewohnern (in Java feiern nur die Dörfer)
answer("festival_places", ({ dimension, at, radius: far }) => {
  const found = towns().filter(town => town.up && town.people.length >= 5 && dimensionOf(town).id === dimension.id && Math.hypot(town.banner[0] - at.x, town.banner[2] - at.z) <= far);
  return found.length ? found.map(town => ({ x: town.banner[0] + 0.5, y: town.banner[1], z: town.banner[2] + 0.5, name: town.name })) : undefined;
});
// Trägt ein Spielleiter ein altes Standard-Dorf ab, bleibt stehen, was die Siedlung dazwischen gebaut hat oder gerade baut
spare(dimension => towns().filter(town => dimensionOf(town).id === dimension.id).flatMap(town => [...town.buildings, ...town.sites].map(bounds)));
answer("crown", ({ player }) => {
  const town = ownTown(player.id);
  return town && crown(player, town);
});
answer("reputation", ({ player }) => points(player));
answer("standing", ({ player }) => rankName(rank(player)));
answer("meter", ({ player, id }) => {
  if (!id.startsWith("building/")) return undefined;
  return ruled(player.id).reduce((n, town) => n + having(town, id.slice(9)).length, 0);
});
answer("owner", ({ entity }) => {
  if (entity.typeId !== "kingdomsatwar:citizen") return undefined;
  const town = townById(entity.getDynamicProperty("kaw:town")), who = town && person(town, entity.getDynamicProperty("kaw:citizen"));
  return who && who.rebel !== 1 ? town.owner : undefined;                                // (wer sich erhoben hat, gehört niemandem)
});
answer("rebel_against", ({ entity, lord }) => {
  if (entity.typeId !== "kingdomsatwar:citizen") return false;
  const town = townById(entity.getDynamicProperty("kaw:town")), who = town?.rule.rebels.length && person(town, entity.getDynamicProperty("kaw:citizen"));
  return !!who && who.rebel === 1 && rules(town, lord);
});
// Gefeiert wird auch hier, rings um das Banner, sobald ein paar Leute da wohnen (events/festival.js). Ohne solche Siedlung: nichts, dann darf ein anderer antworten.
answer("festival_places", ({ dimension, at, radius }) => {
  const near = towns().filter(town => town.up && dimensionOf(town).id === dimension.id && tier(town) >= HAMLET && Math.hypot(town.banner[0] - at.x, town.banner[2] - at.z) < radius);
  return near.length ? near.map(town => ({ x: town.banner[0], y: town.banner[1], z: town.banner[2], name: town.name })) : undefined;
});
answer("may_break", ({ player, block }) => {
  const foreign = towns().find(town => contains(town, player.dimension.id, block.location) && !ruled(player.id).includes(town));
  return foreign && block.typeId === "kingdomsatwar:town_banner" ? false : undefined;
});
