// Baut ein Stück eines Bauwerks nach, das der Weltgenerator am Rand des alten Landes abgeschnitten hat (torn.js) – gedreht, wie der Rest schon steht, und nur in den
// Chunks, in denen es fehlt: roden, ebnen, die Kacheln setzen, die dort hineinreichen. Schilder, Treppenecken und Platzhalter zieht danach anchors.js nach.
//
//   const touched = await patch(place, new Set(["12,-4", "13,-4"]));          // Schlüssel der Chunks, in denen Kacheln gesetzt wurden
//   await patch(place, keys, -1)                                              // nur, was unter dieser Lage des Musters liegt oder beginnt: der Keller
//
// Das Gebiet muss geladen sein (load.js: withLoaded).
import { BlockTypes, StructureRotation, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { footprint, sweep } from "./build.js";
import { SITES } from "./generated/sites.js";
import { clearTrees, level, Relief, weed } from "./ground.js";
import { trace } from "./load.js";
import { cubes, turn, work } from "./pace.js";
import { spin } from "./places.js";
import { Slate } from "./slate.js";

const ROTATIONS = [StructureRotation.None, StructureRotation.Rotate90, StructureRotation.Rotate180, StructureRotation.Rotate270];
const exists = id => BlockTypes.get(id) !== undefined, LAND = new Set(["land", "coast", "edge", "rock"]);

/** Der Grundriss (sites.js: `rows`), gedreht und nur, wo `wanted(x, z)` – wieder als Zeilen: [erste Zeile, von, bis, von, bis, …] */
function turned(rows, q, wanted) {
  const lines = new Map();
  for (let i = 1, c = rows[0]; i < rows.length; i += 2, c++) {
    for (let a = rows[i]; a <= rows[i + 1]; a++) {
      const [x, z] = spin(a, c, q);
      if (!wanted(x, z)) continue;
      const line = lines.get(z);
      if (!line) lines.set(z, [x, x]);
      else [line[0], line[1]] = [Math.min(line[0], x), Math.max(line[1], x)];
    }
  }
  if (!lines.size) return undefined;
  const first = Math.min(...lines.keys()), out = [first];
  for (let z = first; z <= Math.max(...lines.keys()); z++) out.push(...(lines.get(z) ?? [1, 0]));
  return out;
}

export async function patch(place, gone, under) {
  const { dimension, x, y, z, spec, turn: q, box } = place, site = SITES[place.kind], missing = (px, pz) => gone.has(`${px >> 4},${pz >> 4}`), touched = new Set();
  const floor = y - 1 + (site.ground === "rock" ? 31 : 0), sea = site.ground === "seabed", fluid = sea ? "minecraft:water" : undefined;
  const rows = under === undefined && spec.rows?.length && (LAND.has(site.ground) || sea) ? turned(spec.rows, q, (a, c) => missing(x + a, z + c)) : undefined;
  trace("baue nach", place.kind, x, y, z, "gedreht", q, "Chunks", gone.size);
  if (rows) {
    const slate = new Slate(dimension), relief = new Relief(dimension), [x0, z0, x1, z1] = footprint(rows), top = Math.min(floor + 38, dimension.heightRange.max - 1);
    // (was in den übrigen Chunks steht, bleibt unberührt: Für das Ebnen gibt es dort kein Land)
    const here = { dimension, at: (px, pz) => (missing(px, pz) ? relief.at(px, pz) : undefined) };
    const parts = [...gone].map(key => key.split(",").map(Number)).map(([cx, cz]) => [Math.max(cx * 16, x + x0 - 3), Math.max(cz * 16, z + z0 - 3), Math.min(cx * 16 + 15, x + x1 + 3), Math.min(cz * 16 + 15, z + z1 + 3)])
      .filter(([west, north, east, south]) => west <= east && north <= south);
    if (!sea) for (const [west, north, east, south] of parts) await work(clearTrees(slate, west, floor - 2, north, east, top, south, exists), "Roden");
    await work(level(here, rows, x, z, floor, { margin: 9, clear: sea ? 0 : 6, fluid, sea: 62, slate }), "Ebnen");
    const within = (px, py, pz) => {
      const row = pz - z - rows[0];
      return row >= 0 && 2 * row + 2 < rows.length && px - x >= rows[1 + 2 * row] && px - x <= rows[2 + 2 * row] && py > floor;
    };
    for (const [west, north, east, south] of parts) await work(weed(slate, west, floor - 8, north, east, sea ? Math.max(63, floor + 8) : top, south, within), "Mähen");
    await work(slate.carve(), "Gelände");
  }
  await work((function* () {
    for (const [i, [a, b, c]] of spec.tiles.entries()) {
      const tile = !(b >= under) && world.structureManager.get(`kaw:${spec.name}_${i}`);
      if (!tile) continue;
      const { x: w, y: h, z: l } = tile.size, [ax, az] = spin(a, c, q), [bx, bz] = spin(a + w - 1, c + l - 1, q), keys = [];
      const at = { x: x + Math.min(ax, bx), y: y + b, z: z + Math.min(az, bz) }, size = q % 2 ? { x: l, y: h, z: w } : { x: w, y: h, z: l };
      for (let cx = at.x >> 4; cx <= (at.x + size.x - 1) >> 4; cx++) for (let cz = at.z >> 4; cz <= (at.z + size.z - 1) >> 4; cz++) keys.push(`${cx},${cz}`);
      if (!keys.some(key => gone.has(key))) continue;
      yield* turn(dimension, at.x + size.x / 2, at.z + size.z / 2, cubes(at.x, at.y, at.z, size));
      try {
        world.structureManager.place(tile, dimension, at, { rotation: ROTATIONS[q] });
      } catch (error) {
        report(`Kachel ${spec.name}_${i}`, error);
      }
      for (const key of keys) touched.add(key);
      yield;
    }
  })(), "Kacheln");
  await sweep(dimension, [box.x0 - x, box.y0 - y, box.z0 - z, box.x1 - x, box.y1 - y, box.z1 - z], x, y, z);
  return [...touched];
}
