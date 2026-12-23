// Der Bau folgt den Spielern: Auf jeder Ebene, auf der jemand ist (und auf der nächsten, sobald ein Wächter wach ist), entstehen die Räume um ihn herum,
// die nächsten zuerst – aber nur, wo die Welt geladen ist. Wer ankommt, steht schon in fertigen Räumen (`prepare`).
import { world } from "@minecraft/server";
import { every, report, wait } from "../core/time.js";
import { NotNow, withLoaded } from "../world/load.js";
import { DungeonRealm } from "./generated/plan.js";
import { VEIL, boxOf, doorsOf, master, raise, roomsInOrder } from "./floors.js";
import { Ground } from "./ground.js";
import { fillChest } from "./loot.js";
import { planning, planned } from "./plans.js";
import { byIndex } from "./record.js";
import { waiting, work } from "./work.js";

/** So viele Räume stehen, bevor jemand eine Ebene betritt. */
export const START_ROOMS = 8;
const CELL = DungeonRealm.CELL;

/** Nummer -> { ground, masters: Ebene -> Baumeister, busy: Räume in Arbeit -> wann sie fertig sind } */
const yards = new Map();
export function yard(dungeon) {
  let found = yards.get(dungeon.index);
  if (!found) yards.set(dungeon.index, (found = { ground: new Ground(dungeon.dimension), masters: new Map(), busy: new Map() }));
  return found;
}
export const closeYard = dungeon => yards.delete(dungeon.index);

export function masterOf(dungeon, floor) {
  const { ground, masters } = yard(dungeon);
  let found = masters.get(floor);
  if (!found) masters.set(floor, (found = master(ground, { theme: dungeon.theme, index: dungeon.index, seed: dungeon.seed, banes: dungeon.own, mastery: dungeon.mastery }, floor)));
  return found;
}

/** Baut einen Raum (einmal; ist er schon in Arbeit, wartet man mit). */
function build(dungeon, room, urgent) {
  const { busy } = yard(dungeon);
  if (!busy.has(room.id)) {
    if (dungeon.built(room)) return undefined;
    busy.set(room.id, construct(dungeon, room, urgent).finally(() => busy.delete(room.id)));
  }
  return busy.get(room.id);
}
async function construct(dungeon, room, urgent) {
  const { ground } = yard(dungeon), { begun } = dungeon.data;
  try {
    // (beim letzten Mal nicht fertig geworden, weil die Welt geschlossen wurde: dann gilt nichts mehr als leer)
    const again = begun.includes(room.id);
    if (!again) begun.push(room.id);
    dungeon.save();
    // (alles in einem Zug: Der nächste Raum muss schon wissen, dass dieser steht – sonst hängt er einen Schleier davor)
    await work(`${room.kind}/${room.form}`, (function* () {
      const site = yield* raise(ground, masterOf(dungeon, room.floor), room, again, other => dungeon.built(other));
      for (const chest of site.chests) fillChest(dungeon, room, chest);
      yield "Truhen";
      for (const guard of site.mobs) dungeon.data.guards[room.floor] = { type: guard.type, at: guard.at, yaw: guard.yaw, health: guard.factor.max_health, damage: guard.factor.attack_damage };
      begun.splice(begun.indexOf(room.id), 1);
      dungeon.setBuilt(room);
      // (ein Nachbar, der entstand, während dieser Raum noch gerechnet wurde, hat jetzt vielleicht einen Schleier vor der Tür)
      lift(dungeon, room);
    })(), { urgent });
  } catch (error) {
    // (ging jemand mitten im Bau davon und die Gegend ist nicht mehr geladen, entsteht der Raum beim nächsten Mal ganz neu)
    if (!UNLOADED.test(`${error?.name} ${error}`)) report(`Raum ${room}`, error);
  }
}
const UNLOADED = /Unloaded|InvalidBlock|OutOfWorld/i;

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

// Bedrock hält je Paket höchstens 300 Chunks geladen, in denen kein Spieler ist, und die teilt sich der Dungeon mit Siedlungen, Drachen und dem Bauhof.
// Darum: Was schon geladen ist, braucht kein eigenes Gebiet; ist es eng, entstehen erst einmal weniger Räume (der Rest folgt, sobald jemand dort steht);
// und ein Gebiet geht zurück, sobald die Spieler die Gegend selbst geladen halten.
const manager = () => world.tickingAreaManager;
const isLoaded = (dungeon, { x0, z0, x1, z1 }) => yard(dungeon).ground.loaded({ x0, z0, wide: x1 - x0 + 1, deep: z1 - z0 + 1 });
/** Passt dieser Kasten noch in das, was andere übrig lassen? */
function fits(dungeon, { x0, z0, x1, z1 }) {
  const count = ((x1 >> 4) - (x0 >> 4) + 1) * ((z1 >> 4) - (z0 >> 4) + 1), { chunkCount, maxChunkCount } = manager();
  return chunkCount + count <= maxChunkCount && manager().hasCapacity({ dimension: dungeon.dimension, from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } });
}
/** Gegenden, die gerade geladen gehalten werden: „Nummer_Ebene“ -> Kasten. */
const held = new Map();
/** So weit (Blöcke) müssen alle von einer Gegend fort sein, bevor sie wieder ruhen darf – und so lange (drei Blicke zu drei Sekunden). */
const FAR = 112;
/** So viele Blicke lang muss jemand mitten darin stehen, bis die Gegend auf ihn übergeht. */
const HANDOVER = 5;
/**
 * Wartet, bis niemand mehr in der Nähe ist oder die Spieler die Gegend selbst halten. Gäbe man sie gleich nach der Ankunft frei, lüde das Spiel sie nie
 * wieder: Ein Chunk, der im selben Augenblick entladen und verlangt wird, kommt auf 1.26.71 nicht an (siehe world/load.js) – und der Spieler stünde vor
 * dem Nichts.
 */
