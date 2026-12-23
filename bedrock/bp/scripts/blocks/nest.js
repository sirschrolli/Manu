// Spinnennester: Eier, aus denen Spinnlinge schlüpfen, wenn jemand zu nahe kommt, und Kokons, in denen noch eine Spinne sitzen kann.
import { Difficulty, system, world } from "@minecraft/server";
import { block } from "../core/components.js";
import { particle, sound } from "../core/fx.js";
import { chance, randInt } from "../core/vec.js";
import { creative, enchantment, inHand, spectator } from "../gear/lib.js";
import { set } from "./ground.js";

const REACH = 3, SPIDERLING = "kingdomsatwar:spiderling", CAVE_SPIDER = "minecraft:cave_spider";
const wakes = player => player.isValid && !creative(player) && !spectator(player) && world.getDifficulty() !== Difficulty.Peaceful;

function burst(dimension, at, target) {
  for (let n = randInt(2, 3); n > 0; n--) {
    const a = Math.random() * Math.PI * 2, young = dimension.spawnEntity(SPIDERLING, { x: at.x + 0.5 + Math.cos(a) * 0.3, y: at.y + 0.1, z: at.z + 0.5 + Math.sin(a) * 0.3 });
    if (target?.isValid) system.run(() => young.isValid && target.isValid && young.applyDamage(0.001, { cause: "entityAttack", damagingEntity: target }));
  }
  const middle = { x: at.x + 0.5, y: at.y + 0.4, z: at.z + 0.5 };
  particle(dimension, "block", middle, { block: "kingdomsatwar:silk_block", count: 22, spread: 0.3 });
  sound(dimension, "FROGSPAWN_HATCH", middle, { volume: 1.2, pitch: 0.7 });
  sound(dimension, "SPIDER_AMBIENT", middle, { volume: 0.8, pitch: 1.9 });
}

/** Kommt jemand zu nahe, platzen sie (einmal je Sekunde: touch.js). */
export function hatch(player, dimension, at) {
  const { x, y, z } = player.location;
  if ((at.x + 0.5 - x) ** 2 + (at.y + 0.5 - y) ** 2 + (at.z + 0.5 - z) ** 2 > REACH * REACH || !wakes(player)) return;
  const b = dimension.getBlock(at);
  if (b?.typeId !== "kingdomsatwar:spider_eggs" || !set(b, { "kaw:hatched": true })) return;
  burst(dimension, at, player);
}

block("kingdomsatwar:eggs", {
  onPlayerBreak({ block: b, player, brokenBlockPermutation }) {
    if (player && !brokenBlockPermutation.getState("kaw:hatched") && wakes(player)) burst(b.dimension, b.location, player);
  },
});

block("kingdomsatwar:cocoon", {
  onPlayerBreak({ block: b, player, brokenBlockPermutation }) {
    const at = b.center();
    particle(b.dimension, "item_cobweb", at, { count: 12, spread: 0.3 });
    sound(b.dimension, "WOOL_BREAK", at, { pitch: 0.7 });
    if (!player || !wakes(player) || enchantment(inHand(player), "silk_touch") || !chance(1 / 6)) return;
    b.dimension.spawnEntity(CAVE_SPIDER, { x: at.x, y: b.y + (brokenBlockPermutation.getState("kaw:hanging") ? 0.2 : 0.1), z: at.z });
    sound(b.dimension, "SPIDER_AMBIENT", at, { pitch: 1.4 });
  },
});
