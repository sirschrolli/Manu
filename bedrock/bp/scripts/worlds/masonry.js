// Wie die Tore zwischen den Welten gebaut sind (VoidGate, AbyssGate, FaeGate, TideGate, CounterGate samt Ankerinseln in Java). Alles sind Generatoren für
// `work`: wenige Blöcke je Schritt. Der Ort ist jeweils die Unterkante oder Mitte, `axis` „x“ oder „z“: in dieser Richtung steht das Tor breit.
import { isFirm, isSoft } from "../world/ground.js";
import { Dice } from "../world/random.js";
import { block } from "./piece.js";

const own = name => `kingdomsatwar:${name}`, AIR = "minecraft:air";
/** Richtung entlang des Tors und aus ihm heraus */
export const along = axis => (axis === "x" ? { x: 1, z: 0 } : { x: 0, z: 1 });
export const outward = axis => (axis === "x" ? { x: 0, z: 1 } : { x: 1, z: 0 });
/** Blickrichtung eines Schritts */
export const yawOf = ({ x, z }) => (z > 0 ? 0 : z < 0 ? 180 : x > 0 ? -90 : 90);
/** Punkt von `at` aus: `a` entlang des Tors, `b` hinauf, `o` aus dem Tor heraus */
export const shift = (at, axis, a, b = 0, o = 0) => {
  const s = along(axis), f = outward(axis);
  return { x: at.x + s.x * a + f.x * o, y: at.y + b, z: at.z + s.z * a + f.z * o };
};

export const see = (dimension, at) => {
  try {
    return dimension.getBlock(at);
  } catch {
    return undefined;
  }
};
/** Luft, Wasser oder Gewächs, das weichen darf */
export const yields = found => !!found && (found.isAir || found.isLiquid || (isSoft(found.typeId) && !/_(?:log|wood|leaves|stem|cap)$/.test(found.typeId)));
const set = (dimension, at, name) => dimension.setBlockPermutation(at, block(name));

// ------------------------------------------------------------------------------------------------------------ Risse
/** Halbe Breite der Linse je Reihe von unten nach oben */
const LENS = { void: [0, 1, 1, 2, 2, 2, 1, 1, 0], abyss: [0, 1, 1, 2, 2, 2, 2, 2, 1, 1, 0] };
const RIFT = { void: own("void_rift"), abyss: own("abyss_rift") };
export const riftHeight = kind => LENS[kind].length;
export function* lens(kind, bottom, axis) {
  for (const [y, wide] of LENS[kind].entries()) for (let s = -wide; s <= wide; s++) yield shift(bottom, axis, s, y);
}
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;

/** Der Riss mit seinem Saum aus Kristall (Leere) oder Chaosgestein (Abgrund) und Zacken, die wie Splitter herausragen. */
export function* rift(dimension, kind, bottom, axis) {
  const dice = new Dice(bottom.x, bottom.y, bottom.z, 0x5ea4), cells = [...lens(kind, bottom, axis)], inside = new Set(cells.map(keyOf)), high = riftHeight(kind);
  const [crystal, stone, seam, polished] = [own("void_crystal"), own("chaos_stone"), own("world_seam"), own(kind === "void" ? "polished_void_stone" : "polished_chaos_stone")];
  const rim = kind === "void" ? () => (dice.int(4) === 0 ? polished : crystal) : () => [seam, polished, polished, stone, stone, stone][dice.int(6)];
  const place = (at, name) => {
    if (yields(see(dimension, at))) set(dimension, at, name);
  };
  for (const at of cells) {
    for (let up = -1; up <= 1; up++) {
      for (let side = -1; side <= 1; side++) {
        const edge = shift(at, axis, side, up);
        if (!inside.has(keyOf(edge))) place(edge, rim());
      }
    }
    yield;
  }
  for (let k = 0; k < 7; k++) {
    const y = dice.int(high), way = dice.int(2) ? 1 : -1, length = 1 + dice.int(kind === "void" ? 2 : 3);
    for (let l = 0; l < length; l++) {
      place(shift(bottom, axis, way * (LENS[kind][y] + 2 + l), y + (dice.int(3) ? 0 : dice.int(2) * 2 - 1)), kind === "void" ? crystal : l === length - 1 && dice.int(2) ? seam : stone);
    }
  }
  for (const at of cells) set(dimension, at, `${RIFT[kind]}|kaw:axis=${axis}`);
  yield;
  // ein paar Drusen am Boden davor und dahinter
  if (kind === "void") {
    for (let k = 0; k < 5; k++) {
      const at = shift(bottom, axis, dice.int(7) - 3, 0, (dice.int(2) * 2 - 1) * (1 + dice.int(2)));
      if (yields(see(dimension, at)) && isFirm(see(dimension, { ...at, y: at.y - 1 }))) set(dimension, at, own("void_crystal_cluster"));
    }
  }
  return true;
}
/** Nimmt den Riss wieder fort; der Saum bleibt als Mahnmal stehen. */
export function* unrift(dimension, kind, bottom, axis) {
  for (const at of lens(kind, bottom, axis)) if (see(dimension, at)?.typeId === RIFT[kind]) set(dimension, at, AIR);
  yield;
}