async function deserted(dungeon, { x0, z0, x1, z1 }) {
  for (let quiet = 0, inside = 0; quiet < 3 && inside < HANDOVER; ) {
    await wait(60);
    const near = dungeon.people.filter(({ location: { x, z } }) => x > x0 - FAR && x < x1 + FAR && z > z0 - FAR && z < z1 + FAR);
    quiet = near.length ? 0 : quiet + 1;
    inside = near.some(({ location: { x, z } }) => x > x0 && x < x1 && z > z0 && z < z1) ? inside + 1 : 0;
  }
}
/** Der Kasten um diese Räume, mit einem Rand für Türen und falsche Türen. */
function areaOf(dungeon, rooms) {
  const boxes = rooms.map(room => boxOf(dungeon.index, room));
  return { x0: Math.min(...boxes.map(b => b.x0)) - 8, z0: Math.min(...boxes.map(b => b.z0)) - 8, x1: Math.max(...boxes.map(b => b.x1)) + 8, z1: Math.max(...boxes.map(b => b.z1)) + 8 };
}
/** So lange (Ticks) wartet jemand vor dem Schlund auf Platz; danach heißt es „gleich noch einmal“. */
const CROWDED = 200;

/**
 * Baut die ersten Räume einer Ebene (die Ankunft oder den Fuß der Treppe und was darum liegt) und ruft dann `then` – auch wenn noch niemand dort ist.
 * Ist gerade kein Platz (zu viele andere geladene Gegenden), wirft es nach zehn Sekunden `NotNow`; mit `patient` wartet es, solange es dauert.
 */
export async function prepare(dungeon, floor, then, { count = START_ROOMS, patient = false } = {}) {
  if (!planned(dungeon.seed)) await work("Grundriss", planning(dungeon.seed), { urgent: true });
  return raiseAll(dungeon, roomsInOrder(masterOf(dungeon, floor)).slice(0, count), `${dungeon.index}_${floor}`, then, patient);
}
/** Dasselbe für einen einzelnen Raum mitten in einer Ebene und seine Nachbarn: Jemand soll gleich dort stehen. */
export function prepareRoom(dungeon, room, then) {
  const next = [...doorsOf(dungeon.plan, dungeon.index, room)].map(door => door.other).filter(other => other);
  return raiseAll(dungeon, [...new Set([room, ...next])], `${dungeon.index}_${room.floor}_${room.id}`, then);
}
async function raiseAll(dungeon, rooms, key, then, patient) {
  let list = rooms, area = areaOf(dungeon, list);
  const finish = async () => {
    await Promise.all(list.filter(room => !dungeon.built(room)).map(room => build(dungeon, room, true)));
    await then?.();
  };
  if (held.has(key) || isLoaded(dungeon, area)) return finish();
  for (let waited = 0; !fits(dungeon, area); waited += 10) {
    if (list.length > 2) area = areaOf(dungeon, (list = list.slice(0, list.length > 4 ? 4 : 2)));
    else if (!patient && waited >= CROWDED) throw new NotNow(`Dungeon ${key}: ${manager().chunkCount} von ${manager().maxChunkCount} Chunks sind vergeben`);
    else await wait(10);
  }
  held.set(key, area);
  await new Promise((done, failed) => {
    withLoaded(dungeon.dimension, area, async () => {
      try {
        await finish();
        done();
      } catch (error) {
        failed(error);
      }
      await deserted(dungeon, area);
    }, `dungeon_${key}`).catch(failed).finally(() => held.delete(key));
  });
}

/** Für die Fehlersuche: Was hält diesen Raum auf? */
export function why(dungeon, room) {
  const { busy } = yard(dungeon), site = sites.get(dungeon.index), cells = site?.cells.get(room.floor);
  return `gebaut ${dungeon.built(room)}, in Arbeit ${busy.has(room.id)} (${[...busy.keys()]}), begonnen ${dungeon.data.begun}, wartend ${waiting()}, erreichbar ${reachable(dungeon, room)}, Spieler ${JSON.stringify(cells)}, Pause ${site ? site.rest - look : "–"}, als Nächstes ${cells ? nextRoom(dungeon, site.cells, 6) : "–"}`;
}

/** Hängt in einem Durchgang noch ein Schleier, obwohl dahinter längst etwas steht, fällt er (das sollte nie nötig sein – aber niemand soll davor stehen bleiben). */
export function lift(dungeon, room) {
  for (const { other, cells } of doorsOf(dungeon.plan, dungeon.index, room)) {
    if (!other || !dungeon.built(other) || yard(dungeon).busy.has(other.id)) continue;
    for (const at of cells) {
      const block = dungeon.dimension.getBlock(at);
      if (block?.typeId === VEIL) block.setType("minecraft:air");
      else break;
    }
  }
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
