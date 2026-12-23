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

/** Ist die Strecke frei von festen Blöcken? */
export function clear(dimension, from, to) {
  const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  const length = Math.hypot(d.x, d.y, d.z);
  if (length < 0.05) return true;
  return wallAt(dimension, from, { x: d.x / length, y: d.y / length, z: d.z / length }, length - 0.02) === undefined;
}

/** Der Block, auf den ein Spieler schaut, höchstens `range` weit (Länge des Blicks): der Treffer des Spiels ({ block, face, faceLocation }) oder undefined. */
export function lookedAt(player, range, { liquids = false, passable = false } = {}) {
  const dir = player.getViewDirection(), from = player.getHeadLocation();
  try {
    const hit = player.dimension.getBlockFromRay(from, dir, { includePassableBlocks: passable, includeLiquidBlocks: liquids, maxDistance: steps(dir, range) });
    if (!hit) return undefined;
    const p = hitPoint(hit);
    return Math.hypot(p.x - from.x, p.y - from.y, p.z - from.z) <= range ? hit : undefined;
  } catch {
    return undefined;                                     // nicht geladen
  }
}
/** Die Stelle vor einem Spieler: der getroffene Punkt oder, wenn der Blick frei ist, `range` Blöcke voraus. */
export function aimedAt(player, range, options) {
  const hit = lookedAt(player, range, options), from = player.getHeadLocation(), way = mul(norm(player.getViewDirection()), range);
  return hit ? hitPoint(hit) : { x: from.x + way.x, y: from.y + way.y, z: from.z + way.z };
}
