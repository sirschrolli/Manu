// Aufstellungen: Jeder Soldat bekommt seinen eigenen Posten – dicht um einen Punkt (wie in Java), in Reihen, als Keil oder im Kreis.
import { standable } from "../../core/walk.js";

/** So stehen sie in Reih und Glied: die Schweren vorn, Schützen und Feldscher hinten. */
export const RANKS = { shieldbearer: 0, knight: 0, man_at_arms: 0, spearman: 1, swordsman: 1, captain: 1, lancer: 1, engineer: 2, archer: 2, crossbowman: 2, field_surgeon: 3 };
export const FORMS = ["dense", "line", "wedge", "ring"];

const DENSE = [];
for (let x = -5; x <= 5; x++) for (let z = -5; z <= 5; z++) DENSE.push([x, z]);
DENSE.sort((a, b) => a[0] ** 2 + a[1] ** 2 - b[0] ** 2 - b[1] ** 2 || Math.abs(a[0]) - Math.abs(b[0]));

/** Plätze einer Aufstellung für `n` Leute, von vorn nach hinten: [nach rechts, nach vorn, Blickrichtung (Grad, 0 = nach vorn)]. */
export function layout(form, n) {
  const out = [];
  if (form === "line") {
    const wide = Math.max(4, Math.ceil(Math.sqrt(n * 3)));
    for (let i = 0; i < n; i++) {
      const row = Math.floor(i / wide), inRow = Math.min(wide, n - row * wide);
      out.push([(i % wide - (inRow - 1) / 2) * 1.4, -row * 1.6, 0]);
    }
  } else if (form === "wedge") {
    for (let row = 0; out.length < n; row++) for (let i = 0; i <= row && out.length < n; i++) out.push([(i - row / 2) * 1.6, -row * 1.4, 0]);
  } else if (form === "ring") {
    const r = Math.max(2, n * 1.5 / (Math.PI * 2));
    for (let i = 0; i < n; i++) {
      const a = i / n * Math.PI * 2;
      out.push([Math.sin(a) * r, Math.cos(a) * r, a * 180 / Math.PI]);
    }
  }
  return out;
}

/** Ein Platz zum Stehen in dieser Spalte: zwei Blöcke hinauf, drei hinunter. */
function ground(dimension, x, y, z) {
  for (let dy = 2; dy >= -3; dy--) if (standable(dimension, { x, y: y + dy, z })) return { x: Math.floor(x), y: Math.floor(y) + dy, z: Math.floor(z) };
  return undefined;
}

/**
 * Verteilt `men` (Soldaten) um `center`; `yaw`: wohin sie schauen. Gibt je Soldat { x, y, z, yaw } in derselben Reihenfolge zurück; wer keinen
 * eigenen Platz findet, teilt sich den letzten.
 */
export function arrange(form, dimension, center, yaw, men) {
  const posts = [];
  if (form === "dense" || !FORMS.includes(form)) {
    for (const [dx, dz] of DENSE) {
      if (posts.length >= men.length) break;
      const spot = ground(dimension, center.x + dx, center.y, center.z + dz);
      if (spot) posts.push({ ...spot, yaw: undefined });
    }
    if (!posts.length) posts.push({ ...center, yaw: undefined });
    // die Nächsten bekommen die mittleren Plätze
    const order = men.map((f, i) => [i, Math.hypot(f.entity.location.x - center.x, f.entity.location.z - center.z)]).sort((a, b) => a[1] - b[1]), out = [];
    order.forEach(([i], k) => (out[i] = posts[Math.min(k, posts.length - 1)]));
    return out;
  }
  const a = yaw * Math.PI / 180, fx = -Math.sin(a), fz = Math.cos(a), taken = new Set(), out = [];
  const order = men.map((f, i) => [i, RANKS[f.me.t] ?? 1]).sort((p, q) => p[1] - q[1]);
  layout(form, men.length).forEach(([right, ahead, turn], k) => {
    const x = center.x + 0.5 + fx * ahead - fz * right, z = center.z + 0.5 + fz * ahead + fx * right;
    let spot = ground(dimension, x, center.y, z);
    if (!spot || taken.has(`${spot.x},${spot.z}`)) spot = DENSE.map(([dx, dz]) => ground(dimension, x + dx, center.y, z + dz)).find(s => s && !taken.has(`${s.x},${s.z}`)) ?? center;
    taken.add(`${spot.x},${spot.z}`);
    out[order[k][0]] = { ...spot, yaw: Math.round(yaw + turn) };
  });
  return out;
}
