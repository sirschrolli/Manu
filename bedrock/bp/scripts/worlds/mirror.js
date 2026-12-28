// Das Spiegelreich (Java: mirror/MirrorWorlds, MirrorHall): Hinter jedem alten Spiegel schwebt eine eigene Insel. Wer eine ihrer drei Kammern betritt, dem
// treten seine Spiegelbilder aus dem Glas; sind alle zersprungen, zerspringt auch das Tor zum Schatz. Wer den Schatz gehoben hat und durch einen
// Rückspiegel heimkehrt, hinter dem bekommt der alte Spiegel einen Sprung – jeder öffnet sich nur einmal.
import { BlockTypes, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyoneIn } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { handy } from "../core/handy.js";
import { dismount, offShoulders } from "../core/riding.js";
import { book } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { cutsWeb } from "../core/webs.js";
import { dress, enliven, heldBy, mirrorWriting } from "../dungeon/mirror/image.js";
import { WEAPONS } from "../data/weapons.js";
import { raiseInStrips } from "../world/build.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { hurry } from "../world/pace.js";
import { docked } from "./arrive.js";
import { veiled } from "./curtain.js";

const OWN = "kingdomsatwar:", REALM = `${OWN}mirror_realm`, IMAGE = `${OWN}mirror_image`, OLD = `${OWN}ancient_mirror`, RETURN = `${OWN}return_mirror`;
/** Höhe des Bodens, Abstand der Inseln voneinander, Ankunftsplatz, Schatztruhe und Spiegeltor – von der Mitte der Insel aus */
const FLOOR = 100, SPACING = 512, ARRIVAL = [0, 0, 49], TREASURE = [0, 1, 0], GATE_Z = 5, LOST = FLOOR - 45;
/** Kammern: Mitte, wo die Spiegelbilder heraustreten; `ranged`: möglichst mit einer Fernwaffe */
const HALF = 4, ROOMS = [
  { x: -46, z: -2, spots: [[-50, 0, -4]] },
  { x: 0, z: -46, spots: [[-2, 0, -50]], ranged: true },
  { x: 46, z: -2, spots: [[50, 0, -4], [44, 0, -6]] },
];
const ALL = (1 << ROOMS.length) - 1;
/** halls: { i, d, at: Spiegel (untere Hälfte), built, rooms: erwachte Kammern, images: Kennungen, open, looted, back: { Spieler: { d, x, y, z, yaw } } } */
const mirrors = book("kaw:spiegel", () => ({ next: 0, halls: [] }));
const PALE = "§d";
const say = (player, key) => actionbar(player, PALE, t(`message.kingdomsatwar.mirror.${key}`));
const center = hall => ({ x: hall.i * SPACING, y: FLOOR, z: 0 });
const from = (hall, [x, y, z], half = 0) => ({ x: hall.i * SPACING + x + half, y: FLOOR + y, z: z + half });
const hallAt = x => mirrors.data.halls.find(h => h.i === Math.floor((x + SPACING / 2) / SPACING));
const creative = player => player.getGameMode() === "Creative";

