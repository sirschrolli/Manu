// Wege durch eine Ebene, Feld für Feld: für das Irrlicht, den fliehenden Kobold und die Karte.
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "./generated/plan.js";
import { HORIZONTAL } from "./java.js";

/** Kann man vom Feld (i, j) in diese Richtung hinüber? (Bögen, offene Hallen, Tore; Gitter nur, wenn sie oben sind.) */
function passable(dungeon, floor, i, j, dir) {
  const link = dungeon.plan.link(floor, i, j, dir);
  return link === Link.ARCH || link === Link.OPEN || link === Link.BOSS || (link === Link.GATE && dungeon.open(floor));
}
/** Wie viele Felder jedes Feld der Ebene von `from` ([i, j]) entfernt ist: „i j“ -> Zahl. */
export function distances(dungeon, floor, from) {
  const found = new Map([[`${from[0]} ${from[1]}`, 0]]), queue = [from], { grid } = dungeon.plan;
  for (let k = 0; k < queue.length; k++) {
    const [i, j] = queue[k], far = found.get(`${i} ${j}`);
    for (const dir of HORIZONTAL) {
      const ni = i + dir.x, nj = j + dir.z, key = `${ni} ${nj}`;
      if (ni < 0 || nj < 0 || ni >= grid || nj >= grid || found.has(key) || !passable(dungeon, floor, i, j, dir)) continue;
      found.set(key, far + 1);
      queue.push([ni, nj]);
    }
  }
  return found;
}
/** Die Felder von `from` nach `to`, beide eingeschlossen – leer, wenn kein Weg führt. */
export function cellsBetween(dungeon, floor, from, to) {
  const far = distances(dungeon, floor, to), out = [from];
  let left = far.get(`${from[0]} ${from[1]}`);
  if (left === undefined) return [];
  for (let [i, j] = from; left > 0; left--) {
    const dir = HORIZONTAL.find(d => far.get(`${i + d.x} ${j + d.z}`) === left - 1 && passable(dungeon, floor, i, j, d));
    if (!dir) break;
    [i, j] = [i + dir.x, j + dir.z];
    out.push([i, j]);
  }
  return out;
}
/** Punkte entlang dieser Felder in der Luft: die Mitte jedes Felds und dazwischen jeder Durchgang (neben dem Pfeiler einer Wendeltreppe). */
export function waypoints(dungeon, floor, cells, height) {
  const out = [];
  let before;
  for (const [i, j] of cells) {
    const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, floor, i, j), middle = { x: x + 0.5, y: y + height, z: z + 0.5 }, kind = dungeon.plan.roomAt(floor, i, j)?.kind;
    if (before) out.push({ x: (before.x + middle.x) / 2, y: middle.y, z: (before.z + middle.z) / 2 });
    out.push(kind === Kind.STAIRS || kind === Kind.LANDING ? { x: middle.x + 2.5, y: middle.y, z: middle.z + 2.5 } : middle);
    before = middle;
  }
  return out;
}
/** Das Feld, in dem dieser Ort liegt. */
export const cellOf = (dungeon, { x, z }) => DungeonRealm.cell(dungeon.index, x, z);
/** Wohin es auf dieser Ebene geht: zum Wächter, nach seinem Fall zur Treppe, unten zum Endgegner und in die Schatzkammer. */
export function goalOf(dungeon, floor) {
  const { plan } = dungeon;
  if (floor < plan.floors - 1 && dungeon.open(floor)) return plan.stairs(floor);
  const room = floor >= plan.floors - 1 && dungeon.data.slain ? plan.first(Kind.VAULT) : plan.lair(floor);
  return room && [room.i0, room.j0];
}
