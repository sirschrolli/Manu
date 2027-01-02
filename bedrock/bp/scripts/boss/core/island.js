// Ein Stück Welt als Insel in der Leere: Das Abbild eines Horts samt Umgebung, mit zerklüftetem Rand und einer Unterseite wie herausgerissen
// (ArenaIsland in Java). Geschnitten wird aus der wirklichen Welt – so, wie die Spieler ihn umgebaut haben. Truhen bleiben leer.
import { BlockPermutation, BlockTypes, BlockVolume, StructureSaveMode, world } from "@minecraft/server";
import { LOCKED, unlocked } from "../../core/locked.js";
import { report } from "../../core/time.js";
import { work } from "./area.js";

/** Kantenlänge der Stücke: Eins von 48 × 48 hielt beim Setzen das Spiel hundert Millisekunden an (Dauertest, 26.12.), eins von 16 × 16 elf. */
const TILE = 16;
/** Was nicht mitkommt: Portale, Spawner, Befehlsblöcke …, und die Rahmen an der Wand (in Java sind sie Wesen). */
const NEVER = /^minecraft:(portal|end_portal|end_gateway|mob_spawner|trial_spawner|vault|.*command_block|structure_block|jigsaw|frame|glow_frame)$|^kingdomsatwar:.*(_core|_gate|_portal|_rift)$/;
/** Was etwas in sich trägt: Drüben ist es leer – sonst holte sich jeder aus der Kampfwelt noch einmal, was daheim in seiner Truhe liegt. */
const HOLDS = /^minecraft:(.*chest|barrel|.*shulker_box|.*furnace|.*smoker|hopper|dispenser|dropper|brewing_stand|crafter|lectern|jukebox|decorated_pot|chiseled_bookshelf|.*campfire|.*_shelf)$|^kingdomsatwar:locked_barrel$/;
const SOLID = { excludeTypes: ["minecraft:air"] };
const kinds = new Map();
/** Alle Blockarten, auf die das Muster passt (das Verzeichnis des Spiels, einmal gelesen). */
const kindsOf = pattern => kinds.get(pattern) ?? kinds.set(pattern, BlockTypes.getAll().map(type => type.id).filter(id => pattern.test(id))).get(pattern);

const hash = (x, y, salt) => {
  let h = (x * 374761393 + y * 668265263 + salt * 974634777) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
};
/** Weiches Rauschen auf einem Ring (Winkel) – ohne Naht. */
function ringNoise(angle, waves, salt) {
  const a = ((angle / (2 * Math.PI)) % 1 + 1) % 1 * waves, i = Math.floor(a), f = a - i, s = f * f * (3 - 2 * f);
  return hash(i % waves, 0, salt) * (1 - s) + hash((i + 1) % waves, 0, salt) * s;
}

/**
 * Der Rand der Insel auf jeder Höhe und in jeder Richtung (72 Schritte), als Quadrat des Halbmessers.
 * `shape`: { radius, below, above, jagged (Oberkante zerrissen), taper (Anteil des Halbmessers oben), salt }
 */
const STEPS = 72;
function edges({ radius, below, above, jagged = false, taper = 1, salt = 1 }) {
  const table = [];
  for (let y = -below; y <= above; y++) {
    const row = new Float64Array(STEPS);
    for (let k = 0; k < STEPS; k++) {
      const angle = k / STEPS * 2 * Math.PI;
      let edge = radius * (0.82 + 0.18 * ringNoise(angle + y * 0.021, 11, salt));
      if (y >= 0) {
        if (taper < 1) edge *= (1 + (taper - 1) * y / Math.max(1, above)) * (0.92 + 0.08 * ringNoise(angle, 29, salt + 13 + (y >> 2)));
        if (jagged && y > above - 2 - ringNoise(angle, 15, salt + 7) * 9) edge = 0;
      } else {
        edge *= Math.sqrt(Math.max(0, 1 - (-y / below) ** 1.35)) * (0.82 + 0.18 * ringNoise(angle, 23, salt + 3 + (-y >> 1)));
      }
      row[k] = edge * edge;
    }
    table.push(row);
  }
  return table;
}

/** Zählt die Stücke aller Aufrufe: Beginnen zwei Kämpfe zugleich, löschte sonst der eine das Stück, an dem der andere gerade schneidet. */
let count = 0;

/**
 * Schneidet die Insel um `origin` (Boden der Mitte) aus `from` und setzt sie um `target` in `to`. Beide Gebiete müssen geladen sein. Wo der Rand verläuft, sagt die Rechnung; das Spiel
 * wird nur nach dem gefragt, was außerhalb wirklich steht (Block für Block gelesen, dauerte es fünf Sekunden, bis der Kampf begann).
 */