const STONES = {
  void: { stone: "void_stone", top: "void_moss", polished: "polished_void_stone", bricks: "void_stone_bricks", chiseled: "chiseled_void_stone", pillar: "astral_pillar", light: "void_crystal" },
  abyss: { stone: "chaos_stone", top: "chaos_stone", polished: "polished_chaos_stone", bricks: "chaos_stone_bricks", chiseled: "chiseled_chaos_stone", pillar: "chaos_stone_brick_wall", light: "world_seam" },
};
const PLAZA = 5;
/** Die Ankerinsel: ein runder Platz mit vier Säulen; `floating`: Darunter ist nichts, also hängt ein spitzer Kegel aus Stein daran. `center`: Boden der Mitte. */
export function* anchor(dimension, kind, center, floating) {
  const s = Object.fromEntries(Object.entries(STONES[kind]).map(([k, v]) => [k, own(v)]));
  if (floating) {
    const wide = PLAZA + 3;
    for (let down = 0; down <= 9; down++) {
      const r = wide * (1 - down / 10) + (down ? 0 : 0.5);
      for (let x = -wide; x <= wide; x++) for (let z = -wide; z <= wide; z++) if (x * x + z * z <= r * r) set(dimension, { x: center.x + x, y: center.y - down, z: center.z + z }, down ? s.stone : s.top);
      yield;
    }
  }
  for (let x = -PLAZA; x <= PLAZA; x++) {
    for (let z = -PLAZA; z <= PLAZA; z++) {
      const d = Math.hypot(x, z);
      if (d > PLAZA + 0.6) continue;
      const floor = { x: center.x + x, y: center.y, z: center.z + z };
      set(dimension, floor, d < 1.6 ? s.chiseled : d > PLAZA - 0.6 ? s.bricks : s.polished);
      for (let down = 1; down <= 6; down++) {
        const at = { ...floor, y: floor.y - down };
        if (!see(dimension, at)?.isAir) break;
        set(dimension, at, s.stone);
      }
      for (let up = 1; up <= riftHeight(kind) + 2; up++) {
        const at = { ...floor, y: floor.y + up };
        if (!see(dimension, at)?.isAir) set(dimension, at, AIR);
      }
    }
    yield;
  }
  for (const [x, z] of [[-3, -3], [3, -3], [-3, 3], [3, 3]]) {
    for (let up = 1; up <= 3; up++) set(dimension, { x: center.x + x, y: center.y + up, z: center.z + z }, s.pillar);
    set(dimension, { x: center.x + x, y: center.y + 4, z: center.z + z }, s.light);
  }
  return true;
}

/** Die Plattform hinter dem Thron: eine Scheibe aus Chaosgestein mit glühenden Nähten und eine Brücke zum Thronplatz (nach Süden). */
export function* throneStage(dimension, bottom) {
  const dice = new Dice(bottom.x, bottom.y, bottom.z), at = (x, y, z) => ({ x: bottom.x + x, y: bottom.y - 1 + y, z: bottom.z + z });
  const [stone, polished, bricks, chiseled, seam, crystal] = ["chaos_stone", "polished_chaos_stone", "chaos_stone_bricks", "chiseled_chaos_stone", "world_seam", "float_crystal"].map(own);
  for (let x = -6; x <= 6; x++) {
    for (let z = -5; z <= 5; z++) {
      const d = Math.sqrt(x * x * 0.8 + z * z * 1.1);
      if (d > 5.6) continue;
      set(dimension, at(x, 0, z), d < 1.2 ? chiseled : d > 4.6 ? bricks : dice.int(9) === 0 ? seam : polished);
      const deep = Math.round((5.6 - d) * 1.6 + dice.int(3));
      for (let k = 1; k <= deep; k++) if (see(dimension, at(x, -k, z))?.isAir) set(dimension, at(x, -k, z), dice.int(14) === 0 ? seam : stone);
      for (let k = 1; k <= riftHeight("abyss") + 3; k++) if (!see(dimension, at(x, k, z))?.isAir) set(dimension, at(x, k, z), AIR);
    }
    yield;
  }
  for (let z = 6; z <= 12; z++) {
    for (let x = -1; x <= 1; x++) {
      if (!see(dimension, at(x, 0, z))?.isAir) continue;
      set(dimension, at(x, 0, z), x ? bricks : polished);
      if (dice.int(3) === 0) set(dimension, at(x, -1, z), stone);
    }
  }
  for (const x of [-4, 4]) set(dimension, at(x, 1, -2), crystal);
  return true;
}

