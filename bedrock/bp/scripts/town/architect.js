// Eigene Baupläne: Mit dem Vermessungsstab tippt man zwei Ecken eines Gebäudes an (gear/things.js), Schleichen + Tippen öffnet dieses Fenster – Name,
// Vorderseite, Bodenlinie –, und gegen ein Blatt Papier wird daraus ein Bauplan wie jeder andere: Der Baumeister stellt das Gebäude in der Siedlung noch
// einmal auf, in jeder Richtung. Ein Plan gehört dem, der ihn gezeichnet hat; er steht unter „Eigene Baupläne“ im Stadtfenster.
//
// Gespeichert wird je Plan ein Eintrag der Welt („kaw:plan:<Kennung>“): die verschiedenen Blöcke mit ihren Eigenschaften in allen vier Drehungen und eine
// Liste [Stelle, Block, wie oft hintereinander] – ein großer Plan (parts.js) hat eine für jeden Abschnitt. Wie sich ein Block dreht, weiß nur das Spiel selbst: Beim Zeichnen dreht es jeden einmal hoch über dem
// Gebäude. Was mehr enthält als Eigenschaften (Schrift eines Schilds, Muster eines Banners, Farbe eines Betts), liegt als kleines Bauwerk daneben.
import { BlockPermutation, BlockVolume, ItemStack, StructureRotation, StructureSaveMode, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { count as countItems, hand, price as coins, take as takeItems } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { nameOf as blockName } from "../core/icons.js";
import { LOCKED, unlocked } from "../core/locked.js";
import { confirm, drawn, form, list } from "../core/menu.js";
import { lookedAt } from "../core/ray.js";
import { everyone } from "../core/everyone.js";
import { book, read, write } from "../core/store.js";
import { actionbar, german, join, lines, t, tell } from "../core/text.js";
import { every, job, report } from "../core/time.js";
import { MATERIAL, PRECIOUS, TERRAIN, UNBUILDABLE } from "../data/town_goods.js";
import { blueprint } from "./blueprint.js";
import { BAD, BLUE, EVERY, GOLD, GREEN, LABEL, PALE, WARN, arrow, frame, label, sheet, stroke } from "./ink.js";
import { Grid, HANGS, isGreat, sheetBox, sorter } from "./parts.js";
import { artOf, dropArt, painted, sheetOf } from "./planart.js";
import { customPlans, turn } from "./plans.js";
import { CASTLE, castle } from "./royal.js";
import { unsign } from "./signs.js";
import { towns } from "./state.js";
import { extra } from "./windows.js";
import { materialName } from "./types.js";

export const WIDE = 320, HIGH = 128;
const MOST = 64, NAME = 32, GROUND = 12, PAPER = "minecraft:paper";
/** So viele Blöcke hat ein Plan höchstens (die Königsburg: 230.000). Wer einen ganzen Berg mitvermisst, brächte es auf Millionen, und mehr als 250 MB darf der
 *  Speicher aller Skripte nicht brauchen: Dann schließt der Server die Welt. */
export const limits = { blocks: 600000 };
/** Verzeichnis: { next, plans: { id: { name, author, authorName, size: [x, y, z], ground, n, cost, precious, price, hidden } } } */
const index = book("kaw:plans", () => ({ next: 1, plans: {} }));
const keyOf = id => `kaw:plan:${id}`;
const say = (player, key, ...args) => (actionbar(player, "§c", t(`message.kingdomsatwar.architect.${key}`, ...args)), sound(player.dimension, "VILLAGER_NO", player.location, { volume: 0.5, pitch: 1.4 }), undefined);

// ------------------------------------------------------------------------------------------------ Was in einen Plan darf
const precious = new Set(PRECIOUS), terrain = new Set(TERRAIN), never = new Set(UNBUILDABLE);
/** Richtung eines Betts -> wo vom Fußteil aus das Kopfteil steht */
const BED = [[0, 1], [-1, 0], [0, -1], [1, 0]], STRAW = "minecraft:straw_bed", STEPS = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] };
const LIQUID = /:(flowing_)?(water|lava)$/;
/** Was am Boden nur liegt oder steht, braucht kein Fundament. */
const LEANS = /torch|ladder|door|lantern|chain|candle|carpet|banner|bed$|_sign|button|lever|plate|rail$|flower_pot|vine|tripwire|water|wheat|carrots|potatoes|beetroot|chandelier|:(glow_)?frame$|skull|_head$|cocoa|lichen|amethyst_bud|coral_fan|snow_layer/;
/** Erst ohne das, was nur gerade so ist: offen, erleuchtet, gewachsen, unter Strom. */
const CALM = { growth: 0, "kaw:age": 0, powered_bit: false, occupied_bit: false, triggered_bit: false, honey_level: 0, composter_fill_level: 0, persistent_bit: true, redstone_signal: 0, output_lit_bit: false, extinguished: undefined };
/** Behälter kommen leer in den Plan; diese hier tragen etwas, das man sehen soll. */
const TELLING = /_sign$|_banner$|:bed$|flower_pot$|_head$|skull$|decorated_pot$/;
function calm(permutation) {
  const { id } = permutation.type;
  if (id === LOCKED) return unlocked(permutation);
  if (id === "minecraft:lit_furnace" || id === "minecraft:lit_smoker" || id === "minecraft:lit_blast_furnace") return BlockPermutation.resolve(id.replace("lit_", ""), permutation.getAllStates());
  const states = permutation.getAllStates();
  let changed = false;
  for (const name in states) if (CALM[name] !== undefined && states[name] !== CALM[name]) states[name] = CALM[name], changed = true;
  return changed ? BlockPermutation.resolve(id, states) : permutation;
}
/** Nichts davon baut der Baumeister nach: Portale, Feuer, Lava, fließendes Wasser, Befehlsblöcke, Spawner … */
const skipped = ({ type: { id } }, block) => never.has(id) || /lava$|:fire$|soul_fire|portal|piston_arm|piston_head|moving_block|bubble_column|frosted_ice|infested|command_block|structure_block|jigsaw|barrier|bedrock$|light_block/.test(id)
  || LIQUID.test(id) && block.permutation.getState("liquid_depth") !== 0;
