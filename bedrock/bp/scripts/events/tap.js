// Wesen antippen: `tappable("kingdomsatwar:fortune_teller", (wesen, player) => …)`. Damit es am Handy einen Knopf dafür gibt, hat das Wesen den Baustein
// minecraft:interact (bp/entities/ereignisse.patch.json) mit dem Ereignis „kaw:antippen“. Ein echter Spieler meldet sich über `playerInteractWithEntity`,
// ein simulierter nur über dieses Ereignis – beides kommt hier an, aber je Antippen nur einmal.
import { system, world } from "@minecraft/server";
import { nearestPlayer } from "../core/combat.js";
import { kind } from "../core/kinds.js";
import { guard } from "../core/time.js";

const known = new Map(), lately = new Map();
function tap(entity, player) {
  if (!player || system.currentTick - (lately.get(entity.id) ?? -99) < 6) return;
  if (lately.size > 40) lately.clear();
  lately.set(entity.id, system.currentTick);
  guard("Antippen", known.get(entity.typeId))(entity, player);
}
export function tappable(ids, fn) {
  for (const id of [ids].flat()) known.set(id, fn);
  kind(ids, { interact: tap });
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Antippen", ({ entity, eventId }) => {
  if (eventId === "kaw:antippen" && entity.isValid && known.has(entity.typeId)) tap(entity, nearestPlayer(entity.dimension, entity.location, 8));
}));
