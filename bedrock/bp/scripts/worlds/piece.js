// Eine Scholle Gelände: 64 × 64 Blöcke. Gerechnet wird an jedem vierten Block (17 × 17 Stützstellen), dazwischen geradlinig; gesetzt wird Chunk für Chunk
// über eine Schiefertafel (world/slate.js), jeder in einem einzigen Tick. So kostet eine Scholle auf einem Server rund ein Zehntel Sekunde, verteilt auf viele
// kleine Schritte (pace.js), und die Geräte der Spieler müssen jeden 16er-Würfel nur einmal zeichnen.
import { BlockPermutation } from "@minecraft/server";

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

/**
 * Schreibt eine Lage eines Chunks (0 … 15) auf die Tafel: Haut oben, darunter Boden, darunter Fels. `skins[n]` = { top, soil, depth, rock, floor }: `depth`
 * Schichten Boden; `floor`: unterste Schicht (bei festem Land), sonst Fels bis unten; `deep` = [Schichten, Block, Höhe]: So viele Schichten unten sind ein
 * anderer Fels, und alles, was unter dieser Höhe liegt. Was in allen Säulen derselbe Fels ist, kommt als ein Quader.
 */
export function* lay(slate, X, Z, { top, low, skin }, skins, chunk) {
  const cx = (chunk >> 2) * 16, cz = (chunk & 3) * 16, kinds = new Map(), columns = [];
  const look = n => {
    let s = kinds.get(n);
    if (!s) {
      const { top: roof, soil = roof, depth = 3, rock, floor, deep } = skins[n];
      kinds.set(n, (s = { top: slate.number(block(roof)), soil: slate.number(block(soil)), depth, rock: slate.number(block(rock)), floor: floor && slate.number(block(floor)), deep: deep && [deep[0], slate.number(block(deep[1])), deep[2]] }));
    }
    return s;
  };
  /** Der gemeinsame Quader je Fels: [Block, von, bis] */
  const slabs = [[undefined, -999, 999], [undefined, -999, 999]], share = (k, what, from, to) => {
    const slab = slabs[k];
    slab[0] ??= what;
    if (slab[0] !== what) slab[2] = -999;
    slab[1] = Math.max(slab[1], from);
    slab[2] = Math.min(slab[2], to);
  };
  for (let x = cx; x < cx + 16; x++) {
    for (let z = cz; z < cz + 16; z++) {
      const i = x * SIDE + z, t = top[i], b = low[i];
      if (t === NONE) continue;
      const s = look(skin[i]), px = X + x, pz = Z + z, soil = Math.max(b, t - s.depth);
      slate.run(px, pz, t, t, s.top);
      slate.run(px, pz, soil, t - 1, s.soil);
      let from = b, until = b - 1;
      if (s.floor && from < soil) slate.run(px, pz, from, from++, s.floor);
      if (s.deep) {
        until = Math.min(soil, Math.max(b + s.deep[0], s.deep[2])) - 1;
        share(0, s.deep[1], from, until);
      } else share(0, 0, 0, -999);
      const rock = Math.max(from, until + 1);
      share(1, s.rock, rock, soil - 1);
      columns.push(px, pz, from, until, rock, soil - 1, s);
    }
    if ((x & 3) === 3) yield;
  }
  const whole = columns.length === 256 * 7;
  for (const [n, [what, from, to]] of slabs.entries()) {
    const slab = whole && to - from > 1;
    if (slab) slate.slab(X + cx, from, Z + cz, X + cx + 15, to, Z + cz + 15, what);
    for (let k = 0; k < columns.length; k += 7) {
      const [low0, high0] = n ? [columns[k + 4], columns[k + 5]] : [columns[k + 2], columns[k + 3]], name = n ? columns[k + 6].rock : columns[k + 6].deep?.[1];
      if (name === undefined || low0 > high0) continue;
      if (!slab) slate.run(columns[k], columns[k + 1], low0, high0, name);
      else {
        slate.run(columns[k], columns[k + 1], low0, from - 1, name);
        slate.run(columns[k], columns[k + 1], to + 1, high0, name);
      }
    }
    yield;
  }
}
