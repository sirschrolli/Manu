// Fliegen aus eigenem Antrieb: Jeder Tick lenkt die Geschwindigkeit sanft auf ein Ziel – in Bögen, mit begrenzter Wende, vor dem Ziel langsamer,
// an Wänden hinauf. Das Spiel selbst kann große Wesen in der Luft nicht führen (es sucht Wege, wo Bögen gefragt sind).
import { clamp, facing, flat, len, sub, yawTo } from "../core/vec.js";
import { report } from "../core/time.js";

const wrap = a => ((a + 540) % 360 + 360) % 360 - 180;
const NOTHING = { x: 0, y: 0, z: 0 };

/** Höhe des Bodens (oder Wassers) unter einer Stelle; sucht von knapp darüber hinab, damit auch Höhlen und Dächer stimmen. */
export function groundAt(dimension, { x, y, z }) {
  const { min, max } = dimension.heightRange;
  try {
    const from = { x: Math.floor(x), y: Math.floor(clamp(y + 2, min + 1, max - 1)), z: Math.floor(z) };
    const here = dimension.getBlock(from);
    if (here && !here.isAir) {
      const top = dimension.getTopmostBlock({ x: from.x, z: from.z });
      return top ? top.y + 1 : y;
    }
    const below = dimension.getBlockBelow(from, { includeLiquidBlocks: true, includePassableBlocks: false, maxDistance: 200 });
    return below ? below.y + 1 : min;
  } catch {
    return y;                                                                // nicht geladen
  }
}

/**
 * Ein Tick Flug. `mind` ist ein Merkzettel des Aufrufers (v, yaw, at …). `speed` in Blöcken je Tick.
 * `turn`: Grad je Tick; `ease`: wie rasch die Geschwindigkeit folgt; `slow`: ab dieser Entfernung wird er langsamer; `direct`: ab dieser
 * Entfernung geradewegs hin statt der Nase nach; `look`: wohin er dabei schaut.
 */
export function steer(entity, mind, target, speed, { turn = 8, ease = 0.14, slow = 6, lowest = 0.18, direct = 2.5, look } = {}) {
  const at = entity.location, to = sub(target, at), far = len(to), level = flat(target, at);
  mind.v ??= entity.getVelocity();
  mind.yaw ??= entity.getRotation().y;
  // Hängt er fest? Dann stimmt, was er wirklich geflogen ist, und es geht hinauf
  if (mind.last) {
    const went = sub(at, mind.last), meant = Math.hypot(mind.v.x, mind.v.z);
    if (meant > 0.12 && Math.hypot(went.x, went.z) < meant * 0.35) {
      mind.v = { x: went.x, y: mind.v.y, z: went.z };
      mind.blocked = Math.min((mind.blocked ?? 0) + 1, 60);
    } else if (mind.blocked) mind.blocked--;
  }
  mind.last = at;
  if (level > 0.6 || look) mind.yaw = wrap(mind.yaw + clamp(wrap(yawTo(at, look ?? target) - mind.yaw), -turn, turn));
  const pace = speed * clamp(far / slow, lowest, 1), ahead = facing(mind.yaw);
  const off = level > 0.6 ? Math.abs(wrap(yawTo(at, target) - mind.yaw)) : 0;
  // nah am Ziel geradewegs hin, sonst der Nase nach – so entstehen Bögen statt Haken
  const near = level < direct || off < 12;
  const share = far > 1e-3 ? level / far : 0;
  const flatPace = pace * share * (off > 100 ? 0.55 : 1);
  const heading = near && level > 1e-3 ? { x: to.x / level, z: to.z / level } : ahead;
  const wanted = { x: heading.x * flatPace, y: far > 1e-3 ? to.y / far * pace : 0, z: heading.z * flatPace };
  if (mind.blocked > 4) wanted.y = Math.max(wanted.y, speed * 0.7);
  const v = { x: mind.v.x + (wanted.x - mind.v.x) * ease, y: mind.v.y + (wanted.y - mind.v.y) * ease, z: mind.v.z + (wanted.z - mind.v.z) * ease };
  push(entity, mind, v);
  entity.setRotation({ x: clamp(-Math.atan2(v.y, Math.hypot(v.x, v.z) + 0.05) * 180 / Math.PI, -40, 40), y: mind.yaw });
  return far;
}

/** Gleitet ohne Ziel: bremst sanft und sinkt. */
export function settle(entity, mind, sink = 0.35) {
  mind.v ??= entity.getVelocity();
  mind.yaw ??= entity.getRotation().y;
  const v = { x: mind.v.x * 0.86, y: Math.max(mind.v.y - 0.03, -sink), z: mind.v.z * 0.86 };
  mind.last = undefined;
  push(entity, mind, v);
  entity.setRotation({ x: 0, y: mind.yaw });
}

function push(entity, mind, v) {
  try {
    const now = entity.getVelocity() ?? NOTHING;
    entity.applyImpulse({ x: v.x - now.x, y: v.y - now.y, z: v.z - now.z });
    mind.v = v;
  } catch (error) {
    report("Flug", error);
  }
}

/**
 * Rechnet `fn` nur jedes `times`-te Mal neu und merkt sich dazwischen das Ergebnis (je Merkzettel und Name). Jede Frage ans Spiel kostet, und auf
 * einem Handy vier- bis fünfmal so viel wie auf einem Server – was sich von Tick zu Tick kaum ändert, fragen wir seltener.
 */
export function seldom(mind, name, times, fn) {
  const cache = (mind.seldom ??= {}), old = cache[name];
  if (old && --old.left > 0) return old.value;
  const value = fn();
  cache[name] = { value, left: times };
  return value;
}
/** Höhe über dem Boden: hoch oben nur ab und zu gemessen, kurz vor dem Aufsetzen jedes Mal. */
export function altitude(entity, mind, at = entity.location) {
  const cache = (mind.seldom ??= {}), old = cache.floor;
  if (old && --old.left > 0) return at.y - old.value;
  const value = groundAt(entity.dimension, at), high = at.y - value;
  cache.floor = { value, left: high > 12 ? 8 : high > 4 ? 3 : 1 };
  return high;
}
/** Steht er auf festem Boden (oder dicht darüber)? Das Spiel weiß es bei Wesen ohne Schwerkraft nicht. */
export function onFloor(entity, gap = 0.25, mind = {}) {
  if (altitude(entity, mind) < gap) return entity.getVelocity().y <= 0.05;
  return entity.isOnGround;
}

/** Vergisst Schwung und Richtung (nach Versetzen oder Landen). */
export function forgetFlight(mind) {
  mind.v = mind.yaw = mind.last = mind.seldom = undefined;
  mind.blocked = 0;
}
export { wrap };
