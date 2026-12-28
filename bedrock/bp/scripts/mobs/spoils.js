// Beute der Monster mit Minecraft-Kennung (die eigenen haben eigene Beutelisten, tools/kaw/loot.py): Die Welt ist karg – jeder Haufen, den sie fallen
// lassen, geht mit 35 Prozent verloren (nie, was man für den Fortgang braucht, und nichts Seltenes) –, dafür steckt bei jedem zehnten eine Bronzemünze in der Tasche. Gerufene Gebeine zerfallen ohne Beute.
import { ItemStack, system, world } from "@minecraft/server";
import { roll } from "../boss/core/reward.js";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { guard, later, soon } from "../core/time.js";
import { chance, dist } from "../core/vec.js";
import { FOR_PLAYERS } from "../data/loot.js";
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
/** Was in den letzten Ticks zu Boden fiel: { entity, at, tick } – die Beute erscheint einen Tick nach der Nachricht vom Tod. */
let dropped = [];
world.afterEvents.entitySpawn.subscribe(guard("karge Beute", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== "minecraft:item") return;
  const now = system.currentTick;
  if (dropped.length > 24) dropped = dropped.filter(d => now - d.tick < 5);
  dropped.push({ entity, at: entity.location, tick: now });
}));
world.afterEvents.entityDie.subscribe(guard("Beute", ({ deadEntity }) => {
  if (!deadEntity.isValid || !POOR.has(deadEntity.typeId)) return;
  const at = deadEntity.location, when = system.currentTick;
  later(3, () => {
    for (const d of dropped) {
      if (d.done || d.tick < when || d.tick > when + 2 || dist(d.at, at) > 1.8 || !d.entity.isValid) continue;
      d.done = true;
      const stack = d.entity.getComponent("minecraft:item")?.itemStack;
      if (chance(LOST) && stack && !SPARED.test(stack.typeId) && !stack.getComponent("minecraft:enchantable")?.getEnchantments().length) d.entity.remove();
    }
  }, "karge Beute");
}));

on("enemy_killed", ({ player, entity, id, weapon }) => {
  if (!POOR.has(id) || !entity?.isValid || !player?.isValid || !world.gameRules.doMobLoot) return;
  const looting = weapon?.getComponent("minecraft:enchantable")?.getEnchantment("looting")?.level ?? 0;
  if (chance(looting ? 0.1 + 0.03 * looting : 0.1)) entity.dimension.spawnItem(new ItemStack(COIN), { ...entity.location, y: entity.location.y + 0.3 });
});
/** Eigene Wesen, die etwas nur für Spieler fallen lassen (loot_tables/entities/<name>.player.json: dieselben Würfe ohne die Bedingung) */
const RARE = new Set(FOR_PLAYERS);
// Wer mitgekämpft hat, dem gilt der Sieg auch, wenn eine Wache den letzten Schlag setzt (core/credit.js): Die Münze gibt es dann ebenso, und was das Spiel nach zwanzig Sekunden nicht mehr
// herausrückt, legen wir hin
on("enemy_fought", ({ entity, id, killer, late }) => {
  if (killer?.typeId === "minecraft:player" || !entity?.isValid || !world.gameRules.doMobLoot) return;
  const { dimension } = entity, at = { ...entity.location, y: entity.location.y + 0.3 }, name = id.replace("kingdomsatwar:", "");
  if (POOR.has(id) && chance(0.1)) dimension.spawnItem(new ItemStack(COIN), at);
  if (late && id !== name && RARE.has(name)) for (const stack of roll(`entities/${name}.player`)) dimension.spawnItem(stack, at);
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