const materialOf = id => (precious.has(id) || /_head$|skull$/.test(id) ? 3 : MATERIAL[id] ? MATERIAL[id][0] : -1);
/** Gewachsener Boden: Er bleibt am neuen Bauplatz, wie er ist. */
const isTerrain = id => terrain.has(id) || LIQUID.test(id);

// ------------------------------------------------------------------------------------------------ Bodenlinie und Vorderseite
const SIDES = ["north", "east", "south", "west"];
/** Auf welcher Höhe liegt das Gelände ringsum? Die mittlere Höhe einer Reihe von Säulen gleich neben dem Bereich. */
export function groundLine(dimension, min, max) {
  const heights = [], step = Math.max(1, Math.floor((max.x - min.x + max.z - min.z) / 48));
  const look = (x, z) => {
    for (let y = max.y; y >= min.y - 1; y--) {
      const block = dimension.getBlock({ x, y, z });
      if (!block) return;
      if (block.isAir || /grass$|fern|flower|bush|vine|snow_layer|leaves|torch/.test(block.typeId) && !block.typeId.endsWith("grass_block")) continue;
      if (isTerrain(block.typeId)) heights.push(y);
      return;
    }
  };
  for (let x = min.x - 1; x <= max.x + 1; x += step) look(x, min.z - 1), look(x, max.z + 1);
  for (let z = min.z; z <= max.z; z += step) look(min.x - 1, z), look(max.x + 1, z);
  if (heights.length < 3) return 0;
  heights.sort((a, b) => a - b);
  return Math.max(0, Math.min(GROUND, max.y - min.y, heights[heights.length >> 1] + 1 - min.y));
}
/** Die Seite mit der Haupttür – ohne Tür die, vor der der Zeichner steht. */
export function frontOf(dimension, min, max, ground, viewer) {
  const cx = (min.x + max.x + 1) / 2, cz = (min.z + max.z + 1) / 2, dx = viewer.x - cx, dz = viewer.z - cz, own = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : dz > 0 ? 2 : 0;
  let best = own, least = Infinity;
  for (const at of doorsIn(dimension, min, max, ground)) {
    const far = [at.z - min.z, max.x - at.x, max.z - at.z, at.x - min.x];
    for (let i = 0; i < 4; i++) if (far[i] < least || far[i] === least && i === own) [best, least] = [i, far[i]];
  }
  return best;
}
const doorsIn = (dimension, min, max, ground) => [...dimension.getBlocks(new BlockVolume({ ...min, y: Math.min(max.y, min.y + ground) }, max), { includeTypes: [...DOORS()] }, true).getBlockLocationIterator()];
let doors;
const DOORS = () => doors ??= Object.keys(MATERIAL).filter(id => /_door$/.test(id) && !/trapdoor/.test(id)).concat("minecraft:wooden_door", "minecraft:iron_door").filter((id, i, all) => all.indexOf(id) === i && known(id));
function known(id) {
  try {
    return !!BlockPermutation.resolve(id);
  } catch {
    return false;
  }
}

// ------------------------------------------------------------------------------------------------ Vermessen
const TURNS = [StructureRotation.None, StructureRotation.Rotate90, StructureRotation.Rotate180, StructureRotation.Rotate270];
const STAMP = "kaw:turning";
/** Wie dieser Block in allen vier Vierteldrehungen aussieht – das Spiel dreht ihn, hoch in der Luft über `at`. */
function turned(dimension, at, permutation) {
  const { structureManager } = world, spot = { x: at.x, y: dimension.heightRange.max - 2, z: at.z }, block = dimension.getBlock(spot), before = block.permutation;
  structureManager.delete(STAMP);
  const stamp = structureManager.createEmpty(STAMP, { x: 1, y: 1, z: 1 }, StructureSaveMode.Memory);
  stamp.setBlockPermutation({ x: 0, y: 0, z: 0 }, permutation);
  try {
    return TURNS.map((rotation, r) => {
      if (!r) return permutation.getAllStates();
      structureManager.place(stamp, dimension, spot, { rotation, includeEntities: false });
      return dimension.getBlock(spot).permutation.getAllStates();
    });
  } finally {
    block.setPermutation(before);
    structureManager.delete(STAMP);
  }
}

/** Die Kartenfarbe dieses Blocks für das Bild des Plans (planart.js), als 0xRRGGBB; −1: Er hat keine, man sieht hindurch. */
function tintAt(block) {
  const color = block?.getComponent("minecraft:map_color")?.tintedColor;
  if (!color) return undefined;
  const share = value => Math.round(Math.max(0, Math.min(1, value)) * 255);
  return color.alpha === 0 ? -1 : share(color.red) << 16 | share(color.green) << 8 | share(color.blue);
}

/** Stelle des Bereichs -> Stelle des Plans, dessen Vorderseite nach Norden zeigt. */
const laid = (front, x, z, rx, rz) => (front === 1 ? [z, rx - 1 - x] : front === 2 ? [rx - 1 - x, rz - 1 - z] : front === 3 ? [rz - 1 - z, x] : [x, z]);

/** Eine Stelle als eine einzige Zahl – Lage, Reihe, Spalte, Block (0: ausgehoben): So sind auch hunderttausend schnell sortiert und brauchen wenig Platz. */
const SIDE = 512, MANY = 16384;
const pack = (y, z, x, n) => ((y * SIDE + z) * SIDE + x) * MANY + n;
const unpack = value => {
  const n = value % MANY, at = (value - n) / MANY;
  return [at % SIDE, Math.floor(at / (SIDE * SIDE)), Math.floor(at / SIDE) % SIDE, n];
};

