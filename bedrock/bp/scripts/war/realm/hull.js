// Reine Geometrie des abgesteckten Landes: Die Grenzsteine einer Siedlung spannen ihr Land auf (die konvexe Hülle, ab drei Steinen).
export const MIN_STONES = 3, MAX_STONES = 16, MORGEN = 2500;
const cross = (o, a, b) => (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
/** Aus Steinen [[x, y, z] …] die Ecken [[x, z] …] gegen den Uhrzeigersinn; undefined, wenn es noch kein Land ist. */
export function hullOf(stones) {
  if (stones.length < MIN_STONES) return undefined;
  const points = stones.map(([x, , z]) => [x + 0.5, z + 0.5]).sort((a, b) => a[0] - b[0] || a[1] - b[1]), half = list => {
    const out = [];
    for (const p of list) {
      while (out.length >= 2 && cross(out[out.length - 2], out[out.length - 1], p) <= 0) out.pop();
      out.push(p);
    }
    return out.slice(0, -1);
  };
  const hull = [...half(points), ...half([...points].reverse())];
  return hull.length < 3 ? undefined : hull;
}
export const inHull = (hull, x, z) => hull.every((a, i) => cross(a, hull[(i + 1) % hull.length], [x, z]) >= -1e-9);
export const area = hull => Math.abs(hull.reduce((sum, a, i) => {
  const b = hull[(i + 1) % hull.length];
  return sum + a[0] * b[1] - b[0] * a[1];
}, 0)) / 2;
/** Wie weit die Steine vom Stadtbanner stehen dürfen, nach der Stufe der Siedlung. */
export const reachOf = tier => [80, 112, 144, 176, 208][Math.max(0, Math.min(4, tier))];
