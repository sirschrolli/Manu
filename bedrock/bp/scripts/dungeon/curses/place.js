// Flüche und Segen, die den Ort selbst verändern: der Boden bröckelt, Steine fallen, Mauern wandern, Türen fallen zu, Räume laufen voll, Durchgänge
// führen anderswohin. Alles kommt wieder in Ordnung – auch nach einem Neustart, denn was gerade anders steht, merkt sich der Dungeon.
import { BlockVolume, system } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { alive, heal } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { every } from "../../core/time.js";
import { bane, visitOf } from "../banes.js";
import { present, yard } from "../construction.js";
import { boxOf, doorsOf } from "../floors.js";
import { DungeonBane } from "../generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm, DungeonShape } from "../generated/plan.js";
import { DungeonBuilder, DungeonFurnisher, DungeonStyle } from "../generated/rooms.js";
import { look } from "../ground.js";
import { HORIZONTAL, RandomSource, floorMod } from "../java.js";
import { visited } from "../record.js";
import { ceilingOver, dropRock } from "../rocks.js";
import { spotIn } from "../spots.js";
import { TAG } from "../tags.js";
import { crumble, impale } from "../traps.js";
import { hint } from "../words.js";
import { whisper } from "./senses.js";

const BARS = "minecraft:iron_bars", AIR = "minecraft:air", SPIKES = "kingdomsatwar:dungeon_spikes";
const chance = n => Math.random() * n < 1;
const middleOf = cells => cells[cells.length >> 1];
const solid = block => !!block && !block.isAir && !block.isLiquid;

// ------------------------------------------------------------------------------------------------ Bröckelnder Boden, Steinschlag
const CRUMBLE = { delay: 14, back: 140 };
const FULL = /_slab$|_stairs$|_wall$|_fence$|carpet$|spikes$|chest$|barrel$|candle|lantern|_bars$|torch|_door$|web$|sconce|trapdoor$|pressure_plate$/;
/** Kann diese Bodenplatte wegbrechen? Ein voller Block, darunter fester Grund (die Grube bleibt flach), darüber frei. */
export function plate(dimension, at) {
  const block = dimension.getBlock(at), below = dimension.getBlock({ ...at, y: at.y - 1 });
  return solid(block) && !FULL.test(block.typeId) && !block.getComponent("minecraft:inventory") && solid(below) && !FULL.test(below.typeId) && dimension.getBlock({ ...at, y: at.y + 1 })?.isAir;
}
/** Wohin er seit dem letzten Blick ging. */
function stride(visit) {
  const now = visit.player.location, { step } = visit.memo;
  visit.memo.step = now;
  return step && { x: now.x - step.x, z: now.z - step.z };
}
const CALM = new Set([Kind.START, Kind.STAIRS, Kind.LANDING, Kind.VAULT]);
bane("CRUMBLING_GROUND", { tick(visit) {
  const { player, dungeon } = visit, way = stride(visit);
  if (!player.isOnGround || !way || Math.hypot(way.x, way.z) < 0.75 || Math.random() > 0.3) return;
  const room = dungeon.roomAt(player.location), y = room && DungeonRealm.floorY(room.floor) - 1, { x, y: feet, z } = player.location;
  if (!room || CALM.has(room.kind) || Math.floor(feet + 0.1) !== y + 1) return;
  const now = gameTime();
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
    const at = { x: Math.floor(x) + dx, y, z: Math.floor(z) + dz };
    if (((dx || dz) && Math.random() > 0.45) || !plate(dungeon.dimension, at)) continue;
    crumble(dungeon, at, now + CRUMBLE.delay, now + CRUMBLE.delay + CRUMBLE.back);
  }
} });
bane("CAVE_IN", { tick(visit) {
  const { player, dungeon } = visit, way = stride(visit) ?? { x: 0, z: 0 };
  if (!chance(14)) return;
  // (dort, wo man gleich sein wird)
  const { x, y, z } = player.location, ahead = { x: x + way.x * 1.2 + Math.random() * 2 - 1, y, z: z + way.z * 1.2 + Math.random() * 2 - 1 };
  const top = ceilingOver(dungeon.dimension, ahead) ?? ceilingOver(dungeon.dimension, player.location);
  if (top) dropRock(dungeon, top);
} });

