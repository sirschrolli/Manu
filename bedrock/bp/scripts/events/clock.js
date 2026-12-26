// Die Uhr der Ereignisse: Tag, Tageszeit und der Zufall, der für jede Welt feststeht. Gerechnet wird genau wie in der Java-Mod – eine Welt mit
// demselben Samen hat dort und hier denselben Himmelskalender.
//
//   clock()          Ticks seit Anfang der Welt nach der wahren Tageszeit (während einer Sonnenfinsternis steht die Uhr der Welt auf Nacht)
//   day(), time()    Tag (ab 0) und Tageszeit (0 = sechs Uhr früh)
//   seed()           der Samen der Welt als ganze Zahl (BigInt)
import { world } from "@minecraft/server";

export const DAY = 24000;

/** Um so viele Ticks geht die Uhr der Welt gerade vor (nur während der Finsternis ungleich null; eclipse.js stellt es ein). */
let ahead = 0;
export const setAhead = ticks => void (ahead = ticks);
export const clockAhead = () => ahead;

export const clock = () => world.getAbsoluteTime() - ahead;
export const day = () => Math.floor(clock() / DAY);
export const time = () => ((clock() % DAY) + DAY) % DAY;
/** Liegt die Tageszeit zwischen `from` und `to`? */
export const between = (from, to, t = time()) => t >= from && t < to;

// ------------------------------------------------------------------------------------------- Der Zufall der Welt, wie in Java gerechnet
/** (nicht `BigInt.asUintN(64, x)`: Im Spiel behält die Zahl dort ihr Vorzeichen – gemessen auf 1.26.71 –, und Sternschnuppen fielen doppelt so oft wie in Java) */
const u64 = x => x & 0xFFFFFFFFFFFFFFFFn;
const s64 = x => BigInt.asIntN(64, x);
/** h ^= h >>> n (ohne Vorzeichen geschoben) */
const fold = (h, n) => s64(h ^ (u64(h) >> n));
/** Java: Math.floorMod */
const mod = (h, n) => Number(((h % n) + n) % n);

let seedValue;
export function seed() {
  if (seedValue === undefined) {
    try {
      seedValue = s64(BigInt(world.seed));
    } catch {
      seedValue = 0n;
    }
  }
  return seedValue;
}

/** Drei Schritte, die eine Zahl gründlich durchmischen: falten, malnehmen, falten. */
const scramble = (h, a, factor, b) => fold(s64(fold(s64(h), a) * factor), b);

const GOLDEN = 0x9E3779B97F4A7C15n, SILVER = 0xC2B2AE3D27D4EB4Fn, MIX = 0xFF51AFD7ED558CCDn, BF58 = 0xBF58476D1CE4E5B9n, BB13 = 0x94D049BB133111EBn;

/** Blutmond: ein Vollmond, im Schnitt jeder dritte, nicht in der ersten Woche. */
export function bloodMoonDay(d, world_ = seed()) {
  if (d < 8 || d % 8 !== 0) return false;
  return mod(scramble(world_ ^ s64(BigInt(d / 8) * GOLDEN), 33n, MIX, 33n), 3n) === 0;
}

/** Sonnenfinsternis: ein Neumondtag, im Schnitt jeder vierte, nicht in den ersten zehn Tagen. */
export function eclipseDay(d, world_ = seed()) {
  if (d < 10 || d % 8 !== 4) return false;
  return mod(scramble(world_ ^ s64(BigInt(Math.floor(d / 8)) * SILVER) ^ 0x5EC1A5En, 31n, BF58, 29n), 4n) === 0;
}

/** Eine Zahl von 0 bis 1 für die Sternschnuppen dieses Tages. */
export function meteorRoll(d, world_ = seed()) {
  return Number(u64(scramble(world_ ^ s64(BigInt(d) * SILVER) ^ 0x5DEECE66Dn, 31n, BB13, 29n)) >> 40n) / (1 << 24);
}

