// Die Regeln des Urmeers (Java: UrmeerRules). Keine Lava: Wer dort einen Eimer ausgießt, dem erlischt sie zischend, und der Eimer bleibt voll – aus der
// Hand, aus einem Werfer, im Kessel. Und niemand legt es trocken: Ein Schwamm saugt sich sofort voll, aber das Wasser bleibt.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { consume, creative, fx, inHand, roll, snd } from "./lib.js";

/** Wo diese Regeln gelten (die Proben nehmen kurz eine andere Welt dazu). */
export const SEAS = new Set(["kingdomsatwar:urmeer"]);
const SIDES = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], West: [-1, 0, 0], East: [1, 0, 0] };
/** Wohin ein Werfer zeigt (Zustand `facing_direction`). */
const FACING = ["Down", "Up", "North", "South", "West", "East"];
const center = ({ x, y, z }, up = 0.5) => ({ x: x + 0.5, y: y + up, z: z + 0.5 });
const beside = (block, side) => block.offset({ x: SIDES[side][0], y: SIDES[side][1], z: SIDES[side][2] });
const isWater = block => /^minecraft:(flowing_)?water$/.test(block?.typeId ?? "");

/** Die Lava erlischt: Zischen, Dampf und Bläschen, und ein Hinweis an den, der es versucht hat. */
function quench(dimension, at, player) {
  snd(dimension, "FIRE_EXTINGUISH", center(at), 0.7, roll(1.7, 0.6));
  snd(dimension, "LAVA_EXTINGUISH", center(at), 0.6, roll(0.8, 0.3));
  fx(dimension, "LARGE_SMOKE", center(at), 10, 0.4, 0.02);
  fx(dimension, "CLOUD", center(at, 0.8), 6, 0.3, 0.02);
  fx(dimension, "BUBBLE_COLUMN_UP", center(at), 12, 0.35, 0.05);
  if (player?.isValid) actionbar(player, "§b", t("message.kingdomsatwar.urmeer_no_lava"));
}

/** Der Schwamm saugt sich voll und nimmt doch keinen Tropfen weg. */
function soak(player, cell) {
  if (!player.isValid || !cell.isValid || inHand(player)?.typeId !== "minecraft:sponge") return;
  const { dimension } = player, at = center(cell.location);
  cell.setType("minecraft:wet_sponge");
  if (!creative(player)) consume(player);
  snd(dimension, "SPONGE_ABSORB", at, 1, 0.8);
  fx(dimension, "BUBBLE", at, 20, 0.5, 0.05);
  for (const other of dimension.getPlayers({ location: at, maxDistance: 8 })) actionbar(other, "§b", t("message.kingdomsatwar.urmeer_no_sponge"));
}

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Urmeer", event => {
  const { player, block, itemStack: stack } = event, lava = stack?.typeId === "minecraft:lava_bucket";
  if (!lava && stack?.typeId !== "minecraft:sponge" || !SEAS.has(player.dimension.id)) return;
  if (!player.isSneaking && block.getComponent("minecraft:inventory")) return;          // Truhen öffnen sich wie immer
  const cell = lava && block.typeId.endsWith("cauldron") ? block : beside(block, event.blockFace);
  if (!cell) return;
  if (!lava && !(cell.isAir || cell.isLiquid) || !lava && !isWater(cell) && !Object.keys(SIDES).some(side => isWater(beside(cell, side)))) return;
  event.cancel = true;
  if (event.isFirstEvent) soon(() => (lava ? quench(player.dimension, cell.location, player) : soak(player, cell)), "Urmeer");
}));

/** Der Werfer, aus dem die Lava kam, behält seinen Eimer voll. */
function refill(dimension, at) {
  const cell = dimension.getBlock(at);
  for (const side in SIDES) {
    const block = cell && beside(cell, side);
    if (block?.typeId !== "minecraft:dispenser") continue;
    const [x, y, z] = SIDES[FACING[block.permutation.getState("facing_direction")]], bag = block.getComponent("minecraft:inventory")?.container;
    if (!bag || block.x + x !== cell.x || block.y + y !== cell.y || block.z + z !== cell.z) continue;
    for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === "minecraft:bucket") return void bag.setItem(i, new ItemStack("minecraft:lava_bucket"));
  }
}
/** Löscht, was in seiner Nähe doch an Lava steht. Gibt zurück, wie viele Blöcke es waren. */
export function cool(player) {
  const { dimension, location: { x, y, z } } = player, { min, max } = dimension.heightRange, cells = [];
  const volume = new BlockVolume({ x: x - 10, y: Math.max(min, y - 6), z: z - 10 }, { x: x + 10, y: Math.min(max - 1, y + 6), z: z + 10 });
  for (const at of dimension.getBlocks(volume, { includeTypes: ["minecraft:lava", "minecraft:flowing_lava"] }, true).getBlockLocationIterator()) cells.push({ ...at });
  for (const at of cells) {
    const cell = dimension.getBlock(at);
    refill(dimension, at);
    cell.setType(["Up", "North", "South", "West", "East"].some(side => isWater(beside(cell, side))) ? "minecraft:water" : "minecraft:air");
  }
  if (cells.length) quench(dimension, cells[0]);
  return cells.length;
}
const coolFor = guard("Urmeer", cool);
every(20, () => {
  for (const player of everyone()) if (player.isValid && SEAS.has(player.dimension.id)) coolFor(player);
}, "Urmeer");