// ------------------------------------------------------------------------------------------------ Falsche Türen, Falltüren
/** Stacheln, die gleich wieder einfahren: { dungeon, cells, until } */
const sprung = [];
const extend = (block, out) => block?.typeId === SPIKES && block.permutation.getState("kaw:extended") !== out && (block.setPermutation(block.permutation.withState("kaw:extended", out)), true);
bane("FALSE_DOORS", { tick({ player, dungeon }) {
  // (hinter einer falschen Tür ist kein Raum, nur eine Kammer voller Stacheln)
  const { x, y, z } = player.location, feet = { x: Math.floor(x), y: Math.floor(y + 0.05), z: Math.floor(z) }, { dimension } = dungeon;
  if (dimension.getBlock(feet)?.typeId !== SPIKES || dungeon.roomAt(player.location) || dimension.getBlock(feet).permutation.getState("kaw:extended")) return;
  const cells = [];
  for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) {
    const at = { x: feet.x + dx, y: feet.y, z: feet.z + dz };
    if (extend(dimension.getBlock(at), true)) cells.push(at);
  }
  sound(dimension, "IRON_TRAPDOOR_OPEN", feet, { pitch: 0.6 });
  sprung.push({ dungeon, cells, until: system.currentTick + 50 });
  impale(player);
} });
every(10, () => {
  for (let i = sprung.length - 1; i >= 0; i--) {
    if (system.currentTick < sprung[i].until) {
      // (solange sie draußen sind, stechen sie, wie jedes Stachelfeld)
      const { dungeon, cells } = sprung[i];
      for (const player of dungeon.party) {
        const { x, y, z } = player.location;
        if (cells.some(at => at.x === Math.floor(x) && at.z === Math.floor(z) && Math.abs(y - at.y) < 0.6)) impale(player);
      }
      continue;
    }
    const { dungeon, cells } = sprung.splice(i, 1)[0];
    for (const at of cells) extend(dungeon.dimension.getBlock(at), false);
  }
}, "Falsche Türen");
/** Wer auf eine Falltür im Boden tritt, unter dem klappt die ganze Falle weg. */
export function drop(dungeon, at) {
  const { dimension } = dungeon, todo = [at], seen = new Set();
  let open = 0;
  while (todo.length && open < 16) {
    const next = todo.pop(), key = `${next.x} ${next.z}`, block = seen.has(key) ? undefined : dimension.getBlock(next);
    seen.add(key);
    if (block?.typeId !== "minecraft:iron_trapdoor" || block.permutation.getState("open_bit")) continue;
    block.setPermutation(block.permutation.withState("open_bit", true));
    open++;
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) todo.push({ x: next.x + dx, y: next.y, z: next.z + dz });
  }
  if (!open) return false;
  sound(dimension, "IRON_TRAPDOOR_OPEN", at, { volume: 1.2, pitch: 0.6 });
  sound(dimension, "CHAIN_BREAK", at, { volume: 0.8, pitch: 0.7 });
  particle(dimension, "block", { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 }, { block: "minecraft:iron_block", count: 20, spread: { x: 0.6, y: 0.1, z: 0.6 } });
  return true;
}

