// Wesen antippen: `tappable("kingdomsatwar:fortune_teller", (wesen, player) => …)`.
//
// Zwei Wege führen hierher. Ein echter Spieler meldet sich über `playerInteractWithEntity`. Ein simulierter (Proben) löst dieses Ereignis auf 1.26.71 nie
// aus – `playerInteractWithBlock` ebenso wenig, weder davor noch danach –, er kennt nur, was im Verhalten des Wesens steht. Und am Handy erscheint ohne den
// Baustein „minecraft:interact“ gar kein Knopf zum Antippen. Darum braucht jedes Wesen, das man antippen kann, in seinem Verhalten beides:
//
//   "minecraft:interact": { "interactions": [{ "on_interact": { "filters": { "test": "is_family", "subject": "other", "value": "player" },
//                                                               "event": "kaw:tap", "target": "self" }, "interact_text": "action.kaw.talk" }] }
//   "events": { "kaw:tap": {} }
//
// Kommt ein Antippen auf beiden Wegen an, zählt es einmal, ebenso gedrückt Halten. („kaw:talk“, wie ältere Dateien es nennen, gilt auch.)
import { system, world } from "@minecraft/server";
import { nearestPlayer } from "./combat.js";
import { kind } from "./kinds.js";
import { guard, later } from "./time.js";

const EVENTS = new Set(["kaw:tap", "kaw:talk"]), HELD = 6;
const handlers = new Map();
/** Wesen -> wann es zuletzt ein echter Spieler antippte; „Wesen|Spieler“ -> wann überhaupt */
const real = new Map(), lately = new Map();

function tap(entity, player) {
  const now = system.currentTick, key = `${entity.id}|${player.id}`, last = lately.get(key);
  if (lately.size > 80) lately.clear();
  lately.set(key, now);
  if (last !== undefined && now - last < HELD) return;
  for (const fn of handlers.get(entity.typeId)) guard(`Antippen ${entity.typeId}`, fn)(entity, player);
}
/** Das Spiel nennt den, der ihn antippte (Proben rufen es selbst auf, denn simulierte Spieler nennt es nicht). */
export function tapped(entity, player) {
  if (real.size > 80) real.clear();
  real.set(entity.id, system.currentTick);
  tap(entity, player);
}
export function tappable(ids, fn) {
  for (const id of [ids].flat()) {
    if (handlers.has(id)) {
      handlers.get(id).push(fn);
      continue;
    }
    handlers.set(id, [fn]);
    kind(id, { interact: tapped });
  }
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (!EVENTS.has(eventId) || !entity.isValid || !handlers.has(entity.typeId)) return;
  // Hat ihn ein echter Spieler angetippt, wissen wir gleich, welcher; sonst war es der nächste
  later(1, () => {
    if (!entity.isValid || system.currentTick - (real.get(entity.id) ?? -99) < 4) return;
    const player = nearestPlayer(entity.dimension, entity.location, 8);
    if (player) tap(entity, player);
  }, "Antippen");
});
