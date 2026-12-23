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

/** So lange noch, in wirklichen Minuten (ein Tag im Spiel dauert zwanzig): „einer Minute“, „7 Minuten“ – dahinter steht ein „in“. */
export function minutes(ticks) {
  const n = Math.max(1, Math.ceil(ticks / 1200));
  return n === 1 ? t("kaw.story.minute") : t("kaw.story.minutes", n);
}

/** „Die Schattenwelt“, „Gruft“ … – jede Welt, auch die der Kämpfe und Dungeons (rp/texts/geschichte.keys). */
export const worldName = id => t(`kaw.story.world.${id.replace(/^.*:/, "")}`);
