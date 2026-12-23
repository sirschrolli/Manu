// Eine Scholle Gelände: 64 × 64 Blöcke. Gerechnet wird an jedem vierten Block (17 × 17 Stützstellen), dazwischen geradlinig; gesetzt werden Quader aus
// gleich hohen Säulen. So kostet eine Scholle auf einem Server rund ein Zehntel Sekunde, verteilt auf viele kleine Schritte (pace.js).
import { BlockPermutation, BlockVolume } from "@minecraft/server";

export const SIDE = 64, STEP = 4, N = SIDE / STEP + 1, COLUMNS = SIDE * SIDE;
/** Keine Säule */
export const NONE = -999;

// ------------------------------------------------------------------------------------------------------------ Rechnen
/** Rauschen an den Stützstellen. Weite Wellen werden nur alle `step` Blöcke gefragt (4, 8, 16, 32). */
export function sample(noise, X, Z, step = STEP) {
  const out = new Float32Array(N * N), k = step / STEP, n = SIDE / step + 1;
  const grid = k === 1 ? out : new Float32Array(n * n);
  for (let i = 0; i < n; i++) {
    for (let j = 0; j < n; j++) grid[i * n + j] = noise.at(X + i * step, Z + j * step);
  }
  if (k === 1) return out;
  for (let i = 0; i < N; i++) {
    const a = Math.min(n - 2, Math.floor(i / k)), u = i / k - a;
    for (let j = 0; j < N; j++) {
      const b = Math.min(n - 2, Math.floor(j / k)), v = j / k - b, p = a * n + b;
      const near = grid[p] + (grid[p + 1] - grid[p]) * v, far = grid[p + n] + (grid[p + n + 1] - grid[p + n]) * v;
      out[i * N + j] = near + (far - near) * u;
    }
  }
  return out;
}

/** Mehrere Rauschen nacheinander, nach jedem eine Pause: `const [a, b] = yield* samples(X, Z, [LAKES, 16], [HILLS, 8])`. */
export function* samples(X, Z, ...wanted) {
  const out = [];
  for (const [noise, step] of wanted) {
    out.push(sample(noise, X, Z, step));
    yield;
  }
  return out;
}

/** Alle Säulen in vier Schritten: `yield* each(i => { … })`. */
export function* each(paint) {
  for (let i = 0; i < COLUMNS; i++) {
    paint(i);
    if ((i & 1023) === 1023) yield;
  }
}

/** Stützstellen -> Säulen (64 × 64, erst x, dann z). */
export function columns(grid) {
  const out = new Float32Array(COLUMNS);
  for (let i = 0; i < N - 1; i++) {
    for (let j = 0; j < N - 1; j++) {
      const p = i * N + j, a = grid[p], b = grid[p + 1], c = (grid[p + N] - a) / STEP, d = (grid[p + N + 1] - b) / STEP;
      for (let x = 0; x < STEP; x++) {
        let at = (i * STEP + x) * SIDE + j * STEP, value = a + c * x;
        const step = (b + d * x - value) / STEP;
        for (let z = 0; z < STEP; z++, value += step) out[at++] = value;
      }
    }
  }
  return out;
}

/** Ein Flickenteppich, der sich alle 64 Blöcke nahtlos wiederholt: kleine Flecken (vier bis acht Blöcke) für −1 … 1. */
export const PATCHES = (() => {
  let state = 77;
  const next = () => (state = (Math.imul(state, 1664525) + 1013904223) >>> 0) / 2147483648 - 1;
  const out = new Float32Array(COLUMNS);
  for (const [size, force] of [[8, 1], [4, 0.6]]) {
    const n = SIDE / size, grid = Float32Array.from({ length: n * n }, next);
    for (let x = 0; x < SIDE; x++) {
      const a = Math.floor(x / size), u = x / size - a, su = u * u * (3 - 2 * u);
      for (let z = 0; z < SIDE; z++) {
        const b = Math.floor(z / size), v = z / size - b, sv = v * v * (3 - 2 * v), a1 = (a + 1) % n, b1 = (b + 1) % n;
        const near = grid[a * n + b] + (grid[a * n + b1] - grid[a * n + b]) * sv, far = grid[a1 * n + b] + (grid[a1 * n + b1] - grid[a1 * n + b]) * sv;
        out[x * SIDE + z] += (near + (far - near) * su) * force;
      }
    }
  }
  return out;
})();
/** Ein Los je Säule, 0 … 1 (wiederholt sich alle 64 Blöcke; für Muster, die niemand vergleicht) */
export const LOTS = (() => {
  let state = 4711;
  return Float32Array.from({ length: COLUMNS }, () => (state = (Math.imul(state, 1664525) + 1013904223) >>> 0) / 4294967296);
})();

/** Welche Stützstelle für eine Säule gilt: die nächste, am Rand zweier Gegenden verwürfelt – so wird aus der Grenze kein Sägeblatt. */
export const nearest = i => {
  const x = i >> 6, z = i & 63, r = LOTS[i] * 4, s = (LOTS[(i * 7 + 13) & 4095]) * 4;
  return Math.floor((x + r) / STEP) * N + Math.floor((z + s) / STEP);
};

/** Eine Lage Land: je Säule Oberseite, Unterseite und Haut (Nummer in `skins` der Welt). */
export class Layer {
  constructor() {
    this.top = new Int16Array(COLUMNS).fill(NONE);
    this.low = new Int16Array(COLUMNS);
    this.skin = new Uint8Array(COLUMNS);
  }
}

