// Strahlen durch die Welt: wo der Boden ist, wie weit der Weg frei ist, wer wen sieht. Immer diese Funktionen nehmen statt `getBlockFromRay` und
// `getBlockFromViewDirection` von Hand: Deren `maxDistance` zählt die Blöcke, durch die der Strahl geht (dx + dy + dz), nicht seine Länge – schräg
// endet er sonst viel zu früh und übersieht Mauern.
import { mul, norm } from "./vec.js";

const DOWN = { x: 0, y: -1, z: 0 };
const SOLID = { includePassableBlocks: false, includeLiquidBlocks: false };
/**
 * Der getroffene Punkt eines Strahls (`getBlockFromRay`). Gemessen: Auf der fernen Seite eines vollen Blocks (oben, Osten, Süden) meldet das Spiel 0 statt 1.
 */
export function hitPoint(hit) {
  const { block, face, faceLocation: f } = hit, far = (side, v) => (face === side && v < 1e-6 ? 1 : v);
  return { x: block.x + far("East", f.x), y: block.y + far("Up", f.y), z: block.z + far("South", f.z) };
}

/** Höhe der obersten festen Fläche unter einem Punkt (von `up` Blöcken darüber gesucht, höchstens `depth` darunter) oder undefined. */
export function groundY(dimension, at, up = 3, depth = 24) {
  let top = at.y + up;
  try {
    for (let i = 0; i < 8; i++) {
      const hit = dimension.getBlockFromRay({ x: at.x, y: top, z: at.z }, DOWN, { ...SOLID, maxDistance: up + depth });
      if (!hit) return undefined;
      if (hit.block.y + 1 <= top) return hitPoint(hit).y;
      if (!i && up > 1.05) {                           // unter einem Baum oder einer Decke: Dort steckt der Startpunkt im Laub, gesucht ist der Boden darunter
        const low = at.y + 1.05, near = dimension.getBlockFromRay({ x: at.x, y: low, z: at.z }, DOWN, { ...SOLID, maxDistance: 2 + depth });
        if (near && near.block.y + 1 <= low) return hitPoint(near).y;
      }
      top = hit.block.y + 1.05;                       // der Startpunkt steckte im Fels: darüber weitersuchen
    }
  } catch {
    // nicht geladen
  }
  return undefined;
}

/** Der Punkt auf dem Boden; gibt es dort keinen, bleibt die Höhe von `at` (oder `fallback`). */
export const onGround = (dimension, at, up, depth, fallback = at.y) => ({ x: at.x, y: groundY(dimension, at, up, depth) ?? fallback, z: at.z });

/** So viele Blöcke muss das Spiel zählen, damit ein Strahl der Länge `range` ganz geprüft wird. `dir`: Länge 1. */
export const steps = (dir, range) => Math.ceil(range * (Math.abs(dir.x) + Math.abs(dir.y) + Math.abs(dir.z))) + 2;

/**
 * Wie weit ein Strahl kommt, bis ihn ein fester Block aufhält (höchstens `range`); `undefined`, wenn der Weg frei ist. `dir`: Länge 1.
 * Gemessen: `maxDistance` zählt die Blöcke, durch die der Strahl geht (dx + dy + dz), nicht seine Länge – schräg endet er sonst viel zu früh.
 */
export function wallAt(dimension, from, dir, range) {
  try {
    const hit = dimension.getBlockFromRay(from, dir, { ...SOLID, maxDistance: steps(dir, range) });
    if (!hit) return undefined;
    const p = hitPoint(hit), far = Math.hypot(p.x - from.x, p.y - from.y, p.z - from.z);
    return far < range ? far : undefined;
  } catch {
    return undefined;                                     // nicht geladen
  }
}

const LIQUIDS = { includePassableBlocks: true, includeLiquidBlocks: true, includeTypes: ["minecraft:water", "minecraft:flowing_water", "minecraft:lava", "minecraft:flowing_lava"] };
/**
 * Der Treffer des Spiels ({ block, face, faceLocation }), dazu `point` (der genaue Punkt) und `far` (seine Entfernung) – oder undefined, wenn auf `range` Blöcken
 * nichts im Weg ist. Wirft, wenn die Gegend nicht geladen ist. `liquids`: auch Wasser und Lava halten ihn auf, `passable`: auch Gras und Fackeln.
 * Gemessen (tests/oberster.js): Ohne `includePassableBlocks` geht jeder Strahl durch Wasser und Lava, was immer `includeLiquidBlocks` sagt. Darum sucht dann ein
 * zweiter nur danach.
 */
export function struck(dimension, from, way, range, { liquids = false, passable = false } = {}) {
  const dir = norm(way), look = options => {
    const hit = dimension.getBlockFromRay(from, dir, { ...options, maxDistance: steps(dir, range) });
    if (!hit) return undefined;
    const point = hitPoint(hit), far = Math.hypot(point.x - from.x, point.y - from.y, point.z - from.z);
    return far <= range ? { block: hit.block, face: hit.face, faceLocation: hit.faceLocation, point, far } : undefined;
  };
  const found = look({ includePassableBlocks: passable, includeLiquidBlocks: liquids }), wet = liquids && !passable ? look(LIQUIDS) : undefined;
  return wet && (!found || wet.far < found.far) ? wet : found;
}

/** Ist die Strecke frei von festen Blöcken? */
export function clear(dimension, from, to) {
  const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  const length = Math.hypot(d.x, d.y, d.z);
  if (length < 0.05) return true;
  return wallAt(dimension, from, { x: d.x / length, y: d.y / length, z: d.z / length }, length - 0.02) === undefined;
}

/** Der Block, auf den ein Spieler schaut, höchstens `range` weit (Länge des Blicks): der Treffer wie bei `struck` oder undefined. */
export function lookedAt(player, range, options) {
  try {
    return struck(player.dimension, player.getHeadLocation(), player.getViewDirection(), range, options);
  } catch {
    return undefined;                                     // nicht geladen
  }
}
/** Die Stelle vor einem Spieler: der getroffene Punkt oder, wenn der Blick frei ist, `range` Blöcke voraus. */
export function aimedAt(player, range, options) {
  const hit = lookedAt(player, range, options), from = player.getHeadLocation(), way = mul(norm(player.getViewDirection()), range);
  return hit ? hit.point : { x: from.x + way.x, y: from.y + way.y, z: from.z + way.z };
}
