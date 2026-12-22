// Blöcke und ihre Zustände, wie sie die übersetzten Baumeister kennen: Namen und Eigenschaften von Java (`B.oak_stairs.setValue("facing", …)`). Erst beim
// Setzen wird daraus ein Block von Bedrock – nach der Tabelle, die tools/kaw/dungeon.py beim Bauen des Pakets anlegt (generated/blocks.js).
// Reine Rechnung ohne das Spiel.
import { Direction } from "./java.js";

const word = value => (value === null || typeof value !== "object" ? value : value.getSerializedName());
/** Gibt es diese Angabe als Richtung, liefert `getValue` die Richtung selbst. */
const FACING = new Set(["facing", "vertical_direction"]);
const KINDS = { StairBlock: /_stairs$/, SlabBlock: /_slab$/, WallBlock: /_wall$/, DoorBlock: /_door$/, FenceBlock: /_fence$/, DungeonSpikesBlock: /:dungeon_spikes$/, LadderBlock: /:ladder$/,
  LanternBlock: /lantern$/, CarpetBlock: /_carpet$/, LeavesBlock: /_leaves$/ };

/** Angaben, die ein Block gar nicht hat (Fehler in der Tabelle; die Proben sehen hier nach). */
export const UNKNOWN = new Set();

let count = 0;
/** Alle Zustände, die je gebraucht wurden: Nummer -> Zustand (die Räume merken sich nur Nummern; 0 heißt „nichts gesetzt“). */
export const STATES = [null];

export class State {
  constructor(block, values) {
    this.block = block;
    this.values = values;
    this.number = ++count;
    STATES.push(this);
  }
  /** Derselbe Block mit einer anderen Angabe. Gleiche Zustände sind immer dasselbe Ding, `===` genügt also. */
  setValue(name, value) {
    const plain = word(value);
    if (this.values[name] === plain) return this;
    if (!(name in this.values)) {
      UNKNOWN.add(`${this.block.id}.${name}`);
      return this;
    }
    const key = `${name}=${plain}`;
    this.next ??= new Map();
    let found = this.next.get(key);
    if (!found) this.next.set(key, (found = this.block.state({ ...this.values, [name]: plain })));
    return found;
  }
  getValue(name) {
    const value = this.values[name];
    return FACING.has(name) && typeof value === "string" ? Direction.byName(value) : value;
  }
  hasProperty(name) {
    return name in this.values;
  }
  getBlock() {
    return this.block;
  }
  is(block) {
    return this.block === block;
  }
  isAir() {
    return this.block.air;
  }
  liquid() {
    return this.block.wet;
  }
  /** Steht Wasser darin (oder ist es welches)? */
  get water() {
    return this.values.waterlogged === true || this.block.id === "minecraft:water";
  }
  isSolid() {
    return !this.block.air && !this.block.wet && this.block.form !== NONE;
  }
  isSolidRender() {
    return this.block.form === FULL;
  }
  isCollisionShapeFullBlock() {
    return this.block.form === FULL;
  }
  /** Trägt diese Seite eine Fackel, eine Laterne, einen Teppich? */
  isFaceSturdy(level, at, side) {
    const { form } = this.block, { values } = this;
    if (form === FULL) return true;
    if (form === SLAB) return values.type === "double" || side === (values.type === "top" ? Direction.UP : Direction.DOWN);
    if (form === STAIRS) return side === (values.half === "top" ? Direction.UP : Direction.DOWN) || side.name === values.facing;
    return false;
  }
  toString() {
    const values = Object.entries(this.values).map(([k, v]) => `${k}=${v}`).join(",");
    return this.block.id + (values ? `[${values}]` : "");
  }
}

/** Formen: voller Block, Stufe, Treppe, etwas anderes, nichts im Weg. */
export const [FULL, SLAB, STAIRS, SOME, NONE] = [0, 1, 2, 3, 4];

export class Block {
  /** `rules`: siehe `translate`; `values`: der gewöhnliche Zustand; `flags`: Form + 8, wenn er Halt braucht. */
  constructor(id, name, values, rules, flags) {
    Object.assign(this, { id, name, rules, form: flags & 7, hangs: flags >= 8 });
    this.air = id === "minecraft:air";
    this.wet = id === "minecraft:water" || id === "minecraft:lava";
    this.states = new Map();
    this.base = this.state(values);
  }
  state(values) {
    const key = Object.values(values).join(",");
    let found = this.states.get(key);
    if (!found) this.states.set(key, (found = new State(this, values)));
    return found;
  }
  defaultBlockState() {
    return this.base;
  }
  /** Ist es ein Block dieser Klasse von Java („StairBlock“)? */
  isA(kind) {
    const test = KINDS[kind];
    if (!test) throw new Error(`Blockklasse ${kind} unbekannt`);
    return test.test(this.id);
  }
}

/**
 * Der Zustand in Bedrock: { name, states, entity }. Eine Regel ist [Zustand, [Angaben von Java …], { „Werte mit Komma“: Wert }]; heißt der Zustand
 * „name“, ist es der Name des Blocks, bei „entity“ die Nummer eines Bausteins für das, was Bedrock nur in der Blockentität führt (Bettfarbe, Banner, Kopf).
 */
export function translate(state) {
  const { block, values } = state, out = { name: block.name, states: {}, entity: undefined };
  for (const [name, needs, table] of block.rules) {
    const value = table[needs.map(n => values[n]).join(",")];
    if (value === undefined) continue;
    if (name === "name" || name === "entity") out[name] = value;
    else out.states[name] = value;
  }
  return out;
}
