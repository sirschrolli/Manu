// Die Schranken (Java: tourney/Lists): eine gerade Reihe Turnierschranken auf einer Höhe, zu beiden Seiten je eine Bahn – die Schranke zur Linken. Gerechnet
// wird längs der Schranke (`along`: Blöcke entlang der Achse) und quer zu ihr (`side`: Abstand von ihrer Mitte, die eine Bahn plus, die andere minus). Ihre
// Enden heißen 0 (bei `from`) und 1 (bei `to`): Davor warten die Reiter, dahinter wird um das Ende herum gewendet.
//
//   find(dimension, ort)            die nächste Reihe im Umkreis: { axis: "x" | "z", from, to, across, y } – oder nichts
//   obstruction(dimension, reihe)   der erste Block, der in der Bahn stört (oder wo der Boden fehlt)
import { struck } from "../../core/ray.js";

export const MIN_LENGTH = 16, MAX_LENGTH = 64;
/** So weit liegt die Mitte der Bahn neben der Schranke; so weit vor dem Ende warten die Reiter; so weit dahinter wendet der Ritter. */
export const LANE = 1.6, STAND = 2, TURN = 4.5;
export const TILT = "kingdomsatwar:tilt", BOARD = "kingdomsatwar:tourney_board";
const SEARCH = 4, CLEAR_SIDE = 2, CLEAR_ENDS = 7;

const tilt = (dimension, at, axis) => {
  const block = dimension.getBlock(at);
  return block?.typeId === TILT && (axis === undefined || block.permutation.getState("kaw:axis") === axis);
};
export function find(dimension, near) {
  let best, least = Infinity;
  for (let x = -SEARCH; x <= SEARCH; x++) for (let y = -1; y <= 1; y++) for (let z = -SEARCH; z <= SEARCH; z++) {
    const far = x * x + y * y + z * z, at = { x: near.x + x, y: near.y + y, z: near.z + z };
    if (far < least && tilt(dimension, at)) [best, least] = [at, far];
  }
  if (!best) return undefined;
  const axis = dimension.getBlock(best).permutation.getState("kaw:axis"), step = n => (axis === "x" ? { ...best, x: best.x + n } : { ...best, z: best.z + n });
  let from = 0, to = 0;
  while (from > -MAX_LENGTH && tilt(dimension, step(from - 1), axis)) from--;
  while (to < MAX_LENGTH && tilt(dimension, step(to + 1), axis)) to++;
  const base = axis === "x" ? best.x : best.z;
  return { axis, from: base + from, to: base + to, across: axis === "x" ? best.z : best.x, y: best.y };
}
export const count = l => l.to - l.from + 1;
export const longEnough = l => count(l) >= MIN_LENGTH && count(l) <= MAX_LENGTH;
/** Stehen noch alle Schranken der Reihe? */
export function intact(dimension, l) {
  for (let a = l.from; a <= l.to; a++) if (!tilt(dimension, at(l, a + 0.5), l.axis)) return false;
  return true;
}

// ------------------------------------------------------------------------------------------------ Rechnen
export const along = (l, p) => (l.axis === "x" ? p.x : p.z);
export const side = (l, p) => (l.axis === "x" ? p.z : p.x) - l.across - 0.5;
/** Die Stelle `a` längs und `s` quer, `h` über dem Boden der Bahn. */
export const at = (l, a, s = 0, h = 0) => (l.axis === "x" ? { x: a, y: l.y + h, z: l.across + 0.5 + s } : { x: l.across + 0.5 + s, y: l.y + h, z: a });
export const face = (l, end) => (end ? l.to + 1 : l.from);
/** In welche Richtung es am Ende aus den Schranken hinausgeht. */
export const out = end => (end ? 1 : -1);
export const stand = (l, end) => face(l, end) + out(end) * STAND;
export const turnAt = (l, end) => face(l, end) + out(end) * TURN;
export const center = l => at(l, (l.from + l.to + 1) / 2);
/** Blickrichtung für einen Ritt längs der Schranke (`dir`: +1 oder −1). */
export const yawAlong = (l, dir) => (l.axis === "x" ? -90 * dir : dir > 0 ? 0 : 180);
export const nearerEnd = (l, p) => (Math.abs(along(l, p) - face(l, 0)) <= Math.abs(along(l, p) - face(l, 1)) ? 0 : 1);
/** In welcher Himmelsrichtung ein Ende liegt. */
export const compassOf = (l, end) => (l.axis === "x" ? ["west", "east"] : ["north", "south"])[end];

/** Neben der Schranke und über ihre Enden hinaus muss man drei Blöcke hoch reiten können, daneben braucht es festen Boden. Die Tafel selbst stört nicht. */
export function obstruction(dimension, l) {
  const dir = l.axis === "x" ? { x: 1, y: 0, z: 0 } : { x: 0, y: 0, z: 1 }, first = l.from - CLEAR_ENDS + 0.05, last = l.to + 1 + CLEAR_ENDS;
  const sweep = (from, to, s, h) => {
    for (let a = from; a < to;) {
      const hit = struck(dimension, at(l, a, s, h), dir, to - a)?.block;
      if (!hit) return undefined;
      if (hit.typeId !== BOARD) return hit.location;
      a = along(l, hit.location) + 1.02;
    }
    return undefined;
  };
  for (let s = -CLEAR_SIDE; s <= CLEAR_SIDE; s++) {
    for (const h of [0.3, 1.3, 2.3]) {
      const found = s ? sweep(first, last, s, h) : sweep(first, l.from - 0.02, 0, h) ?? sweep(l.to + 1.02, last, 0, h);
      if (found) return found;
    }
    for (let a = l.from - 2; s && a <= l.to + 2; a++) {
      const place = at(l, a + 0.5, s, 0.4), ground = dimension.getBlockBelow(place, { maxSteps: 2, includePassableBlocks: false, includeLiquidBlocks: false });
      if (ground?.location.y !== l.y - 1) return { x: Math.floor(place.x), y: l.y - 1, z: Math.floor(place.z) };
    }
  }
  return undefined;
}
