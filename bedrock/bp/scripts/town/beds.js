// Wer schläft wo, wer arbeitet wo? Betten zählen, wie sie wirklich stehen: Rückt ein Spieler ein Bett in seinem Haus um, zieht der Bewohner mit.
import { BlockVolume } from "@minecraft/server";
import { bounds } from "./plans.js";
import { A, bedsOf, dimensionOf, freeWorkplace, key, plannedBeds, same, save, standing, workplaceOf } from "./state.js";
import { BUILDINGS, JOBS } from "./types.js";

const MOVED = 7;
const BEDS = ["minecraft:bed", "minecraft:straw_bed"];
const stands = block => BEDS.includes(block?.typeId) && block.permutation.getState("head_piece_bit") === true;

/** Sieht nach, welche Betten eines Hauses noch stehen; `undefined`, solange es nicht geladen ist. */
function look(dimension, b) {
  const planned = plannedBeds(b), beds = [], missing = [];
  if (!planned.length) return planned;
  for (const bed of planned) {
    const block = dimension.getBlock({ x: bed[0], y: bed[1], z: bed[2] });
    if (!block) return undefined;
    (stands(block) ? beds : missing).push(bed);
  }
  if (!missing.length) return beds;
  // ein fehlendes Bett: Steht im selben Haus nicht weit davon ein anderes?
  const box = bounds(b), others = [];
  for (const [x, y, z] of missing) {
    const from = { x: Math.max(box.x0, x - MOVED), y: Math.max(box.y0, y - 4), z: Math.max(box.z0, z - MOVED) }, to = { x: Math.min(box.x1, x + MOVED), y: Math.min(box.y1, y + 4), z: Math.min(box.z1, z + MOVED) };
    for (const at of dimension.getBlocks(new BlockVolume(from, to), { includeTypes: BEDS }, true).getBlockLocationIterator()) {
      if (stands(dimension.getBlock(at)) && ![...planned, ...others].some(p => same(p, A(at)))) others.push(A(at));
    }
  }
  for (const gone of missing) {
    const i = others.findIndex(p => Math.abs(p[0] - gone[0]) + Math.abs(p[2] - gone[2]) <= MOVED && Math.abs(p[1] - gone[1]) <= 4);
    if (i >= 0) beds.push(...others.splice(i, 1));
  }
  return beds;
}

/** Sieht in allen Häusern nach den Betten; `true`, wenn sich etwas geändert hat. */
export function checkBeds(town) {
  const dimension = dimensionOf(town);
  let changed = false;
  for (const b of town.buildings) {
    if (b.type === "inn") continue;
    let beds;
    try {
      beds = look(dimension, b);
    } catch {
      continue;                                                           // nicht geladen
    }
    if (!beds) continue;
    if (JSON.stringify(beds) !== JSON.stringify(bedsOf(b))) changed = true;
    standing.set(key(b.at), beds);
  }
  return changed;
}

/** Verteilt Betten und Arbeitsplätze: Leute einer Werkstatt schlafen über ihr, alle anderen im nächsten freien Haus. */
export function settle(town) {
  checkBeds(town);
  const all = [];                                                         // { bed, shop }
  for (const b of town.buildings) for (const bed of bedsOf(b)) all.push({ bed, shop: BUILDINGS[b.type]?.jobs ? key(b.at) : undefined });
  const taken = bed => town.people.some(p => p.bed && same(p.bed, bed));
  for (const p of town.people) {
    if (p.work && !workplaceOf(town, p)) delete p.work;
    if (p.bed && !all.some(({ bed }) => same(bed, p.bed))) delete p.bed;
    if (!p.work && JOBS[p.job].place) {
      const place = freeWorkplace(town, p.job);
      if (place) p.work = key(place.at);
    }
  }
  const free = all.filter(({ bed }) => !taken(bed));
  for (const p of town.people) {
    if (!p.work || p.bed && all.some(({ bed, shop }) => shop === p.work && same(bed, p.bed))) continue;
    const i = free.findIndex(({ shop }) => shop === p.work);
    if (i < 0) continue;
    const [own] = free.splice(i, 1);
    if (p.bed) free.push({ bed: p.bed });
    p.bed = own.bed;
  }
  for (const p of town.people) {
    if (p.bed || !free.length) continue;
    const from = p.work ? p.work.split(",").map(Number) : town.banner;
    const far = ({ bed, shop }) => (bed[0] - from[0]) ** 2 + (bed[1] - from[1]) ** 2 + (bed[2] - from[2]) ** 2 + (shop ? 1e6 : 0);
    free.sort((a, b) => far(a) - far(b));
    p.bed = free.shift().bed;
  }
  save();
}
