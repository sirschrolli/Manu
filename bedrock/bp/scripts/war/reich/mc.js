// Was die aus Java übersetzten Klassen der Reiche (generated/) von Minecraft brauchen, soweit es nur rechnet: Orte, Kästen, Zufall, Winkel – mit denselben Namen wie dort.
// Wesen und Welt stehen in beings.js. Reine Rechnung ohne das Spiel, darum lässt sie sich auch außerhalb prüfen.
import * as base from "../../dungeon/java.js";

export { Direction } from "../../dungeon/java.js";
const { Direction } = base;

const optional = value => ({
  orElse: other => value ?? other, isPresent: () => value !== undefined && value !== null, isEmpty: () => value === undefined || value === null, get: () => value,
  ifPresent: fn => void (value !== undefined && value !== null && fn(value)),
});
const best = (list, sign, compare) => {
  let found;
  for (const value of list) if (found === undefined || sign * compare(value, found) > 0) found = value;
  return optional(found);
};
/** Was der Übersetzer für Listen, Mengen und Verzeichnisse braucht. */
export const J = {
  ...base, optional,
  by: value => (a, b) => value(a) - value(b),
  copySign: (size, sign) => (sign < 0 || Object.is(sign, -0) ? -Math.abs(size) : Math.abs(size)),
  entry: ([key, value]) => ({ getKey: () => key, getValue: () => value }),
  merge(map, key, value, join) {
    const now = map.has(key) ? join(map.get(key), value) : value;
    map.set(key, now);
    return now;
  },
  putIfAbsent(map, key, value) {
    if (map.has(key)) return map.get(key);
    map.set(key, value);
    return null;
  },
  removeIfSet(set, test) {
    const before = set.size;
    for (const value of [...set]) if (test(value)) set.delete(value);
    return set.size < before;
  },
  /** Wie java.util.Iterator über eine Liste, auch zum Streichen. */
  iterator(list) {
    let i = 0;
    return { hasNext: () => i < list.length, next: () => list[i++], remove: () => void list.splice(--i, 1) };
  },
  minBy: (list, compare) => best(list, -1, compare), maxBy: (list, compare) => best(list, 1, compare),
  minOf: list => best(list, -1, (a, b) => a - b), maxOf: list => best(list, 1, (a, b) => a - b),
};

export class Vec3 {
  constructor(x, y, z) {
    this.x = x;
    this.y = y;
    this.z = z;
  }
  add(x, y, z) {
    return typeof x === "number" ? new Vec3(this.x + x, this.y + y, this.z + z) : new Vec3(this.x + x.x, this.y + x.y, this.z + x.z);
  }
  subtract(x, y, z) {
    return typeof x === "number" ? new Vec3(this.x - x, this.y - y, this.z - z) : new Vec3(this.x - x.x, this.y - x.y, this.z - x.z);
  }
  scale(f) {
    return new Vec3(this.x * f, this.y * f, this.z * f);
  }
  multiply(x, y, z) {
    return new Vec3(this.x * x, this.y * y, this.z * z);
  }
  reverse() {
    return this.scale(-1);
  }
  length() {
    return Math.sqrt(this.lengthSqr());
  }
  lengthSqr() {
    return this.x * this.x + this.y * this.y + this.z * this.z;
  }
  horizontalDistance() {
    return Math.sqrt(this.horizontalDistanceSqr());
  }
  horizontalDistanceSqr() {
    return this.x * this.x + this.z * this.z;
  }
  normalize() {
    const long = this.length();
    return long < 1e-5 ? Vec3.ZERO : this.scale(1 / long);
  }
  dot(o) {
    return this.x * o.x + this.y * o.y + this.z * o.z;
  }
  cross(o) {
    return new Vec3(this.y * o.z - this.z * o.y, this.z * o.x - this.x * o.z, this.x * o.y - this.y * o.x);
  }
  lerp(to, f) {
    return new Vec3(this.x + (to.x - this.x) * f, this.y + (to.y - this.y) * f, this.z + (to.z - this.z) * f);
  }
  /** Dreht um die Hochachse (Bogenmaß), wie dort. */
  yRot(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Vec3(this.x * c + this.z * s, this.y, this.z * c - this.x * s);
  }
  distanceToSqr(x, y, z) {
    const o = typeof x === "number" ? { x, y, z } : x;
    return (this.x - o.x) ** 2 + (this.y - o.y) ** 2 + (this.z - o.z) ** 2;
  }
  distanceTo(o) {
    return Math.sqrt(this.distanceToSqr(o));
  }
  equals(o) {
    return this.x === o.x && this.y === o.y && this.z === o.z;
  }
  static of(p) {
    return p instanceof Vec3 ? p : new Vec3(p.x, p.y, p.z);
  }
  static atCenterOf(p) {
    return new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5);
  }
  static atBottomCenterOf(p) {
    return new Vec3(p.x + 0.5, p.y, p.z + 0.5);
  }
}
Vec3.ZERO = new Vec3(0, 0, 0);

