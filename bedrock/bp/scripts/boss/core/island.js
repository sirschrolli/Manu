// Ein Stück Welt als Insel in der Leere: Das Abbild eines Horts samt Umgebung, mit zerklüftetem Rand und einer Unterseite wie herausgerissen
// (ArenaIsland in Java). Geschnitten wird aus der wirklichen Welt – so, wie die Spieler ihn umgebaut haben. Truhen bleiben leer.
import { BlockPermutation, StructureSaveMode, world } from "@minecraft/server";
import { report } from "../../core/time.js";
import { work } from "./area.js";

/** Kantenlänge der Stücke: Eins von 48 × 48 hielt beim Setzen das Spiel hundert Millisekunden an (Dauertest, 26.12.), eins von 16 × 16 elf. */
const TILE = 16;
/** Was nicht mitkommt: Portale, Spawner, Befehlsblöcke … */
const NEVER = /^minecraft:(.*portal.*|end_gateway|mob_spawner|trial_spawner|vault|.*command_block|structure_block|jigsaw)$|_core$|_gate$/;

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

/** Schneidet die Insel um `origin` (Boden der Mitte) aus `from` und setzt sie um `target` in `to`. Beide Gebiete müssen geladen sein. */
export async function copyIsland(from, origin, to, target, shape) {
  const { radius: r, below, above } = shape;
  const air = BlockPermutation.resolve("minecraft:air");
  const rim = edges(shape);
  const low = Math.max(from.heightRange.min, origin.y - below), high = Math.min(from.heightRange.max - 1, origin.y + above);
  for (let x = -r; x <= r; x += TILE) {
    for (let z = -r; z <= r; z += TILE) {
      const name = `kaw:insel_${count++ % 10000}`;
      const a = { x: origin.x + x, y: low, z: origin.z + z }, b = { x: origin.x + Math.min(r, x + TILE - 1), y: high, z: origin.z + Math.min(r, z + TILE - 1) };
      try {
        world.structureManager.delete(name);
      } catch {
        // gab es noch nicht
      }
      const piece = world.structureManager.createFromWorld(name, from, a, b, { includeEntities: false, saveMode: StructureSaveMode.Memory });
      await work((function* () {
        const { x: sx, y: sy, z: sz } = piece.size;
        for (let j = 0; j < sy; j++) {
          const row = rim[low + j - (origin.y - below)];
          for (let k = 0; k < sz; k++) {
            const dz = z + k;
            for (let i = 0; i < sx; i++) {
              const dx = x + i, d = dx * dx + dz * dz;
              const step = Math.round(((Math.atan2(dz, dx) / (2 * Math.PI)) + 1) * STEPS) % STEPS;
              if (d > row[step]) piece.setBlockPermutation({ x: i, y: j, z: k }, air);
              else if (d < 1600) {
                const block = piece.getBlockPermutation({ x: i, y: j, z: k });
                if (block && NEVER.test(block.type.id)) piece.setBlockPermutation({ x: i, y: j, z: k }, air);
              }
            }
            yield;
          }
        }
      })(), "Insel schneiden");
      try {
        world.structureManager.place(piece, to, { x: target.x + x, y: target.y + low - origin.y, z: target.z + z }, { includeEntities: false });
      } catch (error) {
        report("Insel setzen", error);
      }
      world.structureManager.delete(piece);
      await work((function* () {
        yield;
      })());
    }
  }
}
