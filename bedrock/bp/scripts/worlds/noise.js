// Rauschen für das Gelände der eigenen Welten: dieselben Oktaven und Stärken wie in Java (NormalNoise), nur einmal statt doppelt gerechnet – auf
// einem Handy zählt jede Rechnung. Jede Welt fragt nur alle vier Blöcke und rechnet dazwischen geradlinig (field.js).
import { mix } from "../world/random.js";

// Richtungen der Gitterpunkte: acht in der Ebene, zwölf im Raum
const FLAT = [1, 0, -1, 0, 0, 1, 0, -1, 0.7071, 0.7071, -0.7071, 0.7071, 0.7071, -0.7071, -0.7071, -0.7071];
const DEEP = [1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1, 0, 1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, -1, 0, 1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1];

/** Eine Schicht: ein durchmischtes Verzeichnis und ein Versatz. */
class Layer {
  constructor(...salt) {
    let state = mix(...salt);
    const next = () => {
      state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
      return state / 4294967296;
    };
    this.x = next() * 256;
    this.y = next() * 256;
    this.z = next() * 256;
    const p = new Uint8Array(512);
    for (let i = 0; i < 256; i++) p[i] = i;
    for (let i = 255; i > 0; i--) {
      const j = Math.floor(next() * (i + 1)), t = p[i];
      p[i] = p[j];
      p[j] = t;
    }
    p.copyWithin(256, 0, 256);
    this.p = p;
  }

  flat(x, z) {
    x += this.x;
    z += this.z;
    const xi = Math.floor(x), zi = Math.floor(z), p = this.p;
    x -= xi;
    z -= zi;
    const a = p[xi & 255] + (zi & 255), b = p[(xi + 1) & 255] + (zi & 255);
    const g00 = (p[a] & 7) << 1, g01 = (p[a + 1] & 7) << 1, g10 = (p[b] & 7) << 1, g11 = (p[b + 1] & 7) << 1;
    const u = x * x * x * (x * (x * 6 - 15) + 10), v = z * z * z * (z * (z * 6 - 15) + 10);
    const n00 = FLAT[g00] * x + FLAT[g00 + 1] * z, n10 = FLAT[g10] * (x - 1) + FLAT[g10 + 1] * z;
    const n01 = FLAT[g01] * x + FLAT[g01 + 1] * (z - 1), n11 = FLAT[g11] * (x - 1) + FLAT[g11 + 1] * (z - 1);
    const n0 = n00 + u * (n10 - n00), n1 = n01 + u * (n11 - n01);
    return n0 + v * (n1 - n0);
  }

  deep(x, y, z) {
    x += this.x;
    y += this.y;
    z += this.z;
    const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), p = this.p;
    x -= xi;
    y -= yi;
    z -= zi;
    const u = x * x * x * (x * (x * 6 - 15) + 10), v = y * y * y * (y * (y * 6 - 15) + 10), w = z * z * z * (z * (z * 6 - 15) + 10);
    const X = xi & 255, Y = yi & 255, Z = zi & 255;
    const a = p[X] + Y, b = p[X + 1] + Y, aa = p[a] + Z, ab = p[(a + 1) & 511] + Z, ba = p[b] + Z, bb = p[(b + 1) & 511] + Z;
    const g = (i, dx, dy, dz) => {
      const k = (p[i & 511] % 12) * 3;
      return DEEP[k] * dx + DEEP[k + 1] * dy + DEEP[k + 2] * dz;
    };
    const lerp = (t, m, n) => m + t * (n - m);
    return lerp(w, lerp(v, lerp(u, g(aa, x, y, z), g(ba, x - 1, y, z)), lerp(u, g(ab, x, y - 1, z), g(bb, x - 1, y - 1, z))),
      lerp(v, lerp(u, g(aa + 1, x, y, z - 1), g(ba + 1, x - 1, y, z - 1)), lerp(u, g(ab + 1, x, y - 1, z - 1), g(bb + 1, x - 1, y - 1, z - 1))));
  }
}

/** Eichung: Streuung wie bei NormalNoise in Java (mit scripts/…/noise-Probe nachgemessen) */
const FLAT_SCALE = 1.5, DEEP_SCALE = 1.36;

/** `new Noise("fae", 3, -9, [1, 0.8, 0.4])`: erste Oktave 2^-9, Stärken wie in Java. */
export class Noise {
  constructor(name, salt, first, strengths) {
    const n = strengths.length, spread = 0.1 * (1 + 1 / n), whole = (1 / 6 / spread) * (2 ** (n - 1) / (2 ** n - 1));
    const key = [...name].reduce((h, c) => Math.imul(h, 31) + c.charCodeAt(0), 7);
    this.layers = [];
    strengths.forEach((s, i) => {
      if (s) this.layers.push({ layer: new Layer(key, salt, i), size: 2 ** (first + i), force: whole * s * 0.5 ** i });
    });
  }

  at(x, z) {
    let sum = 0;
    for (const { layer, size, force } of this.layers) sum += layer.flat(x * size, z * size) * force;
    return sum * FLAT_SCALE;
  }

  deep(x, y, z) {
    let sum = 0;
    for (const { layer, size, force } of this.layers) sum += layer.deep(x * size, y * size, z * size) * force;
    return sum * DEEP_SCALE;
  }
}

/** Wie clampedMap in Java: zwischen a und b geradlinig von c nach d, außerhalb fest. */
export const ramp = (value, a, b, c, d) => (value <= a ? c : value >= b ? d : c + ((value - a) / (b - a)) * (d - c));
