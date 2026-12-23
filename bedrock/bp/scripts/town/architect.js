// Eigene Baupläne: Mit dem Vermessungsstab tippt man zwei Ecken eines Gebäudes an (gear/things.js), Schleichen + Tippen öffnet dieses Fenster – Name,
// Vorderseite, Bodenlinie –, und gegen ein Blatt Papier wird daraus ein Bauplan wie jeder andere: Der Baumeister stellt das Gebäude in der Siedlung noch
// einmal auf, in jeder Richtung. Ein Plan gehört dem, der ihn gezeichnet hat; er steht unter „Eigene Baupläne“ im Stadtfenster.
//
// Gespeichert wird je Plan ein Eintrag der Welt („kaw:plan:<Kennung>“): die verschiedenen Blöcke mit ihren Eigenschaften in allen vier Drehungen und eine
// Liste [Stelle, Block, wie oft hintereinander]. Wie sich ein Block dreht, weiß nur das Spiel selbst: Beim Zeichnen dreht es jeden einmal hoch über dem
// Gebäude. Was mehr enthält als Eigenschaften (Schrift eines Schilds, Muster eines Banners, Farbe eines Betts), liegt als kleines Bauwerk daneben.
import { BlockPermutation, BlockVolume, ItemStack, StructureRotation, StructureSaveMode, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { count as countItems, hand, price as coins, take as takeItems } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { nameOf as blockName } from "../core/icons.js";
import { confirm, form, list } from "../core/menu.js";
import { everyone } from "../core/everyone.js";
import { book, read, write } from "../core/store.js";
import { actionbar, german, join, lines, t, tell } from "../core/text.js";
import { every, job, report } from "../core/time.js";
import { MATERIAL, PRECIOUS, TERRAIN, UNBUILDABLE } from "../data/town_goods.js";
import { blueprint, line } from "./blueprint.js";
import { customPlans, turn } from "./plans.js";
import { towns } from "./state.js";
import { extra } from "./windows.js";
import { materialName } from "./types.js";

export const WIDE = 320, HIGH = 128;
const MOST = 64, NAME = 32, GROUND = 12, PAPER = "minecraft:paper";
/** Verzeichnis: { next, plans: { id: { name, author, authorName, size: [x, y, z], ground, n, cost, precious, price, hidden } } } */
const index = book("kaw:plans", () => ({ next: 1, plans: {} }));
const keyOf = id => `kaw:plan:${id}`;
const say = (player, key, ...args) => (actionbar(player, "§c", t(`message.kingdomsatwar.architect.${key}`, ...args)), sound(player.dimension, "entity.human_male.no", player.location, { volume: 0.5, pitch: 1.2 }), undefined);

// ------------------------------------------------------------------------------------------------ Was in einen Plan darf
const precious = new Set(PRECIOUS), terrain = new Set(TERRAIN), never = new Set(UNBUILDABLE);
/** Richtung eines Betts -> wo vom Fußteil aus das Kopfteil steht */
const BED = [[0, 1], [-1, 0], [0, -1], [1, 0]];
const LIQUID = /:(flowing_)?(water|lava)$/;
const HANGS = /torch|ladder|door|lantern|chain|candle|carpet|banner|bed$|_sign|button|lever|plate|rail$|flower_pot|vine|tripwire|water|wheat|carrots|potatoes|beetroot|chandelier|frame$|skull|_head$|cocoa|lichen|amethyst_bud|coral_fan|snow_layer/;
/** Erst ohne das, was nur gerade so ist: offen, erleuchtet, gewachsen, unter Strom. */
const CALM = { growth: 0, "kaw:age": 0, powered_bit: false, occupied_bit: false, triggered_bit: false, honey_level: 0, composter_fill_level: 0, persistent_bit: true, redstone_signal: 0, output_lit_bit: false, extinguished: undefined };
/** Behälter kommen leer in den Plan; diese hier tragen etwas, das man sehen soll. */
const TELLING = /_sign$|_banner$|:bed$|flower_pot$|_head$|skull$|decorated_pot$/;
function calm(permutation) {
  const { id } = permutation.type;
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
  const doors = [...DOORS()], from = { ...min, y: Math.min(max.y, min.y + ground) };
  for (const at of dimension.getBlocks(new BlockVolume(from, max), { includeTypes: doors }, true).getBlockLocationIterator()) {
    const far = [at.z - min.z, max.x - at.x, max.z - at.z, at.x - min.x];
    for (let i = 0; i < 4; i++) if (far[i] < least || far[i] === least && i === own) [best, least] = [i, far[i]];
  }
  return best;
}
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

/** Stelle des Bereichs -> Stelle des Plans, dessen Vorderseite nach Norden zeigt. */
const laid = (front, x, z, rx, rz) => (front === 1 ? [z, rx - 1 - x] : front === 2 ? [rx - 1 - x, rz - 1 - z] : front === 3 ? [rz - 1 - z, x] : [x, z]);

/**
 * Vermisst einen Bereich: { size, ground, palette: [[id, Baustoff, [Eigenschaften je Drehung], kleines Bauwerk oder 0, Grunddrehung, andere Teile]], cells: [[x, y, z, Nummer]] …} – als Generator.
 * Gelände unter der Bodenlinie bleibt, wie es ist (und wo unter ihr Luft ist, wird ein Keller ausgehoben).
 */
export function* measure(id, dimension, min, max, ground, front, progress = () => {}) {
  const rx = max.x - min.x + 1, ry = max.y - min.y + 1, rz = max.z - min.z + 1, numbers = new Map(), palette = [], cells = [], left = new Map();
  let seen = 0;
  // was zusammengehört (Bett, Tür, Statue, hohe Blume): wo seine anderen Teile stehen
  const mates = ({ x, y, z }, permutation) => {
    const name = permutation.type.id, states = permutation.getAllStates();
    if (name === "minecraft:bed") {
      const [dx, dz] = BED[states.direction ?? 0], way = states.head_piece_bit ? -1 : 1;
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
    const name = permutation.type.id, states = JSON.stringify(permutation.getAllStates()), telling = TELLING.test(name), parts = mates(at, permutation), key = `${name}|${states}|${JSON.stringify(parts)}${telling ? `|${at.x},${at.y},${at.z}` : ""}`;
    let n = numbers.get(key);
    if (n === undefined) {
      const all = turned(dimension, min, permutation), back = (4 - front) & 3, own = [0, 1, 2, 3].map(r => all[(back + r) & 3]), entry = [name, materialOf(name), own, 0, back, parts.map(([dx, dy, dz]) => {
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
      n = palette.push(entry) - 1;
      numbers.set(key, n);
    }
    return n;
  };
  for (let y = 0; y < ry; y++) {
    const below = y < ground;
    for (let z = 0; z < rz; z++) {
      for (let x = 0; x < rx; x++) {
        if (++seen % 700 === 0) {
          progress(seen / (rx * ry * rz));
          yield;
        }
        const at = { x: min.x + x, y: min.y + y, z: min.z + z }, block = dimension.getBlock(at);
        if (!block) throw new Error("not_loaded");
        if (block.isAir && !below) continue;
        const [px, pz] = laid(front, x, z, rx, rz);
        if (block.isAir || skipped(block.permutation, block)) {
          if (!block.isAir && !(LIQUID.test(block.typeId) && block.permutation.getState("liquid_depth"))) left.set(block.typeId, (left.get(block.typeId) ?? 0) + 1);
          if (below && block.isAir) cells.push([px, y, pz, -1]);
          continue;
        }
        if (below && isTerrain(block.typeId)) continue;
        cells.push([px, y, pz, number(calm(block.permutation), at)]);
      }
    }
  }
  const real = cells.filter(c => c[3] >= 0);
  if (!real.length) throw new Error("empty");
  // leere Ränder abschneiden; die Mitte der Grundfläche liegt bei null
  const low = [0, 2].map(i => Math.min(...real.map(c => c[i]))), high = [0, 2].map(i => Math.max(...real.map(c => c[i]))), size = [high[0] - low[0] + 1, 0, high[1] - low[1] + 1];
  const ox = low[0] + Math.floor((size[0] - 1) / 2), oz = low[1] + Math.floor((size[2] - 1) / 2);
  const inside = cells.filter(c => c[0] >= low[0] && c[0] <= high[0] && c[2] >= low[1] && c[2] <= high[1]).map(([x, y, z, n]) => [x - ox, y - ground, z - oz, n]);
  const top = Math.max(...inside.map(c => c[1])), bottom = Math.min(0, ...inside.map(c => c[1]));
  size[1] = top - bottom + 1;
  return { size, ground: -bottom, palette, cells: inside, left, box: [low[0] - ox, bottom, low[1] - oz, high[0] - ox, top, high[1] - oz] };
}

/** In Baureihenfolge: Lage für Lage, in jeder erst, was von allein steht, dann, was daran hängt. */
function ordered({ palette, cells }) {
  const late = palette.map(([id]) => HANGS.test(id));
  return cells.sort((a, b) => a[1] - b[1] || (late[a[3]] ? 1 : 0) - (late[b[3]] ? 1 : 0) || a[2] - b[2] || a[0] - b[0]);
}
/** Gleiche Blöcke hintereinander auf einmal: [x, y, z, Nummer, wie viele nach rechts] */
function packed(cells) {
  const out = [];
  for (const [x, y, z, n] of cells) {
    const last = out[out.length - 1];
    if (last && last[1] === y && last[2] === z && last[3] === n && last[0] + last[4] === x) last[4]++;
    else out.push([x, y, z, n, 1]);
  }
  return out.map(run => run.join(" ")).join(",");
}

// ------------------------------------------------------------------------------------------------ Der fertige Plan
const ready = new Map();
class Own {
  constructor([id, material, states, structure, base, mates]) {
    Object.assign(this, { id, mates, material: material > 2 ? -1 : material, item: material > 2 ? id : undefined, air: id === "minecraft:air", plant: material < 0 && /sapling|flower|grass$|fern|wheat|carrots|potatoes|beetroot/.test(id), traps: false, water: LIQUID.test(id), states, structure, base, crop: false, turned: [] });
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
/** Der Plan zu einer Kennung, wie ihn plans.js braucht; undefined: Es gibt ihn nicht. */
function find(id) {
  if (ready.has(id)) return ready.get(id);
  const info = index.data.plans[id], data = info && read(world, keyOf(id), undefined);
  if (!data) return void (info && report("Architekt", new Error(`Der Plan ${id} fehlt`)));
  const pieces = data.palette.map(entry => new Own(entry)), air = new Own(AIR), runs = data.cells.split(",").map(run => run.split(" ").map(Number)), n = runs.reduce((sum, run) => sum + run[4], 0);
  const x = new Int16Array(n), y = new Int16Array(n), z = new Int16Array(n), p = new Int16Array(n), dug = new Set(), floor = [];
  let i = 0;
  for (const [x0, y0, z0, number, long] of runs) {
    for (let k = 0; k < long; k++, i++) {
      [x[i], y[i], z[i], p[i]] = [x0 + k, y0, z0, number];
      if (y0 < 0) dug.add(`${x0 + k},${z0}`);
      else if (y0 === 0 && number >= 0 && !HANGS.test(pieces[number].id) && !pieces[number].water) floor.push([x0 + k, z0]);
    }
  }
  const plan = {
    type: "custom", d: 0, id, name: info.name, box: data.box, cost: info.cost, price: info.price, n, x, y, z, piece: k => pieces[p[k]] ?? air, foot: floor.filter(([a, b]) => !dug.has(`${a},${b}`)), yard: [],
    base: BlockPermutation.resolve("minecraft:cobblestone"), baseMaterial: 1, beds: data.beds, door: data.door, marks: [], at: {}, print: `${id}/${n}`, precious: info.precious,
  };
  ready.set(id, plan);
  return plan;
}
customPlans.find = find;

export const plansOf = playerId => Object.entries(index.data.plans).filter(([, info]) => info.author === playerId && !info.hidden).reverse();
const clean = name => String(name ?? "").replace(/[\u0000-\u001f§]/g, "").trim().slice(0, NAME).trim() || "?";

/** Vermisst nebenher; geht es nicht, erfährt der Spieler, warum. */
function* scanning(player, done, measuring) {
  try {
    done(yield* measuring);
  } catch (error) {
    if (!["empty", "not_loaded"].includes(error.message)) report("Architekt", error);
    if (player.isValid) say(player, ["empty", "not_loaded"].includes(error.message) ? error.message : "failed");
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
  const plan = await new Promise(done => job(scanning(player, done, measure(id, dimension, min, max, ground, front, show)), "Vermessen"));
  if (!plan || !player.isValid) return undefined;
  if (!free && takeItems(player, PAPER, 1) < 1) return say(player, "no_paper");
  const cells = ordered(plan), cost = [0, 0, 0], wanted = new Map(), beds = [], real = cells.filter(c => c[3] >= 0);
  let door, score = Infinity;
  for (const [x, y, z, n] of real) {
    const [block, material, states] = plan.palette[n];
    if (material === 3) wanted.set(block, (wanted.get(block) ?? 0) + 1);
    else if (material >= 0) cost[material]++;
    if (block === "minecraft:bed" && states[0].head_piece_bit) beds.push([x, y, z]);
    if (/_door$/.test(block) && !/trapdoor/.test(block) && !states[0].upper_block_bit && z * 1000 + Math.abs(2 * x) * 4 + y < score) [door, score] = [[x, y, z], z * 1000 + Math.abs(2 * x) * 4 + y];
  }
  const info = { name: clean(name), author: player.id, authorName: player.name, size: plan.size, ground: plan.ground, n: real.length, cost, precious: [...wanted], price: 9 + Math.floor(real.length / 8), at: Date.now() };
  write(world, keyOf(id), { v: 1, box: plan.box, palette: plan.palette, cells: packed(cells), beds, door });
  index.data.plans[id] = info;
  const own = find(id);
  cost[own.baseMaterial] += own.foot.length;                              // das Fundament: eine Einheit je Säule
  index.now();
  hand(player, blueprint("custom", 0, id));
  sound(dimension, "ui.cartography_table.take_result", player.location);
  for (let i = 0; i < 30; i++) particle(dimension, "minecraft:wax_particle", { x: min.x + Math.random() * (max.x - min.x + 1), y: max.y + 1.2, z: min.z + Math.random() * (max.z - min.z + 1) });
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
export async function survey(player, dimension, min, max) {
  if (max.x - min.x >= WIDE || max.z - min.z >= WIDE || max.y - min.y >= HIGH) return say(player, "too_large", WIDE, HIGH);
  if (!dimension.isChunkLoaded(min) || !dimension.isChunkLoaded(max)) return say(player, "not_loaded");
  const ground = groundLine(dimension, min, max), front = frontOf(dimension, min, max, ground, player.location);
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
/** Solange er den Vermessungsstab hält, sieht er, was er vermessen hat: den Bereich in Gold, die Bodenlinie in Grün, einen Pfeil an der Vorderseite. */
const ROD = "kingdomsatwar:surveyors_rod", GOLD = { red: 1, green: 0.8, blue: 0.25 }, GREEN = { red: 0.35, green: 0.95, blue: 0.4 };
const sights = new Map();
const corner = text => {
  if (typeof text !== "string") return undefined;
  const [dimension, x, y, z] = text.split("|");
  return { dimension, x: Number(x), y: Number(y), z: Number(z) };
};
function outline(player, a, b, color) {
  const low = { x: Math.min(a.x, b.x), y: Math.min(a.y, b.y), z: Math.min(a.z, b.z) }, high = { x: Math.max(a.x, b.x) + 1, y: Math.max(a.y, b.y) + 1, z: Math.max(a.z, b.z) + 1 };
  const around = [[low.x, low.z], [high.x, low.z], [high.x, high.z], [low.x, high.z]];
  around.forEach(([x, z], i) => {
    const [nx, nz] = around[(i + 1) & 3];
    line(player, { x, y: low.y, z }, { x: nx, y: low.y, z: nz }, color);
    line(player, { x, y: high.y, z }, { x: nx, y: high.y, z: nz }, color);
    line(player, { x, y: low.y, z }, { x, y: high.y, z }, color);
  });
  return { low, high, around };
}
export function sight(player) {
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  if (!slot?.hasItem() || slot.typeId !== ROD) return void sights.delete(player.id);
  const texts = ["kaw:first", "kaw:second"].map(key => slot.getDynamicProperty(key)), [a, b] = texts.map(corner), here = player.dimension.id, key = texts.join();
  let own = sights.get(player.id);
  if (own?.key !== key) sights.set(player.id, (own = { key, since: system.currentTick }));
  const quiet = system.currentTick - own.since < 60;                       // eben hat der Stab selbst etwas gesagt
  if (!a || a.dimension !== here) return void (quiet || actionbar(player, "§7", t("kaw.town.architect.hint.first")));
  if (!b || b.dimension !== here) {
    outline(player, a, a, GOLD);
    return void (quiet || actionbar(player, "§7", t("kaw.town.architect.hint.second")));
  }
  const { low, high, around } = outline(player, a, b, GOLD), top = { x: high.x - 1, y: high.y - 1, z: high.z - 1 };
  if (own.ground === undefined && player.dimension.isChunkLoaded(low) && player.dimension.isChunkLoaded(top)) {
    own.ground = groundLine(player.dimension, low, top);
    own.front = frontOf(player.dimension, low, top, own.ground, player.location);
  }
  if (own.ground !== undefined) {
    const y = low.y + own.ground + 0.03, cx = (low.x + high.x) / 2, cz = (low.z + high.z) / 2, [dx, dz] = [[0, -1], [1, 0], [0, 1], [-1, 0]][own.front];
    around.forEach(([x, z], i) => line(player, { x, y, z }, { x: around[(i + 1) & 3][0], y, z: around[(i + 1) & 3][1] }, GREEN));
    const from = { x: cx + dx * (high.x - low.x) / 2, y, z: cz + dz * (high.z - low.z) / 2 }, tip = { x: from.x + dx * 2, y, z: from.z + dz * 2 };
    line(player, from, tip, GREEN);
    for (const side of [-1, 1]) line(player, tip, { x: tip.x - dx * 0.7 - dz * side * 0.6, y, z: tip.z - dz * 0.7 + dx * side * 0.6 }, GREEN);
  }
  if (!quiet) actionbar(player, "§6", `${high.x - low.x} × ${high.y - low.y} × ${high.z - low.z}`, " §7", t("kaw.town.architect.hint.save"));
}
every(10, () => {
  for (const player of everyone()) if (player.isValid) sight(player);
}, "Vermessungsstab");

/** Was ein Plan kostet: „40 Holz, 12 Stein“ und die kostbaren Blöcke. */
const needs = info => join(...info.cost.flatMap((n, m) => (n ? [`${n} `, materialName(m), " "] : [])), ...(info.precious.length ? ["\n§6", t(`${A}precious_title`), ": §r", countList([...info.precious])] : []));

/** Eigene Baupläne im Stadtfenster: antippen – eine Abschrift, umbenennen oder löschen. */
extra.plans = async player => {
  const all = plansOf(player.id);
  await list(player, {
    title: t("kaw.town.architect.title"), body: all.length ? undefined : lines(t("message.kingdomsatwar.architect.how"), join("§7", t(`${A}save_hint`))),
    entries: [
      ...all.map(([id, info]) => ({ text: info.name, info: join("§8", `${info.size[0]} × ${info.size[1] - info.ground} × ${info.size[2]} · `, t(`${A}blocks`, info.n)), icon: "textures/kaw/item/blueprint", run: () => one(player, id, info) })),
      { text: t("kaw.town.architect.rod"), icon: "textures/kaw/item/surveyors_rod", run: () => rod(player) },
      { text: t("kaw.town.stall.close"), run: () => undefined },
    ],
  });
};
function rod(player) {
  hand(player, new ItemStack("kingdomsatwar:surveyors_rod"));
  tell(player, "§7", t("message.kingdomsatwar.architect.how"));
}
async function one(player, id, info) {
  await list(player, {
    title: info.name, body: lines(join("§7", t(`${A}price`), " ", coins(info.price)), needs(info)),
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
    delete index.data.plans[id];
    ready.delete(id);
  }
  index.now();
}
