// Schaden, Stöße, Wirkungen.
import { EntityDamageCause } from "@minecraft/server";
import { epitaph } from "./epitaph.js";
import { dist, norm, sub } from "./vec.js";

export const alive = entity => {
  if (!entity?.isValid) return false;
  const health = entity.getComponent("minecraft:health");
  return !health || health.currentValue > 0;
};

export const health = entity => entity.getComponent("minecraft:health");

/** Wer hinter einem Schaden steckt. Unsere eigenen Geschosse nennen sich selbst als Angreifer – gemeint ist, wer sie geworfen hat. */
export function culprit(source) {
  const attacker = source.damagingEntity, shot = source.damagingProjectile;
  if (!attacker?.isValid) return undefined;
  if (!shot?.isValid || shot.id !== attacker.id) return attacker;
  const owner = shot.getComponent("minecraft:projectile")?.owner;
  return owner?.isValid ? owner : undefined;
}

/** Kommt der Schaden, der gerade gerechnet wird, von einem Script (Fähigkeit, Talent) und nicht vom Hieb des Spiels? Siehe `hit.scripted`. */
let scripted = 0;
export const isScripted = () => scripted > 0;
/** … und soll er nichts weiter auslösen (Dornen, der Funke einer Krone, ein Rundschlag)? Sonst riefe ein Funke den nächsten. Siehe `hit.quiet`. */
let hushed = 0;
export const isQuiet = () => hushed > 0;

/** `death`: Was alle lesen, wenn dieser Schaden einen Spieler das Leben kostet (epitaph.js) */
export function hurt(target, amount, source, cause = EntityDamageCause.entityAttack, { quiet = false, death } = {}) {
  if (!alive(target)) return false;
  if (cause === "projectile") cause = EntityDamageCause.entityAttack;       // „projectile“ nimmt das Spiel nur mit dem Geschoss selbst an, sonst wirft es
  scripted++;
  if (quiet) hushed++;
  try {
    const done = target.applyDamage(amount, source?.isValid ? { cause, damagingEntity: source } : { cause });
    if (death) epitaph(target, death, source);
    return done;
  } finally {
    scripted--;
    if (quiet) hushed--;
  }
}

let stronger = () => 1;
/** Wie viel stärker Heilung auf jemanden wirkt (core/attributes.js trägt sich hier ein). */
export const healFactor = fn => void (stronger = fn);

/** Heilt; `plain`: genau so viel, ohne Zuschläge für Heilung. */
export function heal(target, amount, { plain = false } = {}) {
  const h = health(target);
  if (h) h.setCurrentValue(Math.min(h.effectiveMax, h.currentValue + (plain ? amount : amount * stronger(target))));
}

/** Stößt `target` von `from` weg: waagerecht `strength`, nach oben `lift`. */
export function push(target, from, strength, lift = 0.35) {
  if (!alive(target)) return;
  const d = norm({ ...sub(target.location, from), y: 0 });
  try {
    target.applyKnockback({ x: d.x * strength, z: d.z * strength }, lift);
  } catch {
    target.applyImpulse({ x: d.x * strength, y: lift, z: d.z * strength });
  }
}

/** Ohne `showParticles` gilt: Wesen dampfen, Spieler nicht (core/quiet.js). */
export function effect(target, id, ticks, amplifier = 0, showParticles = undefined) {
  if (alive(target)) target.addEffect(id, ticks, showParticles === undefined ? { amplifier } : { amplifier, showParticles });
}

/** Alle Lebewesen im Umkreis außer `except`. */
export function around(dimension, at, radius, except, filter) {
  return dimension.getEntities({ location: at, maxDistance: radius })
    .filter(e => e.id !== except?.id && e.getComponent("minecraft:health") && alive(e) && (!filter || filter(e)));
}

export const players = (dimension, at, radius) => dimension.getPlayers({ location: at, maxDistance: radius }).filter(alive);

export function nearestPlayer(dimension, at, radius) {
  let best;
  for (const player of players(dimension, at, radius)) if (!best || dist(player.location, at) < dist(best.location, at)) best = player;
  return best;
}
