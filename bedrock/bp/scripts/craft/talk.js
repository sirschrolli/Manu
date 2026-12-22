// Jemanden ansprechen (Priester, Wanderer): `talk("kingdomsatwar:priest", (wesen, player) => …)`. Damit am Handy ein Knopf „Sprechen“ erscheint, hat
// das Wesen den Baustein minecraft:interact (bp/entities/handwerk.patch.json) mit dem Ereignis „kaw:talk“; auf beiden Wegen kommt es hier an.
import { world } from "@minecraft/server";
import { kind } from "../core/kinds.js";
import { guard, now } from "../core/time.js";
import { nearestPlayer } from "../core/combat.js";

const people = new Map(), lately = new Map();
function speak(entity, player) {
  if (!player || now() - (lately.get(entity.id) ?? -99) < 6) return;
  lately.set(entity.id, now());
  if (lately.size > 64) lately.clear();
  guard("Ansprechen", people.get(entity.typeId))(entity, player);
}
export function talk(id, fn) {
  people.set(id, fn);
  kind(id, { interact: speak });
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Ansprechen", ({ entity, eventId }) => {
  if (eventId === "kaw:talk" && entity.isValid && people.has(entity.typeId)) speak(entity, nearestPlayer(entity.dimension, entity.location, 8));
}));