// ------------------------------------------------------------------------------------------------ Verhexte Türen
/** Ist der Bogen zwischen diesen beiden Räumen verhext (jeder dritte, nach seinem Ort; nie zur Halle eines Wächters, zur Treppe oder Ankunft)? */
const PLAIN = new Set([Kind.LAIR, Kind.BOSS, Kind.STAIRS, Kind.LANDING, Kind.START]);
export function hexed(plan, index, a, b) {
  if (PLAIN.has(a.kind) || PLAIN.has(b.kind)) return false;
  for (const { link, dir, i, j, other } of doorsOf(plan, index, a)) {
    if (other !== b || link !== Link.ARCH) continue;
    const ni = i + dir.x, nj = j + dir.z, key = Math.min(i, ni) * 131 + Math.min(j, nj) * 31 + (dir.x ? 7 : 0) + a.floor * 977;
    return floorMod(Math.imul(key, 0x9e3779b1), 3) === 0;
  }
  return false;
}
const GOALS = new Set([Kind.CHAMBER, Kind.GUARD, Kind.HALL, Kind.PASSAGE, Kind.TRAP, Kind.TREASURE, Kind.SHRINE]);
function hex(visit) {
  const { player, dungeon, memo } = visit, { plan } = dungeon, room = dungeon.roomAt(player.location), before = memo.room;
  if (!room) return;
  memo.room = room;
  if (!before || before === room || before.floor !== room.floor || system.currentTick - (memo.hexed ?? -600) < 600 || !hexed(plan, dungeon.index, before, room)) return;
  const goals = plan.rooms().filter(other => other.floor === room.floor && other !== room && other !== before && dungeon.built(other) && GOALS.has(other.kind)), goal = goals[Math.floor(Math.random() * goals.length)];
  const spot = goal && spotIn(dungeon, goal);
  if (!spot) return;
  memo.hexed = system.currentTick;
  memo.room = goal;
  particle(dungeon.dimension, "reverse_portal", { ...player.location, y: player.location.y + 1 }, { count: 30, spread: { x: 0.3, y: 0.8, z: 0.3 }, speed: 0.1 });
  player.teleport(spot, { keepVelocity: false });
  sound(dungeon.dimension, "ENDERMAN_TELEPORT", spot, { volume: 0.7, pitch: 0.5 });
  hint(player, "§d", "hexed_door");
}
every(3, () => {
  for (const dungeon of visited()) {
    const doors = dungeon.has(DungeonBane.HEXED_DOORS), traps = dungeon.has(DungeonBane.TRAPDOORS);
    if (!doors && !traps) continue;
    for (const player of dungeon.party) {
      const visit = visitOf(player);
      if (!visit) continue;
      if (doors) hex(visit);
      const { x, y, z } = player.location;
      if (traps && player.isOnGround) drop(dungeon, { x: Math.floor(x), y: Math.floor(y - 0.1), z: Math.floor(z) });
    }
  }
}, "Verhexte Türen");

// ------------------------------------------------------------------------------------------------ Gitter in den Bögen (Versiegelte Hallen, Flut)
/** Schließt diesen Bogen mit einem Gitter – nur, wenn gerade niemand darin steht. Gemerkt wird er beim Dungeon: Nach einem Neustart geht er wieder auf. */
function bar(dungeon, cells) {
  const { dimension } = dungeon, middle = middleOf(cells);
  if (dimension.getEntities({ location: middle, maxDistance: 4 }).some(e => e.getComponent("minecraft:health") && cells.some(c => Math.abs(e.location.x - c.x - 0.5) < 0.95 && Math.abs(e.location.z - c.z - 0.5) < 0.95))) return false;
  for (const at of cells) if (dimension.getBlock(at)?.isAir) dimension.setBlockType(at, BARS);
  (dungeon.data.barred ??= []).push(cells.map(({ x, y, z }) => [x, y, z]));
  dungeon.save();
  sound(dimension, "IRON_DOOR_CLOSE", middle, { volume: 1.2, pitch: 0.6 });
  sound(dimension, "CHAIN_BREAK", middle, { volume: 0.8, pitch: 0.6 });
  return true;
}
const sameHole = (cells, saved) => saved[0][0] === cells[0].x && saved[0][1] === cells[0].y && saved[0][2] === cells[0].z;
/** Hebt es wieder; false: Dort ist gerade nichts geladen, es bleibt vermerkt. */
function unbar(dungeon, cells) {
  const { dimension } = dungeon, middle = middleOf(cells);
  if (!cells.every(at => dimension.isChunkLoaded(at))) return false;
  for (const at of cells) {
    const block = dimension.getBlock(at);
    if (block?.typeId === BARS) block.setType(AIR);
  }
  dungeon.data.barred = dungeon.data.barred?.filter(saved => !sameHole(cells, saved));
  dungeon.save();
  sound(dimension, "IRON_DOOR_OPEN", middle, { volume: 1.2, pitch: 0.7 });
  return true;
}
const isBarred = (dungeon, cells) => cells.some(at => dungeon.dimension.getBlock(at)?.typeId === BARS);
/** Dungeon -> was von beim letzten Mal noch übrig ist: { barred: Bögen, flooded: Nummern der Räume } */
const leftover = new Map();
/** Was beim letzten Mal noch zu war (die Welt schloss mitten darin), geht wieder auf; stehendes Wasser läuft ab – jedes, sobald es geladen ist: Wer wiederkommt, steht erst am Eingang. */
export function mend(dungeon) {
  let left = leftover.get(dungeon.index);
  if (!left) leftover.set(dungeon.index, (left = { barred: (dungeon.data.barred ?? []).map(saved => saved.map(([x, y, z]) => ({ x, y, z }))), flooded: [...(dungeon.data.flooded ?? [])] }));
  left.flooded = left.flooded.filter(id => !drain(dungeon, dungeon.plan.rooms()[id]));
  left.barred = left.barred.filter(cells => !unbar(dungeon, cells));
}

