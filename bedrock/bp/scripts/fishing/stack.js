// Ein Fisch als Gegenstand: Name und Seltenheit der Art stehen in der Beschreibung (der Gegenstand ist nur die Gestalt), so stapeln Fische einer Art.
import { ItemStack } from "@minecraft/server";
import { join, t } from "../core/text.js";
import { find, RARITIES, waterOf } from "./kinds.js";

const COLORS = ["§f", "§a", "§b", "§d", "§6"];
export const fishName = id => t(`fish.kingdomsatwar.${id}`);
export const rarityColor = rarity => COLORS[rarity];
export function fishStack(id, count = 1) {
  const fish = find(id), stack = new ItemStack(fish.item, count);
  if (fish.item.startsWith("minecraft:")) return stack;
  const water = waterOf(fish);
  stack.setLore([
    join(COLORS[fish.rarity], t(`fish.kingdomsatwar.${id}`)), join("§8", t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`)),
    ...(water ? [join("§8", t("kitchen.kingdomsatwar.fish_tooltip", t(`kitchen.kingdomsatwar.fish.${water}`)))] : []),
  ]);
  return stack;
}
