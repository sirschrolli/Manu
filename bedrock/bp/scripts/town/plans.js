// Die Baupläne: entpackt data/town_plans.js (65 Entwürfe aus der Java-Mod) und dreht sie. Ein Plan steht in eigenen Koordinaten – x nach
// rechts, y nach oben (0 = Fußboden, eine Lage über dem Gelände), z nach hinten; die Tür zeigt nach −z. Ein Bau in der Welt ist
// { type, at: [x, y, z], r, d }: Ursprung, Vierteldrehungen wie in Java, Nummer des Entwurfs; eigene Pläne haben dazu `plan` (ihre Kennung).
import { BlockPermutation, world } from "@minecraft/server";
import { DIGITS, NAMES, PALETTE, PLANS, STATES } from "../data/town_plans.js";
import { report } from "../core/time.js";

export { isGreat } from "./parts.js";

const DIGIT = new Map([...DIGITS].map((c, i) => [c, i])), BASE = DIGITS.length;
/** Die Zahl aus `n` Ziffern ab der Stelle `at`. */
export const number = (text, at, n) => {
  let value = 0;
  for (let i = 0; i < n; i++) value = value * BASE + DIGIT.get(text[at + i]);
  return value;
};

/** „minecraft:stairs|3=true,5=north“ -> Permutation. */
function resolve(name, states) {
  const wanted = {};
  if (states) {
    for (const pair of states.split(",")) {
      const [k, v] = pair.split("=");
      wanted[STATES[k]] = v === "true" ? true : v === "false" ? false : /^-?\d+$/.test(v) ? Number(v) : v;
    }
  }
  try {
    return BlockPermutation.resolve(name, wanted);
  } catch (error) {
    report(`Bauplan ${name}`, error);
    return BlockPermutation.resolve(name);
  }
}

/** Ein Baustein eines Plans: Kennung, Baustoff (−1: kostet nichts), Eigenschaften, wie er in jeder Drehung aussieht. */
class Piece {
  constructor([name, material, flags, ...rest]) {
    const more = typeof rest.at(-1) === "object" ? rest.pop() : {};
    this.id = NAMES[name];
    this.material = material;
    this.air = flags.includes("a");
    this.plant = flags.includes("p");
    this.traps = flags.includes("t");
    this.water = flags.includes("w");
    this.states = rest;
    this.mates = more.m;
    this.special = more.s;
    this.item = more.i;                                                   // kostbar: genau dieser Gegenstand muss im Lager liegen
    this.crop = !!more.c;
    this.turned = [];
  }

  permutation(r) {
    return this.turned[r] ??= resolve(this.id, this.states[r] ?? this.states[0]);
  }
}
const pieces = [];
/** Der Baustein mit dieser Nummer. */
export const piece = i => pieces[i] ??= new Piece(PALETTE[i]);

const plans = new Map();
/** Eigene Pläne (Architekt) melden sich hier an: Kennung -> Plan. */
export const customPlans = { find: () => undefined };
/** Derselbe Entwurf in den Baustoffen einer anderen Gegend (dress.js): „stil:village_clay“ */
export const styles = { find: () => undefined };

/** Alle Entwürfe eines Baus (Nummern). */
export const designs = type => (PLANS[type] ?? []).map(p => p.n);
const drawnAs = ({ type, d, plan: custom }, home) => (custom || !designs(type).includes(d) ? undefined : `textures/kaw/gui/bau/${home}${type}_${d}`);
/** Die Bauzeichnung dieses Baus (tools/kaw/drawings.py) und ihr Symbol für Listen; eigene Pläne haben keine. */
export const drawingOf = b => drawnAs(b, "");
export const sketchOf = b => drawnAs(b, "klein/");
export const nextDesign = (type, d) => {
  const all = designs(type);
  return all[(all.indexOf(d) + 1) % all.length];
};

