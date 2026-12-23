// Der Bau folgt den Spielern: Auf jeder Ebene, auf der jemand ist (und auf der nächsten, sobald ein Wächter wach ist), entstehen die Räume um ihn herum,
// die nächsten zuerst – aber nur, wo die Welt geladen ist. Wer ankommt, steht schon in fertigen Räumen (`prepare`).
import { every, report } from "../core/time.js";
import { withLoaded } from "../world/load.js";
import { DungeonRealm } from "./generated/plan.js";
import { boxOf, master, raise, roomsInOrder } from "./floors.js";
import { Ground } from "./ground.js";
import { fillChest } from "./loot.js";
import { planning, planned } from "./plans.js";
import { byIndex } from "./record.js";
import { waiting, work } from "./work.js";

/** So viele Räume stehen, bevor jemand eine Ebene betritt. */
export const START_ROOMS = 8;
const CELL = DungeonRealm.CELL;

/** Nummer -> { ground, masters: Ebene -> Baumeister, busy: Räume in Arbeit } */
const yards = new Map();
export function yard(dungeon) {
  let found = yards.get(dungeon.index);
  if (!found) yards.set(dungeon.index, (found = { ground: new Ground(dungeon.dimension), masters: new Map(), busy: new Set(), done: new Set() }));
  return found;
}
export const closeYard = dungeon => yards.delete(dungeon.index);

export function masterOf(dungeon, floor) {
  const { ground, masters } = yard(dungeon);
  let found = masters.get(floor);
  if (!found) masters.set(floor, (found = master(ground, { theme: dungeon.theme, index: dungeon.index, seed: dungeon.seed, banes: dungeon.own, mastery: dungeon.mastery }, floor)));
  return found;
}

/** Baut einen Raum (einmal; wer ihn schon baut, auf den wird gewartet). */
async function build(dungeon, room, urgent) {
  const { busy, ground } = yard(dungeon), { begun } = dungeon.data;
  if (busy.has(room.id) || dungeon.built(room)) return;
  busy.add(room.id);
  try {
    // (beim letzten Mal nicht fertig geworden, weil die Welt geschlossen wurde: dann gilt nichts mehr als leer)
    const again = begun.includes(room.id);
    if (!again) begun.push(room.id);
    dungeon.save();
    const site = await work(`${room.kind}/${room.form}`, raise(ground, masterOf(dungeon, room.floor), room, again), { urgent });
    for (const chest of site.chests) fillChest(dungeon, room, chest);
    for (const guard of site.mobs) dungeon.data.guards[room.floor] = { type: guard.type, at: guard.at, yaw: guard.yaw, health: guard.factor.max_health, damage: guard.factor.attack_damage };
    begun.splice(begun.indexOf(room.id), 1);
    dungeon.setBuilt(room);
  } catch (error) {
    report(`Raum ${room}`, error);
  } finally {
    busy.delete(room.id);
  }
}

const cellOf = (dungeon, { x, z }) => {
  const { corner } = dungeon;
  return [(x - corner.x) / CELL - 0.5, (z - corner.z) / CELL - 0.5];
};
/** Abstand eines Felds von einem Raum, in Feldern. */
const away = (room, [i, j]) => Math.max(room.i0 - i, i - room.i1, room.j0 - j, j - room.j1, 0);

/** Ist die Welt um diesen Raum geladen? */
function reachable(dungeon, room) {
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, room);
  return yard(dungeon).ground.loaded({ x0: x0 - 7, z0: z0 - 7, wide: x1 - x0 + 15, deep: z1 - z0 + 15 });
}

/**
 * Baut die ersten Räume einer Ebene (die Ankunft oder den Fuß der Treppe und was darum liegt) und ruft dann `then` – solange bleibt die Gegend geladen,
 * auch wenn noch niemand da ist.
 */
export async function prepare(dungeon, floor, then, count = START_ROOMS) {
  if (!planned(dungeon.seed)) await work("Grundriss", planning(dungeon.seed), { urgent: true });
  const rooms = roomsInOrder(masterOf(dungeon, floor)).slice(0, count), missing = rooms.filter(room => !dungeon.built(room));
  if (!missing.length && !then) return;
  const boxes = (missing.length ? missing : rooms.slice(0, 1)).map(room => boxOf(dungeon.index, room));
  const area = { x0: Math.min(...boxes.map(b => b.x0)) - 8, z0: Math.min(...boxes.map(b => b.z0)) - 8, x1: Math.max(...boxes.map(b => b.x1)) + 8, z1: Math.max(...boxes.map(b => b.z1)) + 8 };
  await withLoaded(dungeon.dimension, area, async () => {
    await Promise.all(missing.map(room => build(dungeon, room, true)));
    await then?.();
  }, `dungeon_${dungeon.index}`);
}

/** Der nächste Raum, der einem dieser Spieler am nächsten ist, höchstens `far` Felder weit. */
function nextRoom(dungeon, floors, far) {
  const { busy } = yard(dungeon);
  let best, least = Infinity;
  for (const [floor, cells] of floors) {
    for (const room of roomsInOrder(masterOf(dungeon, floor))) {
      if (dungeon.built(room) || busy.has(room.id)) continue;
      const d = Math.min(...cells.map(cell => away(room, cell)));
      if (d < least && d <= far && reachable(dungeon, room)) [best, least] = [room, d];
    }
  }
  return best;
}

/** Nummer -> { floors: Ebene -> Felder, in denen Spieler stehen; rest: bis zu welchem Blick nichts zu tun ist } */
const sites = new Map();
let look = 0;
/** realm.js sagt hier alle zehn Ticks, wer wo ist: `floors` ist Ebene -> [Orte]; leer heißt, es ist niemand mehr da. */
export function buildAround(dungeon, floors) {
  if (!floors.size) return void sites.delete(dungeon.index);
  const cells = new Map([...floors].filter(([floor]) => floor >= 0 && floor < dungeon.plan.floors).map(([floor, places]) => [floor, places.map(at => cellOf(dungeon, at))]));
  sites.set(dungeon.index, { cells, rest: sites.get(dungeon.index)?.rest ?? 0 });
}
every(2, () => {
  look++;
  // Immer nur ein Raum im Voraus: So kommt, wer inzwischen woanders steht, sofort an die Reihe
  if (!sites.size || waiting()) return;
  for (const [index, site] of sites) {
    if (site.rest > look) continue;
    const dungeon = byIndex(index), room = dungeon && !dungeon.collapsed && nextRoom(dungeon, site.cells, 6);
    if (room) build(dungeon, room, false);
    else site.rest = look + 10;
  }
}, "Dungeonbau planen");
