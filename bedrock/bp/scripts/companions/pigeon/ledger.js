// Das Buch der Taubenpost: alle Brieftauben, die gerade unterwegs sind. Eine Reise hat vier Abschnitte: unterwegs zum Empfänger (bis sie da ist und er
// auch), beim Empfänger im Anflug, auf dem Heimweg, daheim im Anflug. Nur im Anflug und beim Abflug sieht man sie. Dazwischen liegt sie samt ihrer Post
// als kleines Bauwerk in der Welt gespeichert – so geht weder ein beschriebenes Buch noch ein gefülltes Bündel verloren, und keine Gegend muss dafür
// geladen sein. Wie bei den Rucksäcken (hero/pack_store.js) wird immer erst neu gesichert und dann das Alte gelöscht, und es gilt nur die neueste Fassung.
import { StructureSaveMode, world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { book } from "../../core/store.js";
import { report } from "../../core/time.js";

export const PIGEON = "kingdomsatwar:carrier_pigeon";
export const OUTBOUND = 0, DELIVERING = 1, HOMEWARD = 2, HOMECOMING = 3;
/** So bald (Ticks) kommt sie wieder, wenn der Anflug misslang. */
const AGAIN = 100;
const FLIGHT = "kaw:flight", VERSION = "kaw:flight_version", CARGO = "kingdomsatwar:cargo";
const WHOLE = { includeBlocks: false, includeEntities: true };

/** Nummer -> { id, o, on: Herr, r, rn: Empfänger, p: Ort statt eines Spielers, stage, due, until, from: [x, z], v, s: Bauwerk, item: wie die Post heißt } */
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
/** Die Reise ist zu Ende; die Taube ist wieder eine gewöhnliche. */
export function close(flight, pigeon) {
  delete post.data.flights[flight.id];
  keep();
  if (flight.s) world.structureManager.delete(flight.s);
  if (!pigeon?.isValid) return;
  pigeon.setDynamicProperty(FLIGHT, undefined);
  pigeon.setDynamicProperty(VERSION, undefined);
}
/** Gilt dieses Wesen noch – oder ist es nach einem Absturz ein Doppel? */
export const isCurrent = pigeon => (flightOf(pigeon)?.v ?? 0) === pigeon.getDynamicProperty(VERSION);

const cell = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;
/** Ein Block, in dem niemand sonst ist – sonst käme er mit ins Bauwerk. */
function alone(pigeon) {
  const { dimension } = pigeon, here = cell(pigeon.location), { max } = dimension.heightRange;
  for (let y = here.y; y < max - 2; y++) {
    const spot = { ...here, y };
    if (!dimension.getEntities({ location: { x: spot.x + 0.5, y: y + 0.5, z: spot.z + 0.5 }, maxDistance: 3 }).some(e => e.id !== pigeon.id && same(cell(e.location), spot))) return spot;
  }
  return here;
}
/** Außer Sicht: Die Taube verschwindet aus der Welt und liegt mit ihrer Post im Buch. Falsch: Es ging gerade nicht, sie bleibt. */
export function stow(pigeon, flight) {
  const { structureManager } = world, before = flight.s;
  try {
    const spot = alone(pigeon), name = `kaw:post_${flight.id}_${(flight.v + 1) % 2}`;
    pigeon.setDynamicProperty(VERSION, flight.v + 1);
    if (!same(spot, cell(pigeon.location))) pigeon.teleport({ x: spot.x + 0.5, y: spot.y + 0.1, z: spot.z + 0.5 });
    if (structureManager.get(name)) structureManager.delete(name);
    structureManager.createFromWorld(name, pigeon.dimension, spot, spot, { ...WHOLE, saveMode: StructureSaveMode.World });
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
  const near = () => dimension.getEntities({ type: PIGEON, location: at, maxDistance: 5 }).filter(e => e.getDynamicProperty(FLIGHT) === flight.id);
  const before = near().map(e => e.id);
  structureManager.place(flight.s, dimension, cell(at), WHOLE);
  const pigeon = near().find(e => !before.includes(e.id));
  if (!pigeon) return undefined;
  flight.v += 1;
  pigeon.setDynamicProperty(VERSION, flight.v);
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
