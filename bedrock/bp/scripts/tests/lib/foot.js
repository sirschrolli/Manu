// Zu Fuß wie ein Spieler: eine Fläche von Stehplätzen über die Blöcke, die wirklich in der Welt stehen. Er steigt einen Block hoch (mit Sprung 1,25), ist
// 1,8 groß, fällt höchstens dreieinhalb Blöcke, klettert Leitern, geht durch Spinnweben, Wasser und über Stacheln. (Die Wegsuche aus core/walk.js ist
// strenger: Sie sucht Wege für Leute, die um all das einen Bogen machen.)
import { system } from "@minecraft/server";
import { B, M } from "../../dungeon/generated/blocks.js";
import { FULL, NONE, SLAB, SOME } from "../../dungeon/state.js";

const HEIGHTS = [[/_carpet$/, 0.0625], [/spikes$/, 0.0625], [/campfire$/, 0.4375], [/candle$|flower_pot$|potted_/, 0.375], [/_skull$|_head$/, 0.5], [/_bed$/, 0.5625], [/chest$/, 0.875], [/_wall$|_fence$|_bars$|_chain$/, 1.5], [/ladder$|snow$|_door$|torch$|sconce$/, 0], [/lily_pad$/, 0.1]];
const known = new Map();
for (const block of [...Object.values(B), ...Object.values(M)]) if (!known.has(block.name)) known.set(block.name, block);

/** Was in dieser Zelle im Weg steht: [[unten, oben]]. */
function boxesOf(block) {
  if (!block) return [[0, 1]];
  if (block.isAir || block.isLiquid) return [];
  // (was Geheimes offen steht, gibt den Weg frei: blocks/secrets.js)
  if (/:secret_/.test(block.typeId) && block.permutation.getState("kaw:open") === true) return [];
  const { typeId } = block, java = known.get(typeId), form = java?.form ?? (/slab$/.test(typeId) ? SLAB : FULL);
  if (form === NONE) return [];
  if (form === SLAB) {
    const p = block.permutation;
    return /double/.test(typeId) || p.getState("kaw:double") ? [[0, 1]] : p.getState("minecraft:vertical_half") === "top" ? [[0.5, 1]] : [[0, 0.5]];
  }
  if (form !== SOME) return [[0, 1]];
  const high = HEIGHTS.find(([test]) => test.test(java?.id ?? typeId))?.[1] ?? 1;
  return high ? [[0, high]] : [];
}

const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
/**
 * Sucht einen Weg von `from` nach `to` (bis `reach` daneben), ohne den Kasten `box` ({ x0, x1, z0, z1 }) zu verlassen. Ergebnis: { reached, at, seen },
 * `at` ist der Stehplatz am Ziel oder der nächste erreichte.
 */
export async function foot(dimension, from, to, box, { reach = 1.2, up = 2.2 } = {}) {
  const cells = new Map(), key = (x, y, z) => ((x + 2097152) * 4194304 + (z + 2097152)) * 512 + (y + 128);
  const at = (x, y, z) => {
    const k = key(x, y, z);
    let found = cells.get(k);
    if (!found) {
      const block = dimension.getBlock({ x, y, z });
      cells.set(k, (found = { boxes: boxesOf(block), ladder: block?.typeId === "minecraft:ladder" }));
    }
    return found;
  };
  const free = (x, z, h) => {
    for (let y = Math.floor(h) - 1; y <= Math.floor(h + 1.8); y++) for (const [a, b] of at(x, y, z).boxes) if (y + a < h + 1.75 && y + b > h + 0.001) return false;
    return true;
  };
  const start = [Math.floor(from.x), Math.floor(from.z), from.y], seen = new Set(), queue = [start], tx = Math.floor(to.x), tz = Math.floor(to.z);
  const name = (x, z, h) => `${x} ${z} ${Math.round(h * 32)}`;
  seen.add(name(...start));
  let best = start, least = Infinity, count = 0;
  for (let i = 0; i < queue.length; i++) {
    const [x, z, h] = queue[i], away = Math.hypot(x - tx, z - tz), off = Math.abs(h - to.y), left = away + Math.max(0, off - 1) * 1.5;
    if (left < least) [best, least] = [queue[i], left];
    if (away <= reach && off <= up) return { reached: true, at: { x: x + 0.5, y: h, z: z + 0.5 }, seen: queue.length };
    if (++count % 250 === 0) await system.waitTicks(1);
    const go = (nx, nz, nh) => {
      if (nx < box.x0 || nx > box.x1 || nz < box.z0 || nz > box.z1) return;
      const id = name(nx, nz, nh);
      if (seen.has(id) || !free(nx, nz, nh)) return;
      seen.add(id);
      queue.push([nx, nz, nh]);
    };
    const low = Math.floor(h);
    if (at(x, low, z).ladder) {
      go(x, z, low + 1);
      go(x, z, low - 1);
    }
    for (const [dx, dz] of SIDES) {
      const nx = x + dx, nz = z + dz;
      if (at(nx, low, nz).ladder) go(nx, nz, low);
      for (let y = Math.floor(h + 1.25); y >= low - 4; y--) {
        const { boxes } = at(nx, y, nz);
        for (const [, b] of boxes) if (y + b <= h + 1.26 && y + b >= h - 3.6) go(nx, nz, y + b);
        if (boxes.length && y < h) break;
      }
    }
  }
  return { reached: false, at: { x: best[0] + 0.5, y: best[2], z: best[1] + 0.5 }, seen: queue.length };
}

/** Eine Karte der Umgebung (für die Fehlersuche): je Zeile z, je Zeichen x. „.“ frei mit Boden, „_“ kein Boden, sonst der Anfang des Namens. */
export function chart(dimension, from, to, y, margin = 3) {
  const [x0, x1] = [Math.floor(Math.min(from.x, to.x)) - margin, Math.floor(Math.max(from.x, to.x)) + margin], [z0, z1] = [Math.floor(Math.min(from.z, to.z)) - margin, Math.floor(Math.max(from.z, to.z)) + margin], lines = [];
  const sign = (x, yy, z) => {
    const block = dimension.getBlock({ x, y: yy, z });
    return !block ? "?" : block.isAir ? "" : { "minecraft:tinted_glass": "V", "minecraft:web": "w", "minecraft:iron_bars": "G", "kingdomsatwar:dungeon_spikes": "s", "minecraft:water": "~", "minecraft:lava": "L" }[block.typeId] ?? (boxesOf(block).length ? "M" : ",");
  };
  for (let z = z0; z <= z1; z++) {
    let line = "";
    for (let x = x0; x <= x1; x++) {
      if (x === Math.floor(from.x) && z === Math.floor(from.z)) line += "A";
      else if (x === Math.floor(to.x) && z === Math.floor(to.z)) line += "Z";
      else line += sign(x, y, z) || (sign(x, y + 1, z) ? "k" : sign(x, y - 1, z) ? "." : "_");
    }
    lines.push(line);
  }
  return lines;
}
