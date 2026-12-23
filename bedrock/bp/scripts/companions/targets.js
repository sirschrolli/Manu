// Wen ein Tier gerade jagt oder bekämpft. Das Spiel verrät Scripts nicht, wen sich ein Wesen zum Ziel genommen hat – darum trägt das Ziel kurz ein
// Zeichen (Ereignis „kaw:foe_seen“ im Verhalten: minecraft:on_target_acquired). Dazu: mit wem ein Spieler kämpft, denn seine Gefährten helfen ihm.
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { onJoin } from "../core/stats.js";
import { every, later, now, report } from "../core/time.js";
import { dist } from "../core/vec.js";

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

// Nehmen sich mehrere im selben Augenblick ein Ziel, tragen alle Ziele das Zeichen: Jedes Tier bekommt das nächste, erst danach fällt es ab
let seekers;
function assign() {
  const list = seekers, marked = new Map();
  seekers = undefined;
  for (const entity of list) {
    if (!entity.isValid) continue;
    const { dimension } = entity;
    if (!marked.has(dimension.id)) marked.set(dimension.id, dimension.getEntities({ tags: ["kaw_seen"] }));
    const at = entity.location;
    let foe, best = 48;
    for (const other of marked.get(dimension.id)) {
      const far = other.id === entity.id ? Infinity : dist(other.location, at);
      if (far < best) [foe, best] = [other, far];
    }
    if (!foe) continue;
    foes.set(entity.id, foe);
    try {
      listeners.get(entity.typeId)(entity, foe);
    } catch (error) {
      report(`Ziel von ${entity.typeId}`, error);
    }
  }
  for (const all of marked.values()) for (const foe of all) if (foe.isValid) foe.removeTag("kaw_seen");
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId !== "kaw:foe_seen" && eventId !== "kaw:foe_lost" || !entity.isValid || !listeners.has(entity.typeId)) return;
  if (eventId === "kaw:foe_lost") return void foes.delete(entity.id);
  if (!seekers) {
    seekers = [];
    later(1, assign, "Ziel eines Tiers");
  }
  seekers.push(entity);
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
