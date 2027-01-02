// Der Bauer: erntet, was reif ist, sät nach, gräbt Zertrampeltes wieder um und pflegt die Pflanzen, damit sie schneller wachsen. Er geht auf den
// Wegen und Rändern und springt nie: Sein Feld bleibt heil.
import { ItemStack, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { particle, sound } from "../../core/fx.js";
import { face } from "../../core/mind.js";
import { STROLL, changed } from "../../core/walk.js";
import { gesture, hold, jobTasks } from "../citizens.js";
import { reach } from "../doorsteps.js";
import { eaters, meal } from "../life.js";
import { planOf, spot } from "../plans.js";
import { dimensionOf, key, workplaceOf } from "../state.js";
import { nutrition, pantry } from "../storage.js";
import { broke } from "../strokes.js";
import { JOBS } from "../types.js";
import { bagCount, carry, closing, deliver, gatherAll, has, haul, jobless, spend, ticks } from "./goods.js";

const RIPE = 7, LOAD = 24;
export const SEEDS = { "minecraft:wheat": "minecraft:wheat_seeds", "minecraft:carrots": "minecraft:carrot", "minecraft:potatoes": "minecraft:potato", "minecraft:beetroot": "minecraft:beetroot_seeds",
  "kingdomsatwar:barley": "kingdomsatwar:barley_seeds", "kingdomsatwar:cabbages": "kingdomsatwar:cabbage_seeds", "kingdomsatwar:onions": "kingdomsatwar:onion", "kingdomsatwar:tomatoes": "kingdomsatwar:tomato_seeds",
  "kingdomsatwar:garlic_crop": "kingdomsatwar:garlic" };
const TILLABLE = new Set(["minecraft:dirt", "minecraft:grass_block", "minecraft:coarse_dirt"]);

const fields = new Map();
/** Alle Pflanzstellen eines Felds: [{ x, y, z, piece }] */
export function cropsOf(b) {
  const name = `${key(b.at)} ${b.type}/${b.d}/${b.r}`;
  let list = fields.get(name);
  if (!list) {
    const p = planOf(b);
    list = [];
    for (let i = 0; i < p.n; i++) if (p.piece(i).crop) list.push({ ...spot(b, [p.x[i], p.y[i], p.z[i]]), piece: p.piece(i), r: b.r });
    fields.set(name, list);
  }
  return list;
}
export const ageOf = block => block.permutation.getState("growth") ?? block.permutation.getState("kaw:age");
export const withAge = (permutation, age) => permutation.withState(permutation.getState("growth") === undefined ? "kaw:age" : "growth", age);

/** Ist hier etwas zu tun? „reif“, „säen“ oder undefined. */
function due(dimension, c) {
  const block = dimension.getBlock(c);
  if (!block) return undefined;
  if (block.typeId === c.piece.id) return ageOf(block) >= RIPE ? "reif" : undefined;
  if (!block.isAir) return undefined;
  const below = block.below(1);
  return below && (below.typeId === "minecraft:farmland" || TILLABLE.has(below.typeId)) ? "säen" : undefined;
}

/** Erntet eine Stelle und sät sie neu ein; gibt die Beute zurück. */
export function reap(dimension, c) {
  const block = dimension.getBlock(c), drops = world.getLootTableManager().generateLootFromBlockPermutation(block.permutation, new ItemStack("minecraft:iron_hoe")) ?? [];
  block.setPermutation(withAge(c.piece.permutation(c.r), 0));
  return drops;
}

const hungryTown = town => (pantry(town) < meal(town) * eaters(town) ? meal(town) : 0);

jobTasks.farmer = function* (body) {
  const { me, town, entity } = body, field = workplaceOf(town, me), dimension = dimensionOf(town);
  if (!field) return yield* jobless(body);
  body.idle = undefined;
  let todo = [], looked = 0;
  for (;;) {
    if (yield* haul(body, hungryTown, nutrition)) continue;
    if (bagCount(me) >= LOAD || bagCount(me) && closing(me)) {
      yield* deliver(body);
      yield 10;
      continue;
    }
    if (!todo.length && looked <= 0) {
      const all = cropsOf(field);
      for (let i = 0; i < all.length; i++) {
        if (due(dimension, all[i])) todo.push(all[i]);
        if (i % 40 === 39) yield 1;
      }
      looked = 6;
    }
    hold(body, JOBS.farmer.tool);
    if (!todo.length) {
      looked--;
      yield* tend(body, dimension, field);
      continue;
    }
    const p = entity.location;
    todo.sort((a, b) => (a.x - p.x) ** 2 + (a.z - p.z) ** 2 - (b.x - p.x) ** 2 - (b.z - p.z) ** 2);
    const c = todo.shift(), what = due(dimension, c);
    if (!what) continue;
    yield* reach(body, { x: c.x + 0.5, y: c.y, z: c.z + 0.5 }, { speed: STROLL * 1.2, reach: 1.8, patience: 500, fields: true });
    face(entity, { x: c.x + 0.5, y: c.y, z: c.z + 0.5 });
    gesture(entity, "hoe");
    yield ticks(body, 16);
    if (due(dimension, c) !== what) continue;
    const seed = SEEDS[c.piece.id];
    if (what === "reif") {
      broke(dimension, c, c.piece.id);
      gatherAll(me, reap(dimension, c));
      if (seed && has(me, seed)) spend(me, seed);
    } else {
      const block = dimension.getBlock(c), below = block.below(1);
      if (below.typeId !== "minecraft:farmland") {
        below.setType("minecraft:farmland");
        sound(dimension, "HOE_TILL", below.location, { volume: 0.9 });
      }
      block.setPermutation(withAge(c.piece.permutation(c.r), 0));
      changed(dimension, c);
      sound(dimension, "CROP_PLANTED", c, { volume: 0.8 });
    }
    yield 2;
  }
};

/** Nichts reif: Er pflegt die Pflanzen – jede dritte wächst dabei ein Stück. */
function* tend(body, dimension, field) {
  const crops = cropsOf(field), c = crops[Math.floor(Math.random() * crops.length)];
  if (!c) return yield 60;
  yield* reach(body, { x: c.x + 0.5, y: c.y, z: c.z + 0.5 }, { speed: STROLL, reach: 1.8, patience: 400, fields: true });
  face(body.entity, { x: c.x + 0.5, y: c.y, z: c.z + 0.5 });
  gesture(body.entity, "hoe");
  const block = dimension.getBlock(c);
  if (block?.typeId === c.piece.id && ageOf(block) < RIPE) {
    particle(dimension, "happy_villager", { x: c.x + 0.5, y: c.y + 0.4, z: c.z + 0.5 }, { count: 3, spread: { x: 0.25, y: 0.2, z: 0.25 } });
    if (Math.random() < 0.34) {
      block.setPermutation(withAge(block.permutation, ageOf(block) + 1));
      emit("plant_fed", { dimension, location: c });
    }
  }
  yield 60;
}
export { carry };
