// Waffen und Schilde, die ein Spieler seinen Soldaten gibt: Sie nehmen, was zu ihrer Art passt, und geben zurück, was sie vorher vom Spieler hatten – genau dieses Stück.
// Was daran hängt, wirkt auch in ihrer Hand (edge.js).
import { EnchantmentTypes, ItemStack } from "@minecraft/server";
import { report } from "../../core/time.js";
import { pack, unpack } from "../../items/stack.js";
import { isShield } from "../../mobs/shield.js";
import { TYPES } from "./types.js";

/** Was Java als Schwert, Axt oder Speer kennzeichnet, dazu der Streitkolben. Phasenklinge und Flammenpeitsche tragen das Kennzeichen hier nicht (sie schlagen anders zu), die
 *  Ritterlanze nur hier: Sie führt allein, wer selbst reitet. */
const BLADES = ["minecraft:is_sword", "minecraft:is_axe", "minecraft:is_spear"], MORE = new Set(["minecraft:mace", "kingdomsatwar:phase_blade", "kingdomsatwar:flame_whip"]);
const isWeapon = stack => MORE.has(stack.typeId) || !stack.typeId.startsWith("kingdomsatwar:knight_lance") && BLADES.some(tag => stack.hasTag(tag));
/** Merkt sich ein Stück ganz (`all`: auch Schmiedegüte, Rune, Fluch, eigene Verzauberungen, Beschreibung), dazu einzeln, was man oft braucht. */
export function gearOf(stack) {
  const gear = { id: stack.typeId, all: pack(stack) }, ench = stack.getComponent("minecraft:enchantable")?.getEnchantments() ?? [];
  if (stack.nameTag) gear.name = stack.nameTag;
  if (ench.length) gear.ench = Object.fromEntries(ench.map(e => [e.type.id.replace("minecraft:", ""), e.level]));
  return gear;
}
/** Dasselbe Stück wieder. */
export function gearStack(gear) {
  try {
    if (gear.all) return unpack(gear.all);
    // (bis Fassung 1.0.4 merkten sie sich nur Kennung, Name, Verzauberungen und Abnutzung)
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
/**
 * Dasselbe Stück nur zum Nachsehen: so weit, wie craft/pieces.js in einen Gegenstand hineinsieht. Einen echten darf ein Script nicht herstellen, während ein Treffer fällt – und gerade
 * da wird manchmal zum ersten Mal gefragt, was an der Waffe hängt.
 */
export const glimpse = ({ id, all, ench = {} }) => ({
  typeId: id,
  getDynamicProperty: key => all?.own?.[key],
  getComponent: name => (name === "minecraft:enchantable" ? { getEnchantments: () => Object.entries(ench).map(([type, level]) => ({ type: { id: type }, level })) } : undefined),
});
/** In welche Hand gehört dieses Stück bei dieser Art? "w" (Waffe), "s" (Schild) oder nichts. */
export function handFor(type, stack) {
  const id = stack.typeId, { ranged, crossbow, shielded } = TYPES[type];
  if (crossbow) return /crossbow$/.test(id) ? "w" : undefined;
  if (ranged) return /bow$/.test(id) && !/crossbow$/.test(id) ? "w" : undefined;
  if (shielded && isShield(id)) return "s";
  return isWeapon(stack) ? "w" : undefined;
}
