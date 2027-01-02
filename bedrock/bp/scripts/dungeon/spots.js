// Wo man in einem Raum stehen kann, und wer dort erscheint.
import { EntityTypes } from "@minecraft/server";
import { standNear } from "../core/walk.js";
import { boxOf } from "./floors.js";
import { DungeonRealm } from "./generated/plan.js";

/** Die Kennung eines Wesens nach seinem Namen in Java: ein eigenes oder das von Minecraft („zombie“ hat die Mod in Bedrock nicht noch einmal). */
export const creature = name => (EntityTypes.get(`kingdomsatwar:${name}`) ? `kingdomsatwar:${name}` : `minecraft:${name}`);

const BAD = /spikes$|lava$|fire$|magma$|iron_trapdoor$/;
/** Eine Stelle in diesem Raum, an der man stehen kann, möglichst nah seiner Mitte – oder undefined. */
export function spotIn(dungeon, room) {
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, room), { dimension } = dungeon;
  return standNear(dimension, { x: (x0 + x1) / 2, y: DungeonRealm.floorY(room.floor), z: (z0 + z1) / 2 }, {
    to: 5, up: 2, down: 1,
    ok: (x, y, z) => ![y, y - 1].some(h => BAD.test(dimension.getBlock({ x, y: h, z })?.typeId ?? "") || dimension.getBlock({ x, y: h, z })?.isLiquid),
  });
}
