// Behutsamkeit: Mit ihr fällt in Bedrock jeder eigene Block als er selbst – auch die Tomatenpflanze, der Kristall, die doppelte Stufe oder der halb
// gegessene Braten. In Java geben sie trotzdem, was in ihrer Beutetabelle steht; das holt dieses Script nach (Liste: tools/kaw/blockbehaviour.py).
import { ItemStack, world } from "@minecraft/server";
import { guard } from "../core/time.js";
import { UNSILKY } from "../data/block_rules.js";
import { creative } from "../gear/lib.js";

const PLAIN = new Set(UNSILKY.map(name => `kingdomsatwar:${name}`));
const bare = stack => !stack.nameTag && !stack.getLore().length && !stack.getDynamicPropertyIds().length;

world.afterEvents.playerBreakBlock.subscribe(guard("Behutsamkeit", ({ player, dimension, block, brokenBlockPermutation, itemStackBeforeBreak: tool }) => {
  const id = brokenBlockPermutation.type.id;
  if (!PLAIN.has(id) || !tool?.getComponent("minecraft:enchantable")?.hasEnchantment("silk_touch") || creative(player)) return;
  const at = block.center();
  // (Hat ein Script dasselbe fallen lassen, etwa ein Fenster mit seinem Muster, trägt es einen Namen oder eine Beschreibung: Das bleibt liegen.)
  const itself = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 1.6 }).find(e => {
    const stack = e.getComponent("minecraft:item").itemStack;
    return stack.typeId === id && bare(stack);
  });
  if (!itself) return;
  itself.remove();
  for (const stack of world.getLootTableManager().generateLootFromBlockPermutation(brokenBlockPermutation, new ItemStack(tool.typeId)) ?? []) dimension.spawnItem(stack, at);
}));
