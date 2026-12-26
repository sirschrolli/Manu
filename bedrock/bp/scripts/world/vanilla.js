// Minecrafts eigene Bauwerke: Unsere Welt hat ihre eigenen, darum soll es sie nicht geben – so ist es auch in der Java-Mod. In neuem Land entstehen die
// meisten gar nicht erst (tools/kaw/lands.py). Nur nach den Portalruinen fragt der Erzeuger kein Biom, sie stehen überall. Diese Datei rechnet nach, wo
// (Minecraft würfelt das aus dem Startwert der Welt; `/locate` nennt dieselben Stellen), und räumt jede weg, bevor jemand hinkommt.
//
//   ruinIn("overworld", x0, z0, x1, z1)      liegt in diesem Kasten eine Portalruine (oder lag eine)? Kostet nichts, lädt nichts.
//
// Geräumt wird nur in neuem Land und nur, wo noch kein Spieler war. Was in alten Welten schon steht, nimmt der Spielleiter fort (oldworld.js).
import { BlockVolume, world } from "@minecraft/server";
import { everyoneIn } from "../core/everyone.js";
import { isNewLand } from "../core/lands.js";
import { book } from "../core/store.js";
import { every, job, report } from "../core/time.js";
import { BASE, breath, LEVEL, UPON, Wound } from "./heal.js";
import { comingIn } from "./grid.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { work } from "./pace.js";
import { BUILDING, CELL, isSettled, placesNear } from "./places.js";
import { Slate } from "./slate.js";

// ------------------------------------------------------------------------------------------------ Wo Minecraft baut
/** Minecrafts Zufall (Mersenne-Twister): die ersten `n` Zahlen nach diesem Startwert */
function draws(start, n) {
  const m = new Uint32Array(398 + n), out = [];
  m[0] = start;
  for (let i = 1; i < m.length; i++) m[i] = Math.imul(1812433253, m[i - 1] ^ (m[i - 1] >>> 30)) + i;
  for (let i = 0; i < n; i++) {
    const y = (m[i] & 0x80000000) | (m[i + 1] & 0x7fffffff);
    let v = m[i + 397] ^ (y >>> 1) ^ (y & 1 ? 0x9908b0df : 0);
    v ^= v >>> 11;
    v ^= (v << 7) & 0x9d2c5680;
    v ^= (v << 15) & 0xefc60000;
    out.push((v ^ (v >>> 18)) >>> 0);
  }
  return out;
}

/** Art -> [Salz, Weite des Rasters, Spielraum darin (Chunks), Mittel aus zwei Würfen?] */
const GRIDS = {
  village: [10387312, 34, 26, true], outpost: [165745296, 80, 56, true], temple: [14357617, 32, 24, false], monument: [10387313, 32, 27, true], mansion: [10387319, 80, 60, true],
  ruins: [14357621, 20, 12, false], shipwreck: [165745295, 24, 20, false], portal: [40552231, 40, 25, false],
};
let seed;
const known = new Map();
/** Der Chunk, in dem Minecraft in diesem Feld seines Rasters baut (wenn das Land dort passt): [cx, cz] */
function chunkIn(grid, rx, rz) {
  const key = `${grid} ${rx} ${rz}`;
  let found = known.get(key);
  if (found) return found;
  const [salt, spacing, room, twice] = GRIDS[grid];
  seed ??= Number(BigInt.asUintN(32, BigInt(world.seed)));
  // (es zählen nur die unteren 32 Bit von rx · 341873128712 + rz · 132897987541 + Startwert + Salz)
  const rolls = draws((Math.imul(rx, 2570712328) + Math.imul(rz, 4048968661) + seed + salt) >>> 0, twice ? 4 : 2).map(v => v % room);
  const [x, z] = twice ? [(rolls[0] + rolls[1]) >> 1, (rolls[2] + rolls[3]) >> 1] : rolls;
  if (known.size > 4000) known.clear();
  known.set(key, (found = [rx * spacing + x, rz * spacing + z]));
  return found;
}
/** Alle Stellen in einem Kasten (Blöcke), an denen Minecraft so etwas gebaut haben könnte: { x, z } ist die Ecke des Chunks, `key` das Feld im Raster. */
export function* spots(grid, { x0, z0, x1, z1 }) {
  const wide = GRIDS[grid][1] * 16;
  for (let rx = Math.floor(x0 / wide); rx <= Math.floor(x1 / wide); rx++) {
    for (let rz = Math.floor(z0 / wide); rz <= Math.floor(z1 / wide); rz++) {
      const [cx, cz] = chunkIn(grid, rx, rz), x = cx * 16, z = cz * 16;
      if (x >= x0 && x <= x1 && z >= z0 && z <= z1) yield { x, z, key: `${rx},${rz}` };
    }
  }
}