// ------------------------------------------------------------------------------------------------------------ Hinein und hinaus
const TURN = { south: [0, 1, 180], north: [0, -1, 0], east: [1, 0, 90], west: [-1, 0, -90] };
/** Zwei Blöcke vor dem Glas, mit dem Blick hinein */
function inFront(block) {
  const [dx, dz, yaw] = TURN[block.permutation.getState("minecraft:cardinal_direction")] ?? TURN.south, { x, y, z } = block.location;
  const free = way => !isFirm(block.dimension.getBlock({ x: x + dx * way, y, z: z + dz * way }));
  const way = free(1) ? (free(2) ? 2 : 1) : free(-1) ? (free(-2) ? -2 : -1) : 2;
  return { x: x + dx * way + 0.5, y, z: z + dz * way + 0.5, yaw: way > 0 ? yaw : yaw + 180 };
}
const moving = new Set(), building = new Map();
/** Baut die Halle hinter einem Spiegel – einmal, auch wenn zwei Freunde ihn zugleich berühren. */
function raiseHall(hall, realm) {
  let running = building.get(hall.i);
  if (!running) {
    running = hurry(raiseInStrips("mirror_hall", { dimension: realm, ...center(hall) }, (box, fn) => withLoaded(realm, box, fn, "ankunft"))).then(() => {
      hall.built = true;
      mirrors.touch();
    }).finally(() => building.delete(hall.i));
    building.set(hall.i, running);
  }
  return running;
}
async function enter(player, block) {
  if (block.permutation.getState("kaw:cracked")) return say(player, "cracked");
  const { dimension } = block, at = [block.location.x, block.location.y, block.location.z];
  let hall = mirrors.data.halls.find(h => h.d === dimension.id && h.at.every((v, i) => v === at[i]));
  if (!hall) mirrors.data.halls.push((hall = { i: mirrors.data.next++, d: dimension.id, at, rooms: 0, images: [], back: {} }));
  hall.back[player.id] = { d: dimension.id, ...inFront(block) };
  mirrors.touch();
  sound(dimension, "AMETHYST_BLOCK_RESONATE", block.location, { volume: 1.2, pitch: 0.7 });
  particle(dimension, "end_rod", { ...player.location, y: player.location.y + 1 }, { count: 24, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.05 });
  const realm = world.getDimension(REALM), goal = from(hall, ARRIVAL, 0.5);
  await veiled(player, (async () => {
    if (!hall.built) await raiseHall(hall, realm);
    await docked(realm, goal, async () => {
      if (player.isValid) await offShoulders(player);
      if (!player.isValid) return;
      dismount(player);
      player.teleport({ ...goal, y: FLOOR }, { dimension: realm, rotation: { x: 0, y: 180 } });
    });
  })(), { to: "mirror" });
  await system.waitTicks(20);
  if (!player.isValid) return;
  sound(realm, "AMETHYST_BLOCK_CHIME", goal, { volume: 1.5, pitch: 0.6 });
  say(player, hall.looted ? "again" : "enter");
}
async function leave(player) {
  const hall = hallAt(player.location.x), back = hall?.back[player.id], spawn = world.getDefaultSpawnLocation();
  const goal = back ?? { d: "minecraft:overworld", x: spawn.x + 0.5, y: undefined, z: spawn.z + 0.5, yaw: 0 }, dimension = world.getDimension(goal.d);
  sound(player.dimension, "AMETHYST_BLOCK_RESONATE", player.location, { volume: 1.2, pitch: 1.2 });
  await veiled(player, docked(dimension, goal, async () => {
    const y = goal.y ?? (dimension.getTopmostBlock({ x: Math.floor(goal.x), z: Math.floor(goal.z) })?.y ?? 100) + 1;
    if (player.isValid) await offShoulders(player);
    if (!player.isValid) return;
    dismount(player);
    player.teleport({ x: goal.x, y, z: goal.z }, { dimension, rotation: { x: 0, y: goal.yaw } });
    if (hall) {
      delete hall.back[player.id];
      if (hall.looted && hall.d === dimension.id) crack(dimension, hall.at) && soon(() => player.isValid && say(player, "shattered"));
      mirrors.touch();
    }
  }), { to: goal.d === "minecraft:overworld" ? "home" : undefined });
  await system.waitTicks(20);
}
/** Der alte Spiegel bekommt einen Sprung (beide Hälften). */
function crack(dimension, [x, y, z]) {
  let broken = false;
  for (const up of [0, 1]) {
    const half = dimension.getBlock({ x, y: y + up, z });
    if (half?.typeId !== OLD || half.permutation.getState("kaw:cracked")) continue;
    half.setPermutation(half.permutation.withState("kaw:cracked", true));
    broken = true;
  }
  if (broken) {
    sound(dimension, "GLASS_BREAK", { x, y: y + 1, z }, { volume: 1.4, pitch: 0.8 });
    particle(dimension, "block", { x: x + 0.5, y: y + 1, z: z + 0.5 }, { block: "minecraft:glass", count: 30, spread: { x: 0.4, y: 0.8, z: 0.4 } });
  }
  return broken;
}
// (die Blöcke haben keinen eigenen Baustein: Auf Antippen antwortet dieses Ereignis bei jedem Block)
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Spiegel", event => {
  const { player, isFirstEvent } = event, id = event.block.typeId;
  if (id !== OLD && id !== RETURN) return;
  event.cancel = true;
  if (!isFirstEvent || moving.has(player.id)) return;
  const upper = event.block.permutation.getState("minecraft:multi_block_part") === 1, place = event.block.location, dimension = event.block.dimension;
  moving.add(player.id);
  system.run(guard("Alter Spiegel", async () => {
    try {
      const lower = dimension.getBlock({ ...place, y: place.y - (upper ? 1 : 0) });
      if (id === OLD) await enter(player, lower);
      else if (dimension.id === REALM) await leave(player);
    } finally {
      moving.delete(player.id);
    }
  }));
}));

