// Wo der Boden ist, wer wen sieht, und Rechnen mit Winkeln.
import { clamp, facing } from "../../core/vec.js";

const DOWN = { x: 0, y: -1, z: 0 };
const SOLID = { includePassableBlocks: false, includeLiquidBlocks: false };
export const RAD = Math.PI / 180;

/**
 * Der getroffene Punkt eines Strahls (`getBlockFromRay`). Gemessen: Auf der fernen Seite eines vollen Blocks (oben, Osten, Süden) meldet das Spiel 0 statt 1.
 */
export function hitPoint(hit) {
  const { block, face, faceLocation: f } = hit, far = (side, v) => (face === side && v < 1e-6 ? 1 : v);
  return { x: block.x + far("East", f.x), y: block.y + far("Up", f.y), z: block.z + far("South", f.z) };
}

/** Höhe der obersten festen Fläche unter einem Punkt (von `up` Blöcken darüber gesucht, höchstens `depth` darunter) oder undefined. */
export function groundY(dimension, at, up = 3, depth = 24) {
  let top = at.y + up;
  try {
    for (let i = 0; i < 8; i++) {
      const hit = dimension.getBlockFromRay({ x: at.x, y: top, z: at.z }, DOWN, { ...SOLID, maxDistance: up + depth });
      if (!hit) return undefined;
      if (hit.block.y + 1 <= top) return hitPoint(hit).y;
      top = hit.block.y + 1.05;                       // der Startpunkt steckte im Fels: darüber weitersuchen
    }
  } catch {
    // nicht geladen
  }
  return undefined;
}

/** Der Punkt auf dem Boden; gibt es dort keinen, bleibt die Höhe von `at` (oder `fallback`). */
export const onGround = (dimension, at, up, depth, fallback = at.y) => ({ x: at.x, y: groundY(dimension, at, up, depth) ?? fallback, z: at.z });

/**
 * Wie weit ein Strahl kommt, bis ihn ein fester Block aufhält (höchstens `range`); `undefined`, wenn der Weg frei ist. `dir`: Länge 1.
 * Gemessen: `maxDistance` zählt die Blöcke, durch die der Strahl geht (dx + dy + dz), nicht seine Länge – schräg endet er sonst viel zu früh.
 */
export function wallAt(dimension, from, dir, range) {
  try {
    const hit = dimension.getBlockFromRay(from, dir, { ...SOLID, maxDistance: Math.ceil(range * (Math.abs(dir.x) + Math.abs(dir.y) + Math.abs(dir.z))) + 2 });
    if (!hit) return undefined;
    const p = hitPoint(hit), far = Math.hypot(p.x - from.x, p.y - from.y, p.z - from.z);
    return far < range ? far : undefined;
  } catch {
    return undefined;                                     // nicht geladen
  }
}

/** Ist die Strecke frei von festen Blöcken? */
export function clear(dimension, from, to) {
  const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  const length = Math.hypot(d.x, d.y, d.z);
  if (length < 0.05) return true;
  return wallAt(dimension, from, { x: d.x / length, y: d.y / length, z: d.z / length }, length - 0.02) === undefined;
}

export const wrap = angle => ((angle + 180) % 360 + 360) % 360 - 180;
/** Nähert einen Winkel (Grad) höchstens um `step` an. */
export const turn = (from, to, step) => wrap(from + clamp(wrap(to - from), -step, step));
export const approach = (from, to, step) => from + clamp(to - from, -step, step);
export const yawOf = d => Math.atan2(-d.x, d.z) / RAD;
export const flatLength = d => Math.hypot(d.x, d.z);
/** Waagerechte Richtung von a nach b (Länge 1); liegen sie übereinander, `otherwise`. */
export function toward(a, b, otherwise = { x: 1, y: 0, z: 0 }) {
  const x = b.x - a.x, z = b.z - a.z, l = Math.hypot(x, z);
  return l < 1e-3 ? otherwise : { x: x / l, y: 0, z: z / l };
}
export const unit = (d, otherwise = { x: 0, y: 0, z: 1 }) => {
  const l = Math.hypot(d.x, d.y, d.z);
  return l < 1e-5 ? otherwise : { x: d.x / l, y: d.y / l, z: d.z / l };
};
/** Dreht eine Richtung um die senkrechte Achse (Bogenmaß). */
export const spin = (d, a) => ({ x: d.x * Math.cos(a) - d.z * Math.sin(a), y: d.y, z: d.x * Math.sin(a) + d.z * Math.cos(a) });
/** Punkt am Körper: x links, y oben, z vorn – bei Blickrichtung `yaw` (Grad). */
export function bodyPoint(at, yaw, x, y, z) {
  const s = Math.sin(yaw * RAD), c = Math.cos(yaw * RAD);
  return { x: at.x + x * c - z * s, y: at.y + y, z: at.z + x * s + z * c };
}
export const forward = yaw => facing(yaw);
/** Abstand eines Punkts von der Strecke a–b. */
export function segmentDistance(p, a, b) {
  const x = b.x - a.x, y = b.y - a.y, z = b.z - a.z, l = x * x + y * y + z * z;
  const t = l < 1e-6 ? 0 : clamp(((p.x - a.x) * x + (p.y - a.y) * y + (p.z - a.z) * z) / l, 0, 1);
  return Math.hypot(p.x - a.x - x * t, p.y - a.y - y * t, p.z - a.z - z * t);
}
/** Liegt ein Punkt in einem Raum ({ min, max })? Etwas Spiel nach oben und unten: Wer springt oder auf einer Stufe steht, zählt mit. */
export const inBox = ({ min, max }, p) => p.x >= min.x && p.x <= max.x && p.z >= min.z && p.z <= max.z && p.y >= min.y - 2 && p.y <= max.y + 1;
/** Holt einen Punkt in den Raum zurück, `edge` Blöcke von der Wand. */
export const clampBox = ({ min, max }, p, edge = 0) => ({ x: clamp(p.x, min.x + edge, max.x - edge), y: p.y, z: clamp(p.z, min.z + edge, max.z - edge) });
/** Weicher Übergang 0..1. */
export const smooth = x => {
  const t = clamp(x, 0, 1);
  return t * t * (3 - 2 * t);
};
