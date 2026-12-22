// Wen ein Tier gerade jagt oder bekämpft. Das Spiel verrät Scripts nicht, wen sich ein Wesen zum Ziel genommen hat – darum trägt das Ziel kurz ein
// Zeichen (Ereignis „kaw:foe_seen“ im Verhalten: minecraft:on_target_acquired). Dazu: mit wem ein Spieler kämpft, denn seine Gefährten helfen ihm.
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { onJoin } from "../core/stats.js";
import { every, later, now, report } from "../core/time.js";

const listeners = new Map();
const foes = new Map();
/** `onTarget(ids, (entity, foe) => …)`: sobald sich ein Wesen dieser Art ein Ziel nimmt. */
export function onTarget(ids, fn = () => {}) {
  for (const id of [ids].flat()) listeners.set(id, fn);
}
/** Sein Ziel, solange es lebt und das Tier es verfolgt. */
export function targetOf(entity) {
  const foe = foes.get(entity.id);
  if (foe && alive(foe) && foe.dimension.id === entity.dimension.id) return foe;
  if (foe) foes.delete(entity.id);
  return undefined;
}
export const forgetTarget = entity => foes.delete(entity.id);

world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId !== "kaw:foe_seen" && eventId !== "kaw:foe_lost" || !entity.isValid || !listeners.has(entity.typeId)) return;
  if (eventId === "kaw:foe_lost") return void foes.delete(entity.id);
  later(1, () => {
    if (!entity.isValid) return;
    for (const foe of entity.dimension.getEntities({ location: entity.location, maxDistance: 48, tags: ["kaw_seen"] })) {
      foe.removeTag("kaw_seen");
      foes.set(entity.id, foe);
      listeners.get(entity.typeId)(entity, foe);
    }
  }, "Ziel eines Tiers");
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => foes.delete(removedEntityId));

const fights = [];
/** `fn(player, foe)`: Der Spieler hat jemanden getroffen oder wurde getroffen. */
export const onFight = fn => void fights.push(fn);
afterDamage("Gefährten helfen", ({ target, attacker }) => {
  if (!attacker?.isValid || attacker.id === target.id) return;
  for (const [player, foe] of [[target, attacker], [attacker, target]]) {
    if (player.typeId !== "minecraft:player" || !alive(foe)) continue;
    for (const fn of fights) {
      try {
        fn(player, foe);
      } catch (error) {
        report("Gefährten helfen", error);
      }
    }
  }
});

// ------------------------------------------------------------------------------------------- Die Herde hilft
// Wer eines angreift, trägt für ein paar Sekunden das Zeichen „kaw_raider“ – im Verhalten der Herdentiere (minecraft:behavior.nearest_attackable_target)
// steht, dass sie auf ihn losgehen.
const RAIDER = "kaw_raider";
const raiders = new Map();
/** Alle Wilden dieser Art in der Nähe gehen jetzt auf ihn los. */
export function outrage(foe, ticks = 200) {
  if (!foe?.isValid || !alive(foe) || foe.typeId === "minecraft:player" && !["Survival", "Adventure"].includes(foe.getGameMode())) return;
  raiders.set(foe.id, { foe, until: now() + ticks });
  foe.addTag(RAIDER);
}
every(20, () => {
  for (const [id, { foe, until }] of raiders) {
    if (foe.isValid && now() < until && alive(foe)) continue;
    raiders.delete(id);
    if (foe.isValid) foe.removeTag(RAIDER);
  }
}, "Herde");
onJoin(player => player.removeTag(RAIDER));