// ------------------------------------------------------------------------------------------------------------ Kammern und Spiegelbilder
const RANGED = /(?:^|[:_])(?:cross)?bow$|trident$/;
/** Wie gefährlich ein Gegenstand in der Hand eines Spiegelbilds wäre (Java: MirrorImages.threat): Waffen und Werkzeuge nach ihrem Schaden, Bogen und Armbrust mindestens
 *  sechseinhalb; Hacken schaden dort nicht und zählen wie alles, was sich abnutzt. */
export function threat(stack) {
  const { typeId: id } = stack, hit = /hoe$/.test(id) ? 0 : (WEAPONS[id] ?? 1) - 1, most = /bow$/.test(id) ? Math.max(hit, 6.5) : hit;
  return most > 0 ? 10 + most : stack.getComponent("minecraft:durability") ? 2 : 1;
}
/** Womit die Spiegelbilder kämpfen: die gefährlichsten Gegenstände des Spielers, jedes ein anderer – und keiner, den ein noch stehendes schon führt (`used`). */
export function arms(player, count, ranged, used) {
  const bag = player.getComponent("minecraft:inventory").container, seen = new Set(used), found = [];
  // (erst die Hand, dann das Gepäck, zuletzt die Zweithand: Bei gleicher Gefahr gilt diese Reihe)
  const stacks = [player.selectedSlotIndex, ...Array(bag.size).keys()].map(i => bag.getItem(i));
  for (const stack of [...stacks, player.getComponent("minecraft:equippable")?.getEquipment("Offhand")]) if (stack && !seen.has(stack.typeId)) seen.add(stack.typeId), found.push(stack);
  found.sort((a, b) => threat(b) - threat(a));
  const first = ranged ? found.find(s => RANGED.test(s.typeId)) : undefined;
  return [...(first ? [first] : []), ...found.filter(s => s !== first)].slice(0, count);
}
function awaken(realm, hall, room, bit, player) {
  // (eben erst hingelangt, und die Kammer ist noch nicht geladen: gleich noch einmal)
  if (!room.spots.every(place => realm.getBlock(from(hall, place)))) return;
  hall.rooms |= bit;
  const standing = hall.images.map(id => world.getEntity(id)).filter(image => image?.isValid), items = arms(player, room.spots.length, room.ranged, standing.map(heldBy).filter(Boolean));
  room.spots.forEach((place, i) => {
    const at = from(hall, place, 0.5), image = realm.spawnEntity(IMAGE, { ...at, y: FLOOR }, { initialPersistence: true, initialRotation: (Math.atan2(at.x - player.location.x, player.location.z - at.z) * 180) / Math.PI });
    image.addTag("kaw_spiegel");
    image.nameTag = mirrorWriting(player.name);
    dress(image, player, items[i]);
    enliven(image, player);
    hall.images.push(image.id);
    particle(realm, "block", { ...at, y: FLOOR + 1 }, { block: "minecraft:glass", count: 40, spread: { x: 0.4, y: 0.8, z: 0.4 }, speed: 0.1 });
    particle(realm, "end_rod", { ...at, y: FLOOR + 1 }, { count: 12, spread: { x: 0.3, y: 0.7, z: 0.3 }, speed: 0.04 });
    sound(realm, "AMETHYST_BLOCK_BREAK", at, { volume: 1.4, pitch: 0.6 });
  });
  say(player, room.spots.length > 1 ? "awaken_two" : "awaken");
  mirrors.touch();
}
/** Spiegelbild -> wie oft es schon nicht zu finden war */
const missing = new Map();
/** Ist eines fort, ohne zu zerspringen (friedlich, ein Befehl), obwohl der ganze Saal geladen ist, gilt es nach zehn Sekunden als zersprungen – sonst bliebe das Tor für immer zu. */
function recount(realm, hall) {
  if (hall.open || !hall.images.length || (hall.rooms & ALL) !== ALL || !ROOMS.every(({ spots }) => realm.isChunkLoaded(from(hall, spots[0])))) return;
  const left = hall.images.filter(id => {
    const times = world.getEntity(id)?.isValid ? 0 : (missing.get(id) ?? 0) + 1;
    if (times && times < 20) missing.set(id, times);
    else missing.delete(id);
    return times < 20;
  });
  if (left.length === hall.images.length) return;
  hall.images = left;
  mirrors.touch();
}
/** Das Spiegeltor zerspringt: Der Weg zum Schatz ist frei. */
function openGate(realm, hall) {
  if (hall.open || hall.images.length || (hall.rooms & ALL) !== ALL) return;
  const middle = from(hall, [0, 1, GATE_Z], 0.5);
  for (let x = -1; x <= 1; x++) for (let y = 0; y <= 2; y++) realm.setBlockType(from(hall, [x, y, GATE_Z]), "minecraft:air");
  hall.open = true;
  mirrors.touch();
  sound(realm, "GLASS_BREAK", middle, { volume: 2, pitch: 0.6 });
  sound(realm, "AMETHYST_BLOCK_RESONATE", middle, { volume: 2 });
  particle(realm, "block", middle, { block: "minecraft:glass", count: 40, spread: { x: 1, y: 1, z: 0.3 } });
  for (const player of everyoneIn(REALM)) if (hallAt(player.location.x) === hall) say(player, "gate");
}
every(10, () => {
  for (const player of everyoneIn(REALM)) {
    const hall = hallAt(player.location.x), { x, y, z } = player.location;
    if (!hall || !alive(player) || player.getGameMode() === "Spectator") continue;
    if (y < LOST) {
      // das Glas fängt ihn auf
      player.teleport({ ...from(hall, ARRIVAL, 0.5), y: FLOOR }, { rotation: { x: 0, y: 180 } });
      say(player, "caught");
      continue;
    }
    const lx = x - hall.i * SPACING;
    ROOMS.forEach((room, i) => {
      if (creative(player) || hall.rooms & (1 << i) || Math.abs(lx - room.x - 0.5) > HALF + 0.5 || Math.abs(z - room.z - 0.5) > HALF + 0.5 || Math.abs(y - FLOOR) > 8) return;
      awaken(player.dimension, hall, room, 1 << i, player);
    });
    // (nach einem Neustart mitten im letzten Zerspringen)
    recount(player.dimension, hall);
    if (!hall.open && !hall.images.length) openGate(player.dimension, hall);
  }
}, "Spiegelreich");
world.afterEvents.entityDie.subscribe(guard("Spiegelbild", ({ deadEntity: image }) => {
  if (image.typeId !== IMAGE) return;
  const hall = mirrors.data.halls.find(h => h.images.includes(image.id));
  if (!hall) return;
  hall.images.splice(hall.images.indexOf(image.id), 1);
  mirrors.touch();
  openGate(world.getDimension(REALM), hall);
}));
world.afterEvents.playerInteractWithBlock.subscribe(guard("Schatz im Spiegelreich", ({ player, block }) => {
  if (block.dimension.id !== REALM || !/chest$/.test(block.typeId)) return;
  const hall = hallAt(block.location.x), goal = hall && from(hall, TREASURE);
  if (!goal || block.location.x !== goal.x || block.location.y !== goal.y || block.location.z !== goal.z) return;
  hall.looted = true;
  mirrors.touch();
  emit("feat", { player, id: "adventure/mirror_treasure" });
}));

