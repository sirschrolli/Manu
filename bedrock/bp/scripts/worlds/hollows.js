// Die Höhlen unter der Schattenwelt: drei Lagen gewundener Gänge, die sich in Schächten treffen, weite Hallen dazwischen und Säle ganz unten. In Java höhlen sie die Rauschen
// der Oberwelt aus (ShadowTerrain: „Käse-, Spaghetti- und Nudelhöhlen“); im Raum zu rechnen wäre hier viel zu teuer. Darum genügen Rauschen in der
// Ebene: Je Säule ergeben sie eine Handvoll Abschnitte Luft, gerechnet an jedem vierten Block. Alles hängt nur am Startwert der Welt – so passen die Gänge über die
// Grenzen der Chunks zusammen, egal, wann und in welcher Reihenfolge sie entstehen (depths.js).
import { Dice } from "../world/random.js";
import { Noise } from "./noise.js";
import { SIDE } from "./piece.js";

const n = (salt, first, ...strengths) => new Noise("tiefe", salt, first, strengths);
/** Die Gänge folgen den Höhenlinien von `line`: Alle LINES (rund fünfzig Blöcke) verläuft einer */
const LINES = 0.42;
/** Wie weit liegt ein Wert neben der nächsten Linie? */
const beside = v => Math.abs((v + 40 * LINES) % LINES - LINES / 2);
/** Je Lage: `rise` hebt und senkt die Gänge um die Höhe `at`; `wide`: so weit neben der Linie ist noch Luft, `high`: Höhe der Decke in der Mitte */
const WAYS = [
  { line: n(1, -7, 1, 0.6), rise: n(2, -7, 1, 0.4), at: 27, sway: 18, wide: 0.032, high: 3.4 },
  { line: n(3, -7, 1, 0.6), rise: n(4, -7, 1, 0.4), at: -4, sway: 20, wide: 0.034, high: 3.8 },
  { line: n(5, -7, 1, 0.6), rise: n(6, -7, 1, 0.4), at: -37, sway: 16, wide: 0.038, high: 4.2 },
];
/** Hallen: wo `where` über `from` steigt; je weiter darüber, desto höher (bis `high`) */
const HALLS = [
  { where: n(7, -6, 1, 0.5), rise: n(8, -7, 1), at: -16, sway: 34, from: 0.4, high: 19 },
  { where: n(9, -6, 1, 0.5), rise: n(10, -7, 1), at: -50, sway: 3, from: 0.42, high: 15 },
];
/** Unebener Boden, unebene Decke */
const ROUGH = n(11, -4, 1, 0.8);
/** Tiefer reicht keine Höhle: Darunter liegen noch zwei Schichten Fels auf dem Grundgestein. (In Java steht dort unten Lava. Hier flösse sie, bis der nächste Chunk seine Tiefe
 *  hat, ins Nichts, und mitten in eine Halle, in der schon jemand steht.) */
const BOTTOM = -56;

/** Ein Rauschen für einen Chunk: 5 × 5 Stützstellen, dazwischen geradlinig (256 Werte, erst x, dann z) */
function spread(noise, X, Z) {
  const grid = [], out = new Float32Array(256);
  for (let i = 0; i <= 4; i++) for (let j = 0; j <= 4; j++) grid.push(noise.at(X + i * 4, Z + j * 4));
  for (let i = 0; i < 4; i++) {
    for (let j = 0; j < 4; j++) {
      const p = i * 5 + j, a = grid[p], b = grid[p + 1], c = (grid[p + 5] - a) / 4, d = (grid[p + 6] - b) / 4;
      for (let x = 0; x < 4; x++) {
        let at = (i * 4 + x) * 16 + j * 4, value = a + c * x;
        const step = (b + d * x - value) / 4;
        for (let z = 0; z < 4; z++, value += step) out[at++] = value;
      }
    }
  }
  return out;
}

/**
 * Alle Höhlen eines Chunks (X, Z: seine Ecke) unter der Höhe `most`: [Säule 0 … 255, von, bis, …]; einander überlappende Abschnitte kommen mehrfach vor. Gibt nach jedem
 * Rauschen ab.
 */
