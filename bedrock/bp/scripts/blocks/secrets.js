// Geheime Türen: Ein lockeres Buch oder ein Leuchter an der Wand öffnet alles, was im Umkreis von sechs Blöcken verborgen ist – Geheimsteine
// (sie verschwinden), Geheimregale (sie schwingen auf) und Trittsteine (aus der Wand schieben sich Stufen). Noch einmal ziehen schließt es wieder.
//
//   "kingdomsatwar:switch": { "kind": "book" | "sconce" }      "kingdomsatwar:secret": { "kind": "stone" | "shelf" | "step" }
import { BlockPermutation, BlockTypes, BlockVolume } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { changed } from "../core/walk.js";
import { after, brick, look, near } from "./careful.js";
import { swing, whole } from "./doors.js";
import { left, lower, next, OPPOSITE, right, set, short, SIDES, STEP, upper, yields } from "./ground.js";

const REACH = 6, MOST = 32, STAIRS = 24, PULL = 20, DELAY = 4;
const STONE = /^kingdomsatwar:secret_(stone_bricks|mossy_stone_bricks|deepslate_bricks|bricks)$/, SHELF = "kingdomsatwar:secret_shelf";
const STEPSTONE = "kingdomsatwar:step_stone", STAIR = "kingdomsatwar:secret_step";
let ids;
const all = () => (ids ??= BlockTypes.getAll().map(t => t.id).filter(id => STONE.test(id) || id === SHELF || id === STEPSTONE));
const facing = b => upper(b.permutation.getState("minecraft:cardinal_direction"));
const lowest = b => (b.permutation.getState("minecraft:multi_block_part") ?? 0) === 0;
const opened = b => b.permutation.getState(b.typeId === STEPSTONE ? "kaw:wanted" : "kaw:open") === true;

/** Alles, was mit diesem Block zusammenhängt und `same` erfüllt. */
function group(start, same, ways, most = MOST) {
  const found = [], seen = new Set(), queue = [start];
  while (queue.length && found.length < most) {
    const b = queue.shift(), key = `${b.x},${b.y},${b.z}`;
    if (seen.has(key)) continue;
    seen.add(key);
    if (!same(b)) continue;
    found.push(b);
    for (const way of ways) {
      const n = near(b, way.x, way.y, way.z);
      if (n) queue.push(n);
    }
  }
  return found;
}
const ROUND = [...SIDES.map(s => STEP[s]), STEP.Up, STEP.Down];
const stones = b => group(b, n => STONE.test(n.typeId), ROUND);
/** Trittsteine derselben Wand, auch schräg übereinander. */
const chain = b => {
  const front = facing(b), side = STEP[right(front)], ways = [];
  for (const dy of [-1, 0, 1]) for (const ds of [-1, 0, 1]) if (dy || ds) ways.push({ x: side.x * ds, y: dy, z: side.z * ds });
  return group(b, n => n.typeId === STEPSTONE && facing(n) === front, ways, STAIRS);
};

function moveStones(list, open) {
  let moved = false;
  for (const b of list) {
    if (!set(b, { "kaw:open": open })) continue;
    moved = true;
    changed(b.dimension, b.location);
    particle(b.dimension, "block", b.center(), { block: "minecraft:stone_bricks", count: 10, spread: 0.3 });
  }
  if (!moved) return;
  sound(list[0].dimension, open ? "PISTON_CONTRACT" : "PISTON_EXTEND", list[0].center(), { volume: 0.7, pitch: 0.5 });
  sound(list[0].dimension, "GRINDSTONE_USE", list[0].center(), { volume: 0.5, pitch: 0.6 });
}