/**
 * Vermisst einen Bereich: { palette: [[id, Baustoff, [Eigenschaften je Drehung], kleines Bauwerk oder 0, Grunddrehung, andere Teile]], cells: [Zahl …], left } – als Generator.
 * Gelände unter der Bodenlinie bleibt, wie es ist (und wo unter ihr Luft ist, wird ein Keller ausgehoben).
 */
export function* measure(id, dimension, min, max, ground, front, progress = () => {}, light = false) {
  const rx = max.x - min.x + 1, ry = max.y - min.y + 1, rz = max.z - min.z + 1, numbers = new Map(), palette = [], cells = [], left = new Map();
  let seen = 0;
  // was zusammengehört (Bett, Tür, Statue, hohe Blume): wo seine anderen Teile stehen
  const mates = ({ x, y, z }, permutation) => {
    const name = permutation.type.id, states = permutation.getAllStates();
    if (name === "minecraft:bed" || name === STRAW) {
      const [dx, dz] = name === STRAW ? STEPS[states["minecraft:cardinal_direction"]] : BED[states.direction ?? 0], way = states.head_piece_bit ? -1 : 1;
      return [[dx * way, 0, dz * way]];
    }
    if (states.upper_block_bit !== undefined) return [[0, states.upper_block_bit ? -1 : 1, 0]];
    if (states["minecraft:multi_block_part"] === undefined) return [];
    const part = states["minecraft:multi_block_part"], out = [];
    for (let k = 0; k < 4; k++) {
      const other = k !== part && dimension.getBlock({ x, y: y + k - part, z });
      if (other && other.typeId === name && other.permutation.getState("minecraft:multi_block_part") === k) out.push([0, k - part, 0]);
    }
    return out;
  };
  const number = (permutation, at) => {
    const name = permutation.type.id, states = JSON.stringify(permutation.getAllStates()), telling = !light && TELLING.test(name), parts = mates(at, permutation), key = `${name}|${states}|${JSON.stringify(parts)}${telling ? `|${at.x},${at.y},${at.z}` : ""}`;
    let n = numbers.get(key);
    if (n === undefined) {
      const all = light ? undefined : turned(dimension, min, permutation), back = (4 - front) & 3, own = light ? [permutation.getAllStates()] : [0, 1, 2, 3].map(r => all[(back + r) & 3]), entry = [name, materialOf(name), own, 0, back, parts.map(([dx, dy, dz]) => {
        const [mx, mz] = turn(back, dx, dz);
        return [mx, dy, mz];
      })];
      if (telling) {
        entry[3] = `kaw:plan_${id}_${palette.length}`;
        world.structureManager.delete(entry[3]);
        // (ein halbes Bett räumt das Spiel sofort weg: beide Teile in einem Bauwerk)
        const other = name === "minecraft:bed" ? { x: at.x + parts[0][0], y: at.y, z: at.z + parts[0][2] } : at;
        const low = { x: Math.min(at.x, other.x), y: at.y, z: Math.min(at.z, other.z) }, high = { x: Math.max(at.x, other.x), y: at.y, z: Math.max(at.z, other.z) };
        world.structureManager.createFromWorld(entry[3], dimension, low, high, { includeEntities: false, saveMode: StructureSaveMode.World });
      }
      entry[6] = tintAt(dimension.getBlock(at));
      n = palette.push(entry) - 1;
      numbers.set(key, n);
    }
    return n;
  };
  /** Es wird nichts daraus: Was schon beiseitegelegt ist (Schilder, Betten), braucht niemand mehr. */
  const drop = why => {
    for (const [, , , structure] of palette) if (structure) world.structureManager.delete(structure);
    throw new Error(why);
  };
  for (let y = 0; y < ry; y++) {
    const below = y < ground;
    for (let z = 0; z < rz; z++) {
      for (let x = 0; x < rx; x++) {
        if (++seen % 700 === 0) {
          progress(seen / (rx * ry * rz));
          yield;
          if (cells.length > limits.blocks) drop("too_much");
        }
        const at = { x: min.x + x, y: min.y + y, z: min.z + z }, block = dimension.getBlock(at);
        if (!block) drop("not_loaded");
        if (block.isAir && !below) continue;
        const [px, pz] = laid(front, x, z, rx, rz);
        if (block.isAir || skipped(block.permutation, block)) {
          if (!block.isAir && !(LIQUID.test(block.typeId) && block.permutation.getState("liquid_depth"))) left.set(block.typeId, (left.get(block.typeId) ?? 0) + 1);
          if (below && block.isAir) cells.push(pack(y, pz, px, 0));
          continue;
        }
        if (below && isTerrain(block.typeId)) continue;
        cells.push(pack(y, pz, px, number(calm(block.permutation), at) + 1));
      }
    }
  }
  return { palette, cells, left };
}

/**
 * Aus den vermessenen Stellen wird der Plan: leere Ränder ab, die Mitte der Grundfläche bei null, alles in Baureihenfolge – Lage für Lage, in jeder erst, was
 * von allein steht, dann, was daran hängt; ein großer Plan in Abschnitten. Generator; gibt { data, size, ground, n, cost, precious }.
 */
