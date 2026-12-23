// Beute der Monster mit Minecraft-Kennung (die eigenen haben eigene Beutelisten, tools/kaw/loot.py): Die Welt ist karg – jeder Haufen, den sie fallen
// lassen, geht mit 35 Prozent verloren (nie, was man für den Fortgang braucht, und nichts Seltenes) –, dafür steckt bei jedem zehnten eine Bronzemünze in der Tasche. Gerufene Gebeine zerfallen ohne Beute.
import { ItemStack, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { guard, soon } from "../core/time.js";
import { chance, dist } from "../core/vec.js";
import { dust } from "./fx.js";
import { middle } from "./strike.js";

/** Java: Merkmal „drops_coins“ */
const POOR = new Set(["zombie", "husk", "drowned", "zombie_villager_v2", "zombie_villager", "skeleton", "stray", "bogged", "parched", "creeper", "spider", "cave_spider", "witch", "slime", "phantom",
  "pillager", "vindicator", "evocation_illager", "ravager", "vex", "silverfish", "endermite", "enderman", "guardian", "elder_guardian", "shulker", "breeze", "blaze", "ghast", "magma_cube",
  "wither_skeleton", "piglin_brute", "zombie_pigman", "hoglin", "zoglin", "creaking", "camel_husk", "sulfur_cube"].map(name => `minecraft:${name}`));
/** Bleibt immer liegen */
const SPARED = /ender_pearl|ender_eye|blaze_rod|ghast_tear|shulker_shell|skull|_head$|nether_star|totem|breeze_rod|echo_shard|trident|nautilus|music_disc|ominous_bottle|banner|heavy_core|enchanted|diamond|netherite|emerald|^kingdomsatwar:/;
const LOST = 0.35, COIN = "kingdomsatwar:bronze_coin";

// ------------------------------------------------------------------------------------------- Karge Beute
/** Wer in diesem Tick starb: { at, dimension } – was gleich darauf dort zu Boden fällt, gehört ihm. */
let fallen = [], since = -1;
world.afterEvents.entityDie.subscribe(guard("Beute", ({ deadEntity }) => {
  if (!deadEntity.isValid || !POOR.has(deadEntity.typeId)) return;
  if (since !== system.currentTick) fallen = [], (since = system.currentTick);
  fallen.push({ at: deadEntity.location, dimension: deadEntity.dimension.id });
}));
world.afterEvents.entitySpawn.subscribe(guard("karge Beute", ({ entity }) => {
  if (since !== system.currentTick || !entity.isValid || entity.typeId !== "minecraft:item") return;
  const at = entity.location, here = entity.dimension.id;
  if (!fallen.some(f => f.dimension === here && dist(f.at, at) < 1.6) || !chance(LOST)) return;
  const stack = entity.getComponent("minecraft:item")?.itemStack;
  if (!stack || SPARED.test(stack.typeId) || stack.getComponent("minecraft:enchantable")?.getEnchantments().length) return;
  entity.remove();
}));

on("enemy_killed", ({ player, entity, id, weapon }) => {
  if (!POOR.has(id) || !entity?.isValid || !player?.isValid || !world.gameRules.doMobLoot) return;
  const looting = weapon?.getComponent("minecraft:enchantable")?.getEnchantment("looting")?.level ?? 0;
  if (chance(looting ? 0.1 + 0.03 * looting : 0.1)) entity.dimension.spawnItem(new ItemStack(COIN), { ...entity.location, y: entity.location.y + 0.3 });
});

// ------------------------------------------------------------------------------------------- Gerufene Gebeine
onDamage("gerufene Gebeine", 298, hit => {
  if (hit.cancel || hit.amount < hit.health || !hit.target.hasTag("kaw_bone_summon")) return;
  const { target } = hit;
  hit.cancel = true;
  soon(() => {
    if (!target.isValid) return;
    dust(target.dimension, middle(target), 0xe6dfca, { count: 26, wide: 0.3, high: 0.8, speed: 1, rise: -2, size: 1.3 });
    target.dimension.playSound("dig.bone_block", target.location, { volume: 1, pitch: 0.7 });
    target.remove();
  }, "Gebeine zerfallen");
});