export class BlockPos {
  constructor(x, y, z) {
    this.x = x;
    this.y = y;
    this.z = z;
  }
  static containing(x, y, z) {
    return typeof x === "number" ? new BlockPos(Math.floor(x), Math.floor(y), Math.floor(z)) : new BlockPos(Math.floor(x.x), Math.floor(x.y), Math.floor(x.z));
  }
  getX() {
    return this.x;
  }
  getY() {
    return this.y;
  }
  getZ() {
    return this.z;
  }
  offset(x, y, z) {
    return typeof x === "number" ? new BlockPos(this.x + x, this.y + y, this.z + z) : new BlockPos(this.x + x.x, this.y + x.y, this.z + x.z);
  }
  above(n = 1) {
    return new BlockPos(this.x, this.y + n, this.z);
  }
  below(n = 1) {
    return new BlockPos(this.x, this.y - n, this.z);
  }
  relative(dir, n = 1) {
    return new BlockPos(this.x + dir.x * n, this.y + dir.y * n, this.z + dir.z * n);
  }
  north(n = 1) {
    return this.relative(Direction.NORTH, n);
  }
  south(n = 1) {
    return this.relative(Direction.SOUTH, n);
  }
  west(n = 1) {
    return this.relative(Direction.WEST, n);
  }
  east(n = 1) {
    return this.relative(Direction.EAST, n);
  }
  mutable() {
    return new BlockPos(this.x, this.y, this.z);
  }
  immutable() {
    return new BlockPos(this.x, this.y, this.z);
  }
  /** (nur für bewegliche: ändert sich selbst) */
  move(dir, n = 1) {
    this.x += dir.x * n;
    this.y += dir.y * n;
    this.z += dir.z * n;
    return this;
  }
  set(x, y, z) {
    Object.assign(this, typeof x === "number" ? { x, y, z } : { x: x.x, y: x.y, z: x.z });
    return this;
  }
  distSqr(o) {
    return (this.x - o.x) ** 2 + (this.y - o.y) ** 2 + (this.z - o.z) ** 2;
  }
  distManhattan(o) {
    return Math.abs(this.x - o.x) + Math.abs(this.y - o.y) + Math.abs(this.z - o.z);
  }
  closerThan(o, far) {
    return this.distSqr(o) < far * far;
  }
  getCenter() {
    return Vec3.atCenterOf(this);
  }
  equals(o) {
    return !!o && this.x === o.x && this.y === o.y && this.z === o.z;
  }
  asLong() {
    return `${this.x},${this.y},${this.z}`;
  }
  static of([x, y, z]) {
    return new BlockPos(x, y, z);
  }
  /** So steht er in den Angaben eines Kriegers. */
  get list() {
    return [this.x, this.y, this.z];
  }
}
BlockPos.ZERO = new BlockPos(0, 0, 0);

