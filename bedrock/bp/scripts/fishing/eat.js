// Rohen Fisch essen: Jede Art wirkt anders – manche versetzt einen, manche nimmt alle Leiden. Was man gekostet hat, steht danach im Fischbuch.
import { system, world } from "@minecraft/server";
import { item } from "../core/components.js";
import { apply, cleanse } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { guard } from "../core/time.js";
import { rand, randInt } from "../core/vec.js";
import { isFish, speciesOf } from "./kinds.js";
import { tasted } from "./log.js";

/** Wie eine Chorusfrucht: an einen freien Platz in der Nähe. */
export function blink(player, range) {
  const { dimension, location: from } = player;
  for (let i = 0; i < 16; i++) {
    const x = Math.floor(from.x) + randInt(-range, range), z = Math.floor(from.z) + randInt(-range, range);
    for (let y = Math.min(dimension.heightRange.max - 3, Math.floor(from.y) + Math.ceil(range / 2)); y > Math.floor(from.y) - range && y > dimension.heightRange.min; y--) {
      const feet = dimension.getBlock({ x, y, z }), ground = feet?.below();
      if (!feet?.isAir || !feet.above()?.isAir || !ground || ground.isAir || ground.isLiquid) continue;
      for (let n = 0; n < 12; n++) particle(dimension, "minecraft:endrod", { x: from.x + rand(-0.4, 0.4), y: from.y + rand(0.2, 1.8), z: from.z + rand(-0.4, 0.4) });
      player.teleport({ x: x + 0.5, y, z: z + 0.5 });
      sound(dimension, "mob.endermen.portal", player.location, { volume: 0.8 });
      return true;
    }
  }
  return false;
}

export function eatFish(player, fish) {
  for (const [effect, ticks, level] of fish.effects) apply(player, effect, Math.max(1, ticks), level);
  if (fish.special === "teleport_far") blink(player, 8);
  else if (fish.special === "teleport_near") blink(player, 4);
  else if (fish.special === "cleanse") for (let i = 0; i < 12 && cleanse(player); i++);
  tasted(player, fish.id);
}

const last = new Map();
function finish(player, stack) {
  if (!stack || !isFish(stack.typeId) || system.currentTick - (last.get(player.id) ?? -9) <= 2) return;
  last.set(player.id, system.currentTick);
  const fish = speciesOf(stack);
  if (fish) eatFish(player, fish);
}
item("kingdomsatwar:fish", {
  onConsume({ itemStack, source }) {
    if (source?.typeId === "minecraft:player") finish(source, itemStack);
  },
});
world.afterEvents.itemCompleteUse.subscribe(guard("Fisch essen", ({ source, itemStack }) => finish(source, itemStack)));
world.afterEvents.playerLeave.subscribe(({ playerId }) => last.delete(playerId));
