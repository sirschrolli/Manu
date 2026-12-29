// Hiebe, Stöße und Sprünge. Alle Monster schlagen hier zu, damit Härte, Temperament und Wirkungen überall gleich zählen.
import { EntityDamageCause, world } from "@minecraft/server";
import { ENEMIES } from "../data/combat.js";
import { onDamage } from "../core/damage.js";
import { effect } from "../core/combat.js";
import { norm, sub } from "../core/vec.js";
import { isMonster, valid } from "./foes.js";

/** Der Schaden, der gerade ausgeteilt wird: { mob, victim, shot, done }. */
let current;
export const dealing = () => current;
onDamage("Kampfstile: getroffen?", 299, hit => {
  if (current && !hit.cancel && hit.amount > 0 && hit.target.id === current.victim.id) current.done = true;
});

/** Was die Schwierigkeit aus dem Schaden eines Geschosses macht (bei Hieben und Zaubern rechnet das Spiel sie selbst dazu). */
export const difficulty = amount => ({ Peaceful: 0, Easy: Math.min(amount, amount / 2 + 1), Hard: amount * 1.5 })[world.getDifficulty()] ?? amount;
/** Umgekehrt: Was ein Hieb des Spiels war, ehe die Schwierigkeit ihn änderte. */
export const easier = amount => ({ Easy: amount > 2 ? (amount - 1) * 2 : amount, Hard: amount / 1.5 })[world.getDifficulty()] ?? amount;

/**
 * Fügt Schaden zu (Rüstung, Schild und die zehn Ticks nach einem Treffer rechnet das Spiel) und sagt, ob er ankam.
 * `shot`: kommt von einem Geschoss; `cause`: "magic" geht durch die Rüstung; `free`: Niemand hat es getan (Frost, Funken) – dann wächst der Schaden wie in Java weder mit
 * der Schwierigkeit noch mit der Härte.
 */
export function deal(mob, victim, amount, { cause = EntityDamageCause.entityAttack, shot, free = false } = {}) {
  if (!valid(victim) || amount <= 0) return false;
  const before = current;
  current = { mob, victim, shot, done: false };
  try {
    const source = mob?.isValid && !free ? { damagingEntity: mob } : {};
    const byShot = shot?.isValid;
    victim.applyDamage(byShot && victim.typeId === "minecraft:player" ? difficulty(amount) : amount, byShot ? { ...source, damagingProjectile: shot } : { ...source, cause });
    return current.done;
  } finally {
    current = before;
  }
}

/** Diese Werte setzt die Java-Fassung erst beim Erscheinen (im Export stehen noch die der Gattung). */
const MIGHT = { "minecraft:wither_skeleton": 8, "minecraft:phantom": 6 };
/** Grundschaden eines Monsters mit seiner Waffe wie in Java, ohne Härte (die kommt in hardness.js dazu). Schleime schlagen nach ihrer Größe zu. */
export function might(mob) {
  const size = /^minecraft:(slime|magma_cube)$/.test(mob.typeId) ? mob.getComponent("minecraft:variant")?.value ?? 1 : 0;
  if (size) return mob.typeId === "minecraft:slime" ? size : size + 2;
  return MIGHT[mob.typeId] ?? ENEMIES[mob.typeId]?.[1] ?? 2;
}

const width = entity => {
  try {
    return entity.getAABB().extent.x;
  } catch {
    return 0.3;
  }
};
/** Halbe Breite und Höhe eines Wesens. */
export const halfWidth = entity => (entity.typeId === "minecraft:player" ? 0.3 : width(entity));
export function height(entity) {
  try {
    return entity.getAABB().extent.y * 2;
  } catch {
    return 1.8;
  }
}
export const middle = (entity, share = 0.5) => ({ x: entity.location.x, y: entity.location.y + height(entity) * share, z: entity.location.z });

/** Gibt einem Wesen genau diese Geschwindigkeit (Blöcke je Tick, wie setDeltaMovement in Java) – für die Sprünge der Monster selbst. */
export function propel(mob, x, y, z) {
  mob.clearVelocity();
  mob.applyImpulse({ x, y: y > 0 ? y / 0.98 + 0.07 : y, z });
}

/** Schleudert ein Opfer; Standfestigkeit rechnet das Spiel. Der waagerechte Stoß zählt dort nur zu zwei Fünfteln. */
export function fling(victim, x, y, z) {
  if (!victim.isValid) return;
  try {
    victim.applyKnockback({ x: x / 0.4, z: z / 0.4 }, y);
  } catch {
    try {
      victim.applyImpulse({ x, y, z });
    } catch {
      // Reittiere und Boote lassen sich nicht stoßen
    }
  }
}

/** Stößt jemanden von einem Ort weg: `power` waagerecht, `lift` zusätzlich nach oben (Java: Fight.knock). */
export function knock(from, victim, power, lift = 0, fallback = { x: 0, y: 0, z: 1 }) {
  if (!victim.isValid) return;
  let away = norm({ ...sub(victim.location, from), y: 0 });
  if (!away.x && !away.z) away = fallback;
  fling(victim, away.x * power, 0.22 + lift, away.z * power);
}

/** Waagerechte Anfangsgeschwindigkeit, um in etwa `ticks` Ticks `h` Blöcke weit zu springen (Boden bremst den ersten Tick, danach die Luft). */
export const leap = (h, ticks, onGround = true) => h / (1 + (onGround ? 0.546 : 0.91) * ((1 - Math.pow(0.91, ticks - 1)) / 0.09));

const THINGS = ["minecraft:item", "minecraft:xp_orb", "minecraft:arrow", "minecraft:armor_stand", "kingdomsatwar:grave_hands"];
function near(dimension, location, maxDistance) {
  try {
    return dimension.getEntities({ location, maxDistance, excludeTypes: THINGS }).filter(e => e.isValid && e.hasComponent("minecraft:health") && valid(e));
  } catch {
    return [];
  }
}
/** Wen ein Flächentreffer von `mob` erwischt: sein Ziel und alle, die keine Monster sind. */
export const victims = (mob, at, radius, target) => near(mob.dimension, at, radius + 1.5).filter(e => e.id !== mob.id && (e.id === target?.id || !isMonster(e)));
/** Alle dort, die keine Monster sind – für etwas, das noch wirkt, wenn das Monster längst fort ist. */
export const bodies = (dimension, at, radius) => near(dimension, at, radius).filter(e => !isMonster(e));

/** Was der gewöhnliche Hieb einer Art noch anrichtet (in Java Teil des Angriffs selbst). */
const TOUCH = {
  "minecraft:husk": victim => effect(victim, "hunger", 420),
  "minecraft:cave_spider": victim => effect(victim, "poison", 300),
  "minecraft:wither_skeleton": victim => effect(victim, "wither", 200),
};
export const touch = (mob, victim) => TOUCH[mob.typeId]?.(victim);
