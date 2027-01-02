// Was die besonderen Wesen gemeinsam brauchen: schweben und schwimmen, hinter jemandem auftauchen, Tag und Nacht am eigenen Leib spüren.
import { system } from "@minecraft/server";
import { effect } from "../../core/combat.js";
import { isDay, openSky, weatherNow } from "../../core/sky.js";
import { clear } from "../../core/ray.js";
import { guard } from "../../core/time.js";
import { chance, dist, facing, lerp, norm, sub, yawTo } from "../../core/vec.js";
import { players } from "../foes.js";
import { ground } from "../fx.js";
import { halfWidth, height, propel } from "../strike.js";

/** Gibt einem Wesen ohne Schwere genau diese Geschwindigkeit (Blöcke je Tick). */
export function glide(mob, v) {
  mob.clearVelocity();
  mob.applyImpulse(v);
}
/** Schwebt oder schwimmt ein Stück auf einen Ort zu und blickt dorthin. */
export function headFor(mob, to, speed, look = to) {
  const way = norm(sub(to, mob.location));
  glide(mob, { x: way.x * speed, y: way.y * speed, z: way.z * speed });
  mob.setRotation({ x: 0, y: yawTo(mob.location, look) });
  return way;
}
/** Zieht (positiv) oder schiebt jemanden waagerecht. */
export function drag(victim, from, strength, up = 0) {
  const way = norm({ ...sub(from, victim.location), y: 0 });
  victim.applyImpulse({ x: way.x * strength, y: up, z: way.z * strength });
}
/** Freier Platz zum Stehen `far` Blöcke hinter dem Rücken eines Opfers (sonst daneben); undefined, wenn dort Mauern sind. */
export function behind(victim, far, { deep = 5, clear = 2 } = {}) {
  const { dimension, location: at } = victim, back = victim.getRotation().y + 180;
  for (const turn of [0, 35, -35, 80, -80, 130, -130]) {
    const way = facing(back + turn), spot = ground(dimension, { x: at.x + way.x * far, y: at.y + 1, z: at.z + way.z * far }, deep);
    if (!spot || Math.abs(spot.y - at.y) > 3) continue;
    let free = true;
    for (let up = 0; up < clear; up++) if (!dimension.getBlock({ x: spot.x, y: spot.y + up + 0.1, z: spot.z })?.isAir) free = false;
    if (free) return spot;
  }
  return undefined;
}
/** Versetzt ein Wesen; falsch, wenn es dort nicht hinpasst. */
export function hop(mob, to, look) {
  try {
    return mob.tryTeleport(to, { checkForBlocks: true, ...(look ? { facingLocation: look } : {}) });
  } catch {
    return false;
  }
}
/** Im hellen Tageslicht unter freiem Himmel? (Regen und Wasser schützen.) */
export const sunlit = mob => isDay(mob) && !mob.isInWater && weatherNow() === "Clear" && openSky(mob.dimension, mob.getHeadLocation());
/** Java würfelt mit der Aussicht `p` jeden Tick (oder alle `every`), gedacht wird hier nur alle sechs: Ohne das kämen solche Künste sechsmal so selten. */
export const often = (p, every = 1) => chance(1 - (1 - p) ** (6 / every));
/** Ist ein Spieler, der mitspielt, so nah – auch wenn er noch nicht zu sehen ist? */
export const intruder = (mob, reach) => players().find(p => p.fair && p.dimension === mob.dimension.id && p.player.isValid && dist(p.player.location, mob.location) <= reach)?.player;
export const wet = mob => mob.isInWater;
/** Höchstens alle `ticks` Ticks einmal wahr (je Wesen und Name). */
export function due(f, name, ticks) {
  const now = system.currentTick;
  if ((f.data[`at_${name}`] ?? -Infinity) + ticks > now) return false;
  f.data[`at_${name}`] = now;
  return true;
}
export const slow = (victim, ticks, level = 0) => effect(victim, "slowness", ticks, level);
export { effect, propel };

// ------------------------------------------------------------------------------------------- Schweben
/** Kennung -> { mob, want, v, until }: wer gerade in eine Richtung gleitet. */
const courses = new Map();
let run;
/** Gleitet weich in dieser Richtung weiter (Blöcke je Tick), bis eine neue kommt – für Wesen ohne Schwere, die nur alle paar Ticks denken. */
export function drift(mob, want, ticks = 8) {
  const known = courses.get(mob.id);
  courses.set(mob.id, { mob, want, v: known?.v ?? mob.getVelocity(), until: system.currentTick + ticks });
  run ??= system.runInterval(guard("Schweben", steer), 1);
}
export const halt = mob => void courses.delete(mob.id);
function steer() {
  if (!courses.size) {
    system.clearRun(run);
    run = undefined;
    return;
  }
  for (const [id, c] of courses) {
    if (!c.mob.isValid || system.currentTick > c.until) {
      courses.delete(id);
      continue;
    }
    c.v = lerp(c.v, c.want, 0.25);
    glide(c.mob, c.v);
  }
}

/** Zieht Kreise um sein Ziel: `radius` Blöcke entfernt, `height` über dessen Füßen. Ist der Weg versperrt, dreht es um. */
export function circle(f, foe, { radius, height, speed, turn = 25 }) {
  const { mob, dimension } = f, at = mob.location, to = foe.location;
  f.data.side ??= chance(0.5) ? 1 : -1;
  const a = Math.atan2(at.z - to.z, at.x - to.x) + f.data.side * turn * Math.PI / 180;
  let goal = { x: to.x + Math.cos(a) * radius, y: to.y + height, z: to.z + Math.sin(a) * radius };
  if (!clear(dimension, { ...at, y: at.y + 0.5 }, { ...goal, y: goal.y + 0.5 })) {
    f.data.side = -f.data.side;
    goal = { ...to, y: to.y + height };
  }
  const way = norm(sub(goal, at)), pace = Math.min(speed, dist(at, goal) * 0.25);
  drift(mob, { x: way.x * pace, y: way.y * pace, z: way.z * pace });
  mob.setRotation({ x: 0, y: yawTo(at, to) });
}

// ------------------------------------------------------------------------------------------- Berühren
/** Berühren sich zwei Leiber (mit `gap` Blöcken Luft)? */
export function touching(mob, victim, gap = 0.35) {
  const a = mob.location, b = victim.location, wide = halfWidth(mob) + halfWidth(victim) + gap;
  return Math.abs(a.x - b.x) < wide && Math.abs(a.z - b.z) < wide && a.y < b.y + height(victim) + gap && b.y < a.y + height(mob) + gap;
}
/**
 * Ablauf eines Satzes auf das Ziel zu (für `act`): `speed(d)` Blöcke je Tick waagerecht, `up` Absprung (steht das Ziel höher, etwas mehr), `ticks`
 * lang reißt ihn eine Berührung ins Ziel, dann läuft `hit(f, opfer)`.
 */
export const leapAt = ({ speed, up, ticks = 20, gap = 0.35, start, hit }) => (f, t) => {
  const { mob, target } = f;
  if (!target?.isValid) return false;
  if (t === 0) {
    const at = mob.location, to = target.location;
    f.yaw = yawTo(at, to);
    f.leapTo(speed(Math.hypot(to.x - at.x, to.z - at.z)), up + Math.max(0, to.y - at.y) * 0.08);
    start?.(f);
  }
  if (!hit || t > ticks || t > 4 && mob.isOnGround) return false;
  if (!touching(mob, target, gap)) return true;
  hit(f, target);
  return false;
};
