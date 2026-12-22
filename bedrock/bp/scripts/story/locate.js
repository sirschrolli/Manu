// Wo steht das nächste Bauwerk dieser Art? Beantwortet `ask("locate", { id, from, dimension })` für alle, die danach fragen: den Wegweiser der
// Chronik, Kompasse, Karten, Rätsel. Das Suchen dauert, darum läuft es nebenher: Beim ersten Mal gibt es noch keine Antwort, kurz darauf schon.
import { answer } from "../core/bus.js";
import { report, soon } from "../core/time.js";
import { system, world } from "@minecraft/server";
import { RULES } from "../world/generated/rules.js";
import { placeById, placesNear, SITES, worldOf } from "../world/places.js";
import { nearest } from "../world/plan.js";

/** Was es nur einmal gibt (Drachennester, Siegelkreis …), liegt höchstens so weit von der Mitte der Welt. */
const REACH = 4500;
/** Alles andere gilt je Gegend dieser Größe – wer weiterzieht, bekommt das nächste dort. */
const AREA = 512;
const AGAIN = 100, PATIENCE = 6000, LIMIT = 200;

/** „Welt|Art|Gegend“ -> { place: Kennung des Orts, next: Tick der nächsten Suche, tries, busy } */
const known = new Map();

async function look(entry, kind, dimension, from) {
  entry.busy = true;
  try {
    const place = RULES.alone[kind] ? placesNear(dimension, { x: 0, z: 0 }, REACH, kind, true)[0] : await nearest(kind, dimension, from);
    entry.place = place?.id ?? entry.place;
    entry.tries = place ? 0 : entry.tries + 1;
  } catch (error) {
    report(`Suche ${kind}`, error);
    entry.tries++;
  }
  entry.busy = false;
  entry.next = system.currentTick + (entry.tries ? Math.min(PATIENCE, AGAIN * 2 ** entry.tries) : PATIENCE);
}

/** Der Ort selbst (ein `Place` aus world/places.js) oder nichts – solange noch gesucht wird. */
export function whereabouts(kind, from, dimension) {
  const name = worldOf(dimension);
  if (!name || !SITES[kind]) return undefined;
  const key = RULES.alone[kind] ? `${name}|${kind}` : `${name}|${kind}|${Math.round(from.x / AREA)},${Math.round(from.z / AREA)}`;
  let entry = known.get(key);
  if (!entry) {
    if (known.size >= LIMIT) known.delete(known.keys().next().value);
    known.set(key, (entry = { place: undefined, next: 0, tries: 0, busy: false }));
  }
  let place = entry.place && placeById(entry.place);
  if (place && place.kind !== kind) place = entry.place = undefined;        // dort war kein Platz: Der Bauhof hat es ein Feld weiter verlegt
  if (!entry.busy && (!entry.place && entry.tries === 0 || system.currentTick >= entry.next)) {
    entry.busy = true;
    const at = { x: from.x, y: from.y ?? 64, z: from.z };
    soon(() => look(entry, kind, world.getDimension(typeof dimension === "string" ? dimension : dimension.id), at), "Ortssuche");
  }
  return place;
}

answer("locate", ({ id, from, dimension }) => {
  const place = whereabouts(String(id).replace(/^.*:/, ""), from, dimension);
  return place && { x: place.x, y: place.y, z: place.z, dimension: place.dimension.id, standing: place.standing };
});