// ------------------------------------------------------------------------------------------------------------ Was dort nicht geht
const forbid = (event, player, key = "forbidden") => {
  event.cancel = true;
  soon(() => player.isValid && say(player, key));
};
const PLACES = /bucket$|flint_and_steel$|fire_charge$|spawn_egg$|boat$|minecart$|end_crystal$|armor_stand$|item_frame$|painting$|_seeds$|bone_meal$|_hoe$|_shovel$/;
world.beforeEvents.playerBreakBlock.subscribe(guard("Spiegel", event => {
  const { player, block } = event;
  // ein heiler Spiegel ist mit seinem Reich verbunden und lässt sich nirgends abbauen
  if (creative(player) || cutsWeb(event)) return;
  if (player.dimension.id === REALM) forbid(event, player);
  else if (block.typeId === OLD && !block.permutation.getState("kaw:cracked")) event.cancel = true;
}));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Spiegel", event => {
  const { itemStack, player, block } = event;
  if (!itemStack || player.dimension.id !== REALM || creative(player) || handy(player, block, itemStack)) return;
  if (PLACES.test(itemStack.typeId) || BlockTypes.get(itemStack.typeId)) forbid(event, player);
}));
world.beforeEvents.explosion.subscribe(event => {
  if (event.dimension.id === REALM) event.setImpactedBlocks([]);
});
// kein Sprung trägt an den Spiegelbildern vorbei
world.beforeEvents.itemUse.subscribe(event => {
  const { source: player, itemStack } = event;
  if (player.dimension.id === REALM && !creative(player) && /ender_pearl$|chorus_fruit$/.test(itemStack.typeId)) forbid(event, player, "no_leap");
});
/** Für Proben: alle Inseln. */
export const halls = () => mirrors.data.halls;