const SEALABLE = new Set([Kind.CHAMBER, Kind.GUARD, Kind.TRAP, Kind.TREASURE, Kind.SHRINE, Kind.HALL, Kind.MIRROR]);
/** Länger als anderthalb Minuten bleibt keine Halle versiegelt. */
const SEAL_MOST = 1800;
const sealed = new Map();
const inner = (dungeon, room) => {
  const { x0, x1, y0, y1, z0, z1 } = boxOf(dungeon.index, room);
  return at => at.x > x0 + 1 && at.x < x1 && at.z > z0 + 1 && at.z < z1 && at.y > y0 - 1 && at.y < y1;
};
/** Will dieser Raum versiegelt sein? Gegner darin, ein Spieler darin – und noch nicht zu lange. */
function wants(dungeon, room) {
  if (!room || !SEALABLE.has(room.kind)) return false;
  const key = `${dungeon.index} ${room.id}`, within = inner(dungeon, room), box = boxOf(dungeon.index, room), middle = { x: (box.x0 + box.x1) / 2, y: (box.y0 + box.y1) / 2, z: (box.z0 + box.z1) / 2 };
  const busy = dungeon.party.some(player => within(player.location)) && dungeon.dimension.getEntities({ location: middle, maxDistance: Math.hypot(box.x1 - box.x0, box.y1 - box.y0, box.z1 - box.z0) / 2 + 1, tags: [TAG.mob] }).some(foe => within(foe.location) && alive(foe));
  if (!busy) return sealed.delete(key), false;
  if (!sealed.has(key)) sealed.set(key, system.currentTick);
  return system.currentTick - sealed.get(key) < SEAL_MOST;
}
bane("SEALED_HALLS", { tick({ player, dungeon }) {
  const room = dungeon.roomAt(player.location);
  if (!room) return;
  const here = wants(dungeon, room), others = new Map();
  for (const { link, other, cells } of doorsOf(dungeon.plan, dungeon.index, room)) {
    if (link !== Link.ARCH || (other && !dungeon.built(other))) continue;
    if (other && !here && !others.has(other)) others.set(other, wants(dungeon, other));
    const want = here || !!others.get(other), shut = isBarred(dungeon, cells);
    if (want && !shut) bar(dungeon, cells);
    else if (!want && shut) unbar(dungeon, cells);
  }
} });

