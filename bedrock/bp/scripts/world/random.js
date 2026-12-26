// Zufall, der nur am Startwert der Welt hängt: Dieselbe Stelle würfelt immer dasselbe, egal, wer sie wann zuerst betritt.
import { world } from "@minecraft/server";

let base;
const seed = () => (base ??= [...String(world.seed)].reduce((h, c) => Math.imul(h ^ c.charCodeAt(0), 0x01000193) >>> 0, 0x811c9dc5));

/** Mischt Zahlen mit dem Startwert der Welt zu einer Zahl von 0 bis 2³²−1. */
export function mix(...values) {
  let h = seed();
  for (const v of values) {
    h = Math.imul(h ^ (v | 0), 0x9e3779b1);
    h ^= h >>> 15;
    h = Math.imul(h, 0x85ebca77);
    h ^= h >>> 13;
  }
  return h >>> 0;
}

/** Ein Würfel für eine Stelle: `const dice = new Dice(3, cellX, cellZ)`, dann `dice.next()`, `dice.int(6)`, `dice.pick(list)`. */
export class Dice {
  constructor(...values) {
    this.state = mix(...values);
  }

  /** 0 bis (ausschließlich) 1 */
  next() {
    this.state = (this.state + 0x6d2b79f5) | 0;
    let t = Math.imul(this.state ^ (this.state >>> 15), 1 | this.state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  }

  /** 0 bis n − 1 */
  int(n) {
    return Math.floor(this.next() * n);
  }

  /** von low bis high, beide eingeschlossen */
  range(low, high) {
    return low + this.int(high - low + 1);
  }

  pick(list) {
    return list[this.int(list.length)];
  }

  /** Eine Reihenfolge nach Losen: [Art, Gewicht, Art, Gewicht …] -> [Art, Art …]; schwere kommen öfter nach vorn. */
  order(lots) {
    const out = [];
    for (let i = 0; i < lots.length; i += 2) out.push([lots[i], -Math.log(1 - this.next()) / lots[i + 1]]);
    return out.sort((a, b) => a[1] - b[1]).map(e => e[0]);
  }
}

const MASK = (1n << 48n) - 1n, FACTOR = 0x5DEECE66Dn;
/** Eine ganze Zahl, wie Java sie in 64 Bit behält */
export const signed = v => BigInt.asIntN(64, v);
/** Javas Zufallszahlen (java.util.Random): Der Weltgenerator würfelt damit, und wo etwas genau so liegen soll wie in der Java-Mod, das Script auch */
export class JavaRandom {
  constructor(seed) {
    this.seed = (seed ^ FACTOR) & MASK;                                    // (es zählen nur die unteren 48 Bit, auch bei einem Samen unter null: tests/grosse_zahlen.js)
  }
  next(bits) {
    this.seed = (this.seed * FACTOR + 0xBn) & MASK;
    return Number(BigInt.asIntN(32, this.seed >> BigInt(48 - bits)));
  }
  int(n) {
    if ((n & (n - 1)) === 0) return Number((BigInt(n) * BigInt(this.next(31))) >> 31n);
    for (;;) {
      const u = this.next(31), r = u % n;
      if (u - r + (n - 1) < 2 ** 31) return r;
    }
  }
  long() {
    return signed((BigInt(this.next(32)) << 32n) + BigInt(this.next(32)));
  }
  double() {
    return (this.next(26) * 2 ** 27 + this.next(27)) / 2 ** 53;
  }
}
let whole;
/** Der Startwert der Welt */
export const worldSeed = () => (whole ??= BigInt(world.seed));