// ------------------------------------------------------------------------------------------------------------ Feentor
const FAE_FRAME = [own("moonstone_bricks"), own("chiseled_moonstone")], TIDE_FRAME = [own("tide_stone_bricks"), own("chiseled_tide_stone")];
/** Ein Feentor (innen 2 × 3) samt Boden und freiem Raum davor und dahinter; `corner`: sein erster Block unten. */
export function* faeGate(dimension, corner, axis, floor) {
  for (let a = -1; a <= 2; a++) {
    for (let o = -2; o <= 2; o++) {
      const below = shift(corner, axis, a, -1, o), found = see(dimension, below);
      if (!isFirm(found)) set(dimension, below, found?.isLiquid ? FAE_FRAME[0] : floor);
      for (let up = 0; up < 5; up++) {
        const at = shift(corner, axis, a, up, o);
        if (o && !see(dimension, at)?.isAir) set(dimension, at, AIR);
      }
    }
    yield;
  }
  for (let a = -1; a <= 2; a++) {
    for (let up = -1; up <= 3; up++) {
      const side = a === -1 || a === 2, end = up === -1 || up === 3;
      set(dimension, shift(corner, axis, a, up), side || end ? FAE_FRAME[side && end ? 1 : 0] : `${own("fae_portal")}|kaw:axis=${axis}`);
    }
  }
  return true;
}

// ------------------------------------------------------------------------------------------------------------ Gezeitentor
const DISC = 3, RING = 5, PLATFORM = 5;
const ringBlock = (a, b) => {
  const d = a * a + b * b, ax = Math.abs(a), ab = Math.abs(b);
  if (d <= (DISC + 0.5) ** 2 || d > (DISC + 2.2) ** 2) return undefined;
  if ((ax === DISC + 1 && b === 0) || (a === 0 && ab === DISC + 1) || (a === 0 && b === RING)) return TIDE_FRAME[1];
  if (ax === RING && b === 0) return "minecraft:sea_lantern";
  return ax === DISC && ab === DISC ? "minecraft:dark_prismarine" : TIDE_FRAME[0];
};
/** Das runde Gezeitentor auf seiner Plattform; `floor`: Mitte der Plattform (oberster Block). Über dem Meer steht sie auf vier Säulen. */
export function* tideGate(dimension, floor, axis) {
  for (let x = -PLATFORM; x <= PLATFORM; x++) {
    for (let z = -PLATFORM; z <= PLATFORM; z++) {
      const d = x * x + z * z;
      if (d > (PLATFORM + 0.5) ** 2) continue;
      const at = { x: floor.x + x, y: floor.y, z: floor.z + z }, lamp = Math.abs(x) === 3 && Math.abs(z) === 3;
      set(dimension, at, lamp ? "minecraft:sea_lantern" : d <= 2 ? TIDE_FRAME[1] : d > (PLATFORM - 0.5) ** 2 ? own("tide_stone") : TIDE_FRAME[0]);
      for (let up = 1; up <= RING * 2 + 2; up++) {
        const above = { ...at, y: at.y + up };
        if (!see(dimension, above)?.isAir) set(dimension, above, AIR);
      }
      for (let down = 1; lamp && down < 96; down++) {
        const below = { ...at, y: at.y - down }, found = see(dimension, below);
        if (!found || isFirm(found)) break;
        set(dimension, below, TIDE_FRAME[0]);
      }
    }
    yield;
  }
  const center = { x: floor.x, y: floor.y + 1 + DISC, z: floor.z };
  for (let a = -RING; a <= RING; a++) {
    for (let b = -RING; b <= RING; b++) {
      const name = ringBlock(a, b) ?? (a * a + b * b <= (DISC + 0.5) ** 2 ? `${own("tide_gate")}|kaw:axis=${axis}` : undefined);
      if (name) set(dimension, shift(center, axis, a, b), name);
    }
  }
  return true;
}

