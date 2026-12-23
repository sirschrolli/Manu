// Ballistik der Belagerungswaffen: Wurfweite für ein Ziel finden, Flugbahn vorausrechnen – genau so, wie das Spiel das Geschoss bewegt (erst Schwerkraft, dann
// Luftwiderstand, dann ein Schritt). Reine Rechnung (Java: siege/SiegeAim), nur `trace` sieht in die Welt.
import { DRAG, GRAVITY } from "./types.js";

const MOST = 400, RAD = Math.PI / 180;
export const forward = yaw => ({ x: -Math.sin(yaw * RAD), z: Math.cos(yaw * RAD) });
/** Der nächste Schritt eines Geschosses: neue Geschwindigkeit. */
export const slow = v => ({ x: v.x * DRAG, y: (v.y - GRAVITY) * DRAG, z: v.z * DRAG });

/** Waagerechte Weite eines Wurfs mit Tempo `v`, bis er wieder auf Höhe `dy` fällt. */
export function reach(type, v, dy = 0) {
  let vx = Math.cos(type.angle * RAD) * v, vy = Math.sin(type.angle * RAD) * v, x = 0, y = 0;
  for (let i = 0; i < MOST; i++) {
    vy = (vy - GRAVITY) * DRAG;
    vx *= DRAG;
    const nx = x + vx, ny = y + vy;
    if (vy < 0 && ny <= dy) return x + vx * (y - dy) / Math.max(1e-6, y - ny);
    x = nx;
    y = ny;
  }
  return x;
}
/** Wie weit ein Wurf mit diesem Tempo auf ebenem Boden reicht (für die Anzeige). */
export const range = (type, v) => reach(type, v, 0);
/** Das Tempo, mit dem ein Wurf von `from` bei `target` landet (begrenzt auf das, was die Waffe kann). */
export function solve(type, from, target) {
  const far = Math.hypot(target.x - from.x, target.z - from.z), dy = target.y - from.y;
  let lo = type.min, hi = type.max;
  if (reach(type, hi, dy) < far) return hi;
  if (reach(type, lo, dy) > far) return lo;
  for (let i = 0; i < 16; i++) {
    const mid = (lo + hi) / 2;
    if (reach(type, mid, dy) < far) lo = mid;
    else hi = mid;
  }
  return (lo + hi) / 2;
}
/** Abschussgeschwindigkeit: Wurfwaffen mit Tempo `power` im festen Winkel, die Balliste mit Neigung `pitch` (Grad, nach oben positiv). */
export function velocity(type, yaw, { power = type.max, pitch = 0 }) {
  const { x, z } = forward(yaw), up = (type.lobs ? type.angle : pitch) * RAD, v = type.lobs ? Math.max(type.min, Math.min(type.max, power)) : type.max;
  return { x: x * Math.cos(up) * v, y: Math.sin(up) * v, z: z * Math.cos(up) * v };
}
/** Die Bahn: [{ x, y, z, v }] je Tick, ohne auf Hindernisse zu achten. */
export function path(from, v, most = MOST, low = -80) {
  const out = [];
  let p = from;
  for (let i = 0; i < most && p.y > low; i++) {
    v = slow(v);
    p = { x: p.x + v.x, y: p.y + v.y, z: p.z + v.z };
    out.push({ ...p, v });
  }
  return out;
}
/** Trifft die Strecke etwas Festes? { at, block, face } oder nichts; "away", wenn die Gegend nicht geladen ist. */
export function strikes(dimension, a, b) {
  const d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, far = Math.hypot(d.x, d.y, d.z);
  if (far < 1e-6) return undefined;
  try {
    if (!dimension.isChunkLoaded(a) || !dimension.isChunkLoaded(b)) return "away";
    const hit = dimension.getBlockFromRay(a, { x: d.x / far, y: d.y / far, z: d.z / far }, { maxDistance: far, includePassableBlocks: false, includeLiquidBlocks: false });
    if (!hit) return undefined;
    const { location: q } = hit.block, f = hit.faceLocation;
    return { at: { x: q.x + f.x, y: q.y + f.y, z: q.z + f.z }, block: hit.block, face: hit.face };
  } catch {
    return "away";
  }
}
/** Wo schlägt ein Schuss ein? Sieht nur jeden `step`-ten Tick nach. { at, ticks, points } – `at` fehlt, wenn er im Unbekannten verschwindet. */
export function trace(dimension, from, v, step = 6) {
  const points = path(from, v, MOST, dimension.heightRange?.min ?? -64);
  let a = from;
  for (let i = step - 1; i < points.length + step; i += step) {
    const b = points[Math.min(i, points.length - 1)], hit = strikes(dimension, a, b);
    if (hit && hit !== "away") return { at: hit.at, block: hit.block, ticks: Math.min(i, points.length - 1) + 1, points: points.slice(0, i) };
    if (i >= points.length - 1) break;
    a = b;
  }
  return { points };
}
