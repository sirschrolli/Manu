// Lampenlicht in den Dörfern. In Java erscheint von selbst kein Ungeheuer, wo auch nur ein Schimmer einer Lampe hinfällt (Blocklicht 0) – für diese Regel
// stehen dort die Laternen. Bedrock lässt sie bis zur Helligkeit 7 kommen: Zwischen denselben Häusern erschienen darum jede Nacht viel mehr als in Java, und
// der Eisenwächter fiel fast jedes Mal (gemessen: tests/lang/dorf_nacht.js). Wer hier im Licht einer Lampe erscheint, geht deshalb gleich wieder.
import { world } from "@minecraft/server";
import { guard, later } from "../core/time.js";
import { placeAt } from "../world/places.js";
import { STYLE } from "./fight.js";
import { lamplit } from "./spots.js";

/** Wer in Java die Dunkelheit braucht (Monster.checkMonsterSpawnRules). Schleime, Phantome, Plünderer und Lindwürmer kommen auch dort im Licht. */
const NIGHT = new Set([
  ...["zombie", "zombie_villager", "zombie_villager_v2", "husk", "drowned", "skeleton", "stray", "bogged", "parched", "creeper", "spider", "cave_spider", "enderman", "witch"].map(n => `minecraft:${n}`),
  ...["bandit", "bandit_archer", "werewolf", "mire_shambler"].map(n => `kingdomsatwar:${n}`),
]);
/** So weit reicht das Licht einer Laterne über das Dorf hinaus. */
const RIM = 14;
/** Hat ihn das Licht eines Dorfs erwischt? (Im Vampirdorf stehen eigene Regeln: events/vampire/mob.js) */
export function dazzled(entity) {
  if (!NIGHT.has(entity.typeId)) return false;
  const { dimension, location } = entity, kind = placeAt(dimension, location, RIM)?.kind;
  return !!kind?.startsWith("village_") && kind !== "village_vampire" && lamplit(dimension, location);
}

/** (Unsere eigenen Arten melden sich bei der Ankunft, arrival.js. Was ein Script setzt, erscheint nah bei einem Spieler oder trägt einen Vermerk.) */
world.afterEvents.entitySpawn.subscribe(guard("Lampenlicht", ({ entity, cause }) => {
  if (cause !== "Spawned" || !entity.isValid || !entity.typeId.startsWith("minecraft:") || !dazzled(entity)) return;
  if (entity.dimension.getPlayers({ location: entity.location, maxDistance: 23 }).length) return;
  later(1, () => entity.isValid && !entity.getDynamicPropertyIds().some(id => id !== STYLE) && !entity.nameTag && !entity.getTags().length && entity.remove(), "Lampenlicht");
}));