// ------------------------------------------------------------------------------------------------ Portalruinen
/** So weit reicht eine Ruine von der Ecke ihres Chunks: Sie dreht sich um diese Ecke, und rundherum liegen dreizehn Blöcke weit Netherrack und Magma. */
const REACH = 26;
/** Liegt in diesem Kasten eine Portalruine (oder lag eine)? */
export function ruinIn(name, x0, z0, x1, z1) {
  if (name !== "overworld") return false;
  for (const _ of spots("portal", { x0: x0 - REACH, z0: z0 - REACH, x1: x1 + REACH, z1: z1 + REACH })) return true;
  return false;
}

const mc = names => names.split(" ").map(name => `minecraft:${name}`);
/** Woran man sie erkennt: Netherrack gibt es sonst nirgends in der Oberwelt */
const ROCK = { includeTypes: mc("netherrack magma") }, SIGN = { includeTypes: mc("netherrack") };
const WALLS = { includeTypes: mc("obsidian crying_obsidian gold_block stone_bricks mossy_stone_bricks cracked_stone_bricks chiseled_stone_bricks stone_brick_stairs mossy_stone_brick_stairs stone_brick_slab mossy_stone_brick_slab "
  + "stone_brick_double_slab mossy_stone_brick_double_slab stone_brick_wall mossy_stone_brick_wall chest iron_bars vine jungle_leaves cobblestone normal_stone_slab normal_stone_double_slab smooth_stone_slab smooth_stone_double_slab polished_blackstone_bricks cracked_polished_blackstone_bricks "
  + "chiseled_polished_blackstone polished_blackstone polished_blackstone_stairs polished_blackstone_brick_stairs polished_blackstone_brick_slab polished_blackstone_slab polished_blackstone_wall "
  + "polished_blackstone_brick_wall blackstone blackstone_stairs blackstone_slab blackstone_wall gilded_blackstone") };
const BUBBLES = { includeTypes: mc("bubble_column") };
const LAVA = { includeTypes: mc("lava flowing_lava fire") }, HOLLOW = { includeTypes: mc("air lava flowing_lava water flowing_water bubble_column seagrass kelp netherrack magma") };
const LOOSE = /:(?:vine|jungle_leaves|cobblestone)$/, HIGHEST = 200;

/** Alle Blöcke einer Sorte in einem Kasten, 16 × 16 × 32 auf einmal */
function* find(dimension, [x0, y0, z0, x1, y1, z1], filter, rest, fn) {
  for (let y = y0; y <= y1; y += 32) {
    for (let x = x0; x <= x1; x += 16) {
      for (let z = z0; z <= z1; z += 16) {
        const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
        for (const at of dimension.getBlocks(box, filter, true).getBlockLocationIterator()) fn(at);
        yield* rest();
      }
    }
  }
}

