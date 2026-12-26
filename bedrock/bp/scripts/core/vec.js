// Rechnen mit Orten und Richtungen ({ x, y, z }).
export const vec = (x, y, z) => ({ x, y, z });
export const add = (a, b) => ({ x: a.x + b.x, y: a.y + b.y, z: a.z + b.z });
export const sub = (a, b) => ({ x: a.x - b.x, y: a.y - b.y, z: a.z - b.z });
export const mul = (a, s) => ({ x: a.x * s, y: a.y * s, z: a.z * s });
export const dot = (a, b) => a.x * b.x + a.y * b.y + a.z * b.z;
export const cross = (a, b) => ({ x: a.y * b.z - a.z * b.y, y: a.z * b.x - a.x * b.z, z: a.x * b.y - a.y * b.x });
export const len = a => Math.hypot(a.x, a.y, a.z);
export const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
export const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
export const norm = a => {
  const l = len(a);
  return l < 1e-6 ? { x: 0, y: 0, z: 0 } : { x: a.x / l, y: a.y / l, z: a.z / l };
};
export const lerp = (a, b, f) => ({ x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f, z: a.z + (b.z - a.z) * f });
export const floor = a => ({ x: Math.floor(a.x), y: Math.floor(a.y), z: Math.floor(a.z) });
export const center = a => ({ x: Math.floor(a.x) + 0.5, y: Math.floor(a.y), z: Math.floor(a.z) + 0.5 });
export const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;
export const key = a => `${Math.floor(a.x)},${Math.floor(a.y)},${Math.floor(a.z)}`;
/** Richtung zu einem Drehwinkel (Grad, wie ihn das Spiel benutzt). */
export const facing = yaw => ({ x: -Math.sin(yaw * Math.PI / 180), y: 0, z: Math.cos(yaw * Math.PI / 180) });
export const yawTo = (from, to) => Math.atan2(from.x - to.x, to.z - from.z) * 180 / Math.PI;
export const clamp = (v, min, max) => Math.max(min, Math.min(max, v));
export const rand = (min, max) => min + Math.random() * (max - min);
export const randInt = (min, max) => Math.floor(min + Math.random() * (max - min + 1));
export const chance = p => Math.random() < p;
export const pick = array => array[Math.floor(Math.random() * array.length)];