/**
 * Der Plan eines Baus: { type, d, box: [x0, y0, z0, x1, y1, z1], cost: [Holz, Stein, Metall], n, x, y, z, piece(i), foot, yard, beds, chest, work, door, marks, at, print }.
 * Ein großer eigener Plan (isGreat) hat statt x, y, z, piece, foot und yard seine Abschnitte (`parts`, siehe parts.js) und mit `sample` ein paar Säulen seiner Grundfläche.
 */
export function plan(type, d, custom) {
  if (custom?.startsWith("stil:")) return styles.find(type, d, custom.slice(5));
  if (custom) return customPlans.find(custom);
  const all = PLANS[type];
  if (!all) return undefined;
  const raw = all.find(p => p.n === d) ?? all[0], key = `${type}/${raw.n}`;
  let found = plans.get(key);
  if (!found) plans.set(key, (found = unpack(type, raw)));
  return found;
}

function unpack(type, raw) {
  const [x0, y0, z0, x1, , z1] = raw.box, sx = x1 - x0 + 1, sz = z1 - z0 + 1, n = raw.b.length / 5;
  const x = new Int16Array(n), y = new Int16Array(n), z = new Int16Array(n), p = new Uint16Array(n);
  for (let i = 0; i < n; i++) {
    const cell = number(raw.b, i * 5, 3);
    x[i] = x0 + cell % sx;
    z[i] = z0 + Math.floor(cell / sx) % sz;
    y[i] = y0 + Math.floor(cell / (sx * sz));
    p[i] = number(raw.b, i * 5 + 3, 2);
  }
  const columns = text => Array.from({ length: text.length / 2 }, (_, i) => {
    const cell = number(text, i * 2, 2);
    return [x0 + cell % sx, z0 + Math.floor(cell / sx)];
  });
  const [baseName, baseStates] = raw.base.split("|");
  return { type, d: raw.n, box: raw.box, cost: raw.cost, n, x, y, z, piece: i => piece(p[i]), foot: columns(raw.f), yard: columns(raw.y), base: resolve(baseName, baseStates), baseMaterial: baseName === "minecraft:dirt" ? -1 : 1,
    beds: raw.beds ?? [], chest: raw.chest, work: raw.work, door: raw.door, marks: raw.marks ?? [], at: raw.at ?? {}, print: raw.print };
}

/** Dreht eine Stelle des Plans. */
export const turn = (r, x, z) => (r === 0 ? [x, z] : r === 1 ? [-z, x] : r === 2 ? [-x, -z] : [z, -x]);
/** Und zurück. */
export const unturn = (r, x, z) => turn((4 - r) & 3, x, z);

export const planOf = b => plan(b.type, b.d, b.plan);

/** Stelle des Plans -> Block der Welt. */
export function spot(b, local) {
  const [x, z] = turn(b.r, local[0], local[2]);
  return { x: b.at[0] + x, y: b.at[1] + local[1], z: b.at[2] + z };
}

const boxes = new WeakMap();
/** Die Grenzen eines Baus in der Welt: { x0, y0, z0, x1, y1, z1 } */
export function bounds(b) {
  const old = boxes.get(b);
  if (old && old.x === b.at[0] && old.y === b.at[1] && old.z === b.at[2] && old.r === b.r && old.d === b.d && old.plan === b.plan) return old.box;
  const box = planOf(b)?.box ?? [0, 0, 0, 0, 0, 0], p = spot(b, [box[0], box[1], box[2]]), q = spot(b, [box[3], box[4], box[5]]);
  const world = { x0: Math.min(p.x, q.x), y0: p.y, z0: Math.min(p.z, q.z), x1: Math.max(p.x, q.x), y1: q.y, z1: Math.max(p.z, q.z) };
  boxes.set(b, { x: b.at[0], y: b.at[1], z: b.at[2], r: b.r, d: b.d, plan: b.plan, box: world });
  return world;
}
export const inside = (box, p, more = 0) => p.x >= box.x0 - more && p.x <= box.x1 + more && p.y >= box.y0 - more && p.y <= box.y1 + more && p.z >= box.z0 - more && p.z <= box.z1 + more;
export const meet = (a, b, gap = 0) => a.x0 - gap <= b.x1 && a.x1 + gap >= b.x0 && a.y0 - gap <= b.y1 && a.y1 + gap >= b.y0 && a.z0 - gap <= b.z1 && a.z1 + gap >= b.z0;
export const middle = box => ({ x: (box.x0 + box.x1) / 2 + 0.5, y: box.y0, z: (box.z0 + box.z1) / 2 + 0.5 });