/** Wo genau steht sie? Der Kasten um den Netherrack, von der Ecke ihres Chunks aus gesucht; undefined: Hier ist keine (mehr). */
export function* findRuin(dimension, { x, z }, rest = breath(1)) {
  let y0 = 999, y1 = -999;
  // Die Mitte liegt höchstens zwölf Blöcke neben der Ecke: In dem Würfelturm darum steckt immer ein Stück davon
  yield* find(dimension, [x - 8, -64, z - 8, x + 7, HIGHEST, z + 7], SIGN, rest, at => {
    y0 = Math.min(y0, at.y);
    y1 = Math.max(y1, at.y);
  });
  if (y1 < y0) return undefined;
  let sx = 0, sz = 0, n = 0;
  const box = { x0: 1e9, z0: 1e9, x1: -1e9, z1: -1e9 };
  yield* find(dimension, [x - REACH, Math.max(-64, y0 - 12), z - REACH, x + REACH, y1 + 12, z + REACH], SIGN, rest, at => {
    sx += at.x;
    sz += at.z;
    n++;
    box.x0 = Math.min(box.x0, at.x);
    box.x1 = Math.max(box.x1, at.x);
    box.z0 = Math.min(box.z0, at.z);
    box.z1 = Math.max(box.z1, at.z);
    y0 = Math.min(y0, at.y);
    y1 = Math.max(y1, at.y);
  });
  return { ...box, y0, y1, x: Math.round(sx / n), z: Math.round(sz / n) };
}

/** Nimmt eine Portalruine fort und heilt das Land. Alles ringsum muss geladen sein (`around`). `spared(x, z)`: Diese Säulen gehören zu etwas anderem. */
export function* clearRuin(dimension, ruin, { most = 1, spared = () => false } = {}) {
  const { x, z, y0, y1 } = ruin, rest = breath(most), wound = new Wound(dimension, around(ruin), { most }), core = { x0: x, z0: z, x1: x, z1: z, y1 };
  // erst das Mauerwerk: Sein Grundriss sagt, wo niemand mehr weiß, wie hoch der Boden lag
  const walls = [], stones = [];
  yield* find(dimension, [x - 12, Math.max(-64, y0 - 1), z - 12, x + 12, y1 + 20, z + 12], WALLS, rest, at => walls.push(at));
  for (const at of walls) {
    if (LOOSE.test(dimension.getBlock(at)?.typeId ?? "")) {
      stones.push([at, UPON]);
      continue;
    }
    stones.push([at, BASE]);
    core.x0 = Math.min(core.x0, at.x);
    core.x1 = Math.max(core.x1, at.x);
    core.z0 = Math.min(core.z0, at.z);
    core.z1 = Math.max(core.z1, at.z);
    core.y1 = Math.max(core.y1, at.y);
  }
  const within = (at, more = 0) => at.x >= core.x0 - more && at.x <= core.x1 + more && at.z >= core.z0 - more && at.z <= core.z1 + more;
  const take = (at, how) => {
    if (!spared(at.x, at.z)) wound.take(at.x, at.y, at.z, how);
  };
  // (Laub und Ranken gehören nur dazu, wo sie auf ihr wachsen: Der Dschungel daneben behält seine)
  for (const [at, how] of stones) if (how === BASE || within(at, 1)) take(at, how);
  const box = [wound.x0, Math.max(-64, y0 - 1), wound.z0, wound.x1, y1 + 1, wound.z1];
  const vents = new Set();
  yield* find(dimension, box, ROCK, rest, at => {
    if (Math.abs(at.x - x) + Math.abs(at.z - z) > 22) return;
    take(at, within(at, 1) ? BASE : LEVEL);
    vents.add(at.x * 65536 + at.z);
  });
  // (über Magma sprudelt das Wasser)
  yield* find(dimension, [box[0], y0, box[2], box[3], 62, box[5]], BUBBLES, rest, at => {
    if (vents.has(at.x * 65536 + at.z)) take(at, UPON);
  });
  yield* find(dimension, [core.x0 - 6, Math.max(-64, y0 - 4), core.z0 - 6, core.x1 + 6, core.y1 + 1, core.z1 + 6], LAVA, rest, at => take(at, within(at) ? BASE : UPON));
  const slate = new Slate(dimension), healed = yield* wound.heal(slate);
  yield* slate.carve();
  // Steckt sie im Fels, ist ihre Kammer noch offen: Unter heilem Boden füllt sie sich wieder mit Stein
  let buried = 0;
  for (let px = core.x0 - 1; px <= core.x1 + 1; px++) {
    for (let pz = core.z0 - 1; pz <= core.z1 + 1; pz++) {
      const i = wound.index(px, pz), roof = i < 0 ? -999 : Math.min(core.y1 + 2, wound.ground[i] - 1);
      if (roof <= y0 || spared(px, pz)) continue;
      buried++;
      if (y0 < 0) dimension.fillBlocks(new BlockVolume({ x: px, y: y0, z: pz }, { x: px, y: Math.min(roof, -1), z: pz }), "minecraft:deepslate", { blockFilter: HOLLOW });
      if (roof >= 0) dimension.fillBlocks(new BlockVolume({ x: px, y: Math.max(y0, 0), z: pz }, { x: px, y: roof, z: pz }), "minecraft:stone", { blockFilter: HOLLOW });
    }
    yield* rest();
  }
  return { healed, buried, core };
}
/** So viel Land muss rings um eine Ruine geladen sein */
export const around = ruin => ({ x0: Math.min(ruin.x0, ruin.x - 12) - 8, z0: Math.min(ruin.z0, ruin.z - 12) - 8, x1: Math.max(ruin.x1, ruin.x + 12) + 8, z1: Math.max(ruin.z1, ruin.z + 12) + 8 });

