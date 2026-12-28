// Ein Fisch als Gegenstand: Name, Seltenheit und Größe der Art stehen in der Beschreibung (der Gegenstand ist nur die Gestalt), so stapeln Fische einer Art.
// Dazu wie in Java ihre Heimat, wozu die Küche sie nimmt und was sie bewirkt, wenn man sie isst.
import { ItemStack } from "@minecraft/server";
import { join, t } from "../core/text.js";
import { effectText } from "../craft/names.js";
import { find, isFish, RARITIES, speciesOf, waterOf } from "./kinds.js";

const COLORS = ["§f", "§a", "§b", "§d", "§6"];
export const fishName = id => t(`fish.kingdomsatwar.${id}`);
export const rarityColor = rarity => COLORS[rarity];
export const biomeName = biome => t(biome.startsWith("kingdomsatwar:") ? `biome.kingdomsatwar.${biome.slice(14)}` : `kaw.biome.${biome.replace("minecraft:", "")}`);
/** Was gegessen schadet, steht rot da, alles andere blau. */
export const HARM = new Set(["blindness", "darkness", "hunger", "levitation", "mining_fatigue", "nausea", "poison", "slowness", "weakness", "wither"]);
export function loreOf(fish) {
  const water = waterOf(fish), odd = fish.special === "none" ? [] : [join(" §d", t(`fishing.kingdomsatwar.special.${fish.special}`))];
  const eaten = [...odd, ...fish.effects.map(effect => join(HARM.has(effect[0]) ? " §c" : " §9", effectText(effect)))];
  return [
    join(COLORS[fish.rarity], fishName(fish.id)), join("§8", t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), "§7 · ", t("fishing.kingdomsatwar.size", fish.low, fish.high)),
    ...(fish.biome ? [join("§3", t("item.kingdomsatwar.fish.home", biomeName(fish.biome)))] : []),
    ...(water ? [join("§8", t("kitchen.kingdomsatwar.fish_tooltip", t(`kitchen.kingdomsatwar.fish.${water}`)))] : []),
    ...(eaten.length ? [join("§5", t("fishing.kingdomsatwar.eaten")), ...eaten] : []),
  ];
}
export function fishStack(id, count = 1) {
  const fish = find(id), stack = new ItemStack(fish.item, count);
  if (!fish.item.startsWith("minecraft:")) stack.setLore(loreOf(fish));
  return stack;
}
/** Fische aus früheren Fassungen tragen eine kürzere Beschreibung: Damit neue derselben Art sich dazustapeln, bekommen sie die heutige. */
export function refresh(container) {
  for (let i = 0; i < container.size; i++) {
    const slot = container.getSlot(i);
    if (!slot.hasItem() || slot.typeId.startsWith("minecraft:") || !isFish(slot.typeId)) continue;
    const fish = speciesOf(slot.getItem()), lore = fish && loreOf(fish);
    if (lore && slot.getRawLore().length !== lore.length) slot.setLore(lore);
  }
}