// ------------------------------------------------------------------------------------------------------------ Selbst gebaute Rahmen
const FRAMES = { fae: { frame: FAE_FRAME, veil: own("fae_portal") }, tide: { frame: TIDE_FRAME, veil: own("tide_gate") } };
export const isFrame = (kind, id) => FRAMES[kind].frame.includes(id);
const MOST = 21;
/** Sucht um `inside` einen geschlossenen Rahmen (2 bis 21 breit, 3 bis 21 hoch, die Ecken dürfen fehlen): { corner, axis, wide, high } */
export function findFrame(dimension, kind, inside) {
  const { veil } = FRAMES[kind];
  const open = at => {
    const found = see(dimension, at);
    return !!found && (found.typeId === veil || yields(found));
  };
  const frame = at => isFrame(kind, see(dimension, at)?.typeId);
  for (const axis of ["x", "z"]) {
    if (!open(inside)) return undefined;
    let at = inside;
    for (let i = 0; i < MOST && open(shift(at, axis, 0, -1)); i++) at = shift(at, axis, 0, -1);
    if (!frame(shift(at, axis, 0, -1))) continue;
    for (let i = 0; i < MOST && open(shift(at, axis, -1)) && frame(shift(at, axis, -1, -1)); i++) at = shift(at, axis, -1);
    if (!frame(shift(at, axis, -1))) continue;
    let wide = 0, high = 0;
    while (wide < MOST && open(shift(at, axis, wide)) && frame(shift(at, axis, wide, -1))) wide++;
    if (wide < 2 || !frame(shift(at, axis, wide))) continue;
    const row = Array.from({ length: wide }, (_, a) => a);
    while (high < MOST && row.every(a => open(shift(at, axis, a, high))) && frame(shift(at, axis, -1, high)) && frame(shift(at, axis, wide, high))) high++;
    if (high >= 3 && row.every(a => frame(shift(at, axis, a, high)))) return { corner: at, axis, wide, high };
  }
  return undefined;
}
/** Füllt einen Rahmen mit seinem Schleier. */
export function light(dimension, kind, { corner, axis, wide, high }) {
  for (let a = 0; a < wide; a++) {
    for (let b = 0; b < high; b++) {
      const at = shift(corner, axis, a, b), wet = see(dimension, at)?.isLiquid;
      set(dimension, at, `${FRAMES[kind].veil}|kaw:axis=${axis}`);
      if (wet && kind === "tide") see(dimension, at)?.setWaterlogged(true);
    }
  }
}

// ------------------------------------------------------------------------------------------------------------ Gegentor der Schattenwelt
const WIDE = 7;
/** Die alte Plattform mit dem Gegentor; `center`: Mitte, eine Schicht über dem Boden. */
export function* counterGate(dimension, center) {
  const [bricks, polished, chiseled, cracked] = ["shadow_stone_bricks", "polished_shadow_stone", "chiseled_shadow_stone", "cracked_shadow_stone_bricks"].map(own);
  const at = (x, y, z) => ({ x: center.x + x, y: center.y + y, z: center.z + z });
  for (let x = -WIDE - 2; x <= WIDE + 2; x++) {
    for (let z = -WIDE - 2; z <= WIDE + 2; z++) {
      const d = Math.hypot(x, z), ring = Math.floor(d);
      if (d > WIDE + 1.5) continue;
      const step = d > WIDE + 0.5;
      set(dimension, at(x, -1, z), step ? `${own("shadow_stone_brick_slab")}|minecraft:vertical_half=top` : ring === WIDE && (x + z) % 5 === 0 ? cracked : ring % 3 === 2 ? bricks : polished);
      for (let k = 2; k < 24; k++) {
        const found = see(dimension, at(x, -k, z));
        if (!found || !yields(found)) break;
        set(dimension, at(x, -k, z), k % 4 || step ? bricks : polished);
      }
      if (!step) for (let k = 0; k < 9; k++) if (!see(dimension, at(x, k, z))?.isAir) set(dimension, at(x, k, z), AIR);
    }
    yield;
  }
  for (let x = -2; x <= 2; x++) {
    for (let z = -2; z <= 2; z++) {
      const inner = Math.abs(x) <= 1 && Math.abs(z) <= 1;
      set(dimension, at(x, -1, z), inner ? polished : chiseled);
      if (inner) set(dimension, at(x, 0, z), own("shadow_portal"));
    }
  }
  for (const side of [-3, 3]) for (let k = 0; k < 5; k++) set(dimension, at(side, k, 0), k === 4 ? chiseled : bricks);
  for (let x = -3; x <= 3; x++) set(dimension, at(x, 5, 0), x ? polished : chiseled);
  for (const [x, facing] of [[-2, "west"], [2, "east"]]) {
    set(dimension, at(x, 4, 0), `${own("shadow_stone_brick_stairs")}|minecraft:cardinal_direction=${facing}|minecraft:vertical_half=top`);
  }
  set(dimension, at(0, 4, 0), "minecraft:soul_lantern|hanging=true");
  yield;
  for (const x of [-5, 5]) {
    for (const z of [-5, 5]) {
      for (let k = 0; k < 3; k++) set(dimension, at(x, k, z), k ? own("shadow_stone_brick_wall") : chiseled);
      set(dimension, at(x, 3, z), "minecraft:soul_lantern");
    }
  }
  return true;
}