// ------------------------------------------------------------------------------------------------ Flut
/** Läuft dieser Raum voll (jeder dritte Raum mit Gegnern oder Fallen; nicht auf Inseln)? */
export const floodRoom = (plan, room) => plan.shape !== DungeonShape.ISLANDS && [Kind.CHAMBER, Kind.GUARD, Kind.HALL, Kind.TRAP, Kind.TREASURE].includes(room.kind) && floorMod(room.id * 7 + 2, 3) === 0;
const floods = new Set();
const archesOf = (dungeon, room) => [...doorsOf(dungeon.plan, dungeon.index, room)].filter(({ link, other }) => link === Link.ARCH && (!other || dungeon.built(other))).map(({ cells }) => cells);
bane("FLOOD", { tick({ player, dungeon }) {
  const room = dungeon.roomAt(player.location), wet = (dungeon.data.wet ??= []);
  if (!room || wet.includes(room.id) || !floodRoom(dungeon.plan, room) || !inner(dungeon, room)(player.location)) return;
  wet.push(room.id);
  floods.add({ dungeon, room, start: system.currentTick, stage: 0 });
  (dungeon.data.flooded ??= []).push(room.id);
  dungeon.save();
} });
const pool = (dungeon, room, low, high) => {
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, room);
  return new BlockVolume({ x: x0 + 1, y: low, z: z0 + 1 }, { x: x1 - 1, y: high, z: z1 - 1 });
};
/** Das Wasser fließt ab, die Gitter heben sich; false: Dort ist gerade nichts geladen, es bleibt vermerkt. */
function drain(dungeon, room) {
  if (!room) return true;
  if (!present(dungeon, room)) return false;
  const y0 = DungeonRealm.floorY(room.floor), { dimension } = dungeon;
  dimension.fillBlocks(pool(dungeon, room, y0 - 3, y0 + 1), AIR, { blockFilter: { includeTypes: ["minecraft:water", "minecraft:flowing_water"] }, ignoreChunkBoundErrors: true });
  for (const cells of archesOf(dungeon, room)) if (isBarred(dungeon, cells)) unbar(dungeon, cells);
  dungeon.data.flooded = dungeon.data.flooded?.filter(id => id !== room.id);
  dungeon.save();
  return true;
}
every(10, () => {
  for (const flood of floods) {
    if (flood.dungeon.collapsed) {
      floods.delete(flood);
      continue;
    }
    const { dungeon, room, start, stage } = flood, { dimension } = dungeon, age = system.currentTick - start, y0 = DungeonRealm.floorY(room.floor), box = boxOf(dungeon.index, room);
    const middle = { x: (box.x0 + box.x1) / 2, y: y0 + 1, z: (box.z0 + box.z1) / 2 }, within = inner(dungeon, room), guests = dungeon.party.filter(player => within(player.location));
    if (stage === 0) {
      for (const cells of archesOf(dungeon, room)) bar(dungeon, cells);
      sound(dimension, "AMBIENT_UNDERWATER_ENTER", middle, { volume: 1.4, pitch: 0.6 });
      for (const player of guests) hint(player, "§b", "flood");
      flood.stage = 1;
    } else if (stage < 3 && age >= (stage === 1 ? 60 : 140)) {
      const [low, high] = stage === 1 ? [y0 - 3, y0] : [y0 + 1, y0 + 1];
      dimension.fillBlocks(pool(dungeon, room, low, high), "minecraft:water", { blockFilter: { includeTypes: [AIR] }, ignoreChunkBoundErrors: true });
      sound(dimension, "BUCKET_EMPTY", middle, { volume: 1.5, pitch: 0.5 });
      flood.stage++;
    } else if ((age >= 740 || (age > 200 && !guests.length)) && drain(dungeon, room)) {
      floods.delete(flood);
      for (const player of guests) hint(player, "§b", "flood_drained");
    }
  }
  for (const dungeon of visited()) mend(dungeon);
}, "Fluten");