// ------------------------------------------------------------------------------------------------ Ein Block des Plans in der Welt
// Bett, Banner, Truhe oder Kräuter: Was schon richtig dasteht, wird nicht noch einmal gesetzt. Verglichen wird nur, was ein Nachbar oder ein Spieler
// nicht ändert (eine offene Tür bleibt offen, Weizen darf wachsen).
const LOOSE = new Set(["open_bit", "kaw:open", "growth", "kaw:age", "age_bit", "lit", "powered_bit", "occupied_bit", "extinguished", "update_bit", "persistent_bit", "moisturized_amount",
  "liquid_depth", "minecraft:corner", "minecraft:connection_east", "minecraft:connection_north", "minecraft:connection_south", "minecraft:connection_west", "kaw:east", "kaw:north",
  "kaw:south", "kaw:west", "wall_connection_type_east", "wall_connection_type_north", "wall_connection_type_south", "wall_connection_type_west", "wall_post_bit", "kaw:post", "kaw:tall",
  "in_wall_bit", "kaw:in_wall", "composter_fill_level", "cauldron_liquid", "fill_level", "candles", "kaw:servings_eaten", "books_stored", "redstone_signal", "toggle_bit", "deprecated",
  "brewing_stand_slot_a_bit", "brewing_stand_slot_b_bit", "brewing_stand_slot_c_bit", "kaw:figure", "kaw:ground", "kaw:pattern", "attachment", "door_hinge_bit"]);
const SAME = [["minecraft:grass_block", "minecraft:dirt"], ["minecraft:water", "minecraft:flowing_water"], ["minecraft:lit_furnace", "minecraft:furnace"], ["minecraft:lit_smoker", "minecraft:smoker"], ["minecraft:lit_blast_furnace", "minecraft:blast_furnace"]];
const twin = (a, b) => a === b || SAME.some(pair => pair.includes(a) && pair.includes(b));

/** Steht hier schon, was der Plan will? */
export function stands(block, piece, r) {
  if (piece.air) return block.isAir;
  if (!twin(block.typeId, piece.id)) return false;
  if (block.typeId !== piece.id) return true;
  const want = piece.permutation(r).getAllStates(), have = block.permutation.getAllStates();
  for (const name in want) if (!LOOSE.has(name) && have[name] !== want[name]) return false;
  return true;
}

/** Setzt einen Block des Plans (mehrteilige als Ganzes). `false`: Es ging nicht. */
export function put(dimension, at, piece, r) {
  const block = dimension.getBlock(at);
  if (!block) return false;
  if (piece.structure) {                                                  // eigener Plan (architect.js): ein Schild mit seiner Schrift, ein Banner mit seinem Muster
    try {
      piece.place(dimension, at, r);
      return true;
    } catch {
      // das kleine Bauwerk ist fort: dann ohne
    }
  }
  if (piece.special) {
    // Farbe eines Betts, Muster eines Banners, Pflanze im Topf: Das kann kein Script setzen, darum liegen diese Blöcke als kleine Bauwerke bei
    try {
      world.structureManager.place(`kaw:town/${piece.special}_${r}`, dimension, at, { includeEntities: false });
      return true;
    } catch {
      // die Bauwerke sind nicht im Paket (Probe): dann ohne Farbe
    }
  }
  block.setPermutation(piece.permutation(r));
  return true;
}
