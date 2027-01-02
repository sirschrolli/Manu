// Die Lunte eines Creepers (Java: DodgeFuseGoal, seit 1.1.4): Soldaten, Söldner und die Krieger der Reiche kämpfen gegen Creeper – und lassen sich nicht mit ihnen in die Luft jagen. Zischt einer
// in der Nähe, springen sie nach ihrem Hieb zurück, bis die Lunte aus ist (dafür muss sein Ziel sechs Blöcke fort sein), und kommen dann wieder. So steht auch das Haus noch, vor dem gekämpft wird.
//
// Ob ein Creeper zischt, sagt ihm kein Script an; er löst dabei aber jedes Mal dieselben Ereignisse aus, ob er selbst zündet, jemand ihn anzündet oder er nur so tut (mobs/moves/special.js).
import { system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { guard, later } from "../core/time.js";
import { dist } from "../core/vec.js";
import { escape } from "../core/walk.js";
import { hands } from "./blows.js";
import { raise } from "./fight.js";
import { everyFighter, reflexes, wake } from "./fighter.js";
import { go, halt, turnTo } from "./march.js";

const CREEPER = "minecraft:creeper", OUT = "minecraft:stop_exploding", LIT = ["minecraft:start_exploding", "minecraft:start_exploding_forced"];
/** So nahe (Blöcke) muss einer sein, damit seine Lunte kümmert; so weit springen sie zurück; und weiter weg ist es vorbei. */
const ALARM = 5, SAFE = 8.5, GONE = 16;
/** Wer den Creeper getroffen hat (in den letzten Ticks), springt gleich zurück; sonst erst, wenn die Lunte so lange (Ticks) brennt: So kommt jeder zum Hieb und trotzdem fort (nach dreißig knallt es). */
const STRUCK = 10, FUSE = 10;
/** So schnell springt jeder, ob leicht oder schwer gerüstet (Blöcke je Tick; in Java das Attribut 0,5). */
export const LEAP = 0.55;
/** Kennung -> { creeper, since } */
const lit = new Map();

world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Lunte", ({ entity: creeper, eventId }) => {
  const { id } = creeper;
  if (eventId === OUT) return void lit.delete(id);
  if (lit.has(id)) return;
  const own = { creeper, since: system.currentTick };
  lit.set(id, own);
  // (im Kampf denkt einer nur alle zehn Ticks: Wer nah ist, soll jetzt schneller zuschlagen und es gleich merken)
  const alarm = () => {
    if (lit.get(id) !== own || !creeper.isValid) return;
    for (const f of everyFighter()) if (f.entity.isValid && f.entity.dimension.id === creeper.dimension.id && dist(f.entity.location, creeper.location) < ALARM) wake(f);
  };
  for (let after = 1; after <= FUSE + 1; after += 2) later(after, alarm, "Lunte");
}), { entityTypes: [CREEPER], eventTypes: [...LIT, OUT] });
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => lit.delete(removedEntityId));

/** Der nächste Creeper, dessen Lunte schon eine Weile brennt – oder überhaupt, wenn er gerade den getroffen hat (`struck`: seine Kennung). */
function hissing({ dimension, location }, struck) {
  let best, near = ALARM;
  for (const { creeper, since } of lit.values()) {
    if (creeper.id !== struck && system.currentTick - since < FUSE || !creeper.isValid || !alive(creeper) || creeper.dimension.id !== dimension.id) continue;
    const far = dist(creeper.location, location);
    if (far < near) [best, near] = [creeper, far];
  }
  return best;
}
/** Der Weg, der am weitesten fortführt. */
function refuge(entity, creeper, far) {
  const search = escape(entity.dimension, entity.location, creeper.location, { far, limit: 160 });
  for (;;) {
    const { done, value } = search.next();
    if (done) return value;
  }
}

/**
 * Muss er gerade vor einem zischenden Creeper weichen? Nichts: nein. Sonst { creeper, spot, way } – `spot`: dorthin soll er springen, `way`: die Stationen, wenn der Weg neu ist; kein `spot`: Er ist
 * weit genug fort und wartet, bis die Lunte aus ist. `memo`: sein Merkzettel dafür (ein leeres Objekt); `hit`: wen er zuletzt getroffen hat und wann ({ id, at }).
 */
export function shelter(entity, memo, hit) {
  if (!lit.size) return void (memo.creeper = undefined);
  const now = system.currentTick, creeper = memo.creeper && lit.has(memo.creeper.id) && memo.creeper.isValid && alive(memo.creeper) ? memo.creeper : hissing(entity, hit && now - hit.at < STRUCK ? hit.id : undefined);
  const far = creeper ? dist(creeper.location, entity.location) : Infinity;
  if (far > GONE) return void (memo.creeper = undefined);
  if (memo.creeper !== creeper) Object.assign(memo, { creeper, spot: undefined });
  const safe = creeper.hasComponent("minecraft:is_charged") ? SAFE * 1.5 : SAFE;
  if (far >= safe) return { creeper };
  let way;
  if (!memo.spot || now >= memo.until) {
    way = refuge(entity, creeper, safe - far + 1.5);
    Object.assign(memo, { spot: way.at(-1), until: now + 12 });
  }
  return { creeper, spot: memo.spot, way: way?.length ? way : undefined };
}

// Der Kämpfer: Das geht allem vor, was er sonst tut. (Wer im Sattel sitzt oder auf einem Belagerungsgerät, weicht nicht; wer sich ergab, auch nicht.)
reflexes.push((f, now) => {
  if (!lit.size && !f.fuse || f.yields || f.mount?.isValid || f.entity.hasComponent("minecraft:riding")) return undefined;
  const before = f.fuse?.creeper, danger = shelter(f.entity, (f.fuse ??= {}), f.hit);
  if (!danger) {
    f.fuse = undefined;
    if (before) halt(f);
    return undefined;
  }
  if (!before) {
    halt(f);
    f.drawn = 0;
    hands(f, 0);
  }
  if (danger.spot) {
    if (go(f, danger.spot, { speed: LEAP, reach: 0.8 }) !== "going") f.fuse.spot = undefined;
  } else {
    halt(f);
    turnTo(f, danger.creeper.location);
    if (f.type.shielded && !(f.shield > now)) raise(f, now, 20);
  }
  return 4;
});
