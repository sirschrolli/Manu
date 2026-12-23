// Namen von Gegenständen, Blöcken und Wesen als übersetzbarer Text: eigene stehen in unseren Sprachdateien, die von Minecraft übersetzt das
// Spiel selbst (wir kennen nur ihren Schlüssel).
import { BlockTypes, ItemTypes } from "@minecraft/server";
import { entityName, itemName, t } from "../core/text.js";

export function thingName(id) {
  if (!id.startsWith("minecraft:")) return itemName(id);
  const key = ItemTypes.get(id)?.localizationKey ?? BlockTypes.get(id)?.localizationKey;
  return key ? t(key) : id.slice(10);
}
export const creatureName = id => (id.startsWith("minecraft:") ? t(`entity.${id.slice(10)}.name`) : entityName(id));

/** „Die Schattenwelt“, „Gruft“ … – jede Welt, auch die der Kämpfe und Dungeons (rp/texts/geschichte.keys). */
export const worldName = id => t(`kaw.story.world.${id.replace(/^.*:/, "")}`);