export function* composed({ palette, cells }, ground) {
  let count = 0, x0 = SIDE, x1 = -1, z0 = SIDE, z1 = -1, top = 0, bottom = ground;
  for (let i = 0; i < cells.length; i++) {
    if (i % 5000 === 4999) yield;
    const [x, , z, n] = unpack(cells[i]);
    if (n) count++, x0 = Math.min(x0, x), x1 = Math.max(x1, x), z0 = Math.min(z0, z), z1 = Math.max(z1, z);
  }
  if (!count) throw new Error("empty");
  const ox = x0 + Math.floor((x1 - x0) / 2), oz = z0 + Math.floor((z1 - z0) / 2), inside = (x, z) => x >= x0 && x <= x1 && z >= z0 && z <= z1;
  for (let i = 0; i < cells.length; i++) {
    if (i % 5000 === 4999) yield;
    const [x, y, z] = unpack(cells[i]);
    if (inside(x, z)) top = Math.max(top, y), bottom = Math.min(bottom, y);
  }
  const box = [x0 - ox, bottom - ground, z0 - oz, x1 - ox, top - ground, z1 - oz], great = isGreat({ type: "custom", box });
  const kinds = palette.map(([id, material, states, , , mates]) => ({ id, material, mates, state: states[0], hangs: HANGS.test(id), wet: LIQUID.test(id), leans: LEANS.test(id) || LIQUID.test(id) }));
  // ein großer: Was fest steht, entscheidet, zu welchem Abschnitt gehört, was daran hängt
  const solid = new Grid(great ? box : [0, 0, 0, 0, 0, 0]), loose = new Grid(great ? box : [0, 0, 0, 0, 0, 0]), dug = new Grid([box[0], 0, box[2], box[3], 0, box[5]]);
  for (let i = 0; i < cells.length; i++) {
    if (i % 5000 === 4999) yield;
    const [x, y, z, n] = unpack(cells[i]), kind = kinds[n - 1];
    if (!inside(x, z)) continue;
    if (y < ground) dug.add(x - ox, 0, z - oz);
    if (great && kind && !kind.wet) (kind.hangs ? loose : solid).add(x - ox, y - ground, z - oz);
  }
  const { goal, corner, of, count: many } = great ? sorter(box, solid, loose) : { goal: () => 0, corner: () => [0, 0], of: () => 0, count: 1 };
  // sortiert wird eine einzige Zahl: Abschnitt, Wasser zuletzt, Lage, was hängt, Reihe, Spalte, Block
  const keys = new Float64Array(cells.length);
  let used = 0;
  for (let i = 0; i < cells.length; i++) {
    if (i % 2000 === 1999) yield;
    const [x, y, z, n] = unpack(cells[i]), kind = kinds[n - 1];
    if (!inside(x, z)) continue;
    const part = great && kind ? goal(x - ox, y - ground, z - oz, kind) : of(x - ox, z - oz);
    keys[used++] = pack(((part * 2 + (great && kind?.wet ? 1 : 0)) * 256 + y) * 2 + (kind?.hangs ? 1 : 0), z, x, n);
  }
  const order = keys.subarray(0, used).sort();
  yield;
  const parts = Array.from({ length: many }, (_, k) => ({ corner: corner(k), n: 0, need: [0, 0, 0], goods: new Map(), runs: [], foot: [] })), beds = [];
  let door, score = Infinity, last;
  for (let i = 0; i < used; i++) {
    if (i % 3000 === 2999) yield;
    const [px, step, pz, n] = unpack(order[i]), high = Math.floor(step / 2), y = high % 256 - ground, part = parts[Math.floor(high / 512)], x = px - ox, z = pz - oz, kind = kinds[n - 1];
    part.n++;
    if (last && last.part === part && last.y === y && last.z === z && last.n === n && last.x + last.long === x) last.long++;
    else part.runs.push(last = { part, x, y, z, n, long: 1 });
    if (!kind) continue;
    const { id, material, state } = kind;
    if (material === 3) part.goods.set(id, (part.goods.get(id) ?? 0) + 1);
    else if (material >= 0) part.need[material]++;
    if (y === 0 && !kind.leans && !dug.has(x, 0, z)) parts[of(x, z)].foot.push(`${x} ${z}`);
    if ((id === "minecraft:bed" || id === STRAW) && state.head_piece_bit) beds.push([x, y, z]);
    const far = z * 1000 + Math.abs(2 * x) * 4 + y;
    if (/_door$/.test(id) && !/trapdoor/.test(id) && !state.upper_block_bit && far < score) [door, score] = [[x, y, z], far];
  }
  const cost = [0, 0, 0], precious = new Map(), foot = parts.flatMap(part => part.foot), text = part => part.runs.map(run => `${run.x} ${run.y} ${run.z} ${run.n - 1} ${run.long}`).join(",");
  for (const part of parts) {
    part.need[FOUNDATION] += part.foot.length;                            // das Fundament: eine Einheit je Säule
    part.need.forEach((n, m) => (cost[m] += n));
    for (const [id, n] of part.goods) precious.set(id, (precious.get(id) ?? 0) + n);
  }
  const data = { v: 1, box, palette, beds, door };
  if (!great) data.cells = text(parts[0]);
  else {
    data.sample = foot.filter((_, i) => i % Math.max(1, Math.floor(foot.length / 400)) === 0).map(at => at.split(" ").map(Number));
    data.parts = [];
    for (const part of parts) {
      data.parts.push([...part.corner, part.n, part.need, [...part.goods], text(part), part.foot.join(",")]);
      yield;
    }
  }
  return { data, size: [box[3] - box[0] + 1, box[4] - box[1] + 1, box[5] - box[2] + 1], ground: -box[1], n: count, cost, precious: [...precious] };
}

// ------------------------------------------------------------------------------------------------ Der fertige Plan
const ready = new Map();
class Own {
  constructor([id, material, states, structure, base, mates, tint]) {
    Object.assign(this, { id, mates, tint: tint ?? undefined,material: material > 2 ? -1 : material, item: material > 2 ? id : undefined, air: id === "minecraft:air", plant: material < 0 && /sapling|flower|grass$|fern|wheat|carrots|potatoes|beetroot/.test(id), traps: false, water: LIQUID.test(id), states, structure, base, crop: false, turned: [] });
  }

  permutation(r) {
    return this.turned[r] ??= BlockPermutation.resolve(this.id, this.states[r]);
  }