export async function copyIsland(from, origin, to, target, shape) {
  const { radius: r, below, above } = shape, rim = edges(shape), wall = Array.from({ length: STEPS }, (_, k) => Float64Array.from(rim, row => row[k]));
  const air = BlockPermutation.resolve("minecraft:air"), floor = Math.max(from.heightRange.min, origin.y - below), roof = Math.min(from.heightRange.max - 1, origin.y + above);
  const over = { x: target.x - origin.x, y: target.y - origin.y, z: target.z - origin.z }, there = p => ({ x: p.x + over.x, y: p.y + over.y, z: p.z + over.z });

  function* cut(x, z) {
    const wide = Math.min(r, x + TILE - 1) - x + 1, long = Math.min(r, z + TILE - 1) - z + 1, gaps = [];
    // je Säule: Von wo bis wo liegt sie außerhalb? Und wie weit reicht die Insel in diesem Stück hinab und hinauf?
    let low = roof + 1, high = floor - 1;
    for (let i = 0; i < wide; i++) {
      for (let k = 0; k < long; k++) {
        const dx = x + i, dz = z + k, d = dx * dx + dz * dz, edge = wall[Math.round((Math.atan2(dz, dx) / (2 * Math.PI) + 1) * STEPS) % STEPS];
        let open;
        for (let y = floor; y <= roof; y++) {
          if (d > edge[y - origin.y + below]) {
            open ??= y;
            continue;
          }
          if (y < low) low = y;
          if (y > high) high = y;
          if (open !== undefined) gaps.push([i, k, open, y - 1]), open = undefined;
        }
        if (open !== undefined) gaps.push([i, k, open, roof]);
      }
      yield;
    }
    const layer = (y0, y1) => new BlockVolume({ x: origin.x + x, y: y0, z: origin.z + z }, { x: origin.x + x + wide - 1, y: y1, z: origin.z + z + long - 1 });
    // was drüben noch von einem früheren Kampf steht
    const sweep = (y0, y1) => {
      if (y0 > y1) return;
      const old = new BlockVolume(there({ x: origin.x + x, y: y0, z: origin.z + z }), there({ x: origin.x + x + wide - 1, y: y1, z: origin.z + z + long - 1 }));
      if (to.containsBlock(old, SOLID)) to.fillBlocks(old, "minecraft:air");
    };
    sweep(floor, low - 1);
    if (low > high) return;
    sweep(high + 1, roof);
    yield;

    const name = `kaw:insel_${count++ % 10000}`, box = layer(low, high), a = { x: origin.x + x, y: low, z: origin.z + z };
    try {
      world.structureManager.delete(name);
    } catch {
      // gab es noch nicht
    }
    const list = pattern => [...from.getBlocks(box, { includeTypes: kindsOf(pattern) }).getBlockLocationIterator()], never = list(NEVER), full = list(HOLDS);
    const piece = world.structureManager.createFromWorld(name, from, a, { x: a.x + wide - 1, y: high, z: a.z + long - 1 }, { includeEntities: false, saveMode: StructureSaveMode.Memory });
    yield;
    for (const [i, k, y0, y1] of gaps) {
      const bottom = Math.max(low, y0), top = Math.min(high, y1);
      if (bottom > top || !from.containsBlock(new BlockVolume({ x: a.x + i, y: bottom, z: a.z + k }, { x: a.x + i, y: top, z: a.z + k }), SOLID)) continue;
      for (let y = bottom; y <= top; y++) piece.setBlockPermutation({ x: i, y: y - low, z: k }, air);
      yield;
    }
    const inside = p => ({ x: p.x - a.x, y: p.y - low, z: p.z - a.z }), empty = [];
    for (const p of never) piece.setBlockPermutation(inside(p), air);
    for (const p of full) {
      const kind = piece.getBlockPermutation(inside(p));
      if (!kind || kind.type.id === "minecraft:air") continue;
      empty.push([there(p), kind.type.id === LOCKED ? unlocked(kind) : kind]);
      piece.setBlockPermutation(inside(p), air);
    }
    yield;
    try {
      world.structureManager.place(piece, to, there(a), { includeEntities: false });
      for (const [at, kind] of empty) to.setBlockPermutation(at, kind);
    } catch (error) {
      report("Insel setzen", error);
    }
    world.structureManager.delete(piece);
  }
  // (alles in einem Zug: Jede neue Arbeit begänne erst im nächsten Tick)
  await work((function* () {
    for (let x = -r; x <= r; x += TILE) for (let z = -r; z <= r; z += TILE) yield* cut(x, z);
  })(), "Insel schneiden");
}
