// Wen die Wilde Jagd hetzt und trifft: Spieler, die kämpfen können, Tiere, Dorfbewohner, Soldaten – keine Monster und nicht sich selbst.
import { alive, hurt, push } from "../../core/combat.js";
import { dist, norm, sub } from "../../core/vec.js";
import { fighter } from "../frame.js";
import { isMonster } from "../monsters.js";

export function isPrey(entity) {
  if (!entity?.isValid || !alive(entity)) return false;
  if (entity.typeId === "minecraft:player") return fighter(entity);
  if (!entity.getComponent("minecraft:health") || isMonster(entity)) return false;
  const family = entity.getComponent("minecraft:type_family");
  return !!family && !family.hasTypeFamily("inanimate");
}

/** Freie Sicht (Laub und Glas halten sie auf, Gras nicht)? */
export function sees(spirit, target) {
  const from = { ...spirit.at, y: spirit.at.y + 2 }, to = { ...target.location, y: target.location.y + 1.4 }, far = dist(from, to);
  if (far < 1) return true;
  try {
    return !spirit.dimension.getBlockFromRay(from, norm(sub(to, from)), { maxDistance: far });
  } catch {
    return false;
  }
}

/** Alle Gegner im Umkreis, bis `up` Blöcke darüber und einen darunter. */
export const foesAround = (hunt, at, radius, up) =>
  hunt.lord.dimension.getEntities({ location: at, maxDistance: radius + 3 }).filter(e => isPrey(e) && Math.hypot(e.location.x - at.x, e.location.z - at.z) <= radius + 0.3
    && e.location.y >= at.y - 1.5 && e.location.y <= at.y + up);

/** Ein Sturz durch die Luft: trifft jeden, der im Weg ist, einmal. */
export function sweep(spirit, hit, { reach, damage, knock }) {
  const at = spirit.at, middle = { ...at, y: at.y + 1.2 };
  let count = 0;
  for (const victim of spirit.dimension.getEntities({ location: middle, maxDistance: reach + 3 })) {
    if (hit.has(victim.id) || !isPrey(victim)) continue;
    const { x, y, z } = victim.location;
    if (Math.abs(x - at.x) > reach + 1 || Math.abs(z - at.z) > reach + 1 || y > at.y + 2.9 + reach * 0.6 || y + 1.8 < at.y - reach * 0.6) continue;
    hit.add(victim.id);
    if (hurt(victim, damage, spirit.entity)) {
      push(victim, at, knock, 0.45);
      count++;
    }
  }
  return count;
}

/** Wo etwas am Boden einschlägt: die erste freie Stelle über festem Grund. */
export function groundAt(dimension, at) {
  for (let dy = 2; dy >= -6; dy--) {
    const p = { x: Math.floor(at.x), y: Math.floor(at.y) + dy, z: Math.floor(at.z) };
    try {
      const block = dimension.getBlock(p);
      if (block && !block.isAir && !block.isLiquid && block.above()?.isAir) return { x: at.x, y: p.y + 1, z: at.z };
    } catch {
      break;
    }
  }
  return at;
}

/** Schiebt jemanden waagerecht, ohne ihn hochzuwerfen. */
export function fling(target, { x, z }) {
  try {
    target.applyKnockback({ x, z }, Math.max(0, target.getVelocity().y));
  } catch {
    // Wesen ohne Rückstoß
  }
}