  /** Schilder, Banner, Betten: mit dem, was darauf steht (ein Bett gleich ganz). */
  place(dimension, { x, y, z }, r) {
    const [dx, dz] = this.id === "minecraft:bed" ? turn(r, this.mates[0][0], this.mates[0][2]) : [0, 0];
    world.structureManager.place(this.structure, dimension, { x: x + Math.min(0, dx), y, z: z + Math.min(0, dz) }, { rotation: TURNS[(this.base + r) & 3], includeEntities: false });
  }
}
const AIR = ["minecraft:air", -1, [{}, {}, {}, {}]];
/** Baustoff des Fundaments: Stein */
const FOUNDATION = 1;
/** Eine Liste von Läufen als Stellen: { n, x, y, z, piece } */
function laidOut(text, pieces, air) {
  const runs = text ? text.split(",").map(run => run.split(" ").map(Number)) : [], n = runs.reduce((sum, run) => sum + run[4], 0);
  const x = new Int16Array(n), y = new Int16Array(n), z = new Int16Array(n), p = new Int16Array(n);
  let i = 0;
  for (const [x0, y0, z0, number, long] of runs) for (let k = 0; k < long; k++, i++) [x[i], y[i], z[i], p[i]] = [x0 + k, y0, z0, number];
  return { n, x, y, z, piece: k => pieces[p[k]] ?? air };
}
/** Der Plan zu einer Kennung, wie ihn plans.js braucht; undefined: Es gibt ihn nicht. */
function find(id) {
  if (id === CASTLE) return castle();
  if (ready.has(id)) return ready.get(id);
  const info = index.data.plans[id];
  let data = info && read(world, keyOf(id), undefined);
  if (!data) return void (info && report("Architekt", new Error(`Der Plan ${id} fehlt`)));
  if (!data.parts && isGreat({ type: "custom", box: data.box })) write(world, keyOf(id), (data = divided(data)));
  const pieces = data.palette.map(entry => new Own(entry)), air = new Own(AIR);
  const plan = {
    type: "custom", d: 0, id, name: info.name, box: data.box, cost: info.cost, price: info.price, base: BlockPermutation.resolve("minecraft:cobblestone"), baseMaterial: FOUNDATION, beds: data.beds, door: data.door,
    marks: [], at: {}, precious: info.precious, by: info.authorName, blocks: info.n,
  };
  if (data.parts) {
    Object.assign(plan, {
      n: info.n, print: `${id}/${info.n}`, sample: data.sample,
      parts: data.parts.map(([x, z, n, need, goods, cells, foot]) => {
        const columns = foot ? foot.split(",").map(at => at.split(" ").map(Number)) : [];
        return { corner: [x, z], n, columns: columns.length, need, goods, sheet: () => ({ box: sheetBox([x, z], data.box), ...laidOut(cells, pieces, air), foot: columns, yard: [] }) };
      }),
    });
  } else {
    const all = laidOut(data.cells, pieces, air), dug = new Set(), floor = [];
    for (let i = 0; i < all.n; i++) {
      const piece = all.piece(i);
      if (all.y[i] < 0) dug.add(`${all.x[i]},${all.z[i]}`);
      else if (all.y[i] === 0 && !piece.air && !LEANS.test(piece.id) && !piece.water) floor.push([all.x[i], all.z[i]]);
    }
    Object.assign(plan, all, { foot: floor.filter(([x, z]) => !dug.has(`${x},${z}`)), yard: [], print: `${id}/${all.n}` });
  }
  ready.set(id, plan);
  return plan;
}
/** Ein großer Plan aus einer früheren Fassung: jetzt in Abschnitten. */
function divided({ box, palette, cells }) {
  const all = laidOut(cells, palette.map((_, i) => i), -1), work = composed({ palette, cells: Array.from({ length: all.n }, (_, i) => pack(all.y[i] - box[1], all.z[i] - box[2], all.x[i] - box[0], all.piece(i) + 1)) }, -box[1]);
  for (;;) {
    const { value, done } = work.next();
    if (done) return value.data;
  }
}
customPlans.find = find;

export const plansOf = playerId => Object.entries(index.data.plans).filter(([, info]) => info.author === playerId && !info.hidden).reverse();
const clean = name => String(name ?? "").replace(/[\u0000-\u001f§]/g, "").trim().slice(0, NAME).trim() || "?";

/** Vermisst nebenher; geht es nicht, erfährt der Spieler, warum. */
function* scanning(player, done, measuring) {
  try {
    done(yield* measuring);
  } catch (error) {
    const known = ["empty", "not_loaded", "too_much"].includes(error.message);
    if (!known) report("Architekt", error);
    if (player.isValid) say(player, known ? error.message : "failed");
    done(undefined);
  }
}

/** Zeichnet den Bereich als Plan; das Ergebnis ist seine Kennung – oder undefined (der Spieler weiß dann, warum). */
export async function draw(player, dimension, min, max, { name, ground, front }) {
  if (max.x - min.x >= WIDE || max.z - min.z >= WIDE || max.y - min.y >= HIGH) return say(player, "too_large", WIDE, HIGH);
  if (![[min.x, min.z], [max.x, max.z], [min.x, max.z], [max.x, min.z]].every(([x, z]) => dimension.isChunkLoaded({ x, y: min.y, z }))) return say(player, "not_loaded");
  if (plansOf(player.id).length >= MOST) return say(player, "too_many", MOST);
  const free = player.getGameMode() === "Creative";
  if (!free && countItems(player, PAPER) < 1) return say(player, "no_paper");
  const id = `p${index.data.next++}`;
  index.touch();
  const show = part => player.isValid && actionbar(player, "§b", t("message.kingdomsatwar.architect.scanning", Math.round(part * 100)));
  const drawing = function* () {
    const raw = yield* measure(id, dimension, min, max, ground, front, show);
    return { left: raw.left, ...yield* composed(raw, ground) };
  };
  const plan = await new Promise(done => job(scanning(player, done, drawing()), "Vermessen"));
  if (!plan || !player.isValid) return undefined;
  if (!free && takeItems(player, PAPER, 1) < 1) return say(player, "no_paper");
  const info = { name: clean(name), author: player.id, authorName: player.name, size: plan.size, ground: plan.ground, n: plan.n, cost: plan.cost, precious: plan.precious, price: 9 + Math.floor(plan.n / 8), at: Date.now() };
  write(world, keyOf(id), plan.data);
  index.data.plans[id] = info;
  index.now();
  hand(player, blueprint("custom", 0, id));
  artOf(id, () => find(id)).catch(error => report("Bauplan malen", error));           // (nebenher: Öffnet er gleich das Fenster, liegt das Bild schon da)
  sound(dimension, "ui.cartography_table.take_result", player.location);
  particle(dimension, "wax_on", { x: (min.x + max.x + 1) / 2, y: max.y + 1.2, z: (min.z + max.z + 1) / 2 }, { count: 30, spread: { x: (max.x - min.x) / 3, y: 0.4, z: (max.z - min.z) / 3 } });
  tell(player, "§a", t("message.kingdomsatwar.architect.saved", info.name, plan.size[0], plan.size[1] - plan.ground, plan.size[2], info.n));
  if (plan.left.size) tell(player, "§6", t("message.kingdomsatwar.architect.skipped", countList([...plan.left], 4)));
  return id;
}
/** „3× Spawner, 1× Grundgestein …“, die häufigsten zuerst. */
export const countList = (all, most = 6) => join(...all.sort((a, b) => b[1] - a[1]).slice(0, most).flatMap(([id, n], i) => [i ? ", " : "", t("message.kingdomsatwar.architect.count", n, blockName(id))]), all.length > most ? " …" : "");