export class AABB {
  /** Aus zwei Ecken, sechs Zahlen oder dem Feld eines Blocks. */
  constructor(a, b, c, d, e, f) {
    const [x0, y0, z0, x1, y1, z1] = typeof a === "number" ? [a, b, c, d, e, f] : b ? [a.x, a.y, a.z, b.x, b.y, b.z] : [a.x, a.y, a.z, a.x + 1, a.y + 1, a.z + 1];
    this.minX = Math.min(x0, x1);
    this.minY = Math.min(y0, y1);
    this.minZ = Math.min(z0, z1);
    this.maxX = Math.max(x0, x1);
    this.maxY = Math.max(y0, y1);
    this.maxZ = Math.max(z0, z1);
  }
  inflate(x, y = x, z = x) {
    return new AABB(this.minX - x, this.minY - y, this.minZ - z, this.maxX + x, this.maxY + y, this.maxZ + z);
  }
  move(x, y, z) {
    const d = typeof x === "number" ? { x, y, z } : x;
    return new AABB(this.minX + d.x, this.minY + d.y, this.minZ + d.z, this.maxX + d.x, this.maxY + d.y, this.maxZ + d.z);
  }
  expandTowards(x, y, z) {
    const d = typeof x === "number" ? { x, y, z } : x;
    return new AABB(this.minX + Math.min(0, d.x), this.minY + Math.min(0, d.y), this.minZ + Math.min(0, d.z), this.maxX + Math.max(0, d.x), this.maxY + Math.max(0, d.y), this.maxZ + Math.max(0, d.z));
  }
  getCenter() {
    return new Vec3((this.minX + this.maxX) / 2, (this.minY + this.maxY) / 2, (this.minZ + this.maxZ) / 2);
  }
  contains(p) {
    return p.x >= this.minX && p.x < this.maxX && p.y >= this.minY && p.y < this.maxY && p.z >= this.minZ && p.z < this.maxZ;
  }
  /** Wo die Strecke von `from` nach `to` hineinführt. */
  clip(from, to) {
    let enter = 0, leave = 1;
    for (const [a, b, low, high] of [[from.x, to.x, this.minX, this.maxX], [from.y, to.y, this.minY, this.maxY], [from.z, to.z, this.minZ, this.maxZ]]) {
      const d = b - a;
      if (Math.abs(d) < 1e-9) {
        if (a < low || a > high) return optional(null);
        continue;
      }
      const s = (low - a) / d, t = (high - a) / d;
      enter = Math.max(enter, Math.min(s, t));
      leave = Math.min(leave, Math.max(s, t));
      if (enter > leave) return optional(null);
    }
    return optional(new Vec3(from.x + (to.x - from.x) * enter, from.y + (to.y - from.y) * enter, from.z + (to.z - from.z) * enter));
  }
  intersects(o) {
    return this.minX < o.maxX && this.maxX > o.minX && this.minY < o.maxY && this.maxY > o.minY && this.minZ < o.maxZ && this.maxZ > o.minZ;
  }
}

const RAD = Math.PI / 180;
const wrap = degrees => {
  const d = degrees % 360;
  return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
};
export const Mth = {
  PI: Math.PI, TWO_PI: Math.PI * 2, HALF_PI: Math.PI / 2, DEG_TO_RAD: RAD, RAD_TO_DEG: 1 / RAD,
  clamp: (value, low, high) => (value < low ? low : value > high ? high : value),
  sin: Math.sin, cos: Math.cos, sqrt: Math.sqrt, abs: Math.abs, atan2: Math.atan2, floor: Math.floor, ceil: Math.ceil, square: x => x * x,
  lerp: (f, from, to) => from + f * (to - from),
  wrapDegrees: wrap,
  rotLerp: (f, from, to) => from + f * wrap(to - from),
  approachDegrees: (from, to, step) => from + Math.min(step, Math.max(-step, wrap(to - from))),
  rotateIfNecessary: (from, to, most) => to - Math.min(most, Math.max(-most, wrap(to - from))),
};

/** Zufall, wie ihn Wesen und Welt dort haben. */
class Luck {
  nextInt(a, b) {
    return b === undefined ? Math.floor(Math.random() * a) : a + Math.floor(Math.random() * (b - a));
  }
  nextFloat() {
    return Math.random();
  }
  nextDouble() {
    return Math.random();
  }
  nextBoolean() {
    return Math.random() < 0.5;
  }
  nextGaussian() {
    return Math.sqrt(-2 * Math.log(1 - Math.random())) * Math.cos(2 * Math.PI * Math.random());
  }
  triangle(middle, wide) {
    return middle + wide * (Math.random() - Math.random());
  }
}
export { Luck as RandomSource };
export const luck = new Luck();