// ------------------------------------------------------------------------------------------------ Räumen, bevor jemand hinkommt
/** Erledigte Ruinen: Feld im Raster -> GONE (geräumt, oder da war keine) oder KEPT (altes Land, oder ein Spieler war zuerst da: Dann bleibt sie für immer) */
const ruins = book("kaw:ruinen", () => ({}));
const GONE = 1, KEPT = 2;
/** So nah an ihrer Ecke war ein Spieler „in ihren Chunks“; von hier an wird geräumt, auch wenn ihr Land dafür erst entsteht; so weit wird vorausgesehen */
const THERE = 30, NEAR = 130, AHEAD = 340;
const OVERWORLD = "minecraft:overworld";
const mark = (key, how) => {
  ruins.data[key] = how;
  ruins.touch();
};
const far = (at, { x, z }) => Math.max(Math.abs(at.x - x), Math.abs(at.z - z));
const nearest = spot => Math.min(...everyoneIn(OVERWORLD).map(player => far(player.location, spot)));

/** Ist ihr Land schon da, weil jemand bis dorthin sehen kann? Dann kostet es nichts mehr, und sie kann gleich weg. */
function there(dimension, { x, z }) {
  for (const a of [-REACH, REACH]) for (const b of [-REACH, REACH]) if (!dimension.isChunkLoaded({ x: x + a, y: 64, z: z + b })) return false;
  return true;
}

/** Was von uns hier steht, bleibt unberührt – auch, was der Weltgenerator gerade erst gesetzt hat und noch in keinem Verzeichnis steht: spared(x, z). Nur
 *  Vorgemerktes zählt nicht (da steht noch nichts, die Ruine darf ganz verschwinden), und auch nicht, was tief unter ihr oder hoch darüber liegt. */
function* ours(dimension, ruin, except) {
  const near = placesNear(dimension, ruin, 260, undefined, true).filter(place => place.entry.s >= BUILDING && place.id !== except).map(place => place.box);
  const own = near.filter(b => b.y1 >= ruin.y0 - 6 && b.y0 <= ruin.y1 + 20);
  for (const { natural, box } of yield* comingIn(dimension, around(ruin))) if (natural) own.push(box);
  return (px, pz) => own.some(b => px >= b.x0 - 2 && px <= b.x1 + 2 && pz >= b.z0 - 2 && pz <= b.z1 + 2);
}
/** Bevor der Bauhof in diesem Kasten baut (alles darin ist geladen): Eine Portalruine verschwindet zuerst, sonst stünde sie nachher mitten im Dorf.
 *  `except`: Kennung des Orts, der hier entstehen soll */
