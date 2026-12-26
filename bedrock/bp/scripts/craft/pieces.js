// Was ist das für ein Stück? Art, Stärke und Material von Waffen, Werkzeugen und Rüstungen – eigenen (Tabellen) und denen von Minecraft.
import { PIECES } from "../data/craft_pieces.js";
import { MATERIALS } from "../data/recipes_forge.js";
import { iconOf } from "../core/icons.js";

export const WORN = { head: "Head", chest: "Chest", legs: "Legs", feet: "Feet" };
const TOOL = /^minecraft:(wooden|stone|copper|iron|golden|diamond|netherite)_(sword|axe|pickaxe|shovel|hoe|spear)$/;
const ARMOR = /^minecraft:(leather|copper|chainmail|iron|golden|diamond|netherite)_(helmet|chestplate|leggings|boots)$/;
const PART = { helmet: "head", chestplate: "chest", leggings: "legs", boots: "feet" };
const POINTS = { leather: [1, 3, 2, 1], copper: [2, 4, 3, 1], chainmail: [2, 5, 4, 1], iron: [2, 6, 5, 2], golden: [2, 5, 3, 1], diamond: [3, 8, 6, 3], netherite: [3, 8, 6, 3] };
const OTHER = {
  "minecraft:turtle_helmet": ["head", 2], "minecraft:elytra": ["chest", 0], "minecraft:mace": ["mace", 6], "minecraft:trident": ["trident", 8], "minecraft:bow": ["bow", 0],
  "minecraft:crossbow": ["crossbow", 0], "minecraft:fishing_rod": ["fishing_rod", 0], "minecraft:shield": ["shield", 0], "minecraft:shears": ["shears", 0],
  "minecraft:flint_and_steel": ["flintsteel", 0], "minecraft:brush": ["brush", 0], "minecraft:carrot_on_a_stick": ["carrot_stick", 0],
};
const known = new Map();

/** [Art, Stärke]: sword, axe, pickaxe, shovel, hoe, spear, mace, trident, bow, crossbow, fishing_rod, shield, head, chest, legs, feet … – oder `undefined`. */
export function piece(id) {
  if (known.has(id)) return known.get(id);
  let found = OTHER[id] ?? (id.startsWith("kingdomsatwar:") ? PIECES[id.slice(14)] : undefined);
  if (!found) {
    const tool = TOOL.exec(id), armor = tool ? undefined : ARMOR.exec(id);
    if (tool) found = [tool[2], 0];
    else if (armor) found = [PART[armor[2]], POINTS[armor[1]][["helmet", "chestplate", "leggings", "boots"].indexOf(armor[2])]];
  }
  known.set(id, found);
  return found;
}
/** Das Bild eines Stücks für Fenster (bei Minecraft heißen Holz und Gold im Bildnamen anders, Speere liegen in einem eigenen Ordner). */
export function pictureOf(id) {
  const found = iconOf(id);
  if (found || !id.startsWith("minecraft:") || !piece(id)) return found;
  const file = id.slice(10).replace("wooden_", "wood_").replace("golden_", "gold_");
  return `textures/items/${file.endsWith("_spear") ? "spear/" : ""}${file}`;
}
export const kindOf = stack => (stack ? piece(stack.typeId)?.[0] : undefined);
export const powerOf = stack => (stack ? piece(stack.typeId)?.[1] ?? 0 : 0);

