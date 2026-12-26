// Was die aus Java übersetzten Klassen (dungeon/generated, erzeugt von tools/kaw/dungeon.py) von Minecraft brauchen: Richtungen, Orte, Zufall und
// ein paar Rechenregeln. Reine Rechnung ohne das Spiel – darum lässt sich der Grundriss auch außerhalb prüfen.

export const floorDiv = (a, b) => Math.floor(a / b);
export const floorMod = (a, b) => ((a % b) + b) % b;
export const clamp = (value, low, high) => Math.min(high, Math.max(low, value));
/** Ein Feld mit mehreren Ebenen: grid(0, 3, 5) = drei Reihen zu fünf Nullen. */
export function grid(value, size, ...rest) {
  const out = new Array(size);
  for (let i = 0; i < size; i++) out[i] = rest.length ? grid(value, ...rest) : value;
  return out;
}
export const missing = () => {
  throw new Error("Auswahl ohne Treffer");
};

// ------------------------------------------------------------------------------------------------ Zufall
/** Mischt eine Zahl gut durch (32 Bit). */
export function mix(h) {
  h = Math.imul(h ^ (h >>> 16), 0x85ebca6b);
  h = Math.imul(h ^ (h >>> 13), 0xc2b2ae35);
  return h ^ (h >>> 16);
}
/** Eine Zahl aus einem Text, immer dieselbe. */
export function hash(text) {
  let h = 0;
  for (let i = 0; i < text.length; i++) h = (Math.imul(h, 31) + text.charCodeAt(i)) | 0;
  return h;
}

export class RandomSource {
  constructor(seed) {
    this.state = seed | 0;
  }
  static create(seed) {
    return new RandomSource(mix(seed | 0));
  }
  /** 0 bis 2³²−1 */
  bits() {
    this.state = (this.state + 0x6d2b79f5) | 0;
    let t = this.state;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return (t ^ (t >>> 14)) >>> 0;
  }
  nextFloat() {
    return this.bits() / 4294967296;
  }
  nextDouble() {
    return this.nextFloat();
  }
  /** 0 bis a−1, oder a bis b−1 */
  nextInt(a, b) {
    return b === undefined ? Math.floor(this.nextFloat() * a) : a + Math.floor(this.nextFloat() * (b - a));
  }
  nextBoolean() {
    return this.bits() >= 2147483648;
  }
  nextLong() {
    return this.bits() | 0;
  }
  nextGaussian() {
    return Math.sqrt(-2 * Math.log(1 - this.nextFloat())) * Math.cos(2 * Math.PI * this.nextFloat());
  }
  fork() {
    return new RandomSource(this.nextLong());
  }
}

export function shuffle(list, random) {
  for (let i = list.length; i > 1; i--) {
    const j = random.nextInt(i);
    [list[i - 1], list[j]] = [list[j], list[i - 1]];
  }
}
export const randomOf = (list, random) => list[random.nextInt(list.length)];
export const between = (random, low, high) => low + random.nextInt(high - low + 1);

// ------------------------------------------------------------------------------------------------ Listen, Mengen, Verzeichnisse
export const same = (a, b) => a === b || (a !== null && typeof a === "object" && typeof a.equals === "function" && a.equals(b));
export function remove(list, value) {
  const i = list.indexOf(value);
  if (i >= 0) list.splice(i, 1);
  return i >= 0;
}
export function removeIf(list, test) {
  const before = list.length;
  for (let i = list.length - 1; i >= 0; i--) if (test(list[i])) list.splice(i, 1);
  return list.length < before;
}
export function addNew(set, value) {
  const before = set.size;
  return set.add(value).size > before;
}
export function addAll(set, values) {
  const before = set.size;
  for (const value of values) set.add(value);
  return set.size > before;
}
export function computeIfAbsent(map, key, make) {
  let value = map.get(key);
  if (value === undefined) map.set(key, (value = make(key)));
  return value;
}
export const getOrDefault = (map, key, value) => map.get(key) ?? value;

export class BitSet {
  constructor() {
    this.bits = new Set();
  }
  get(i) {
    return this.bits.has(i);
  }
  set(i) {
    this.bits.add(i);
  }
  clear(i) {
    if (i === undefined) this.bits.clear();
    else this.bits.delete(i);
  }
  cardinality() {
    return this.bits.size;
  }
}