/** Achsen, wie `VoxelShape.max` sie will. */
export const Axis = { X: "x", Y: "y", Z: "z" };
/** Texte: Was davon ein Spieler zu lesen bekommt, schreiben die Scripts selbst. */
export const Component = {
  translatable: (translate, ...given) => ({ translate, given, withStyle() {
    return this;
  } }),
  literal: text => ({ text, withStyle() {
    return this;
  } }),
  empty: () => ({ text: "", withStyle() {
    return this;
  } }),
};
export const SoundSource = { HOSTILE: "hostile", PLAYERS: "players", NEUTRAL: "neutral" };
export class MobEffectInstance {
  constructor(effect, ticks, level = 0, ambient = false, visible = true) {
    Object.assign(this, { effect, ticks, level, ambient, visible });
  }
}
export class BlockParticleOption {
  constructor(type, state) {
    Object.assign(this, { name: type.name, block: state.id });
  }
}
export class ScreenShakePayload {
  constructor(strength, ticks) {
    Object.assign(this, { strength, ticks });
  }
}
/** Jemand, der jemandem schadet: selbst oder mit einem Geschoss. */
export class DamageSource {
  constructor(by, direct = by, cause = "entityAttack", at = undefined) {
    Object.assign(this, { by, direct, cause, at });
  }
  getEntity() {
    return this.by ?? null;
  }
  getDirectEntity() {
    return this.direct ?? null;
  }
  getSourcePosition() {
    return this.at ?? (this.direct ? this.direct.position() : null);
  }
  is(tag) {
    return tag.causes.has(this.cause);
  }
}
/** Etiketten für Schaden: welche Ursachen von Bedrock dazugehören. */
const tag = (...causes) => ({ causes: new Set(causes) });
export const DamageTypeTags = { BYPASSES_INVULNERABILITY: tag("void", "selfDestruct"), BYPASSES_SHIELD: tag("magic", "wither", "drowning", "suffocation", "starve", "void", "fall", "sonicBoom"), IS_FIRE: tag("fire", "fireTick", "lava", "campfire", "soulCampfire", "magma"), IS_PROJECTILE: tag("projectile"), IS_EXPLOSION: tag("entityExplosion", "blockExplosion"), IS_FALL: tag("fall"), BYPASSES_ARMOR: tag("magic", "wither", "drowning", "suffocation", "starve", "void", "fall") };
export const DamageTypes = { FALL: tag("fall", "stalagmite"), IN_WALL: tag("suffocation"), DROWN: tag("drowning"), MAGIC: tag("magic") };

/** Feste Werte eines Wesens, die sich im Kampf ändern dürfen. */
export class AttributeInstance {
  constructor(value, changed) {
    this.value = value;
    this.changed = changed;
  }
  getBaseValue() {
    return this.value;
  }
  getValue() {
    return this.value;
  }
  setBaseValue(value) {
    if (value === this.value) return;
    this.value = value;
    this.changed?.();
  }
}
/** Was Java mit dem Client teilt; hier nur ein Merkzettel, den lord.js in Eigenschaften des Wesens überträgt. */
export class SynchedEntityData {
  constructor() {
    this.values = new Map();
  }
  static defineId(_, serializer) {
    return { id: SynchedEntityData.count = (SynchedEntityData.count ?? 0) + 1, serializer };
  }
  define(key, value) {
    this.values.set(key, value);
    return this;
  }
  get(key) {
    return this.values.get(key);
  }
  set(key, value) {
    this.values.set(key, value);
  }
}
export { Direction as default };
/** Eine Menge von Zahlen, die sagt, ob eine neu war. */
export class IntOpenHashSet extends Set {
  add(value) {
    if (this.has(value)) return false;
    super.add(value);
    return true;
  }
  contains(value) {
    return this.has(value);
  }
  remove(value) {
    return this.delete(value);
  }
  isEmpty() {
    return this.size === 0;
  }
}
export const Difficulty = { PEACEFUL: "Peaceful", EASY: "Easy", NORMAL: "Normal", HARD: "Hard" };
