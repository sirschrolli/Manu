// Bäume aus Setzlingen. Die Formen sind dieselben Vorlagen, aus denen die Welt ihre Bäume bekommt (structures/kaw/feature/<art>_<n>); hier werden
// sie Block für Block gesetzt – und nur, wenn der Stamm Platz hat: Kein Baum wächst durch ein Haus.
//
//   sprout(setzling, info)      lässt ihn wachsen; `info` aus GROWS: trees (einer davon), four (vier Setzlinge im Quadrat)
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { TREES } from "../data/block_rules.js";
import { pick, randInt } from "../core/vec.js";
import { look, near, work } from "./careful.js";
import { isLeaves, yields } from "./ground.js";

const SOFT = /(leaves|vine|moss_carpet|cocoa|hanging_moss|fern|mushroom|glow|berries|lantern|sprouts|air)/;
/** Darin darf ein Stamm wurzeln. */
const EARTH = /^(minecraft:(grass_block|dirt|coarse_dirt|dirt_with_roots|podzol|mycelium|mud|moss_block|clay|sand|gravel|farmland|end_stone|stone)|kingdomsatwar:(shadow_(grass|soil|sand|farmland)|fae_(grass|soil)|ender_moss|chorus_moss|ender_mycelium|abyssal_sand|peat|ash_snow_block))$/;

/** Liest eine Vorlage: Stamm (muss Platz haben) und Laub (füllt nur, was frei ist). */
function read(kind, n) {
  const { at: [cx, cy, cz] } = TREES[kind], form = world.structureManager.get(`kaw:feature/${kind}_${n}`);
  if (!form) return undefined;
  const wood = [], crown = [], { x: sx, y: sy, z: sz } = form.size;
  for (let x = 0; x < sx; x++) {
    for (let y = 0; y < sy; y++) {
      for (let z = 0; z < sz; z++) {
        const permutation = form.getBlockPermutation({ x, y, z });
        if (!permutation || permutation.type.id === "minecraft:air" || permutation.type.id === "minecraft:structure_void") continue;
        (SOFT.test(permutation.type.id) ? crown : wood).push({ x: x + cx, y: y + cy, z: z + cz, permutation });
      }
    }
  }
  return { wood, crown };
}

/** Wurzelanläufe liegen am Boden neben dem Stamm: Sie kommen nur dorthin, wo Platz und fester Grund ist, und halten den Baum nicht auf. */
const spread = (cell, thick) => cell.y >= -1 && cell.y <= 1 && (cell.x < 0 || cell.z < 0 || cell.x > thick || cell.z > thick);
function* root(dimension, origin, cells, thick) {
  const seat = (x, z) => x >= 0 && z >= 0 && x <= thick && z <= thick, laid = new Set();
  cells = cells.filter(cell => cell.y >= 0); // tiefer steckt Holz nur in den Vorlagen der Welt: Hier wird geprüft, ob Grund da ist
  cells.sort((a, b) => a.y - b.y || Math.abs(a.x) + Math.abs(a.z) - Math.abs(b.x) - Math.abs(b.z));
  for (const cell of cells) {
    const b = look(dimension, at(origin, cell)), below = look(dimension, at(origin, { ...cell, y: cell.y - 1 }));
    if (!b || !below || !yields(b) || yields(below) || below.isLiquid) continue;
    if (cell.y === 0 && ![[1, 0], [-1, 0], [0, 1], [0, -1]].some(([x, z]) => seat(cell.x + x, cell.z + z) || laid.has(`${cell.x + x},${cell.z + z}`))) continue;
    if (cell.y === 1 && !laid.has(`${cell.x},${cell.z}`)) continue;
    place(dimension, at(origin, cell), cell.permutation);
    if (cell.y === 0) laid.add(`${cell.x},${cell.z}`);
  }
  yield;
}

const at = (origin, cell) => ({ x: origin.x + cell.x, y: origin.y + cell.y, z: origin.z + cell.z });
const place = (dimension, where, permutation) => {
  const target = look(dimension, where);
  if (!target) return;
  const wet = target.typeId === "minecraft:water" || target.isWaterlogged, dyed = permutation.type.id === "kingdomsatwar:shadow_leaves" && ask("tinted", { dimension, at: where, permutation });
  target.setPermutation(dyed || permutation);
  if (wet && !target.isWaterlogged && target.canContainLiquid("Water")) target.setWaterlogged(true);
};

/** Unter den Riesenfichten wird der Boden zu Podsol. */
function* podzol(dimension, origin) {
  for (let i = 0; i < 60; i++) {
    const spot = { x: randInt(-3, 4), z: randInt(-3, 4) };
    for (let y = 1; y > -4; y--) {
      const b = look(dimension, at(origin, { ...spot, y }));
      if (!b || yields(b)) continue;
      if (/^minecraft:(grass_block|dirt|coarse_dirt)$/.test(b.typeId)) b.setType("minecraft:podzol");
      break;
    }
    if (i % 15 === 14) yield;
  }
}

function* build(dimension, origin, kinds, saplings, done) {
  const kind = pick(kinds), { count } = TREES[kind], first = randInt(0, count - 1);
  for (let i = 0; i < Math.min(3, count); i++) {
    const form = read(kind, (first + i) % count);
    yield;
    if (!form) continue;
    const thick = saplings.length > 1 ? 1 : 0, roots = form.wood.filter(cell => spread(cell, thick)), stem = form.wood.filter(cell => !spread(cell, thick));
    let free = true, seen = 0;
    for (const cell of stem) {
      const where = at(origin, cell), b = look(dimension, where);
      if (!b || !(yields(b) || isLeaves(b.typeId) || saplings.some(s => s.x === where.x && s.y === where.y && s.z === where.z) || cell.y < 0 && EARTH.test(b.typeId))) {
        free = false;
        break;
      }
      if (++seen % 60 === 0) yield;
    }
    if (!free) continue;
    for (const s of saplings) {
      const b = look(dimension, s);
      if (b?.typeId.endsWith("_sapling")) b.setType(b.isWaterlogged ? "minecraft:water" : "minecraft:air");
    }
    for (const cell of stem) {
      place(dimension, at(origin, cell), cell.permutation);
      if (++seen % 60 === 0) yield;
    }
    yield* root(dimension, origin, roots, thick);
    for (const cell of form.crown) {
      const b = look(dimension, at(origin, cell));
      if (b && yields(b)) place(dimension, at(origin, cell), cell.permutation);
      if (++seen % 60 === 0) yield;
    }
    if (/^(spruce|pine)_giant$/.test(kind)) yield* podzol(dimension, origin);
    return done?.(true);
  }
  return done?.(false);
}

export function sprout(b, { trees, four }) {
  const { dimension, location: here, typeId } = b;
  let kinds = trees, saplings = [here], origin = here;
  if (four) {
    const same = (x, z) => near(b, x, 0, z)?.typeId === typeId;
    for (const [dx, dz] of [[0, 0], [-1, 0], [0, -1], [-1, -1]]) {
      if (same(dx, dz) && same(dx + 1, dz) && same(dx, dz + 1) && same(dx + 1, dz + 1)) {
        origin = { x: here.x + dx, y: here.y, z: here.z + dz };
        saplings = [[0, 0], [1, 0], [0, 1], [1, 1]].map(([x, z]) => ({ x: origin.x + x, y: origin.y, z: origin.z + z }));
        kinds = four;
        break;
      }
    }
  }
  if (kinds?.length) work(build(dimension, origin, kinds, saplings), "Baum");
}
