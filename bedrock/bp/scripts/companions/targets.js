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

// Das Zeichen kommt erst nach dem Ereignis an (meist im nächsten Tick, unter Last später: Dann sieht das Tier noch einmal nach), und oft nehmen sich mehrere kurz
// nacheinander dasselbe Ziel: Es bleibt darum ein paar Ticks stehen. Nimmt sich eines sein Ziel genau in dem Augenblick, in dem wir das Zeichen wegwischen, fände es
// keines mehr – darum zählt auch, wer es eben noch trug. Jedes Tier bekommt das nächste von ihnen.
const SEEN = "kaw_seen", STAYS = 4, PATIENCE = 10;
const marks = new Map();                                                     // wer das Zeichen gerade trägt
const lately = new Map();                                                    // … und wer es eben noch trug: Kennung -> { foe, until }
/** Wer gerade wissen will, wen er sieht: [{ entity, tries, lost }] */
let seekers, washed = 0;
function seek(one) {
  if (!seekers) {
    seekers = [];
    later(1, assign, "Ziel eines Tiers");
  }
  seekers.push(one);
}
function assign() {
  const list = seekers, marked = new Map();
  seekers = undefined;
  for (const one of list) {
    const { entity } = one;
    if (one.lost || !entity.isValid) continue;
    const { dimension } = entity, at = entity.location;
    if (!marked.has(dimension.id)) {
      const bearers = dimension.getEntities({ tags: [SEEN] });
      for (const foe of bearers) marks.set(foe.id, foe);
      for (const { foe, until } of lately.values()) if (now() <= until && foe.isValid && foe.dimension.id === dimension.id && !marks.has(foe.id)) bearers.push(foe);
      marked.set(dimension.id, bearers);
    }
    let foe, best = 48;
    for (const other of marked.get(dimension.id)) {
      const far = other.id === entity.id ? Infinity : dist(other.location, at);
      if (far < best) [foe, best] = [other, far];
    }
    if (!foe) {
      if (++one.tries < PATIENCE) seek(one);
      continue;
    }
    foes.set(entity.id, foe);
    try {
      listeners.get(entity.typeId)(entity, foe);
    } catch (error) {
      report(`Ziel von ${entity.typeId}`, error);
    }
  }
  washed = now() + STAYS;
  later(STAYS, () => {
    if (now() < washed) return;                                              // inzwischen kam noch jemand dazu, der räumt auf
    lately.clear();
    for (const [id, foe] of marks) {
      if (!foe.isValid) continue;
      foe.removeTag(SEEN);
      lately.set(id, { foe, until: now() + PATIENCE });
    }
    marks.clear();
  }, "Ziel eines Tiers");
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId !== "kaw:foe_seen" && eventId !== "kaw:foe_lost" || !entity.isValid || !listeners.has(entity.typeId)) return;
  if (eventId === "kaw:foe_seen") return void seek({ entity, tries: 0 });
  foes.delete(entity.id);
  for (const one of seekers ?? []) if (one.entity.isValid && one.entity.id === entity.id) one.lost = true;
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
onJoin(player => {
  player.removeTag(RAIDER);
  player.removeTag(SEEN);
});