const stir = z => {
  let h = s64(fold(s64(z), 30n) * BF58);
  h = s64(fold(h, 27n) * BB13);
  return fold(h, 31n);
};
/** Hitzetag (nur im Sommer gefragt): etwa jeder vierte. */
export const heatRoll = (d, world_ = seed()) => mod(stir(world_ ^ stir(s64(BigInt(d) * GOLDEN + 0x7A11DF1En))), 4n) === 0;

/** Wann (Tageszeit) der Vulkan mit diesem Krater an diesem Tag ausbricht – oder −1. Im Schnitt jeden fünften Tag, zwischen 7 und 1 Uhr. */
export function eruptionTime(crater, d, world_ = seed()) {
  if (d < 2) return -1;
  const at = ((BigInt(crater.x) & 0x3FFFFFFn) << 38n) | ((BigInt(crater.z) & 0x3FFFFFFn) << 12n) | (BigInt(crater.y) & 0xFFFn);
  const h = scramble(world_ ^ s64(s64(at) * GOLDEN) ^ s64(BigInt(d) * SILVER), 33n, MIX, 33n);
  if (mod(h, 5n) !== 0) return -1;
  return 1000 + mod(s64(u64(h) >> 8n), 18000n);
}

/** Aus welcher Richtung der Wind an diesem Tag bläst (Bogenmaß; 0 = nach Osten, π/2 = nach Süden). */
function dayAngle(d) {
  let h = s64((BigInt(d) + 0x5A1Dn) * GOLDEN);
  h = scramble(h, 29n, BF58, 32n);
  return (Number(u64(h) >> 11n) / 2 ** 53) * Math.PI * 2;
}
const angles = new Map();
const angleOf = d => {
  if (!angles.has(d)) {
    if (angles.size > 8) angles.clear();
    angles.set(d, dayAngle(d));
  }
  return angles.get(d);
};
/** Wohin der Wind gerade bläst: jeden Tag aus einer anderen Richtung, über den Tag sanft gedreht. */
export function wind(at = clock()) {
  const t = at / DAY, d = Math.floor(t);
  let f = t - d;
  f = f * f * (3 - 2 * f);
  const a = angleOf(d), turn = Math.atan2(Math.sin(angleOf(d + 1) - a), Math.cos(angleOf(d + 1) - a));
  return a + turn * f;
}

/** Der Zufallsgenerator von Java (java.util.Random), damit Mischungen wie dort ausfallen. */
export class JavaRandom {
  constructor(start) {
    this.state = (BigInt(start) ^ 0x5DEECE66Dn) & ((1n << 48n) - 1n);
  }
  next(bits) {
    this.state = (this.state * 0x5DEECE66Dn + 0xBn) & ((1n << 48n) - 1n);
    return Number(BigInt.asIntN(32, this.state >> BigInt(48 - bits)));
  }
  float() {
    return this.next(24) / (1 << 24);
  }
  int(bound) {
    if ((bound & (bound - 1)) === 0) return Number((BigInt(bound) * BigInt(this.next(31))) >> 31n);
    let u, r;
    do {
      u = this.next(31);
      r = u % bound;
    } while (((u - r + (bound - 1)) | 0) < 0);
    return r;
  }
}
/** Der Samen einer Mischung: seed ^ lauf·GOLDEN ^ zugabe (alles auf 64 Bit). */
export const mixedSeed = (run, extra, world_ = seed()) => s64(world_ ^ s64(BigInt(run) * GOLDEN) ^ extra);

// ------------------------------------------------------------------------------------------- Der Lauf der Himmelskörper
/** Stand der Sonne in Grad (0 = Mittag, 90 = Untergang, 180 = Mitternacht) – dieselbe Formel, mit der das Spiel Sonne, Mond und Sterne dreht. */
export function sunAngle(t = time()) {
  const share = (((t / DAY - 0.25) % 1) + 1) % 1;
  const eased = 0.5 - Math.cos(share * Math.PI) / 2;
  return ((share * 2 + eased) / 3) * 360;
}
/** Richtung zur Sonne (der Mond steht genau gegenüber): Sie geht im Osten (+x) auf. */
export function sunDirection(t = time()) {
  const a = sunAngle(t) * Math.PI / 180;
  return { x: -Math.sin(a), y: Math.cos(a), z: 0 };
}