/** Unzerbrechliches (die Stücke des Schöpfers) lässt sich verzaubern, trägt aber weder Rune noch Fluch und braucht keinen Schmied. */
const eternal = stack => !!piece(stack.typeId)?.[2];
const MELEE = new Set(["sword", "axe", "spear", "mace", "trident"]), TOOLS = new Set(["axe", "pickaxe", "shovel", "hoe"]);
/** Eine Nahkampfwaffe (keine Hacke, Schaufel oder Spitzhacke)? */
export const isWeapon = stack => MELEE.has(kindOf(stack)) && !eternal(stack);
export const isTool = stack => TOOLS.has(kindOf(stack));
/** Der Platz am Körper (head, chest, legs, feet) oder `undefined`. */
export const armorSlot = stack => (WORN[kindOf(stack)] ? kindOf(stack) : undefined);
/** Ein Rüstungsteil, das auch schützt (keine Flügel). */
export const isArmor = stack => !!armorSlot(stack) && powerOf(stack) > 0 && !eternal(stack);

const METAL = {
  wooden: ["minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks", "minecraft:acacia_planks", "minecraft:dark_oak_planks",
    "minecraft:mangrove_planks", "minecraft:cherry_planks", "minecraft:pale_oak_planks", "minecraft:bamboo_planks", "minecraft:crimson_planks", "minecraft:warped_planks"],
  stone: ["minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:blackstone"], copper: ["minecraft:copper_ingot"], iron: ["minecraft:iron_ingot"], chainmail: ["minecraft:iron_ingot"],
  golden: ["minecraft:gold_ingot"], diamond: ["minecraft:diamond"], netherite: ["minecraft:netherite_ingot"], leather: ["minecraft:leather"],
};
const REPAIR = { "minecraft:turtle_helmet": ["minecraft:turtle_scute"], "minecraft:mace": ["minecraft:breeze_rod"], "minecraft:elytra": ["minecraft:phantom_membrane"] };
/** Womit man es am Schmiedeamboss schmiedet (Kennungen, bei der Trollkeule eine Gruppe: { tags }) – oder `undefined`, wenn es sich nicht schmieden lässt. */
export function materials(stack) {
  if (!stack) return undefined;
  const found = TOOL.exec(stack.typeId) ?? ARMOR.exec(stack.typeId);
  return MATERIALS[stack.typeId] ?? REPAIR[stack.typeId] ?? (found ? METAL[found[1]] : undefined);
}

/** Ist dieser Stapel so ein Material? */
export const isMaterial = (stack, need) => need.some(n => (typeof n === "string" ? n === stack.typeId : [...n.tags.matchAll(/'([^']+)'/g)].some(([, tag]) => stack.hasTag(tag))));
/** Eine Kennung, unter der man das Material kennt (von einer Gruppe ihr bekanntester Vertreter). */
export const materialId = need => (typeof need[0] === "string" ? need[0] : "minecraft:oak_log");

// ------------------------------------------------------------------------------------------- was an einem Stück hängt
export const forgeOf = stack => stack?.getDynamicProperty("kaw:forge") ?? 0;
export const runeOf = stack => stack?.getDynamicProperty("kaw:rune");
/** Der Fluch eines Stücks: { id, lifted } – oder `undefined`. */
export function curseOf(stack) {
  const id = stack?.getDynamicProperty("kaw:curse");
  return id ? { id, lifted: !!stack.getDynamicProperty("kaw:lifted") } : undefined;
}
export const isCursed = stack => !!curseOf(stack) && !curseOf(stack).lifted;
/** Die Verzauberungen der Mod: { dragonslayer: 2, … } */
export function magicOf(stack) {
  const text = stack?.getDynamicProperty("kaw:ench");
  return text ? JSON.parse(text) : {};
}
export const magic = (stack, id) => magicOf(stack)[id] ?? 0;

/** Stufe einer Verzauberung von Minecraft (0: keine). */
export function vanilla(stack, id) {
  try {
    return stack?.getComponent("minecraft:enchantable")?.getEnchantment(id)?.level ?? 0;
  } catch {
    return 0;
  }
}
export function vanillaAll(stack) {
  try {
    return Object.fromEntries((stack?.getComponent("minecraft:enchantable")?.getEnchantments() ?? []).map(e => [e.type.id.replace("minecraft:", ""), e.level]));
  } catch {
    return {};
  }
}
