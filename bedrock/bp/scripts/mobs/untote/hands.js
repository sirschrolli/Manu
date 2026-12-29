// Hände aus dem Boden (Java: GraveHands): Ein Zombie hat die Arme in die Erde gerammt, und unter seinem Opfer greift etwas nach den Füßen. Erst bröckelt der Boden – wer dann
// beiseitegeht, entkommt. Wen sie packen, den halten sie fest, bis man auf sie einschlägt, der Zombie fällt oder ihre Zeit um ist.
import { system, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { late, waiting } from "../../core/lag.js";
import { mountBelow } from "../../core/riding.js";
import { every, guard } from "../../core/time.js";
import { dist, flat } from "../../core/vec.js";
import { isMonster } from "../foes.js";
import { dust, groundDust, groundOr, snd } from "../fx.js";
import { bodies, deal } from "../strike.js";
import { bind, free } from "./bound.js";

const ID = "kingdomsatwar:grave_hands", CAUSE = "Hände aus dem Boden";
/** So lange (Ticks) bröckelt der Boden, so lange halten sie, so lange sinken sie wieder ein; so weit greifen sie, so viel halten sie aus. */
const WARNS = 13, HOLDS = 46, SINKS = 9, REACH = 1.25, LIFE = 9, DAMAGE = 1;
/** Kennung -> { hands, mob, born, warns, late, life, held: Map(Kennung -> Opfer), sinks: seit wann sie sinken } */
const risen = new Map();

export function rise(z, spot, target) {
  const { mob, skin } = z, at = groundOr(mob.dimension, { ...spot, y: spot.y + 0.6 });
  let hands;
  try {
    hands = mob.dimension.spawnEntity(ID, at);
  } catch {
    return undefined;           // nicht geladen
  }
  hands.setProperty("kingdomsatwar:look", skin);
  hands.setRotation({ x: 0, y: Math.random() * 360 });
  // Wer auf seinem Bild rechtzeitig beiseitegeht, ist es hier erst ein paar Ticks später: So lange bröckelt der Boden noch
  const wait = target?.isValid ? late(target) : 0;
  const entry = { hands, mob, at, born: system.currentTick, warns: WARNS + wait, late: wait, life: LIFE, held: new Map() };
  risen.set(hands.id, entry);
  return entry;
}

function grab(entry) {
  const { hands, at, held } = entry;
  for (const victim of bodies(hands.dimension, at, REACH + 1)) {
    if (flat(victim.location, at) > REACH || Math.abs(victim.location.y - at.y) > 0.9 || held.has(victim.id) || mountBelow(victim)) continue;
    held.set(victim.id, victim);
    victim.clearVelocity();
    bind(victim, CAUSE, { still: true });
    snd(victim, "mob.slime.squish", 1, 0.5);
  }
}
function sink(entry) {
  for (const victim of entry.held.values()) free(victim, CAUSE);
  entry.held.clear();
  entry.sinks = system.currentTick;
  if (entry.hands.isValid) entry.hands.setProperty("kingdomsatwar:state", 2);
}

function turn(entry, now) {
  const { hands, mob, at, warns, held } = entry, age = now - entry.born;
  if (entry.sinks !== undefined) return now - entry.sinks < SINKS;
  if (age < warns) {
    if (age % 2 === 0) groundDust(hands.dimension, at, 7, 0.55, 0.8);
    if (age % 5 === 1) snd(hands, "dig.gravel", 1, 0.55 + age * 0.02);
    return true;
  }
  if (age === warns) {
    hands.setProperty("kingdomsatwar:state", 1);
    groundDust(hands.dimension, at, 34, 0.75, 1.6);
    snd(hands, "mob.zombie.wood", 0.7, 0.6);
    snd(hands, "dig.gravel", 1.4, 0.5);
  }
  if (age <= warns + 3 && !held.size) waiting(entry.late, () => grab(entry));                  // (auch wer im ersten Augenblick noch hineinläuft)
  for (const [id, victim] of held) {
    if (victim.isValid && alive(victim) && victim.dimension.id === hands.dimension.id && dist(victim.location, at) <= 2.6) {
      if ((age - warns) % 12 === 6) deal(mob.isValid ? mob : undefined, victim, DAMAGE);
      continue;
    }
    held.delete(id);
    free(victim, CAUSE);
  }
  if (!mob.isValid || !alive(mob) || age >= warns + (held.size ? HOLDS : 16)) sink(entry);
  return true;
}
every(1, () => {
  if (!risen.size) return;
  const now = system.currentTick;
  for (const [id, entry] of risen) {
    if (entry.hands.isValid && turn(entry, now)) continue;
    risen.delete(id);
    for (const victim of entry.held.values()) free(victim, CAUSE);
    if (entry.hands.isValid) entry.hands.remove();
  }
}, "Hände aus dem Boden");
world.afterEvents.entityRemove.subscribe(guard("Hände aus dem Boden", ({ removedEntityId: id }) => {
  const entry = risen.get(id);
  if (!entry) return;
  risen.delete(id);
  for (const victim of entry.held.values()) free(victim, CAUSE);
}));

// Wer auf die Hände einschlägt, kommt los. (Der Hieb zählt an ihnen nur als Zucken: Was sie aushalten, steht hier.)
onDamage("Hände aus dem Boden", 298.5, hit => {
  if (hit.target.typeId !== ID || hit.cancel) return;
  const entry = risen.get(hit.target.id);
  if (!entry || entry.sinks !== undefined || system.currentTick - entry.born < entry.warns || (hit.attacker && isMonster(hit.attacker))) return void (hit.cancel = true);
  entry.life -= hit.amount;
  hit.amount = 0.5;
  system.run(() => {
    const { hands } = entry;
    if (!hands.isValid || entry.sinks !== undefined) return;
    snd(hands, "mob.zombie.wood", 0.5, 1.3);
    dust(hands.dimension, { ...entry.at, y: entry.at.y + 0.5 }, 0x7a2f22, { count: 8, wide: 0.3, high: 0.2, speed: 1.2, rise: -5, size: 1 });
    if (entry.life > 0) return;
    snd(hands, "dig.bone_block", 1.2, 0.7);
    sink(entry);
  });
});

export const holds = victim => [...risen.values()].some(({ held }) => held.has(victim.id));
/** Für Proben: alle, die gerade greifen */
export const reaching = () => [...risen.values()];