/** Wie steil eine Säule zu ihren Nachbarn steht (größter Unterschied). */
export function steep(top, i) {
  const x = i >> 6, z = i & 63, h = top[i];
  let most = 0;
  if (x > 0) most = Math.max(most, Math.abs(h - top[i - SIDE]));
  if (x < 63) most = Math.max(most, Math.abs(h - top[i + SIDE]));
  if (z > 0) most = Math.max(most, Math.abs(h - top[i - 1]));
  if (z < 63) most = Math.max(most, Math.abs(h - top[i + 1]));
  return most;
}

/** Setzt die Unterseite festen Landes: je Chunk so tief unter dem tiefsten Punkt, dass nie ein Loch bleibt. */
export function under(layer, depth) {
  const { top, low } = layer;
  for (let cx = 0; cx < SIDE; cx += 16) {
    for (let cz = 0; cz < SIDE; cz += 16) {
      let least = 999;
      for (let x = cx; x < cx + 16; x++) {
        for (let z = cz; z < cz + 16; z++) least = Math.min(least, top[x * SIDE + z]);
      }
      for (let x = cx; x < cx + 16; x++) low.fill(least - depth, x * SIDE + cz, x * SIDE + cz + 16);
    }
  }
}

// ------------------------------------------------------------------------------------------------------------ Setzen
const blocks = new Map();
/** Ein Block nach seiner Kennung (mit Zuständen: „minecraft:basalt|pillar_axis=y“); jeder wird nur einmal aufgelöst. */
export function block(name) {
  let found = blocks.get(name);
  if (!found) {
    const [id, ...states] = name.split("|");
    found = BlockPermutation.resolve(id, Object.fromEntries(states.map(s => s.split("=")).map(([k, v]) => [k, /^-?\d+$/.test(v) ? Number(v) : v === "true" ? true : v === "false" ? false : v])));
    blocks.set(name, found);
  }
  return found;
}

/** Höchstens so viele Blöcke je Schritt: Danach darf der Tick an anderes denken. */
const BITE = 2048;
let bitten = 0;
/** Füllt einen Quader in Bissen. */
export function* put(dimension, x0, y0, z0, x1, y1, z1, what) {
  const area = (x1 - x0 + 1) * (z1 - z0 + 1), high = Math.max(1, Math.floor(BITE / area));
  for (let y = y0; y <= y1; y += high) {
    const top = Math.min(y1, y + high - 1), count = area * (top - y + 1);
    if (count === 1) dimension.setBlockPermutation({ x: x0, y, z: z0 }, what);
    else dimension.fillBlocks(new BlockVolume({ x: x0, y, z: z0 }, { x: x1, y: top, z: z1 }), what);
    // (jeder Aufruf kostet so viel wie acht Blöcke)
    bitten += count + 8;
    if (bitten >= BITE) {
      bitten = 0;
      yield;
    }
  }
}

/** Fasst gleiche Säulen zu Rechtecken zusammen und ruft `paint(x0, z0, x1, z1, i)`. `key(i)`: gleiche Zahl = gleiche Säule, NONE = keine. */
export function* rectangles(key, paint) {
  const keys = new Int32Array(COLUMNS);
  for (let i = 0; i < COLUMNS; i++) keys[i] = key(i);
  yield;
  for (let x = 0; x < SIDE; x++) {
    for (let z = 0; z < SIDE; z++) {
      const i = x * SIDE + z, k = keys[i];
      if (k === NONE) continue;
      let wide = 1;
      while (z + wide < SIDE && wide < 16 && keys[i + wide] === k) wide++;
      let long = 1;
      grow: while (x + long < SIDE && long < 16) {
        for (let w = 0; w < wide; w++) if (keys[i + long * SIDE + w] !== k) break grow;
        long++;
      }
      for (let l = 0; l < long; l++) keys.fill(NONE, i + l * SIDE, i + l * SIDE + wide);
      yield* paint(x, z, x + long - 1, z + wide - 1, i);
      z += wide - 1;
    }
  }
}

/**
 * Setzt eine Lage: Haut oben, darunter Boden, darunter Fels. `skins[n]` = { top, soil, depth, rock, floor }: `depth` Schichten Boden; `floor`:
 * unterste Schicht (bei festem Land), sonst Fels bis unten; `deep` = [Schichten, Block, Höhe]: So viele Schichten unten sind ein anderer Fels, und alles,
 * was unter dieser Höhe liegt.
 */
export function* lay(dimension, X, Z, layer, skins) {
  const { top, low, skin } = layer;
  const resolved = skins.map(s => ({ top: block(s.top), soil: block(s.soil ?? s.top), depth: s.depth ?? 3, rock: block(s.rock), floor: s.floor && block(s.floor), deep: s.deep && [s.deep[0], block(s.deep[1]), s.deep[2]] }));
  yield* rectangles(i => (top[i] === NONE ? NONE : (top[i] + 64) * 65536 + (low[i] + 64) * 64 + skin[i]), function* (x0, z0, x1, z1, i) {
    const s = resolved[skin[i]], t = top[i], b = low[i], put4 = (y0, y1, what) => put(dimension, X + x0, y0, Z + z0, X + x1, y1, Z + z1, what);
    yield* put4(t, t, s.top);
    const soil = Math.max(b, t - s.depth);
    if (soil < t) yield* put4(soil, t - 1, s.soil);
    let from = b;
    if (s.floor && from < soil) yield* put4(from, from++, s.floor);
    if (s.deep) {
      const until = Math.min(soil, Math.max(b + s.deep[0], s.deep[2])) - 1;
      if (until >= from) yield* put4(from, until, s.deep[1]);
      from = Math.max(from, until + 1);
    }
    if (from < soil) yield* put4(from, soil - 1, s.rock);
  });
}