/** Wohin die Stufe steigt: zum höheren Nachbarn in der Wand, sonst zur Wand hin. */
function climb(b, front) {
  const step = (dy, side) => {
    const s = STEP[side], n = near(b, s.x, dy, s.z);
    return n?.typeId === STEPSTONE && facing(n) === front;
  };
  const l = left(front), r = right(front);
  return step(1, l) ? l : step(1, r) ? r : step(-1, l) ? r : step(-1, r) ? l : OPPOSITE[front];
}
function slide(b) {
  if (b.typeId !== STEPSTONE) return;
  const front = facing(b), out = next(b, front), wanted = opened(b), extended = b.permutation.getState("kaw:extended") === true;
  if (!out || wanted === extended) return;
  if (wanted) {
    if (!yields(out)) return;      // da steht etwas im Weg
    const wet = out.typeId === "minecraft:water";
    out.setPermutation(BlockPermutation.resolve(STAIR, { "minecraft:cardinal_direction": lower(climb(b, front)), "minecraft:vertical_half": "bottom" }));
    if (wet && out.canContainLiquid("Water")) out.setWaterlogged(true);
  } else if (out.typeId === STAIR) out.setType(out.isWaterlogged ? "minecraft:water" : "minecraft:air");
  set(b, { "kaw:extended": wanted });
  changed(out.dimension, out.location);
  sound(b.dimension, wanted ? "PISTON_EXTEND" : "PISTON_CONTRACT", out.center(), { volume: 0.45, pitch: 0.65 + Math.random() * 0.1 });
}
/** Eine Stufe nach der anderen, von unten nach oben (beim Schließen umgekehrt). */
function moveSteps(list, open) {
  const order = [...list].sort((a, b) => (open ? a.y - b.y : b.y - a.y));
  order.forEach((b, i) => {
    set(b, { "kaw:wanted": open });
    after(1 + i * DELAY, () => b.isValid && slide(b), "Trittstein");
  });
}

function moveShelf(b, open) {
  swing(b, open);
  sound(b.dimension, "PISTON_CONTRACT", b.center(), { volume: 0.4, pitch: 0.55 });
  sound(b.dimension, "CHISELED_BOOKSHELF_PICKUP", b.center(), { volume: 0.8, pitch: 0.8 });
}

function operate(b, open) {
  if (b.typeId === STEPSTONE) moveSteps(chain(b), open);
  else if (b.typeId === SHELF) moveShelf(b, open);
  else moveStones(stones(b), open);
}

/** Löst aus, was um diese Stelle verborgen ist; „opened“, „closed“ oder nichts. */
export function trigger(b) {
  const { x, y, z } = b.location, range = b.dimension.heightRange;
  const box = new BlockVolume({ x: x - REACH, y: Math.max(range.min, y - REACH), z: z - REACH }, { x: x + REACH, y: Math.min(range.max - 1, y + REACH), z: z + REACH });
  const found = [...b.dimension.getBlocks(box, { includeTypes: all() }, true).getBlockLocationIterator()].map(at => look(b.dimension, at)).filter(n => n && lowest(n));
  if (!found.length) return undefined;
  const open = found.some(n => !opened(n));
  for (const n of found) if (opened(n) !== open) operate(n, open);
  return open ? "opened" : "closed";
}

const NOISE = { book: [["BOOK_PAGE_TURN", 1, 0.8], ["LEVER_CLICK", 0.4, 0.5]], sconce: [["LEVER_CLICK", 0.5, 0.55], ["CHAIN_PLACE", 0.6, 0.7]] };
brick("kingdomsatwar:switch", {
  onPlayerInteract({ block: b, player }, { params }) {
    if (b.permutation.getState("kaw:pulled")) return;
    set(b, { "kaw:pulled": true });
    b.scheduleNamedTick("kaw_release", PULL);
    for (const [name, volume, pitch] of NOISE[params.kind]) sound(b.dimension, name, b.center(), { volume, pitch });
    if (trigger(b) === "opened" && player?.isValid) emit("feat", { player, id: "adventure/secret_passage" });
  },
  onNamedTick({ block: b, name }, { params }) {
    if (name !== "kaw_release" || !set(b, { "kaw:pulled": false })) return;
    sound(b.dimension, params.kind === "book" ? "CHISELED_BOOKSHELF_PICKUP" : "LEVER_CLICK", b.center(), { volume: 0.4, pitch: params.kind === "book" ? 1.1 : 0.45 });
  },
});

/** Mit Redstone geht es auch: Strom an einem Stück öffnet die ganze Gruppe. */
const strong = list => list.some(b => whole(b).some(part => (part.getRedstonePower() ?? 0) > 0));
brick("kingdomsatwar:secret", {
  onRedstoneUpdate({ block: b, powerLevel, previousPowerLevel }, { params }) {
    if (powerLevel > 0 === previousPowerLevel > 0) return;
    const list = params.kind === "stone" ? stones(b) : params.kind === "step" ? chain(b) : [b], open = strong(list);
    if (list.some(n => opened(n) !== open)) operate(b, open);
  },
  /** Bricht ein Trittstein ab, verschwindet auch seine Stufe. */
  onBreak({ block: b, brokenBlockPermutation: p }) {
    if (p.type.id !== STEPSTONE || !p.getState("kaw:extended")) return;
    const out = next(b, upper(p.getState("minecraft:cardinal_direction")));
    if (out?.typeId === STAIR) out.setType(out.isWaterlogged ? "minecraft:water" : "minecraft:air");
  },
});
