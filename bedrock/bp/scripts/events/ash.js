// Asche, die ein Vulkan streut: Frische Asche liegt ein paar Minuten, dann sinkt sie ein, und das Land blüht (FreshAshBlock); Vulkanasche ist ein
// Dünger wie Knochenmehl.
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { PACE } from "../blocks/growth.js";
import { block, item } from "../core/components.js";
import { particle, sound } from "../core/fx.js";
import { chance, pick, randInt } from "../core/vec.js";
import { grow, isCrop } from "./crops.js";
import { blockAt, idAt, isAir, isGround, isPlant, isWater, surface } from "./land.js";

export const FRESH_ASH = "kingdomsatwar:fresh_ash";
const FLOWERS = ["poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "orange_tulip", "red_tulip"];
const DIRT = new Set(["minecraft:dirt", "minecraft:coarse_dirt", "minecraft:dirt_with_roots", "kingdomsatwar:cinder_soil"]);

/** Wächst hier etwas nach: ein Halm, ein Farn, eine Blume? */
export function sprout(dimension, at) {
  const roll = Math.random(), plant = roll < 0.42 ? "short_grass" : roll < 0.5 ? "fern" : roll < 0.85 ? pick(FLOWERS) : undefined;
  if (plant) dimension.setBlockType(at, `minecraft:${plant}`);
  return !!plant;
}

/** Die Asche sinkt ein: Aus Erde wird Gras, und auf dem Gras wächst etwas. Auf Sand und Stein verweht sie nur. */
export function bloom(dimension, at) {
  const below = { ...at, y: at.y - 1 };
  dimension.setBlockType(at, "minecraft:air");
  let green = false;
  if (DIRT.has(idAt(dimension, below))) {
    dimension.setBlockType(below, "minecraft:grass_block");
    green = true;
  }
  if (idAt(dimension, below) !== "minecraft:grass_block") return;
  if (sprout(dimension, at) || green) particle(dimension, "happy_villager", { x: at.x + 0.5, y: at.y + 0.4, z: at.z + 0.5 }, { count: 4, spread: 0.3 });
}

block(FRESH_ASH, {
  onRandomTick({ block: ash, dimension }) {
    // (Bedrock lost Blöcke seltener aus als Java: Darum zählt mancher Zug doppelt)
    const age = ash.permutation.getState("kaw:age") + (chance(PACE - 1) ? 2 : 1);
    if (isAir(ash.below()?.typeId ?? "minecraft:air")) dimension.setBlockType(ash.location, "minecraft:air");
    else if (age <= 3) ash.setPermutation(ash.permutation.withState("kaw:age", age));
    else bloom(dimension, ash.location);
  },
});

/** Ein Hauch Asche auf diese Stelle: auf natürlichen Boden als frische Asche, auf ein Feld als Dünger. */
export function sprinkle(dimension, x, z) {
  const land = surface(dimension, x, z);
  if (!land) return undefined;
  const at = { x, y: land.y, z };
  if (isCrop(land.on)) return grow(blockAt(dimension, at), randInt(1, 3)) ? "crop" : undefined;
  if (!(isAir(land.on) || isPlant(land.on)) || !isGround(land.ground) || land.ground === FRESH_ASH || land.ground === "kingdomsatwar:ash_layer" || isWater(land.ground)) return undefined;
  dimension.setBlockPermutation(at, BlockPermutation.resolve(FRESH_ASH));
  return "ash";
}

/** Düngt wie Knochenmehl: Felder wachsen, Setzlinge auch, auf Gras sprießt es ringsum. Wahr, wenn es gewirkt hat. */
export function fertilize(dimension, at) {
  const target = blockAt(dimension, at);
  if (!target) return false;
  const { typeId } = target;
  let done = false;
  if (isCrop(typeId)) done = grow(target, randInt(2, 5)) || grow(target, 1);
  else if (/_sapling$/.test(typeId) && typeId.startsWith("minecraft:")) {
    done = true;
    if (chance(0.45)) target.setPermutation(target.permutation.withState("age_bit", true));
  } else if (typeId === "minecraft:grass_block" && isAir(target.above()?.typeId ?? "")) {
    done = true;
    for (let i = 0; i < 24; i++) {
      const spot = { x: at.x + randInt(-3, 3), y: at.y + 1, z: at.z + randInt(-3, 3) };
      for (let dy = 1; dy >= -1; dy--) {
        if (idAt(dimension, { ...spot, y: at.y + dy }) === "minecraft:grass_block" && isAir(idAt(dimension, { ...spot, y: at.y + dy + 1 }))) {
          sprout(dimension, { ...spot, y: at.y + dy + 1 });
          break;
        }
      }
    }
  }
  if (!done) return false;
  particle(dimension, "happy_villager", { x: at.x + 0.5, y: at.y + 0.6, z: at.z + 0.5 }, { count: 12, spread: { x: 0.4, y: 0.3, z: 0.4 } });
  sound(dimension, "BONE_MEAL_USE", at, { volume: 1, pitch: 1 });
  return true;
}
item("kingdomsatwar:fertilizer", {
  onUseOn({ source, block: target, itemStack }) {
    if (!fertilize(target.dimension, target.location) || source.typeId !== "minecraft:player" || source.getGameMode() === "Creative") return;
    const hand = source.getComponent("minecraft:equippable");
    hand.setEquipment("Mainhand", itemStack.amount > 1 ? new ItemStack(itemStack.typeId, itemStack.amount - 1) : undefined);
  },
});
