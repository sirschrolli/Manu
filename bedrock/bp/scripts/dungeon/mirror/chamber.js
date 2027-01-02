// Die Spiegelkammern der Dungeons: Wer eintritt, dem treten seine Spiegelbilder aus dem Glas entgegen (je tiefer, desto mehr). Sind alle zersprungen,
// zerspringt auch der große Spiegel, und der Schatz dahinter ist frei.
import { EquipmentSlot, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { guard } from "../../core/time.js";
import { weaponDamage } from "../../hero/powers.js";
import { present } from "../construction.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../generated/plan.js";
import { DungeonFurnisher } from "../generated/rooms.js";
import { onRoom } from "../realm.js";
import { dungeonOf } from "../record.js";
import { TAG } from "../tags.js";
import { hint } from "../words.js";
import { IMAGE, image } from "./fight.js";
import { WEAPON, weaponOf } from "./image.js";

const AWAKE = 1, DONE = 2, MARK = "kaw_dungeon_mirror_", GLASS = "kingdomsatwar:mirror_glass";
const shoots = stack => weaponOf(stack) !== WEAPON.MELEE;
/** Wie gefährlich ein Gegenstand in der Hand eines Spiegelbilds ist. */
function threat(stack) {
  // (ohne die Faust, die in jedem Hieb steckt)
  const damage = Math.max(weaponDamage(stack) - 1, shoots(stack) ? 6.5 : 0);
  return damage > 0 ? 10 + damage : stack.getComponent("minecraft:durability") ? 2 : 1;
}
/** Womit seine Spiegelbilder kämpfen: das Gefährlichste, was er trägt, jedes etwas anderes; `ranged`: zuerst etwas, das schießt. Fehlt etwas, sind die Hände leer. */
export function arms(player, count, used, ranged) {
  const { container } = player.getComponent("minecraft:inventory"), seen = new Set(used), found = [];
  const look = stack => stack && !seen.has(stack.typeId) && (seen.add(stack.typeId), found.push(stack));
  look(container.getItem(player.selectedSlotIndex));
  for (let i = 0; i < container.size; i++) look(container.getItem(i));
  look(player.getComponent("minecraft:equippable").getEquipment(EquipmentSlot.Offhand));
  found.sort((a, b) => threat(b) - threat(a));
  const first = ranged ? found.find(shoots) : undefined;
  return Array.from({ length: count }, (_, i) => [...(first ? [first] : []), ...found.filter(stack => stack !== first)][i]);
}

const center = (dungeon, room) => {
  const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, room.floor, room.i0, room.j0);
  return { x: x + 0.5, y: y + 1, z: z + 0.5 };
};
/** Wie viele Spiegelbilder dieser Kammer noch stehen. */
const left = (dungeon, room) => dungeon.dimension.getEntities({ type: IMAGE, tags: [MARK + room.id], location: center(dungeon, room), maxDistance: 60 }).filter(alive).length;

/** Jedem, der darin steht, treten seine Spiegelbilder entgegen. */
function awaken(dungeon, room) {
  dungeon.data.mirrors[room.id] = AWAKE;
  dungeon.save();
  const { dimension } = dungeon, spots = DungeonFurnisher.mirrorSpots(dungeon.plan, dungeon.index, room), inside = dungeon.party.filter(player => dungeon.roomAt(player.location) === room);
  if (!spots.length) return;
  const each = Math.min(3, 1 + Math.floor((room.floor + 1) / 2)), used = new Set();
  let k = 0;
  for (const player of inside) {
    for (const stack of arms(player, each, used, !k)) {
      const { x, y, z } = spots[k++ % spots.length], one = image(dimension, { x, y, z }, player, stack, { tags: [MARK + room.id, TAG.mob], yaw: (Math.atan2(x - player.location.x, player.location.z - z) * 180) / Math.PI });
      // (für die Zählung der Gegner einer Ebene; schlafen legt es sich nie)
      one.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: room.id }));
      if (stack) used.add(stack.typeId);
      particle(dimension, "block", { x, y: y + 1, z }, { block: "minecraft:glass", count: 24, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.05 });
    }
  }
  const middle = center(dungeon, room);
  sound(dimension, "AMETHYST_BLOCK_RESONATE", middle, { volume: 2, pitch: 0.6 });
  sound(dimension, "GLASS_BREAK", middle, { pitch: 1.4 });
  for (const player of inside) hint(player, "§u", "mirror_awake");
}
const doorOf = (dungeon, room) => DungeonFurnisher.mirrorDoor(dungeon.plan, dungeon.index, room);
function clear({ dimension }, door) {
  for (const { x, y, z } of door) {
    const block = dimension.getBlock({ x, y, z });
    if (!block || block.isAir) continue;
    particle(dimension, "block", { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, { block: "minecraft:glass", count: 8, spread: 0.4 });
    block.setType("minecraft:air");
  }
}
/** Keines steht mehr: Der große Spiegel zerspringt. */
export function shatter(dungeon, room) {
  if (dungeon.data.mirrors[room.id] === DONE) return;
  dungeon.data.mirrors[room.id] = DONE;
  dungeon.save();
  const { dimension } = dungeon, middle = center(dungeon, room);
  clear(dungeon, doorOf(dungeon, room));
  sound(dimension, "GLASS_BREAK", middle, { volume: 2, pitch: 0.6 });
  sound(dimension, "AMETHYST_BLOCK_CHIME", middle, { volume: 2 });
  for (const player of dungeon.people) if (Math.hypot(player.location.x - middle.x, player.location.y - middle.y, player.location.z - middle.z) < 30) hint(player, "§u", "mirror_shattered");
}

/** Kammer -> wie oft hintereinander kein Spiegelbild zu sehen war. Die Wesen laden später als die Blöcke: Erst nach so vielen Blicken (fünf Sekunden) steht wirklich keines mehr. */
const missing = new Map(), PATIENCE = 10;
onRoom((dungeon, player, room) => {
  // (wer mitten in der Kammer wieder in die Welt kommt, steht manchmal eher da als sie: Dann ist noch nichts zu sehen, und es ginge auch nichts auf)
  if (room.kind !== Kind.MIRROR || !dungeon.built(room) || !present(dungeon, room)) return;
  const state = dungeon.data.mirrors[room.id], key = `${dungeon.index}/${room.id}`;
  if (!state) return void awaken(dungeon, room);
  if (state === DONE) {
    // (bis 1.0.10 galt er in diesem Augenblick als zersprungen und stand doch noch da)
    const door = doorOf(dungeon, room);
    if (dungeon.dimension.getBlock(door[0])?.typeId === GLASS) clear(dungeon, door);
    return;
  }
  if (left(dungeon, room)) return void missing.delete(key);
  // (nach einem Neustart mitten im letzten Zerspringen)
  missing.set(key, (missing.get(key) ?? 0) + 1);
  if (missing.get(key) <= PATIENCE) return;
  missing.delete(key);
  shatter(dungeon, room);
});
world.afterEvents.entityDie.subscribe(guard("Spiegelkammer", ({ deadEntity: dead }) => {
  if (dead.typeId !== IMAGE || !dead.isValid) return;
  const tag = dead.getTags().find(name => name.startsWith(MARK)), dungeon = tag && dungeonOf(dead), room = dungeon?.plan.rooms()[+tag.slice(MARK.length)];
  if (room && !left(dungeon, room)) shatter(dungeon, room);
}));