// ------------------------------------------------------------------------------------------------ Richtungen und Orte
export class Direction {
  constructor(name, x, y, z, number, axis) {
    Object.assign(this, { name, x, y, z, number, axis });
  }
  getStepX() {
    return this.x;
  }
  getStepY() {
    return this.y;
  }
  getStepZ() {
    return this.z;
  }
  getOpposite() {
    return this.opposite;
  }
  getClockWise() {
    return this.clockwise;
  }
  getCounterClockWise() {
    return this.counter;
  }
  /** „x“, „y“ oder „z“ */
  getAxis() {
    return this.axis;
  }
  /** Süden 0, Westen 1, Norden 2, Osten 3 */
  get2DDataValue() {
    return this.number;
  }
  toYRot() {
    return this.number * 90;
  }
  getSerializedName() {
    return this.name;
  }
  getName() {
    return this.name;
  }
  toString() {
    return this.name;
  }
  static from2DDataValue(number) {
    return BY_NUMBER[floorMod(number, 4)];
  }
  static fromYRot(yaw) {
    return BY_NUMBER[floorMod(Math.floor(yaw / 90 + 0.5), 4)];
  }
  static byName(name) {
    return Direction[name.toUpperCase()];
  }
  /** Die Himmelsrichtung, in die (x, y, z) am ehesten zeigt. */
  static getApproximateNearest(x, y, z) {
    let best = Direction.NORTH, most = -Infinity;
    for (const dir of Direction.ALL) {
      const d = x * dir.x + y * dir.y + z * dir.z;
      if (d > most) [best, most] = [dir, d];
    }
    return best;
  }
  static getNearest(x, y, z) {
    return Direction.getApproximateNearest(x, y, z);
  }
  static values() {
    return Direction.ALL;
  }
}
Direction.DOWN = new Direction("down", 0, -1, 0, -1, "y");
Direction.UP = new Direction("up", 0, 1, 0, -1, "y");
Direction.NORTH = new Direction("north", 0, 0, -1, 2, "z");
Direction.SOUTH = new Direction("south", 0, 0, 1, 0, "z");
Direction.WEST = new Direction("west", -1, 0, 0, 1, "x");
Direction.EAST = new Direction("east", 1, 0, 0, 3, "x");
Direction.ALL = [Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST];
const BY_NUMBER = [Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST];
for (const dir of Direction.ALL) {
  const flat = dir.number >= 0;
  dir.opposite = Direction.ALL.find(o => o.x === -dir.x && o.y === -dir.y && o.z === -dir.z);
  dir.clockwise = flat ? BY_NUMBER[(dir.number + 1) % 4] : dir;
  dir.counter = flat ? BY_NUMBER[(dir.number + 3) % 4] : dir;
}
/** In dieser Reihenfolge geht Java die vier Himmelsrichtungen durch. */
export const HORIZONTAL = [Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST];

/** Ein Ort mit Bruchteilen. */
export class Vec3 {
  constructor(x, y, z) {
    Object.assign(this, { x, y, z });
  }
}
export class BlockPos {
  constructor(x, y, z) {
    this.x = Math.floor(x);
    this.y = Math.floor(y);
    this.z = Math.floor(z);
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
    return typeof x === "object" ? new BlockPos(this.x + x.x, this.y + x.y, this.z + x.z) : new BlockPos(this.x + x, this.y + y, this.z + z);
  }
  relative(dir, n = 1) {
    return new BlockPos(this.x + dir.x * n, this.y + dir.y * n, this.z + dir.z * n);
  }
  above(n = 1) {
    return new BlockPos(this.x, this.y + n, this.z);
  }
  below(n = 1) {
    return this.above(-n);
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
  immutable() {
    return this;
  }
  equals(other) {
    return !!other && other.x === this.x && other.y === this.y && other.z === this.z;
  }
  distSqr(other) {
    return (this.x - other.x) ** 2 + (this.y - other.y) ** 2 + (this.z - other.z) ** 2;
  }
  toString() {
    return `${this.x} ${this.y} ${this.z}`;
  }
}

export class BoundingBox {
  constructor(x0, y0, z0, x1, y1, z1) {
    this.min = { x: x0, y: y0, z: z0 };
    this.max = { x: x1, y: y1, z: z1 };
  }
  isInside(p) {
    return p.x >= this.min.x && p.x <= this.max.x && p.y >= this.min.y && p.y <= this.max.y && p.z >= this.min.z && p.z <= this.max.z;
  }
}

/** Ein Text, den jedes Spiel in seiner Sprache zeigt. */
export const translatable = (key, ...args) => (args.length ? { translate: key, with: { rawtext: args.map(a => (typeof a === "object" ? a : { text: String(a) })) } } : { translate: key });
export const literal = text => ({ text: String(text) });

// ------------------------------------------------------------------------------------------------ Bauteile und Wesen, wie die Baumeister sie beschreiben
export const VillageBuilder = {
  stairs: (block, facing, half, shape) => {
    const state = block.base.setValue("facing", facing).setValue("half", half);
    return shape ? state.setValue("shape", shape) : state;
  },
  slab: (block, type) => block.base.setValue("type", type),
};

export class ItemStack {
  constructor(id) {
    this.id = id;
  }
  /** Nur die Farbe von Leder („dyed_color“) kommt vor. */
  set(name, value) {
    this[name] = value;
  }
}
export class AttributeModifier {
  constructor(id, amount, operation) {
    Object.assign(this, { id, amount, operation });
  }
}
/**
 * Ein Wesen, das mit dem fertigen Raum erscheint. `factor`: Leben, Schaden und Tempo als Vielfaches seiner gewöhnlichen Werte, `armor`: Rüstungspunkte dazu,
 * `worn`: was es trägt (head, chest, legs, feet, mainhand), `data`: was sonst noch über es zu sagen ist.
 */
export class Mob {
  constructor(type, at, yaw = 0) {
    Object.assign(this, { type, at, yaw, tags: [], factor: { max_health: 1, attack_damage: 1, movement_speed: 1 }, armor: 0, worn: {}, name: undefined, data: {} });
  }
  addTag(tag) {
    if (!this.tags.includes(tag)) this.tags.push(tag);
  }
  has(tag) {
    return this.tags.includes(tag);
  }
  getAttribute(name) {
    return { addPermanentModifier: ({ amount, operation }) => this.change(name, amount, operation) };
  }
  change(name, amount, operation = "add_multiplied_total") {
    if (operation === "add_value") this.armor += name === "armor" ? amount : 0;
    else if (name in this.factor) this.factor[name] *= 1 + amount;
  }
  getMaxHealth() {
    return 0;
  }
  setHealth() {}
  setItemSlot(slot, stack) {
    this.worn[slot] = stack;
  }
  setDropChance() {}
  setCustomName(name) {
    this.name = name;
  }
}
