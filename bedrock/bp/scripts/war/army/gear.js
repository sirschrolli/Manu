// Waffen und Schilde, die ein Spieler seinen Soldaten gibt: Sie nehmen, was zu ihrer Art passt, und geben zurück, was sie vorher vom Spieler hatten.
import { EnchantmentTypes, ItemStack } from "@minecraft/server";
import { report } from "../../core/time.js";
import { TYPES } from "./types.js";

const SWORD = /_sword$|blade$|_dagger$|khopesh|cutlass|_fang$/, AXE = /_axe$|labrys|halberd|_club$|hammer$|morning_star|sickle/, SPEAR = /_spear$|trident$|knight_lance|star_lance/;
/** Merkt sich ein Stück: Kennung, Name, Verzauberungen, Abnutzung. */
export function gearOf(stack) {
  const gear = { id: stack.typeId }, ench = stack.getComponent("minecraft:enchantable")?.getEnchantments() ?? [], worn = stack.getComponent("minecraft:durability")?.damage;
  if (stack.nameTag) gear.name = stack.nameTag;
  if (ench.length) gear.ench = Object.fromEntries(ench.map(e => [e.type.id.replace("minecraft:", ""), e.level]));
  if (worn) gear.dmg = worn;
  return gear;
}
export function gearStack(gear) {
  try {
    const stack = new ItemStack(gear.id);
    if (gear.name) stack.nameTag = gear.name;
    if (gear.ench) stack.getComponent("minecraft:enchantable")?.addEnchantments(Object.entries(gear.ench).map(([id, level]) => ({ type: EnchantmentTypes.get(id), level })).filter(e => e.type));
    const durability = stack.getComponent("minecraft:durability");
    if (gear.dmg && durability) durability.damage = Math.min(gear.dmg, durability.maxDurability - 1);
    return stack;
  } catch (error) {
    report("Ausrüstung", error);
    return undefined;
  }
}
/** In welche Hand gehört dieses Stück bei dieser Art? "w" (Waffe), "s" (Schild) oder nichts. */
export function handFor(type, id) {
  const { ranged, crossbow, shielded } = TYPES[type];
  if (crossbow) return /crossbow$/.test(id) ? "w" : undefined;
  if (ranged) return /bow$/.test(id) && !/crossbow$/.test(id) ? "w" : undefined;
  if (shielded && /shield$/.test(id)) return "s";
  return SWORD.test(id) || AXE.test(id) || SPEAR.test(id) || id === "minecraft:mace" ? "w" : undefined;
}