// ------------------------------------------------------------------------------------------------ Fenster
const A = "gui.kingdomsatwar.architect.";
on("survey", ({ player, dimension, min, max }) => {
  survey(player, dimension, min, max).catch(error => report("Architekt", error));
});
/** So viele Stellen hat ein Bereich höchstens, den man sich vor dem Zeichnen ansehen kann: Mehr zu vermessen dauert zu lange, um es nach jedem Drehen neu zu tun. */
const GLANCE = 60000;
/** Der Plan, wie er würde – Maße, Kosten und beide Bilder –, ohne dass in der Welt etwas davon bleibt. */
function* glimpse(dimension, min, max, ground, front) {
  const raw = yield* measure("", dimension, min, max, ground, front, undefined, true), { data, ...plan } = yield* composed(raw, ground);
  const pieces = data.palette.map(([id, , , , , , tint]) => ({ id, tint: tint ?? undefined, air: id === "minecraft:air" }));
  const all = laidOut(data.cells ?? data.parts.map(part => part[5]).filter(Boolean).join(","), pieces, { air: true });
  return { ...plan, left: [...raw.left], beds: data.beds.length, door: data.door, art: yield* painted({ box: data.box, door: data.door, ...all }) };
}
/** Das Fenster „Bauplan zeichnen“ wie in Java (client/architect/SavePlanScreen): Ansicht mit der Bodenlinie, Grundriss mit dem Eingang, was der Bau kostet. Vorderseite und Bodenlinie lassen
 *  sich ändern, dann wird neu vermessen; erst „Zeichnen“ fragt nach dem Namen und verbraucht das Papier. */
async function ponder(player, dimension, min, max, ground, front) {
  const most = Math.min(GROUND, max.y - min.y), doors = doorsIn(dimension, min, max, ground).length > 0, given = front;
  const title = german(player) ? "Mein Bauwerk" : "My Building";
  for (;;) {
    const seen = await new Promise(done => job(scanning(player, done, glimpse(dimension, min, max, ground, front)), "Vermessen"));
    if (!seen || !player.isValid) return undefined;
    const free = player.getGameMode() === "Creative", paper = free || countItems(player, PAPER) > 0;
    const next = await list(player, {
      title: t(`${A}title`), page: "blueprint", chart: sheetOf(seen.art, true),
      body: lines(join(t(`${A}front_label`), ": §l", t(`${A}side.${SIDES[front]}`), "§r"), join("§8", t(`${A}${doors && front === given ? "front_door_hint" : "front_hint"}`)), join(t(`${A}ground_label`), ": §l", t(`${A}${ground === 1 ? "layer" : "layers"}`, ground), "§r"), join("§8", t(`${A}ground_hint`))),
      facts: lines(join(`${seen.size[0]} × ${seen.size[1] - seen.ground} × ${seen.size[2]} · `, t(`${A}blocks`, seen.n)), seen.beds > 0 && t("item.kingdomsatwar.blueprint.beds", seen.beds), join("§7", t(`${A}price`), " ", coins(9 + Math.floor(seen.n / 8))),
        needs(seen), seen.left.length > 0 && join("§4", t(`${A}skipped`, countList(seen.left, 2)))),
      entries: [
        { text: join("§l", t(`${A}save`)), info: paper ? join("§8", t(`${A}${free ? "paper_free" : "paper"}`)) : join("§4", t("message.kingdomsatwar.architect.no_paper")), icon: "textures/kaw/item/blueprint_custom", run: () => "draw" },
        { text: t("kaw.town.architect.front.turn"), icon: "textures/ui/refresh_light", run: () => "turn" },
        ground < most && { text: t("kaw.town.architect.ground.up"), icon: "textures/ui/locator_arrow_up", run: () => "up" },
        ground > 0 && { text: t("kaw.town.architect.ground.down"), icon: "textures/ui/locator_arrow_down", run: () => "down" },
        { text: t("kaw.town.stall.close"), run: () => undefined },
      ],
    });
    if (next === "turn") front = (front + 1) & 3;
    else if (next === "up") ground++;
    else if (next === "down") ground--;
    else if (next !== "draw" || !player.isValid) return undefined;
    else if (!paper) return say(player, "no_paper");
    else {
      const answer = await form(player, { title: t(`${A}title`), submit: t(`${A}save`), fields: [{ type: "text", label: t(`${A}name`), value: title }] });
      if (answer) return draw(player, dimension, min, max, { name: answer[0], front, ground });      // (abgebrochen: zurück zum Bild)
      if (!player.isValid) return undefined;
    }
  }
}
export async function survey(player, dimension, min, max) {
  if (max.x - min.x >= WIDE || max.z - min.z >= WIDE || max.y - min.y >= HIGH) return say(player, "too_large", WIDE, HIGH);
  if (!dimension.isChunkLoaded(min) || !dimension.isChunkLoaded(max)) return say(player, "not_loaded");
  const ground = groundLine(dimension, min, max), front = frontOf(dimension, min, max, ground, player.location);
  if (drawn(player) && (max.x - min.x + 1) * (max.y - min.y + 1) * (max.z - min.z + 1) <= GLANCE) return ponder(player, dimension, min, max, ground, front);
  const answer = await form(player, {
    title: t(`${A}title`), submit: t(`${A}save`),
    fields: [
      { type: "text", label: join(t(`${A}name`), "\n§8", t(player.getGameMode() === "Creative" ? `${A}paper_free` : `${A}paper`)), value: german(player) ? "Mein Bauwerk" : "My Building" },
      { type: "choice", label: join(t(`${A}front_label`), "\n§8", t(`${A}front_hint`)), options: SIDES.map(side => t(`${A}side.${side}`)), value: front },
      { type: "slider", label: join(t(`${A}ground_label`), "\n§8", t(`${A}ground_hint`), "§r"), min: 0, max: Math.min(GROUND, max.y - min.y) || 1, value: Math.min(ground, Math.min(GROUND, max.y - min.y) || 1) },
    ],
  });
  if (!answer) return undefined;
  const [name, side, line] = answer;
  return draw(player, dimension, min, max, { name, front: Number(side), ground: Math.round(line) });
}
/**
 * Solange er den Vermessungsstab hält, sieht er wie in Java, was er vermisst: die erste Ecke grün, die zweite blau (vorher die, auf die er zeigt), dazwischen den
 * Bereich in Gold (rot, wenn er zu groß ist) mit seinen Maßen – und steht er fest, die Bodenlinie und einen Pfeil auf die Vorderseite zu.
 */
