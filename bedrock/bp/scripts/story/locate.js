// Wo steht das nächste Bauwerk dieser Art? Beantwortet `ask("locate", { id, from, dimension })` für alle, die danach fragen: den Wegweiser der
// Chronik, Kompasse, Karten, Rätsel. Das Suchen dauert, darum läuft es nebenher: Beim ersten Mal gibt es noch keine Antwort, kurz darauf schon.
import { system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { report, soon } from "../core/time.js";
import { briskly } from "../world/climate.js";
import { RULES } from "../world/generated/rules.js";
import { placeById, placesNear, SITES, worldOf } from "../world/places.js";
import { seek } from "../world/grid.js";
import { work } from "../world/pace.js";
import { nearest } from "../world/plan.js";

// ------------------------------------------------------------------------------------------------ Was seinen festen Platz hat
// Drachennester, Siegelkreis, Zitadelle, Burgen: Der Bauhof merkt sie beim allerersten Start vor. Ein Blick ins Verzeichnis findet alle auf einmal.
/** Weiter von der Mitte der Welt liegt keines. */
const REACH = 4500;
const SOON = 60, LATER = 1200, EAGER = 20;
/** Welt -> { found: Map(Art -> Kennungen der Orte), next: Tick des nächsten Blicks, tries } */
const directories = new Map();

function fixed(kind, name, dimension, from) {
  let mine = directories.get(name);
  if (!mine) directories.set(name, (mine = { found: new Map(), next: 0, tries: 0 }));
  let best;
  for (const id of mine.found.get(kind) ?? []) {
    const place = placeById(id);
    if (place?.kind === kind && !(best?.distance(from) <= place.distance(from))) best = place;
  }
  // unbekannt – oder dort war kein Platz, und der Bauhof hat es ein Feld weiter verlegt
  if (!best && system.currentTick >= mine.next) {
    mine.next = system.currentTick + (++mine.tries > EAGER ? LATER : SOON);
    // (in einer neuen Welt sucht der Bauhof diese Orte erst nebenher; wer jetzt danach fragt, dem geht es schneller)
    if (mine.tries === 2) nearest(kind, dimension, from).catch(error => report("Ortssuche", error));
    soon(() => {
      mine.found.clear();
      for (const place of placesNear(dimension, { x: 0, z: 0 }, REACH, undefined, true)) {
        if (RULES.alone[place.kind]) mine.found.set(place.kind, [...(mine.found.get(place.kind) ?? []), place.id]);
      }
    }, "Ortssuche");
  }
  return best;
}

// ------------------------------------------------------------------------------------------------ Alles andere
/** Eine Antwort gilt für die Gegend, aus der gefragt wurde – wer weiterzieht, bekommt das nächste dort. */
const AREA = 512, AGAIN = 200, PATIENCE = 6000, LIMIT = 200;
/** „Welt|Art|Gegend“ -> { place: Kennung des Orts, next: Tick der nächsten Suche, tries, busy } */
const areas = new Map();

/** Diese Art gibt es nicht als Bauwerk: das nächste Dorf, gleich in welchem Stil. */
export const VILLAGES = ["village_clay", "village_nordic", "village_stilt", "village_timber"];
const VILLAGE = "village", CLOSE = 800, WIDE = 3000;
const fits = (place, kind) => (kind === VILLAGE ? VILLAGES.includes(place.kind) : place.kind === kind);

async function look(entry, kind, dimension, from) {
  try {
    const place = await (kind === VILLAGE ? nearestVillage(dimension, from) : nearest(kind, dimension, from));
    if (place) entry.place = place.id;
    entry.tries = place ? 0 : entry.tries + 1;
  } catch (error) {
    report(`Suche ${kind}`, error);
    entry.tries++;
  }
  entry.busy = false;
  entry.next = system.currentTick + (entry.tries ? Math.min(PATIENCE, AGAIN * 2 ** entry.tries) : PATIENCE);
}

function around(kind, name, dimension, from) {
  const key = `${name}|${kind}|${Math.round(from.x / AREA)},${Math.round(from.z / AREA)}`;
  let entry = areas.get(key);
  if (!entry) {
    if (areas.size >= LIMIT) areas.delete(areas.keys().next().value);
    areas.set(key, (entry = { place: undefined, next: 0, tries: 0, busy: false }));
  }
  let place = entry.place && placeById(entry.place);
  if (place && !fits(place, kind)) {
    place = entry.place = undefined;
    entry.next = 0;
  }
  if (!entry.busy && system.currentTick >= entry.next) {
    entry.busy = true;
    const at = { x: from.x, y: from.y ?? 64, z: from.z };
    soon(() => look(entry, kind, dimension, at), "Ortssuche");
  }
  return place;
}

/** Der Ort selbst (ein `Place` aus world/places.js) oder nichts – solange noch gesucht wird. */
export function whereabouts(kind, from, dimension) {
  const name = worldOf(dimension);
  if (!name || !SITES[kind] && kind !== VILLAGE) return undefined;
  const there = typeof dimension === "string" ? world.getDimension(dimension) : dimension;
  return RULES.alone[kind] ? fixed(kind, name, there, from) : around(kind, name, there, from);
}

answer("locate", ({ id, from, dimension }) => {
  const place = whereabouts(String(id).replace(/^.*:/, ""), from, dimension);
  return place && { x: place.x, y: place.y, z: place.z, dimension: place.dimension.id, standing: place.standing, kind: place.kind };
});

// ------------------------------------------------------------------------------------------------ Das nächste Dorf
/** Eines, das in der Nähe schon steht oder vorgemerkt ist – sonst wird im nächsten passenden Land eines vorgemerkt. (Dauert einen Augenblick; wer nicht warten
 *  will, fragt `ask("locate", { id: "village", from, dimension })`.) */
export async function nearestVillage(dimension, from) {
  const known = within => placesNear(dimension, from, within, undefined, true).find(place => VILLAGES.includes(place.kind));
  if (known(CLOSE)) return known(CLOSE);
  // Setzt der Weltgenerator eines in der Nähe, ist es das (von allen Arten das nächste – sonst führte der Weg an zwei Dörfern vorbei zu einem dritten)
  const natural = await briskly(work(byGenerator(dimension, from), "Dorfsuche")), near = { within: STROLL, reach: STROLL };
  if (natural) return await nearest(natural, dimension, from, near) ?? known(WIDE);
  // Sonst wird nur eines vorgemerkt: dort, wo die Landschaft am nächsten beginnt. (Sonst entstünden nach jeder Frage vier Dörfer in derselben Gegend.)
  const kinds = await work(byLand(dimension, from), "Dorfsuche") ?? VILLAGES;
  for (const wanted of [near, undefined]) {
    for (const kind of kinds) {
      const place = await nearest(kind, dimension, from, wanted);
      if (place) return place;
    }
  }
  return known(WIDE);
}
/** Weiter schickt der Wegweiser niemanden, solange es näher geht: drei bis vier Minuten im Laufschritt */
const STROLL = 1000;
/** Die Art des nächsten Dorfs, das der Weltgenerator dort setzt: nur aus dem Weltsamen gerechnet, nichts wird vorgemerkt */
function* byGenerator(dimension, from) {
  let best;
  for (const kind of VILLAGES) {
    const told = yield* seek(dimension, kind, from, best?.d ?? STROLL);
    if (told && !(best?.d <= told.d)) best = { kind, d: told.d };
  }
  return best?.kind;
}
/** Die Dorfarten, geordnet danach, wie nah die Landschaft beginnt, in die sie gehören */
function* byLand(dimension, { x, z }) {
  const far = new Map(VILLAGES.map(kind => [kind, Infinity]));
  for (const kind of VILLAGES) {
    for (const biome of RULES.homes[kind] ?? []) {
      try {
        const at = dimension.calculateClosestBiomeFromSeed({ x, y: 64, z }, biome, { boundingSize: { x: 1536, y: 128, z: 1536 } });
        if (at) far.set(kind, Math.min(far.get(kind), Math.hypot(at.x - x, at.z - z)));
      } catch {
        // diese Landschaft gibt es hier nicht
      }
      yield;
    }
  }
  return [...far].sort((a, b) => a[1] - b[1]).map(([kind]) => kind);
}