export function* makeWay(dimension, box, except) {
  if (dimension.id !== OVERWORLD || !ruins.data.since) return;
  for (const spot of spots("portal", box)) {
    if (ruins.data[spot.key] || busy === spot.key || nearest(spot) < THERE || !isNewLand(dimension, { x: spot.x, y: 64, z: spot.z })) continue;
    const ruin = yield* findRuin(dimension, spot), land = ruin && around(ruin);
    // (ragt sie über den Kasten hinaus, kommt sie später an die Reihe)
    if (ruin && (land.x0 < box.x0 || land.z0 < box.z0 || land.x1 > box.x1 || land.z1 > box.z1)) continue;
    if (ruin) yield* clearRuin(dimension, ruin, { spared: yield* ours(dimension, ruin, except) });
    mark(spot.key, GONE);
    trace("Ruine vor dem Bau", spot.key, spot.x, spot.z);
  }
}

/** Räumt eine Ruine ({ x, z, key } aus `spots`): Erst wird nachgesehen, wo sie genau steht, dann ist nur noch das geladen, was sie berührt. */
export async function clear(dimension, spot) {
  const { x, z, key } = spot;
  let how = GONE;
  await withLoaded(dimension, { x0: x - 16, z0: z - 16, x1: x + 15, z1: z + 15 }, async narrow => {
    if (![[0, 0], [-16, -16], [15, -16], [-16, 15], [15, 15]].every(([a, b]) => isNewLand(dimension, { x: x + a, y: 64, z: z + b }))) return void (how = KEPT);
    const ruin = await work(findRuin(dimension, spot), "Ruine suchen");
    if (!ruin) return;
    await narrow(around(ruin));
    if (nearest(spot) < THERE) return void (how = KEPT);
    const done = await work(clearRuin(dimension, ruin, { spared: await work(ours(dimension, ruin), "Nachbarn") }), "Ruine räumen");
    trace("Ruine", key, ruin.x, ruin.y0, ruin.z, done?.healed, done?.buried ? "im Fels" : "");
  }, "ruine");
  mark(key, how);
}

/** Was vor dieser Fassung schon erkundet war, bleibt, wie es ist (seitdem merkt sich `look`, wo jemand war). */
function* old() {
  for (const id of world.getDynamicPropertyIds()) {
    const [, lx, lz] = /^kaw:orte\/overworld\/(-?\d+),(-?\d+)$/.exec(id) ?? [];
    if (lx === undefined) continue;
    for (let i = 0; i < 256; i++) {
      if (i % 32 === 0) yield;
      const cx = Number(lx) * 16 + (i >> 4), cz = Number(lz) * 16 + (i & 15);
      if (!isSettled("overworld", cx, cz)) continue;
      for (const { key } of spots("portal", { x0: cx * CELL - REACH, z0: cz * CELL - REACH, x1: (cx + 1) * CELL + REACH, z1: (cz + 1) * CELL + REACH })) ruins.data[key] = KEPT;
    }
  }
  ruins.data.since = 1;
  ruins.touch();
}

let busy = false;
/** Für Proben: `true` hält den Räumer an */
export const hold = { on: false };
/** Alle anderthalb Sekunden: Wer war wo, und welche Ruine ist als Nächste dran? */
function look() {
  const players = everyoneIn(OVERWORLD);
  if (!players.length || hold.on || !ruins.data.since) return;
  const dimension = players[0].dimension, { data } = ruins;
  let best, low = Infinity;
  for (const { location } of players) {
    for (const spot of spots("portal", { x0: location.x - AHEAD, z0: location.z - AHEAD, x1: location.x + AHEAD, z1: location.z + AHEAD })) {
      if (data[spot.key]) continue;
      const d = far(location, spot);
      if (d < THERE) {
        if (busy !== spot.key) mark(spot.key, KEPT);
      } else if (d < low && !busy && (d <= NEAR || there(dimension, spot))) [best, low] = [spot, d];
    }
  }
  if (!best) return;
  busy = best.key;
  clear(dimension, best).catch(error => {
    // (gerade ist zu viel anderes geladen: beim nächsten Mal)
    if (error instanceof NotNow) return;
    report("Portalruine", error);
    mark(best.key, KEPT);
  }).finally(() => (busy = false));
}
world.afterEvents.worldLoad.subscribe(() => {
  if (!ruins.data.since) job(old(), "Altes Land merken");
  every(30, look, "Portalruinen");
});