const ROD = "kingdomsatwar:surveyors_rod", TAGS = ["corner", "size", "size2", "front"], REACH = 6;
const sights = new Map();
const corner = text => {
  if (typeof text !== "string") return undefined;
  const [dimension, x, y, z] = text.split("|");
  return { dimension, x: Number(x), y: Number(y), z: Number(z) };
};
const grown = (a, b, by) => [{ x: Math.min(a.x, b.x) - by, y: Math.min(a.y, b.y) - by, z: Math.min(a.z, b.z) - by }, { x: Math.max(a.x, b.x) + 1 + by, y: Math.max(a.y, b.y) + 1 + by, z: Math.max(a.z, b.z) + 1 + by }];
export function sight(player) {
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  if (!slot?.hasItem() || slot.typeId !== ROD) {
    if (sights.delete(player.id)) for (const name of TAGS) unsign(`${name} ${player.id}`);
    return;
  }
  const texts = ["kaw:first", "kaw:second"].map(key => slot.getDynamicProperty(key)), here = player.dimension.id, [a, b] = texts.map(corner).map(p => (p?.dimension === here ? p : undefined)), key = texts.join();
  let own = sights.get(player.id);
  if (own?.key !== key) sights.set(player.id, (own = { key, since: system.currentTick }));
  const said = new Set(), tag = (name, ...rest) => (said.add(name), label(player, name, ...rest));
  outline(player, own, a, b, tag);
  for (const name of TAGS) if (!said.has(name)) unsign(`${name} ${player.id}`);
}
function outline(player, own, a, b, tag) {
  const { dimension } = player, aim = !b && lookedAt(player, REACH)?.block.location, mark = (p, color) => frame(player, ...grown(p, p, 0.006), color), above = p => ({ x: p.x + 0.5, y: p.y + 1.45, z: p.z + 0.5 });
  // (eben hat der Stab selbst etwas gesagt; und zeigt er auf einen Block, steht es dort)
  const hint = what => !aim && system.currentTick - own.since > 60 && actionbar(player, "§7", t(`kaw.town.architect.hint.${what}`));
  if (!a) {
    if (aim) mark(aim, GREEN), tag("corner", above(aim), t(`${A}corner1`), GREEN, 0.4);
    return void hint("first");
  }
  mark(a, GREEN);
  const end = b ?? aim;
  if (!end) return void hint("second");
  const [low, high] = grown(a, end, 0.012), size = ["x", "y", "z"].map(axis => Math.abs(a[axis] - end[axis]) + 1), fits = size[0] <= WIDE && size[2] <= WIDE && size[1] <= HIGH;
  frame(player, low, high, fits ? GOLD : BAD, b ? 1 : 0.7);
  mark(end, BLUE);
  const mid = { x: (low.x + high.x) / 2, z: (low.z + high.z) / 2 }, eye = player.getHeadLocation(), k = Math.min(6, Math.max(1, Math.hypot(mid.x - eye.x, high.y + 0.75 - eye.y, mid.z - eye.z) / 8)), top = { ...mid, y: high.y + 0.75 + 0.25 * k }, below = { ...mid, y: top.y - 0.42 * k };
  tag("size", top, size.join(" × "), fits ? LABEL : WARN, 0.6);
  if (!fits) return void tag("size2", below, t(`${A}too_large`, WIDE, HIGH), WARN, 0.4);
  if (!b) return void tag("corner", above(end), t(`${A}corner2`), BLUE, 0.4);
  const min = { x: Math.min(a.x, b.x), y: Math.min(a.y, b.y), z: Math.min(a.z, b.z) }, max = { x: Math.max(a.x, b.x), y: Math.max(a.y, b.y), z: Math.max(a.z, b.z) };
  if (own.ground === undefined && dimension.isChunkLoaded(min) && dimension.isChunkLoaded(max)) {
    own.ground = groundLine(dimension, min, max);
    own.front = frontOf(dimension, min, max, own.ground, player.location);
    own.door = doorsIn(dimension, min, max, own.ground).length > 0;
  }
  if (own.ground === undefined) return;
  const y = min.y + own.ground + 0.06, [dx, dz] = [[0, -1], [1, 0], [0, 1], [-1, 0]][own.front], around = [[low.x, low.z], [high.x, low.z], [high.x, high.z], [low.x, high.z]];
  around.forEach(([x, z], i) => stroke(player, { x, y, z }, { x: around[(i + 1) & 3][0], y, z: around[(i + 1) & 3][1] }, GREEN));
  sheet(player, low, high, y, GREEN, 0.18);
  const half = dx ? (high.x - low.x) / 2 : (high.z - low.z) / 2, out = r => ({ x: mid.x + dx * (half + r), y: y + 1, z: mid.z + dz * (half + r) }), tail = out(2.6);
  arrow(player, tail, out(0.25), GREEN);
  tag("front", { ...tail, y: tail.y + 0.55 }, t(`${A}${own.door ? "front_door" : "front"}`), GREEN, 0.4);
  tag("size2", below, t(`${A}save_hint`), PALE, 0.38);
}
every(EVERY, () => {
  for (const player of everyone()) if (player.isValid) sight(player);
}, "Vermessungsstab");

