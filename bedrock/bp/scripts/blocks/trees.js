// Bäume aus Setzlingen. Die Formen sind dieselben Vorlagen, aus denen die Welt ihre Bäume bekommt (structures/kaw/feature/<art>_<n>); hier werden
// sie Block für Block gesetzt – und nur, wenn der Stamm Platz hat: Kein Baum wächst durch ein Haus.
//
//   sprout(setzling, info)      lässt ihn wachsen; `info` aus GROWS: trees (einer davon), four (vier Setzlinge im Quadrat)
import { system, world } from "@minecraft/server";
import { TREES } from "../data/block_rules.js";
import { report } from "../core/time.js";
import { pick, randInt } from "../core/vec.js";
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

const at = (origin, cell) => ({ x: origin.x + cell.x, y: origin.y + cell.y, z: origin.z + cell.z });
const place = (dimension, where, permutation) => {
  const target = dimension.getBlock(where), wet = target.typeId === "minecraft:water" || target.isWaterlogged;
  target.setPermutation(permutation);
  if (wet && !target.isWaterlogged && target.canContainLiquid("Water")) target.setWaterlogged(true);
};

function* build(dimension, origin, kinds, saplings, done) {
  const kind = pick(kinds), { count } = TREES[kind], first = randInt(0, count - 1);
  for (let i = 0; i < Math.min(3, count); i++) {
    const form = read(kind, (first + i) % count);
    yield;
    if (!form) continue;
    let free = true, seen = 0;
    for (const cell of form.wood) {
      const where = at(origin, cell), b = dimension.getBlock(where);
      if (!b || !(yields(b) || isLeaves(b.typeId) || saplings.some(s => s.x === where.x && s.y === where.y && s.z === where.z) || cell.y < 0 && EARTH.test(b.typeId))) {
        free = false;
        break;
      }
      if (++seen % 60 === 0) yield;
    }
    if (!free) continue;
    for (const s of saplings) if (dimension.getBlock(s)?.typeId.endsWith("_sapling")) dimension.setBlockType(s, dimension.getBlock(s).isWaterlogged ? "minecraft:water" : "minecraft:air");
    for (const cell of form.wood) place(dimension, at(origin, cell), cell.permutation);
    yield;
    for (const cell of form.crown) {
      const b = dimension.getBlock(at(origin, cell));
      if (b && yields(b)) place(dimension, at(origin, cell), cell.permutation);
      if (++seen % 60 === 0) yield;
    }
    return done?.(true);
  }
  return done?.(false);
}

export function sprout(b, { trees, four }) {
  const { dimension, location: here, typeId } = b;
  let kinds = trees, saplings = [here], origin = here;
  if (four) {
    const same = (x, z) => b.offset({ x, y: 0, z })?.typeId === typeId;
    for (const [dx, dz] of [[0, 0], [-1, 0], [0, -1], [-1, -1]]) {
      if (same(dx, dz) && same(dx + 1, dz) && same(dx, dz + 1) && same(dx + 1, dz + 1)) {
        origin = { x: here.x + dx, y: here.y, z: here.z + dz };
        saplings = [[0, 0], [1, 0], [0, 1], [1, 1]].map(([x, z]) => ({ x: origin.x + x, y: origin.y, z: origin.z + z }));
        kinds = four;
        break;
      }
    }
  }
  const work = build(dimension, origin, kinds, saplings);
  system.runJob((function* () {
    try {
      yield* work;
    } catch (error) {
      report("Baum", error);
    }
  })());
}