export function* hollows(X, Z, most) {
  const out = [], rough = spread(ROUGH, X, Z), add = (i, from, to) => {
    from = Math.max(BOTTOM, Math.round(from));
    to = Math.min(most, Math.round(to));
    if (from <= to) out.push(i, from, to);
  };
  yield;
  let above;
  for (const { line, rise, at, sway, wide, high } of WAYS) {
    const l = spread(line, X, Z), here = [];
    for (let i = 0; i < 256; i++) if (beside(l[i]) < wide) here.push(i);
    yield;
    let mid;
    if (here.length) {
      const r = spread(rise, X, Z);
      mid = new Map();
      for (const i of here) {
        const near = 1 - (beside(l[i]) / wide) ** 2, y = at + sway * r[i], h = high * Math.sqrt(near);
        // unten flach, damit man darin gehen kann, oben gewölbt
        add(i, y - Math.min(1, h * 0.5) + rough[i], y + h + rough[i] * 1.5);
        if (near < 0.6) continue;
        // Kreuzen sich zwei Lagen, verbindet sie dort ein Schacht
        const over = above?.get(i);
        if (over !== undefined) add(i, y, over);
        mid.set(i, y);
      }
      yield;
    }
    above = mid;
  }
  for (const { where, rise, at, sway, from, high } of HALLS) {
    const w = spread(where, X, Z);
    if (!w.some(v => v > from)) continue;
    yield;
    const r = spread(rise, X, Z);
    for (let i = 0; i < 256; i++) {
      // (Säulen aus Fels tragen die Decke)
      if (w[i] <= from || rough[i] > 0.55) continue;
      const h = high * Math.sqrt(Math.min(1, (w[i] - from) * 3.2)), y = at + sway * r[i];
      add(i, y - h * 0.3 + rough[i] * 2, y + h * 0.7 + rough[i] * 3);
    }
    yield;
  }
  return out;
}

// ------------------------------------------------------------------------------------------------------------ Eingänge
/** So oft gibt es auf einer Scholle (64 × 64) einen Eingang; so viele Stellen werden dafür angesehen */
const OFTEN = 0.5, TRIES = 80;
/** Halbe Weite des Gangs, der hinabführt */
export const MOUTH = 2.7;
/**
 * Der Eingang einer Scholle (X, Z: ihre Ecke): eine Wendel vom Boden hinab in den obersten Gang. `good(x, z)`: Darf er an dieser Stelle (0 … 63) münden? undefined: keiner.
 * Er hängt nur am Startwert und an der Form des Landes, also findet ihn die Tiefe später an derselben Stelle wieder.
 */
export function mouthOf(X, Z, good) {
  const dice = new Dice(0x40e1, X >> 6, Z >> 6);
  if (dice.next() > OFTEN) return undefined;
  const { line, rise, at, sway, wide } = WAYS[0];
  for (let k = 0; k < TRIES; k++) {
    const x = dice.range(12, SIDE - 13), z = dice.range(12, SIDE - 13), winding = 4 + dice.next() * 2, turn = dice.int(2) ? 1 : -1, phase = dice.next() * 6.28;
    if (beside(line.at(X + x, Z + z)) > wide * 0.5 || !good(x, z)) continue;
    return { x: X + x, z: Z + z, foot: Math.round(at + sway * rise.at(X + x, Z + z)), winding, turn, phase };
  }
  return undefined;
}
/** Wo die Wendel auf dieser Höhe verläuft: [x, z] */
export function windAt({ x, z, foot, winding, turn, phase }, y) {
  const a = phase + (turn * (y - foot)) / 4.4, far = winding * Math.min(1, (y - foot) / 6);
  return [x + Math.cos(a) * far, z + Math.sin(a) * far];
}
/** Alles, was der Eingang zwischen zwei Höhen aushöhlt: ruft `dig(x, z, von, bis)` je Säule */
export function wind(mouth, from, to, dig) {
  const columns = new Map(), reach = Math.ceil(MOUTH);
  for (let y = Math.max(from, mouth.foot); y <= to; y++) {
    const [cx, cz] = windAt(mouth, y), x0 = Math.floor(cx) - reach, z0 = Math.floor(cz) - reach;
    for (let x = x0; x <= x0 + 2 * reach + 1; x++) {
      for (let z = z0; z <= z0 + 2 * reach + 1; z++) {
        const d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
        if (d > MOUTH) continue;
        // (über jedem Tritt vier Blöcke Luft, am Rand drei)
        const key = `${x},${z}`, until = Math.min(to, y + (d < MOUTH - 0.8 ? 3 : 2)), last = columns.get(key)?.at(-1);
        if (last && last[3] >= y - 1) last[3] = Math.max(last[3], until);
        else if (last) columns.get(key).push([x, z, y, until]);
        else columns.set(key, [[x, z, y, until]]);
      }
    }
  }
  for (const list of columns.values()) for (const cut of list) dig(...cut);
}