// ------------------------------------------------------------------------------------------------ Wandernde Mauern
const SHIFT = 3600, WANDER = new Set([Kind.CHAMBER, Kind.GUARD, Kind.TRAP, Kind.TREASURE, Kind.SHRINE, Kind.HALL]);
const FIXED = new Set([Kind.START, Kind.STAIRS, Kind.LANDING, Kind.LAIR, Kind.BOSS, Kind.VAULT, Kind.SECRET, Kind.MIRROR]);
const shuffled = (list, random) => {
  for (let i = list.length - 1; i > 0; i--) {
    const k = random.nextInt(i + 1);
    [list[i], list[k]] = [list[k], list[i]];
  }
  return list;
};
/** Ist jeder Raum der Ebene vom Eingang aus noch zu erreichen, wenn diese Bögen zu sind? */
function connected(dungeon, floor, closed) {
  const { plan } = dungeon, start = plan.entry(floor), shut = new Set([...closed].flatMap(({ i, j, dir }) => [`${i} ${j} ${dir}`, `${i + dir.x} ${j + dir.z} ${dir.getOpposite()}`])), found = new Set([start]), queue = [start];
  while (queue.length) {
    for (const { link, dir, i, j, other } of doorsOf(plan, dungeon.index, queue.shift())) {
      if (!other || found.has(other) || (link === Link.ARCH && shut.has(`${i} ${j} ${dir}`))) continue;
      found.add(other);
      queue.push(other);
    }
  }
  return plan.rooms().every(room => room.floor !== floor || found.has(room));
}
/** Stellt die Mauern einer Ebene so, wie sie in dieser Zeit stehen sollen: ein, zwei gehen auf, ein, zwei Bögen zu (nie so, dass ein Raum abgeschnitten ist). */
export function shift(dungeon, floor, epoch) {
  const { plan, dimension, corner } = dungeon, walls = [], arches = [], bridge = room => `${room.form}` === "BRIDGE";
  for (let i = 0; i < plan.grid; i++) for (let j = 0; j < plan.grid; j++) for (const [dx, dz] of [[1, 0], [0, 1]]) {
    const a = plan.roomAt(floor, i, j), b = plan.roomAt(floor, i + dx, j + dz);
    if (!a || !b || a === b || !dungeon.built(a) || !dungeon.built(b)) continue;
    const dir = dirOf(dx, dz), link = plan.link(floor, i, j, dir);
    if (!link && WANDER.has(a.kind) && WANDER.has(b.kind) && !bridge(a) && !bridge(b)) walls.push({ i, j, dir });
    else if (link === Link.ARCH && !FIXED.has(a.kind) && !FIXED.has(b.kind)) arches.push({ i, j, dir });
  }
  const random = RandomSource.create(dungeon.seed ^ Math.imul(floor + 1, 0x9e3779b9) ^ Math.imul(epoch, 0x27d4eb4f));
  const open = new Set(shuffled(walls, random).slice(0, 2)), closed = new Set();
  for (const arch of shuffled(arches, random)) {
    if (closed.size >= 2) break;
    closed.add(arch);
    if (!connected(dungeon, floor, closed)) closed.delete(arch);
  }
  const style = DungeonStyle.of(dungeon.theme, dungeon.seed), stone = at => look(style.wall(at.x - corner.x, at.y, at.z - corner.z)).permutation;
  const isAir = cells => cells.every(at => dimension.getBlock(at)?.isAir), isWall = cells => cells.every(at => dimension.getBlock(at)?.typeId === stone(at).type.id);
  const free = (cells, dir) => cells.every(at => [1, -1].every(k => dimension.getBlock({ x: at.x + dir.x * k, y: at.y, z: at.z + dir.z * k })?.isAir));
  const blocked = cells => dimension.getEntities({ location: middleOf(cells), maxDistance: 5 }).some(e => e.getComponent("minecraft:health") && cells.some(c => Math.abs(e.location.x - c.x - 0.5) < 1.1 && Math.abs(e.location.z - c.z - 0.5) < 1.1));
  const grind = cells => {
    const at = middleOf(cells);
    particle(dimension, "block", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { block: stone(at).type.id, count: 20, spread: 0.8 });
    sound(dimension, "GRINDSTONE_USE", at, { volume: 1.4, pitch: 0.4 });
  };
  const carve = cells => (cells.forEach(at => dimension.setBlockType(at, AIR)), grind(cells)), build = cells => (cells.forEach(at => dimension.setBlockPermutation(at, stone(at))), grind(cells));
  let done = true;
  for (const wall of walls) {
    const cells = DungeonBuilder.breach(dungeon.index, floor, wall.i, wall.j, wall.dir), isOpen = isAir(cells);
    if (open.has(wall) ? !isOpen && isWall(cells) && free(cells, wall.dir) : false) carve(cells);
    else if (!open.has(wall) && isOpen) blocked(cells) ? (done = false) : build(cells);
  }
  for (const arch of arches) {
    const cells = DungeonBuilder.opening(dungeon.index, floor, arch.i, arch.j, arch.dir, Link.ARCH), shut = isWall(cells);
    if (closed.has(arch) && !shut && isAir(cells)) blocked(cells) ? (done = false) : build(cells);
    else if (!closed.has(arch) && shut) carve(cells);
  }
  return done;
}
const dirOf = (dx, dz) => HORIZONTAL.find(dir => dir.x === dx && dir.z === dz);
const shifted = new Map();
bane("WANDERING_WALLS", { tick({ player, dungeon }) {
  const floor = dungeon.floorOf(player.location), epoch = Math.floor(gameTime() / SHIFT), key = `${dungeon.index} ${floor}`;
  if (floor < 0 || floor >= dungeon.plan.floors || shifted.get(key) === epoch || yard(dungeon).busy.size) return;
  // (gleich nach dem Betreten steht alles noch, wie es soll)
  if (!shifted.has(key)) return void shifted.set(key, epoch);
  if (shift(dungeon, floor, epoch)) shifted.set(key, epoch);
} });

