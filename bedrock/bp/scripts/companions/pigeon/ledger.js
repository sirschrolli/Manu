// Das Buch der Taubenpost: alle Brieftauben, die gerade unterwegs sind. Eine Reise hat vier Abschnitte: unterwegs zum Empfänger (bis sie da ist und er
// auch), beim Empfänger im Anflug, auf dem Heimweg, daheim im Anflug. Nur im Anflug und beim Abflug sieht man sie. Dazwischen liegt sie samt ihrer Post
// als kleines Bauwerk in der Welt gespeichert – so geht weder ein beschriebenes Buch noch ein gefülltes Bündel verloren, und keine Gegend muss dafür
// geladen sein. Wie bei den Rucksäcken (hero/pack_store.js) wird immer erst neu gesichert und dann das Alte gelöscht, und es gilt nur die neueste Fassung.
import { world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { book } from "../../core/store.js";
import { report } from "../../core/time.js";
import { lock, still, unlock } from "../../core/vault.js";

export const PIGEON = "kingdomsatwar:carrier_pigeon";
export const OUTBOUND = 0, DELIVERING = 1, HOMEWARD = 2, HOMECOMING = 3;
/** So bald (Ticks) kommt sie wieder, wenn der Anflug misslang. */
const AGAIN = 100;
const FLIGHT = "kaw:flight", VERSION = "kaw:flight_version", CARGO = "kingdomsatwar:cargo";

/** Nummer -> { id, o, on: Herr, r, rn: Empfänger, p: Ort statt eines Spielers, stage, due, until, from: [x, z], v, s: Bauwerk, item: wie die Post heißt, empty: abgegeben } */
const post = book("kaw:post", () => ({ next: 1, flights: {} }));
export function keep() {
  post.touch();
  post.save();
}
export const flights = () => Object.values(post.data.flights);
export const flightOf = pigeon => post.data.flights[pigeon.getDynamicProperty(FLIGHT)];
export const flightsOf = player => flights().filter(flight => flight.o === player.id);
export const travels = pigeon => pigeon.getDynamicProperty(FLIGHT) !== undefined;

// Was sie trägt, liegt in ihrem Fach, das das Spiel mit ihr zusammen speichert: vorn der Brief, dahinter die Beilage. Bündel nimmt sie nicht (in Java
// schon): Greift ein Script in ein Bündel aus dem Rucksack eines Spielers, stürzt das Spiel ab (gemessen auf 1.26.71). Dafür darf man zu jedem Brief etwas legen.
const pouch = pigeon => pigeon.getComponent("minecraft:inventory").container;
const LETTER = 0, GIFT = 1;
/** Zu sehen ist am Bein ein Briefröhrchen oder ein Beutel. */
const show = (pigeon, what) => pigeon.setProperty(CARGO, what);

/** Nimmt so viele Stück aus einem Platz; `change` ändert sie vorher. */
function take(container, slot, amount, change) {
  const stack = container.getItem(slot), one = stack.clone();
  one.amount = Math.min(amount, stack.amount);
  change?.(one);
  if (stack.amount > one.amount) {
    stack.amount -= one.amount;
    container.setItem(slot, stack);
  } else container.setItem(slot, undefined);
  return one;
}
/** Der Brief aus Platz `slot` und, wenn gewünscht, eine Beilage: { slot, amount }. */
export function pickUp(pigeon, container, slot, change, gift) {
  const own = pouch(pigeon);
  own.clearAll();
  own.setItem(LETTER, take(container, slot, 1, change));
  if (gift) own.setItem(GIFT, take(container, gift.slot, gift.amount));
  show(pigeon, gift ? 2 : 1);
}
/** Gibt ihre Post in den ersten Behälter, in den sie passt, sonst fällt sie an `at` zu Boden. Nichts: Sie trug keine. */
export function handOver(pigeon, containers, at) {
  const own = pouch(pigeon);
  let any = false, stored = true;
  for (const slot of [LETTER, GIFT]) {
    let rest = own.getItem(slot);
    if (!rest) continue;
    any = true;
    for (const container of containers) rest &&= container.addItem(rest);
    if (!rest) continue;
    stored = false;
    pigeon.dimension.spawnItem(rest, at);
  }
  own.clearAll();
  show(pigeon, 0);
  return any ? { stored } : undefined;
}

export function enter(pigeon, flight) {
  const id = post.data.next++;
  post.data.flights[id] = { ...flight, id, v: 1 };
  pigeon.setDynamicProperty(FLIGHT, id);
  pigeon.setDynamicProperty(VERSION, 1);
  keep();
  return post.data.flights[id];
}
/** So viele beendete Reisen bleiben im Gedächtnis: Nummer -> die Fassung, die heimkam (siehe `retire`). */
const PAST = 60;
/** Die Reise ist zu Ende; die Taube ist wieder eine gewöhnliche. */
export function close(flight, pigeon) {
  const past = (post.data.past ??= {}), known = Object.keys(past);
  if (known.length >= PAST) delete past[known[0]];
  past[flight.id] = flight.v;
  delete post.data.flights[flight.id];
  keep();
  if (flight.s) world.structureManager.delete(flight.s);
  if (pigeon?.isValid) release(pigeon);
}
function release(pigeon) {
  pigeon.setDynamicProperty(FLIGHT, undefined);
  pigeon.setDynamicProperty(VERSION, undefined);
}
/** Gilt dieses Wesen noch – oder ist es nach einem Absturz ein Doppel? */
export const isCurrent = pigeon => (flightOf(pigeon)?.v ?? 0) === pigeon.getDynamicProperty(VERSION);
/** Für eine Taube, deren Reise das Buch nicht mehr kennt. Kam eine neuere Fassung von ihr heim, während ihr Land entladen war, ist sie ein Doppel und geht (wahr); sonst ist sie wieder eine gewöhnliche. */
export function retire(pigeon) {
  const last = post.data.past?.[pigeon.getDynamicProperty(FLIGHT)];
  if (last === undefined || last === pigeon.getDynamicProperty(VERSION)) return release(pigeon), false;
  pigeon.remove();
  return true;
}

/** Außer Sicht: Die Taube verschwindet aus der Welt und liegt mit ihrer Post im Buch. Falsch: Es ging gerade nicht, sie bleibt. */
export function stow(pigeon, flight) {
  if (still(pigeon)) return false;                                           // (der Empfänger ging, und sein Land steht still: So gilt weiter die vorige Fassung, siehe checkPost)
  const { structureManager } = world, before = flight.s;
  try {
    const name = `kaw:post_${flight.id}_${(flight.v + 1) % 2}`;
    pigeon.setDynamicProperty(VERSION, flight.v + 1);
    if (structureManager.get(name)) structureManager.delete(name);
    lock(name, pigeon);
    flight.v += 1;
    flight.s = name;
    keep();
    if (before && before !== name) structureManager.delete(before);
    pigeon.remove();
    return true;
  } catch (error) {
    report("Taubenpost: verstauen", error);
    pigeon.setDynamicProperty(VERSION, flight.v);
    return false;
  }
}
/** Holt sie an diesen Ort (er muss geladen sein). */
export function fetch(flight, dimension, at) {
  const { structureManager } = world;
  if (!flight.s || !structureManager.get(flight.s)) return undefined;
  const pigeon = unlock(flight.s, dimension, at, found => found.typeId === PIGEON && found.getDynamicProperty(FLIGHT) === flight.id);
  if (!pigeon) return undefined;
  flight.v += 1;
  pigeon.setDynamicProperty(VERSION, flight.v);
  if (flight.empty) {                                                        // (ihr Land wurde entladen, ehe sie nach dem Abgeben neu verstaut war)
    pouch(pigeon).clearAll();
    show(pigeon, 0);
  }
  pigeon.teleport(at);
  keep();
  return pigeon;
}
/** Der Anflug misslang (der Spieler ging, die Gegend wurde entladen): zurück in den Abschnitt davor. */
export function retreat(pigeon, flight) {
  if (!stow(pigeon, flight)) return;
  flight.stage = flight.stage === DELIVERING ? OUTBOUND : flight.stage === HOMECOMING ? HOMEWARD : flight.stage;
  flight.due = Math.max(flight.due, gameTime() + AGAIN);
  keep();
}