/** Was ein Plan kostet: „40 Holz, 12 Stein“ und die kostbaren Blöcke. */
const needs = info => join(...info.cost.flatMap((n, m) => (n ? [`${n} `, materialName(m), " "] : [])), ...(info.precious.length ? ["\n§6", t(`${A}precious_title`), ": §r", countList([...info.precious])] : []));

/** Eigene Baupläne im Stadtfenster: antippen – eine Abschrift, umbenennen oder löschen. */
extra.count = player => plansOf(player.id).length;
extra.plans = async player => {
  const all = plansOf(player.id);
  // (die Königsburg zu malen dauert drei Sekunden: Bis er sie antippt, ist es geschafft, und dann ist es das für immer)
  if (drawn(player)) artOf(CASTLE, castle).catch(error => report("Bauplan malen", error));
  await list(player, {
    title: t("kaw.town.architect.title"), body: lines(t("message.kingdomsatwar.architect.how"), join("§7", t(`${A}save_hint`))),
    entries: [
      { text: join("§6", t("gui.kingdomsatwar.town.import.royal")), info: join("§8", t("gui.kingdomsatwar.town.import.royal.info")), icon: "textures/kaw/item/gemstone_crown", run: () => royal(player) },
      ...all.map(([id, info]) => ({ text: info.name, info: join("§8", `${info.size[0]} × ${info.size[1] - info.ground} × ${info.size[2]} · `, t(`${A}blocks`, info.n)), icon: "textures/kaw/item/blueprint_custom", run: () => one(player, id, info) })),
      { text: t("kaw.town.architect.rod"), icon: "textures/kaw/item/surveyors_rod", run: () => rod(player) },
      { text: t("kaw.town.stall.close"), run: () => undefined },
    ],
  });
};
function rod(player) {
  hand(player, new ItemStack("kingdomsatwar:surveyors_rod"));
  tell(player, "§7", t("message.kingdomsatwar.architect.how"));
}
/** Die Königsburg: ein fertiger Plan, den jeder abzeichnen darf. */
async function royal(player) {
  const plan = castle(), R = "gui.kingdomsatwar.town.import.royal";
  const chart = drawn(player) && await artOf(CASTLE, () => plan);
  await list(player, {
    title: t(R), page: "blueprint", chart, body:lines(...[1, 2, 3].map(i => t(`${R}.hint${i}`)), "", join("§7", t(`${A}blocks`, plan.n)), join("§7", t(`${A}price`), " ", coins(plan.price)), needs(plan)),
    entries: [
      { text: t("kaw.town.architect.copy"), info: join("§8", t(`${A}paper`)), icon: "textures/items/paper", run: () => copy(player, CASTLE) },
      { text: t("kaw.town.stall.close"), run: () => extra.plans(player) },
    ],
  });
}
async function one(player, id, info) {
  const chart = drawn(player) && await artOf(id, () => find(id));
  await list(player, {
    title: info.name, page: "blueprint", chart, body:lines(join("§7", t(`${A}price`), " ", coins(info.price)), needs(info)),
    entries: [
      { text: t("kaw.town.architect.copy"), info: join("§8", t(`${A}paper`)), icon: "textures/items/paper", run: () => copy(player, id) },
      { text: t("kaw.town.architect.rename"), icon: "textures/items/name_tag", run: async () => {
        const answer = await form(player, { title: info.name, fields: [{ type: "text", label: t(`${A}name`), value: info.name }], submit: t(`${A}save`) });
        if (!answer) return;
        info.name = clean(answer[0]);
        if (ready.has(id)) ready.get(id).name = info.name;
        index.touch();
      } },
      { text: join("§4", t("kaw.town.architect.delete")), icon: "textures/ui/trash", run: async () => {
        if (await confirm(player, { title: info.name, body: t("kaw.town.architect.delete.ask"), yes: t("kaw.town.architect.delete"), no: t("kaw.town.stall.close") })) forget(id);
      } },
      { text: t("kaw.town.stall.close"), run: () => extra.plans(player) },
    ],
  });
}
export function copy(player, id) {
  if (player.getGameMode() !== "Creative" && takeItems(player, PAPER, 1) < 1) return void say(player, "no_paper");
  hand(player, blueprint("custom", 0, id));
  return true;
}
/** Aus dem Verzeichnis nehmen. Steht er noch irgendwo (oder wird gerade gebaut), bleibt er für den Baumeister aufgehoben. */
export function forget(id) {
  const info = index.data.plans[id];
  if (!info) return;
  if (towns().some(town => [...town.buildings, ...town.sites].some(b => b.plan === id))) info.hidden = true;
  else {
    const data = read(world, keyOf(id), undefined);
    for (const [, , , structure] of data?.palette ?? []) if (structure) world.structureManager.delete(structure);
    write(world, keyOf(id), undefined);
    dropArt(id);
    delete index.data.plans[id];
    ready.delete(id);
  }
  index.now();
}
