// Wo der Boden ist, wer wen sieht, und Rechnen mit Winkeln.
import { clamp, facing } from "../../core/vec.js";

export const RAD = Math.PI / 180;
export { clear, groundY, hitPoint, onGround, wallAt } from "../../core/ray.js";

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
/** Ein Fächer von `count` Richtungen um `d`, `degrees` Grad auseinander; ihre Startpunkte liegen `gap` Blöcke auseinander auf einem Bogen durch `from`, sonst träfen Geschosse einander. */
export function fanOut(from, d, count, degrees, gap = 0.75) {
  const step = degrees * RAD, r = count > 1 ? gap / (2 * Math.sin(step / 2)) : 0;
  return Array.from({ length: count }, (_, i) => {
    const dir = spin(d, (i - (count - 1) / 2) * step);
    return { dir, at: { x: from.x + (dir.x - d.x) * r, y: from.y, z: from.z + (dir.z - d.z) * r } };
  });
}
/** Weicher Übergang 0..1. */
export const smooth = x => {
  const t = clamp(x, 0, 1);
  return t * t * (3 - 2 * t);
};
