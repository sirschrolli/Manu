// Wo kann ein Wesen erscheinen? Sucht um einen Ort herum festen Boden, freie Luft oder Wasser, prüft Licht, Bodenart und Tiefe – für alles, was Scripts
// statt der Natur setzen (eigene Welten, Bauwerke, Schneestürme).
import { GROUNDS } from "../data/spawns.js";
import { randInt } from "../core/vec.js";
import { isFirm } from "../world/ground.js";

const SOILS = Object.fromEntries(Object.entries(GROUNDS).map(([name, blocks]) => [name, new Set(blocks)]));
const typeAt = (dimension, x, y, z) => dimension.getBlock({ x, y, z })?.typeId ?? "";
const isWater = id => id === "minecraft:water" || id === "minecraft:flowing_water";
/** Licht von Fackeln und leuchtenden Blöcken; 0, wo nur der Himmel scheint. */
export function glow(dimension, at) {
  const light = dimension.getLightLevel(at);
  return light > dimension.getSkyLightLevel(at) ? light : 0;
}
const STEPS = [[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0], [0, -1, 0]];
/** Licht an dieser Stelle; 0, wo nichts geladen ist. */
const lightAt = (dimension, at) => {
  try {
    return dimension.getLightLevel(at) ?? 0;
  } catch {
    return 0;
  }
};
/**
 * Fällt hierher das Licht einer Lampe, und sei es noch so schwach (in Java: Blocklicht über null)? Das Spiel nennt nur das stärkere von beiden, Himmel oder
 * Lampe: Unter freiem Himmel geht nachts ein Lampenlicht bis 4 im Mondlicht unter. Es wird aber mit jedem Schritt um eins schwächer – wer ihm entgegengeht, ist
 * nach höchstens vier Schritten dort, wo es den Himmel überstrahlt. (Am hellen Tag lässt es sich nicht unterscheiden: Dann zählt nur, was heller ist als er.)
 */
export function lamplit(dimension, { x, y, z }) {
  const start = [Math.floor(x), Math.floor(y + 0.01), Math.floor(z)], seen = new Set([start.join()]);
  let ring = [start];
  for (let far = 0; far < 8 && ring.length; far++) {
    const next = [];
    for (const cell of ring) {
      const at = { x: cell[0], y: cell[1], z: cell[2] }, light = lightAt(dimension, at);
      // auf dem Weg zur Lampe müsste es hier schon heller sein (in festen Blöcken und finsteren Winkeln ist es das nie)
      if (light <= far) continue;
      const sky = dimension.getSkyLightLevel(at);
      if (light > sky) return true;
      if (sky > 7) continue;
      for (const step of STEPS) {
        const beside = cell.map((n, i) => n + step[i]), key = beside.join();
        if (!seen.has(key)) seen.add(key) && next.push(beside);
      }
    }
    ring = next;
  }
  return false;
}
/** Ist Wasser in der Nähe? */
function shore(dimension, x, y, z, reach) {
  for (let dx = -reach; dx <= reach; dx += 2) for (let dz = -reach; dz <= reach; dz += 2) if (isWater(typeAt(dimension, x + dx, y - 1, z + dz))) return true;
  return false;
}

const SEARCH = {
  /** Fester Boden unter `from`, darüber zwei Blöcke Platz (die Suche kommt von oben ungehindert herunter). */
  ground(dimension, x, from, z, need) {
    // (Diese Suche sieht nur volle Blöcke, durch Laub, Stufen, Glas und Wasser geht sie hindurch: Was über dem Boden ist, muss man eigens nachsehen – sonst
    // stünden Trolle auf dem Meeresgrund und Räuber in einem Zaun.)
    const block = dimension.getBlockBelow({ x, y: from, z }, { maxDistance: 60, includePassableBlocks: false });
    if (!block || from - block.y < 3 || (need.on && !SOILS[need.on].has(block.typeId))) return undefined;
    for (const up of [1, 2]) {
      const over = block.above(up);
      if (!over || over.isLiquid || isFirm(over)) return undefined;
    }
    const y = block.y + 1, near = need.shore ?? need.deep?.[1];
    return near && !shore(dimension, x, y, z, near) ? undefined : { x, y, z };
  },
  air(dimension, x, from, z) {
    for (let up = 0; up < 3; up++) if (typeAt(dimension, x, from + up, z) !== "minecraft:air") return undefined;
    return { x, y: from, z };
  },
  /** Irgendwo zwischen Grund und Oberfläche, so tief, wie die Art lebt. */
  water(dimension, x, from, z, need) {
    const floor = dimension.getTopmostBlock({ x, z });
    if (!floor) return undefined;
    let top = floor.y;
    while (top - floor.y < 120 && isWater(typeAt(dimension, x, top + 6, z))) top += 6;
    while (isWater(typeAt(dimension, x, top + 1, z))) top++;
    const [least, most] = need.deep ?? [1, 40], low = Math.max(floor.y + 1, top - most), high = top - least;
    return high < low ? undefined : { x, y: randInt(low, high), z };
  },
};

/**
 * Ein Ort in der Säule x, z für eine Art mit diesen Bedürfnissen (NEEDS in data/spawns.js), gesucht ab Höhe `from`; undefined, wenn es nicht passt.
 * `clear`: so weit müssen alle Spieler weg sein.
 */
export function findSpot(dimension, x, z, from, need, clear = 20) {
  const { min, max } = dimension.heightRange, place = need.where ?? "ground";
  if (from <= min + 2 || from >= max - 4) return undefined;
  const at = SEARCH[place](dimension, x, Math.floor(from), z, need);
  if (!at || (need.high && (at.y < need.high[0] || at.y > need.high[1])) || (need.dark !== undefined && glow(dimension, at) > need.dark)) return undefined;
  return clear && dimension.getPlayers({ location: at, maxDistance: clear }).length ? undefined : at;
}

/** Los nach Gewicht aus [Kennung, Gewicht, mindestens, höchstens]. */
export function draw(rows) {
  let left = Math.random() * rows.reduce((sum, row) => sum + row[1], 0);
  return rows.find(row => (left -= row[1]) < 0) ?? rows[0];
}
/** Ein Gebiet am Rand ist nicht geladen: kein Fehler, dort erscheint eben niemand. */
export const unloaded = error => /[Uu]nloaded|OutOfWorld/.test(String(error));