// ------------------------------------------------------------------------------------------------ Heilquellen, Vertauschte Hebel
bane("HEALING_SPRINGS", { tick({ player, dungeon }) {
  // (sprudelndes Wasser über Seelensand)
  const { x, y, z } = player.location, { dimension } = dungeon, life = player.getComponent("minecraft:health");
  if (life.currentValue >= life.effectiveMax || !/bubble_column|water$/.test(dimension.getBlock({ x, y: y + 0.1, z })?.typeId ?? "") || dimension.getBlock({ x, y: Math.floor(y + 0.1) - 1, z })?.typeId !== "minecraft:soul_sand") return;
  heal(player, 1.5);
  particle(dimension, "heart", { x, y: y + 1.9, z }, { count: 1, spread: 0.3 });
} });
/** Die eiserne Tür der Nische eines Raums (ihr Fuß) – oder undefined. */
export function nicheDoor(dungeon, room) {
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, room), y = DungeonRealm.floorY(room.floor);
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
    if (x !== x0 && x !== x1 && z !== z0 && z !== z1) continue;
    const block = dungeon.dimension.getBlock({ x, y, z });
    if (block?.typeId === "minecraft:iron_door" && !block.permutation.getState("upper_block_bit")) return block;
  }
  return undefined;
}
/** Ein Hebel öffnet (oder schließt) die Tür im nächsten Raum mit einem Hebel – nie die eigene. */
export function pull(player, dungeon, at) {
  const here = dungeon.roomAt({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }), rooms = dungeon.plan.rooms().filter(room => room.floor === here?.floor && DungeonFurnisher.leverRoom(room)), k = rooms.indexOf(here);
  if (k < 0) return undefined;
  const goal = rooms[(k + 1) % rooms.length], door = dungeon.built(goal) ? nicheDoor(dungeon, goal) : undefined;
  if (door) {
    const open = !door.permutation.getState("open_bit");
    for (const half of [door, door.above()]) if (half?.typeId === door.typeId) half.setPermutation(half.permutation.withState("open_bit", open));
    sound(dungeon.dimension, "IRON_DOOR_OPEN", door.location, { pitch: 0.7 });
    particle(dungeon.dimension, "enchant", door.center(), { count: 30, spread: { x: 0.4, y: 0.8, z: 0.4 } });
  }
  const { x, y, z } = player.location, look_ = player.getViewDirection();
  whisper(player, "IRON_DOOR_OPEN", { x: x - look_.x * 6, y, z: z - look_.z * 6 }, 0.5, 0.6);
  hint(player, "§7", goal === here ? "swapped_lever_self" : "swapped_lever");
  return goal;
}

