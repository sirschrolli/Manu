// Laub fällt, wenn sein Stamm fort ist. Kein Blatt prüft das ständig selbst (in einem Wald wären das Tausende): Wer einen Stamm fällt, stößt die
// Suche an. Sie geht von allen Stämmen ringsum durch das Laub, höchstens sechs Blöcke weit; was sie nicht erreicht, fällt nach und nach.
//
// Wer einen ganzen Hain auf einmal umlegt (ein Bauwerk entsteht, ein Drache tobt), stößt Hunderte Suchen an. Liefen sie nebeneinander, hielte jede das Laub ihrer
// Gegend fest: Einmal waren es so vierzig Megabyte zugleich. Darum läuft immer nur eine, die übrigen warten als bloßer Ort.
import { BlockTypes, BlockVolume, system } from "@minecraft/server";
import { report } from "../core/time.js";
import { randInt } from "../core/vec.js";
import { after, brick, edge, look, work } from "./careful.js";
import { drop, FACES, STEP } from "./ground.js";

const REACH = 6, WIDE = 13, SIDE = 2 * WIDE + 1;
const LOG = /(_log|_wood|_stem|_hyphae)$/, NOT_LOG = /(mushroom|melon|pumpkin)_stem$/;
const isLog = id => LOG.test(id) && !NOT_LOG.test(id);
const isOwnLeaf = id => /^kingdomsatwar:.*leaves$/.test(id);
const loose = b => isOwnLeaf(b.typeId) && b.permutation.getState("kaw:persistent") !== true;

/** Ort des gefällten Stamms -> wann gesucht wird; mehrere Schläge am selben Baum zählen einmal. */
const felled = new Map();

let kinds;
/** Alle Stämme und alles eigene Laub – für die schnelle Suche des Spiels. */
const types = () => (kinds ??= { leaves: BlockTypes.getAll().map(t => t.id).filter(isOwnLeaf), logs: BlockTypes.getAll().map(t => t.id).filter(isLog) });

/** Was in einem Tick fällt: „Welt Tick“ -> x, y, z, x, y, z … (ein eigener Zettel je Blatt wäre bei einem ganzen Hain zu viel) */
const falling = new Map();
function fallLater(dimension, { x, y, z }) {
  const ticks = randInt(10, 500), key = `${dimension.id} ${system.currentTick + ticks}`;
  let list = falling.get(key);
  if (!list) {
    falling.set(key, (list = []));
    after(ticks, () => {
      falling.delete(key);
      for (let i = 0; i < list.length; i += 3) {
        try {
          // (ist es dann nicht mehr geladen, bleibt es eben hängen)
          const b = look(dimension, { x: list[i], y: list[i + 1], z: list[i + 2] });
          if (b && loose(b)) drop(b);
        } catch (error) {
          if (!edge(error)) report("Laub", error);
        }
      }
    }, "Laub");
  }
  list.push(x, y, z);
}

const LEAF = 1, HELD = 2;
function* search(dimension, at) {
  const x0 = at.x - WIDE, x1 = at.x + WIDE, z0 = at.z - WIDE, z1 = at.z + WIDE, y0 = Math.max(dimension.heightRange.min, at.y - WIDE), y1 = Math.min(dimension.heightRange.max - 1, at.y + WIDE);
  const box = new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 });
  const find = includeTypes => dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator();
  // je Block der Gegend ein Feld: nichts, Laub oder Laub, das ein Stamm hält
  const grid = new Uint8Array(SIDE * SIDE * SIDE), field = (x, y, z) => x - x0 + SIDE * (z - z0 + SIDE * (y - y0)), leaves = [];
  let steps = 0;
  for (const p of find(types().leaves)) {
    grid[field(p.x, p.y, p.z)] = LEAF;
    if (Math.max(Math.abs(p.x - at.x), Math.abs(p.y - at.y), Math.abs(p.z - at.z)) <= REACH + 1) leaves.push(p);
  }
  yield;
  if (!leaves.length) return;
  let front = [...find(types().logs)];
  yield;
  for (let d = 1; d <= REACH && front.length; d++) {
    const further = [];
    for (const { x, y, z } of front) {
      for (const face of FACES) {
        const s = STEP[face], px = x + s.x, py = y + s.y, pz = z + s.z;
        if (px < x0 || px > x1 || py < y0 || py > y1 || pz < z0 || pz > z1) continue;
        const i = field(px, py, pz);
        if (grid[i] !== LEAF) continue;
        grid[i] = HELD;
        further.push({ x: px, y: py, z: pz });
        if (++steps % 400 === 0) yield;
      }
    }
    front = further;
  }
  for (const leaf of leaves) if (grid[field(leaf.x, leaf.y, leaf.z)] === LEAF) fallLater(dimension, leaf);
}

/** Orte, an denen noch gesucht wird: [Welt, Ort] */
const waiting = [];
let searching = false;
function* searches() {
  for (let next; (next = waiting.shift());) {
    try {
      yield* search(...next);
    } catch (error) {
      if (!edge(error)) report("Laub", error);
    }
  }
  searching = false;
}

function fell(dimension, at) {
  const k = `${dimension.id} ${at.x >> 2} ${at.y >> 3} ${at.z >> 2}`;
  if (felled.has(k)) system.clearRun(felled.get(k));
  felled.set(k, after(40, () => {
    felled.delete(k);
    waiting.push([dimension, at]);
    if (searching) return;
    searching = true;
    work(searches(), "Laub");
  }, "Laub"));
}

brick("kingdomsatwar:trunk", {
  onBreak({ block: b, brokenBlockPermutation }) {
    if (!isLog(b.typeId) && isLog(brokenBlockPermutation.type.id)) fell(b.dimension, b.location);
  },
});
/** Von Hand gesetztes Laub bleibt. */
brick("kingdomsatwar:leaves", {
  beforeOnPlayerPlace(event) {
    event.permutationToPlace = event.permutationToPlace.withState("kaw:persistent", true);
  },
});
