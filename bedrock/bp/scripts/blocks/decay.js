// Laub fällt, wenn sein Stamm fort ist. Kein Blatt prüft das ständig selbst (in einem Wald wären das Tausende): Wer einen Stamm fällt, stößt die
// Suche an. Sie geht von allen Stämmen ringsum durch das Laub, höchstens sechs Blöcke weit; was sie nicht erreicht, fällt nach und nach.
import { BlockTypes, BlockVolume, system } from "@minecraft/server";
import { block } from "../core/components.js";
import { report } from "../core/time.js";
import { randInt } from "../core/vec.js";
import { drop, FACES, STEP } from "./ground.js";

const REACH = 6, WIDE = 13;
const LOG = /(_log|_wood|_stem|_hyphae)$/, NOT_LOG = /(mushroom|melon|pumpkin)_stem$/;
const isLog = id => LOG.test(id) && !NOT_LOG.test(id);
const isOwnLeaf = id => /^kingdomsatwar:.*leaves$/.test(id);
const loose = b => isOwnLeaf(b.typeId) && b.permutation.getState("kaw:persistent") !== true;
const key = (x, y, z) => `${x},${y},${z}`;

/** Ort des gefällten Stamms -> wann gesucht wird; mehrere Schläge am selben Baum zählen einmal. */
const felled = new Map();

let kinds;
/** Alle Stämme und alles eigene Laub – für die schnelle Suche des Spiels. */
const types = () => (kinds ??= { leaves: BlockTypes.getAll().map(t => t.id).filter(isOwnLeaf), logs: BlockTypes.getAll().map(t => t.id).filter(isLog) });

function* search(dimension, at) {
  const box = new BlockVolume({ x: at.x - WIDE, y: Math.max(dimension.heightRange.min, at.y - WIDE), z: at.z - WIDE },
    { x: at.x + WIDE, y: Math.min(dimension.heightRange.max - 1, at.y + WIDE), z: at.z + WIDE });
  const find = includeTypes => [...dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator()];
  const ids = new Map(), leaves = [], logs = [];
  let steps = 0;
  for (const p of find(types().leaves)) {
    ids.set(key(p.x, p.y, p.z), true);
    if (Math.max(Math.abs(p.x - at.x), Math.abs(p.y - at.y), Math.abs(p.z - at.z)) <= REACH + 1) leaves.push(p);
  }
  yield;
  if (leaves.length) for (const p of find(types().logs)) logs.push([p.x, p.y, p.z]);
  yield;
  if (!leaves.length) return;
  const reached = new Map();
  let edge = logs;
  for (let d = 1; d <= REACH && edge.length; d++) {
    const further = [];
    for (const [x, y, z] of edge) {
      for (const face of FACES) {
        const s = STEP[face], px = x + s.x, py = y + s.y, pz = z + s.z, k = key(px, py, pz);
        if (ids.get(k) !== true || reached.has(k)) continue;
        reached.set(k, d);
        further.push([px, py, pz]);
        if (++steps % 400 === 0) yield;
      }
    }
    edge = further;
  }
  for (const leaf of leaves) {
    if (reached.has(key(leaf.x, leaf.y, leaf.z))) continue;
    system.runTimeout(() => {
      try {
        const b = dimension.getBlock(leaf);
        if (b && loose(b)) drop(b);
      } catch {
        // nicht mehr geladen: Dann bleibt es eben hängen
      }
    }, randInt(10, 500));
  }
}

function fell(dimension, at) {
  const k = `${dimension.id} ${at.x >> 2} ${at.y >> 3} ${at.z >> 2}`;
  if (felled.has(k)) system.clearRun(felled.get(k));
  felled.set(k, system.runTimeout(() => {
    felled.delete(k);
    system.runJob((function* () {
      try {
        yield* search(dimension, at);
      } catch (error) {
        if (!/unloaded|LocationInUnloaded|boundar/i.test(String(error))) report("Laub", error);
      }
    })());
  }, 40));
}

block("kingdomsatwar:trunk", {
  onBreak({ block: b, brokenBlockPermutation }) {
    if (!isLog(b.typeId) && isLog(brokenBlockPermutation.type.id)) fell(b.dimension, b.location);
  },
});
/** Von Hand gesetztes Laub bleibt. */
block("kingdomsatwar:leaves", {
  beforeOnPlayerPlace(event) {
    event.permutationToPlace = event.permutationToPlace.withState("kaw:persistent", true);
  },
});
